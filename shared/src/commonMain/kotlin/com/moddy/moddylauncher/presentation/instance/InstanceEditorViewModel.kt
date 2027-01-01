package com.moddy.moddylauncher.presentation.instance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstanceCreatePreset
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.InstanceIcon
import com.moddy.moddylauncher.domain.model.LoaderVersionStability
import com.moddy.moddylauncher.domain.model.ModLoaderVersion
import com.moddy.moddylauncher.domain.model.VersionType
import com.moddy.moddylauncher.domain.usecase.GetInstanceByIdUseCase
import com.moddy.moddylauncher.domain.usecase.GetJreListUseCase
import com.moddy.moddylauncher.domain.usecase.GetLoaderVersionsUseCase
import com.moddy.moddylauncher.domain.usecase.GetMinecraftVersionsUseCase
import com.moddy.moddylauncher.domain.usecase.ObserveSettingsUseCase
import com.moddy.moddylauncher.domain.usecase.ResourceCompatibilityMatcher
import com.moddy.moddylauncher.domain.usecase.SaveInstanceUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class InstanceEditorUiState(
    val editingId: Int? = null,
    val instanceName: String = "",
    val instanceNamePlaceholder: String = "New Instance",
    val iconKey: String = InstanceIcon.DEFAULT.key,
    val availableVersionTypes: List<VersionType> = listOf(
        VersionType.release,
        VersionType.snapshot,
        VersionType.old_beta,
        VersionType.old_alpha,
    ),
    val versionFilter: VersionType = VersionType.release,
    val clientFilter: ClientType = ClientType.vanilla,
    val version: String = "",
    val versions: List<String> = emptyList(),
    val loaderVersion: String = "",
    val loaderVersions: List<String> = emptyList(),
    val loaderVersionEntries: List<ModLoaderVersion> = emptyList(),
    val showUnstableLoaders: Boolean = false,
    val loadingLoaderVersions: Boolean = false,
    val ramGb: Int = 4,
    val javaExecutable: String = "Default",
    val jreList: List<String> = listOf("Default"),
    val jvmArgs: String = AppConfig.DEFAULT_JVM_ARGS,
    val width: String = "",
    val height: String = "",
    val fullWindow: Boolean = false,
    val showAdvanced: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
) {
    val isEditing: Boolean get() = editingId != null
    val needsLoaderVersion: Boolean get() = clientFilter != ClientType.vanilla

    val visibleLoaderEntries: List<ModLoaderVersion>
        get() = if (showUnstableLoaders) {
            loaderVersionEntries
        } else {
            val releases = loaderVersionEntries.filter { it.stability == LoaderVersionStability.RELEASE }
            // Never return empty if only beta/alpha builds exist (e.g. NeoForge 26.1+)
            releases.ifEmpty { loaderVersionEntries }
        }

    val selectedLoaderEntry: ModLoaderVersion?
        get() = loaderVersionEntries.firstOrNull { it.version == loaderVersion }

    val hasUnstableLoaderBuilds: Boolean
        get() = loaderVersionEntries.any { it.stability != LoaderVersionStability.RELEASE }
}

