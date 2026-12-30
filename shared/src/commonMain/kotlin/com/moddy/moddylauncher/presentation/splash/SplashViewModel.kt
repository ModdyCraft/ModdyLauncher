package com.moddy.moddylauncher.presentation.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moddy.moddylauncher.core.cache.StartupPreloadCache
import com.moddy.moddylauncher.domain.model.UpdateCheckResult
import com.moddy.moddylauncher.domain.model.UpdateInfo
import com.moddy.moddylauncher.domain.model.VersionType
import com.moddy.moddylauncher.domain.usecase.CheckForUpdatesUseCase
import com.moddy.moddylauncher.domain.usecase.DownloadManifestUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstanceDiskSummaryUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstanceWorldsUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstancesUseCase
import com.moddy.moddylauncher.domain.usecase.GetJreListUseCase
import com.moddy.moddylauncher.domain.usecase.GetRecentWorldsUseCase
import com.moddy.moddylauncher.domain.usecase.GetUserUseCase
import com.moddy.moddylauncher.domain.usecase.GetMinecraftVersionsUseCase
import com.moddy.moddylauncher.domain.usecase.InstallAppUpdateUseCase
import com.moddy.moddylauncher.domain.usecase.ObserveSettingsUseCase
import com.moddy.moddylauncher.domain.usecase.PrepareInstanceUseCase
import com.moddy.moddylauncher.presentation.navigation.Route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicInteger

data class SplashUiState(
    val statusKey: String = "splash.starting",
    val statusArg: String? = null,
    val detailKey: String? = null,
    val detailRaw: String = "",
    val progress: Float = 0.15f,
    val availableUpdate: UpdateInfo? = null,
    val isDownloadingUpdate: Boolean = false,
    val updateError: String? = null,
    val destination: Route? = null,
)