class InstanceEditorViewModel(
    private val getVersions: GetMinecraftVersionsUseCase,
    private val getLoaderVersions: GetLoaderVersionsUseCase,
    private val getJreList: GetJreListUseCase,
    private val getInstanceById: GetInstanceByIdUseCase,
    private val saveInstance: SaveInstanceUseCase,
    private val observeSettings: ObserveSettingsUseCase,
    private val startupPreloadCache: com.moddy.moddylauncher.core.cache.StartupPreloadCache,
) : ViewModel() {

    private val _uiState = MutableStateFlow(InstanceEditorUiState())
    val uiState: StateFlow<InstanceEditorUiState> = _uiState.asStateFlow()

    private var loadedInstance: InstanceData? = null
    private var loaderFetchJob: Job? = null

    fun load(instanceId: Int?, preset: InstanceCreatePreset? = null) {
        viewModelScope.launch {
            val globalSettings = observeSettings().value
            val allowedTypes = VersionType.availableFor(
                enableSnapshots = globalSettings.enableSnapshots,
                enableOldVersions = globalSettings.enableOldVersions,
            )

            _uiState.value = InstanceEditorUiState(
                editingId = instanceId,
                availableVersionTypes = allowedTypes,
                javaExecutable = globalSettings.defaultJavaExec,
                jvmArgs = globalSettings.defaultJvmArgs,
                width = globalSettings.defaultWidth.takeIf { it > 0 }?.toString().orEmpty(),
                height = globalSettings.defaultHeight.takeIf { it > 0 }?.toString().orEmpty(),
                fullWindow = globalSettings.defaultFullWindow,
                loading = true,
            )

            val existing = instanceId?.let { id ->
                withContext(Dispatchers.IO) { getInstanceById(id) }
            }
            loadedInstance = existing

            val targetFilter = existing?.let { VersionType.fromName(it.versionFilter) } ?: VersionType.release
            val effectiveTypes = if (targetFilter !in allowedTypes) allowedTypes + targetFilter else allowedTypes
            val targetClient = existing?.let { ClientType.fromName(it.clientFilter) }
                ?: preset?.loader
                ?: ClientType.vanilla

            val jres = startupPreloadCache.jreVersions ?: runCatching {
                withContext(Dispatchers.IO) { getJreList() }
            }.getOrDefault(emptyList()).also { startupPreloadCache.updateJreVersions(it) }

            val jreOptions = buildList {
                add("Default")
                addAll(jres.map { it.toString() })
            }.distinct()

            val cachedReleaseIds = if (targetFilter == VersionType.release) {
                startupPreloadCache.releaseVersionIds
            } else {
                null
            }
            val versionIds = cachedReleaseIds ?: runCatching {
                withContext(Dispatchers.IO) { getVersions(targetFilter).map { it.id } }
            }.getOrDefault(emptyList()).also { ids ->
                if (targetFilter == VersionType.release) startupPreloadCache.updateReleaseVersions(ids)
            }
            val presetVersion = preset?.minecraftVersion?.takeIf { it.isNotBlank() }
            val selectedVersion = existing?.version?.takeIf { it.isNotBlank() }
                ?: presetVersion?.takeIf { it in versionIds || versionIds.isEmpty() }
                ?: presetVersion
                ?: versionIds.firstOrNull().orEmpty()

            val finalVersions = buildList {
                if (selectedVersion.isNotBlank() && selectedVersion !in versionIds) {
                    add(selectedVersion)
                }
                addAll(versionIds)
            }

            val effectiveJvmArgs = existing?.jvmArgs?.ifBlank { globalSettings.defaultJvmArgs }
                ?: globalSettings.defaultJvmArgs
            val parsedRam = com.moddy.moddylauncher.core.system.SystemHardware.clampRamGb(
                ResourceCompatibilityMatcher.parseRamGb(effectiveJvmArgs, globalSettings.defaultRamGb),
            )

            val defaultIconKey = existing?.iconKey
                ?: preset?.iconKey
                ?: InstanceIcon.entries.random().key

            _uiState.update {
                it.copy(
                    editingId = existing?.id,
                    instanceName = existing?.instanceName ?: preset?.suggestedName.orEmpty(),
                    instanceNamePlaceholder = defaultInstanceName(selectedVersion, targetClient),
                    iconKey = defaultIconKey,
                    availableVersionTypes = effectiveTypes,
                    versionFilter = targetFilter,
                    clientFilter = targetClient,
                    version = selectedVersion,
                    versions = finalVersions,
                    loaderVersion = existing?.loaderVersion.orEmpty(),
                    ramGb = parsedRam,
                    javaExecutable = existing?.javaExec?.ifBlank { globalSettings.defaultJavaExec }
                        ?: globalSettings.defaultJavaExec,
                    jreList = jreOptions,
                    jvmArgs = effectiveJvmArgs,
                    width = existing?.width?.takeIf { w -> w > 0 }?.toString()
                        ?: globalSettings.defaultWidth.takeIf { w -> w > 0 }?.toString().orEmpty(),
                    height = existing?.height?.takeIf { h -> h > 0 }?.toString()
                        ?: globalSettings.defaultHeight.takeIf { h -> h > 0 }?.toString().orEmpty(),
                    fullWindow = existing?.fullWindow ?: globalSettings.defaultFullWindow,
                    loading = false,
                    error = if (versionIds.isEmpty()) {
                        "Could not load Minecraft versions. Check your internet connection."
                    } else {
                        null
                    },
                )
            }

            if (targetClient != ClientType.vanilla && selectedVersion.isNotBlank()) {
                refreshLoaderVersions(targetClient, selectedVersion, preferred = existing?.loaderVersion.orEmpty())
            }
        }
    }

    private fun refreshLoaderVersions(
        loader: ClientType,
        mcVersion: String,
        preferred: String = "",
    ) {
        loaderFetchJob?.cancel()
        if (loader == ClientType.vanilla || mcVersion.isBlank()) {
            _uiState.update {
                it.copy(
                    loaderVersions = emptyList(),
                    loaderVersionEntries = emptyList(),
                    loaderVersion = "",
                    loadingLoaderVersions = false,
                )
            }
            return
        }

        _uiState.update { it.copy(loadingLoaderVersions = true, error = null) }
        loaderFetchJob = viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    getLoaderVersions(loader, mcVersion)
                }
            }
            val entries = result.getOrDefault(emptyList())
            val list = entries.map { it.version }
            val hasOnlyUnstable = entries.isNotEmpty() && entries.none { it.stability == LoaderVersionStability.RELEASE }
            val preferredMatch = preferred.takeIf { it.isNotBlank() && it in list }
            val recommendedVersion = entries.firstOrNull { it.recommended }?.version
            val firstStable = entries.firstOrNull { it.stability == LoaderVersionStability.RELEASE }?.version
            val selected = preferredMatch
                ?: recommendedVersion
                ?: firstStable
                ?: list.firstOrNull()
                ?: preferred

            _uiState.update {
                it.copy(
                    loaderVersions = list,
                    loaderVersionEntries = entries,
                    loaderVersion = selected,
                    showUnstableLoaders = if (hasOnlyUnstable) true else it.showUnstableLoaders,
                    loadingLoaderVersions = false,
                    error = when {
                        result.isFailure -> "Could not load ${loader.displayName} builds."
                        list.isEmpty() -> "${loader.displayName} has no published builds for Minecraft $mcVersion."
                        else -> null
                    },
                )
            }
        }
    }

    fun toggleShowUnstableLoaders(show: Boolean) {
        _uiState.update { state ->
            val next = state.copy(showUnstableLoaders = show)
            val visible = next.visibleLoaderEntries
            val currentStillVisible = visible.any { it.version == next.loaderVersion }
            val adjusted = if (currentStillVisible) next.loaderVersion else visible.firstOrNull()?.version ?: next.loaderVersion
            next.copy(loaderVersion = adjusted)
        }
    }

    fun setInstanceName(name: String) {
        _uiState.update { it.copy(instanceName = name, error = null) }
    }

    fun setIconKey(iconKey: String) {
        _uiState.update { it.copy(iconKey = iconKey) }
    }

    fun setClientFilter(clientName: String) {
        val loader = ClientType.fromName(clientName)
        if (loader == _uiState.value.clientFilter) return
        _uiState.update {
            it.copy(
                clientFilter = loader,
                instanceNamePlaceholder = defaultInstanceName(it.version, loader),
                error = null,
            )
        }
        refreshLoaderVersions(loader, _uiState.value.version)
    }

    fun setLoaderVersion(loaderVer: String) {
        _uiState.update { it.copy(loaderVersion = loaderVer, error = null) }
    }

    fun setVersionFilter(filterName: String) {
        val filter = VersionType.fromName(filterName)
        if (filter == _uiState.value.versionFilter) return

        _uiState.update { it.copy(versionFilter = filter, loading = true, error = null) }
        viewModelScope.launch {
            val versionsResult = runCatching {
                withContext(Dispatchers.IO) { getVersions(filter).map { it.id } }
            }
            val versionIds = versionsResult.getOrDefault(emptyList())
            var chosenVersion = ""
            _uiState.update { state ->
                chosenVersion = state.version.takeIf(versionIds::contains) ?: versionIds.firstOrNull().orEmpty()
                state.copy(
                    versions = versionIds,
                    version = chosenVersion,
                    instanceNamePlaceholder = defaultInstanceName(chosenVersion, state.clientFilter),
                    loading = false,
                    error = if (versionsResult.isFailure) "Error loading Minecraft versions." else null,
                )
            }
            if (_uiState.value.clientFilter != ClientType.vanilla) {
                refreshLoaderVersions(_uiState.value.clientFilter, chosenVersion)
            }
        }
    }

    fun setVersion(version: String) {
        _uiState.update {
            it.copy(
                version = version,
                instanceNamePlaceholder = defaultInstanceName(version, it.clientFilter),
                error = null,
            )
        }
        if (_uiState.value.clientFilter != ClientType.vanilla) {
            refreshLoaderVersions(_uiState.value.clientFilter, version)
        }
    }

    fun setRamGb(ramGb: Int) {
        val clamped = ramGb.coerceIn(2, 16)
        _uiState.update { state ->
            state.copy(
                ramGb = clamped,
                jvmArgs = ResourceCompatibilityMatcher.applyRamGb(state.jvmArgs, clamped),
            )
        }
    }

    fun setJavaExecutable(javaExec: String) {
        _uiState.update { it.copy(javaExecutable = javaExec) }
    }

    fun setJvmArgs(args: String) {
        _uiState.update {
            it.copy(
                jvmArgs = args,
                ramGb = ResourceCompatibilityMatcher.parseRamGb(args, it.ramGb),
            )
        }
    }

    fun setWidth(width: String) {
        _uiState.update { it.copy(width = width.filter(Char::isDigit)) }
    }

    fun setHeight(height: String) {
        _uiState.update { it.copy(height = height.filter(Char::isDigit)) }
    }

    fun toggleFullWindow(enabled: Boolean) {
        _uiState.update { it.copy(fullWindow = enabled) }
    }

    fun toggleAdvanced() {
        _uiState.update { it.copy(showAdvanced = !it.showAdvanced) }
    }

    fun save(onSaved: () -> Unit) {
        val state = _uiState.value
        if (state.version.isBlank()) {
            _uiState.update { it.copy(error = "Select a Minecraft version.") }
            return
        }
        if (state.needsLoaderVersion && state.loaderVersion.isBlank()) {
            _uiState.update {
                it.copy(error = "Select a compatible ${state.clientFilter.displayName} version.")
            }
            return
        }

        _uiState.update { it.copy(loading = true, error = null) }

        viewModelScope.launch {
            val finalName = state.instanceName.trim().ifEmpty {
                defaultInstanceName(state.version, state.clientFilter)
            }
            val instance = (loadedInstance ?: InstanceData(
                instanceName = finalName,
                versionFilter = state.versionFilter.name,
                clientFilter = state.clientFilter.name,
                version = state.version,
                loaderVersion = if (state.needsLoaderVersion) state.loaderVersion else "",
                iconKey = state.iconKey,
            )).copy(
                instanceName = finalName,
                versionFilter = state.versionFilter.name,
                clientFilter = state.clientFilter.name,
                version = state.version,
                loaderVersion = if (state.needsLoaderVersion) state.loaderVersion else "",
                javaExec = state.javaExecutable.ifBlank { "Default" },
                jvmArgs = state.jvmArgs,
                width = state.width.toLongOrNull() ?: 0L,
                height = state.height.toLongOrNull() ?: 0L,
                fullWindow = state.fullWindow,
                iconKey = state.iconKey,
            )

            withContext(Dispatchers.IO) {
                saveInstance(instance)
            }

            _uiState.update { it.copy(loading = false) }
            onSaved()
        }
    }

    companion object {
        /**
         * Builds the smart default instance name when the user leaves the name field blank:
         * - Vanilla: `"1.21.1"`
         * - Modloader: `"1.16.5 Forge"`, `"1.21.1 Fabric"`, `"1.21.1 NeoForge"`, `"1.20.4 Quilt"`
         */
        fun defaultInstanceName(version: String, loader: ClientType): String {
            val cleanVersion = version.trim()
            if (cleanVersion.isBlank()) return "Minecraft"
            return if (loader == ClientType.vanilla) cleanVersion else "$cleanVersion ${loader.displayName}"
        }
    }
}