class SplashViewModel(
    private val getUser: GetUserUseCase,
    private val getInstances: GetInstancesUseCase,
    private val getRecentWorlds: GetRecentWorldsUseCase,
    private val getInstanceWorlds: GetInstanceWorldsUseCase,
    private val getInstanceDiskSummary: GetInstanceDiskSummaryUseCase,
    private val prepareInstanceUseCase: PrepareInstanceUseCase,
    private val downloadManifest: DownloadManifestUseCase,
    private val getVersions: GetMinecraftVersionsUseCase,
    private val getJreList: GetJreListUseCase,
    private val startupPreloadCache: StartupPreloadCache,
    private val observeSettings: ObserveSettingsUseCase,
    private val checkForUpdates: CheckForUpdatesUseCase,
    private val installAppUpdate: InstallAppUpdateUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SplashUiState())
    val uiState: StateFlow<SplashUiState> = _uiState.asStateFlow()

    init {
        startBootSequence()
    }

    private fun startBootSequence() {
        viewModelScope.launch {
            val autoUpdateEnabled = observeSettings().value.autoCheckUpdates
            val totalTasks = if (autoUpdateEnabled) 4 else 3
            val completedTasks = AtomicInteger(0)

            _uiState.update {
                it.copy(
                    statusKey = "splash.loading_parallel",
                    statusArg = null,
                    detailKey = "splash.detail_boot",
                    detailRaw = "",
                    progress = 0.18f,
                )
            }

            fun onTaskCompleted() {
                val done = completedTasks.incrementAndGet()
                val ratio = 0.18f + (done.toFloat() / totalTasks.toFloat()) * 0.74f
                _uiState.update { current ->
                    if (current.availableUpdate == null) {
                        current.copy(progress = ratio.coerceIn(current.progress, 0.92f))
                    } else {
                        current
                    }
                }
            }

            val updateResult: UpdateCheckResult? = coroutineScope {
                // 1. Preload local instances + all worlds/saves + readiness + disk summaries
                val localDataJob = async(Dispatchers.IO) {
                    runCatching {
                        val instances = getInstances()
                        val recentWorldsDeferred = async(Dispatchers.IO) { getRecentWorlds(instances, limit = null) }
                        val worldsByInstDeferred = async(Dispatchers.IO) {
                            instances.associate { inst -> inst.id to getInstanceWorlds(inst) }
                        }
                        val readyIdsDeferred = async(Dispatchers.IO) {
                            instances.filter { prepareInstanceUseCase.isReady(it) }.map { it.id }.toSet()
                        }
                        val diskSummariesDeferred = async(Dispatchers.IO) { getInstanceDiskSummary(instances) }

                        startupPreloadCache.updateHomeSnapshot(
                            recentWorlds = recentWorldsDeferred.await(),
                            worldsByInstanceId = worldsByInstDeferred.await(),
                            readyInstanceIds = readyIdsDeferred.await(),
                            diskSummaries = diskSummariesDeferred.await(),
                        )
                    }
                    onTaskCompleted()
                }

                // 2. Refresh Mojang manifest (with offline timeout fallback) + parse release versions
                val manifestJob = async(Dispatchers.IO) {
                    val synced = withTimeoutOrNull(NETWORK_TIMEOUT_MS) {
                        runCatching { downloadManifest() }.isSuccess
                    } == true
                    runCatching {
                        val releaseIds = getVersions(VersionType.release).map { it.id }
                        startupPreloadCache.updateReleaseVersions(releaseIds)
                    }
                    onTaskCompleted()
                    synced
                }

                // 3. Preload available Adoptium JRE versions (offline timeout falls back gracefully)
                val jreJob = async(Dispatchers.IO) {
                    val jres = withTimeoutOrNull(NETWORK_TIMEOUT_MS) {
                        runCatching { getJreList() }.getOrNull()
                    }
                    if (!jres.isNullOrEmpty()) {
                        startupPreloadCache.updateJreVersions(jres)
                    }
                    onTaskCompleted()
                }

                // 4. Check GitHub Releases in parallel with offline timeout (skip silently on error/timeout)
                val updateJob = if (autoUpdateEnabled) {
                    async(Dispatchers.IO) {
                        val res = withTimeoutOrNull(NETWORK_TIMEOUT_MS) {
                            runCatching { checkForUpdates() }.getOrNull()
                        }
                        onTaskCompleted()
                        res
                    }
                } else {
                    null
                }

                localDataJob.await()
                val manifestOnline = manifestJob.await()
                jreJob.await()
                val update = updateJob?.await()

                if (!manifestOnline && update !is UpdateCheckResult.UpdateAvailable) {
                    _uiState.update {
                        it.copy(
                            statusKey = "splash.offline_mode",
                            statusArg = null,
                            detailKey = null,
                            detailRaw = "",
                        )
                    }
                }

                update
            }

            // Pause on splash ONLY when a newer release is available and awaiting user choice
            if (updateResult is UpdateCheckResult.UpdateAvailable) {
                _uiState.update {
                    it.copy(
                        statusKey = "splash.update_available",
                        statusArg = updateResult.info.latestVersion,
                        detailKey = null,
                        detailRaw = updateResult.info.releaseName,
                        progress = 0.92f,
                        availableUpdate = updateResult.info,
                    )
                }
                return@launch
            }

            finishBootNavigation()
        }
    }

    fun installUpdateNow() {
        val info = _uiState.value.availableUpdate ?: return
        if (_uiState.value.isDownloadingUpdate) return

        _uiState.update {
            it.copy(
                isDownloadingUpdate = true,
                updateError = null,
                statusKey = "splash.downloading_update",
                statusArg = info.latestVersion,
                detailKey = "splash.preparing_download",
                detailRaw = "",
                progress = 0.05f,
            )
        }

        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    installAppUpdate(info) { progress, detail ->
                        _uiState.update {
                            it.copy(
                                progress = progress,
                                detailKey = null,
                                detailRaw = detail,
                            )
                        }
                    }
                }
            }

            if (result.isSuccess) {
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        statusKey = "splash.installer_started",
                        statusArg = null,
                        detailKey = "splash.installer_detail",
                        detailRaw = "",
                        progress = 1f,
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        updateError = result.exceptionOrNull()?.message ?: "Update download failed.",
                        statusKey = "splash.update_failed",
                        statusArg = null,
                    )
                }
            }
        }
    }

    fun skipUpdate() {
        _uiState.update {
            it.copy(
                availableUpdate = null,
                isDownloadingUpdate = false,
                updateError = null,
            )
        }
        viewModelScope.launch {
            finishBootNavigation()
        }
    }

    private suspend fun finishBootNavigation() {
        val existingUser = withContext(Dispatchers.IO) { getUser() }
        val nextRoute = if (existingUser != null) Route.Home else Route.Auth

        _uiState.update {
            it.copy(
                statusKey = if (existingUser != null) "splash.welcome" else "splash.preparing_access",
                statusArg = existingUser?.username,
                detailKey = null,
                detailRaw = "",
                progress = 1f,
                destination = nextRoute,
            )
        }
    }

    companion object {
        const val NETWORK_TIMEOUT_MS = 4_000L
    }
}
