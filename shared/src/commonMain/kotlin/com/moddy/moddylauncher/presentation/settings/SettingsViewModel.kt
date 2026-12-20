package com.moddy.moddylauncher.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.domain.model.AppTheme
import com.moddy.moddylauncher.domain.model.JavaRequirementInfo
import com.moddy.moddylauncher.domain.model.LauncherSettings
import com.moddy.moddylauncher.domain.model.UpdateCheckResult
import com.moddy.moddylauncher.domain.model.UpdateInfo
import com.moddy.moddylauncher.domain.usecase.CheckForUpdatesUseCase
import com.moddy.moddylauncher.domain.usecase.GetJavaRequirementsUseCase
import com.moddy.moddylauncher.domain.usecase.GetJreListUseCase
import com.moddy.moddylauncher.domain.usecase.InstallAppUpdateUseCase
import com.moddy.moddylauncher.domain.usecase.InstallJreUseCase
import com.moddy.moddylauncher.domain.usecase.ObserveSettingsUseCase
import com.moddy.moddylauncher.domain.usecase.UpdateSettingsUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class SettingsTab(val title: String) {
    GENERAL("General"),
    INSTANCES("Instancias"),
    JAVA("Java"),
    UPDATES("Actualizaciones"),
}

data class SettingsUiState(
    val activeTab: SettingsTab = SettingsTab.GENERAL,
    val settings: LauncherSettings = LauncherSettings(),
    val jreOptions: List<String> = listOf("Default", "8", "17", "21"),
    val javaRequirements: List<JavaRequirementInfo> = emptyList(),
    val widthInput: String = "",
    val heightInput: String = "",
    val checkingUpdate: Boolean = false,
    val updateInfo: UpdateInfo? = null,
    val updateStatusMessage: String = "Version actual: v${AppConfig.APP_VERSION}",
    val downloadingUpdate: Boolean = false,
    val updateDownloadProgress: Float = 0f,
    val updateDownloadDetail: String = "",
)

class SettingsViewModel(
    private val observeSettings: ObserveSettingsUseCase,
    private val updateSettings: UpdateSettingsUseCase,
    private val getJavaRequirements: GetJavaRequirementsUseCase,
    private val getJreList: GetJreListUseCase,
    private val installJre: InstallJreUseCase,
    private val checkForUpdates: CheckForUpdatesUseCase,
    private val installAppUpdate: InstallAppUpdateUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        val current = observeSettings().value
        _uiState.update {
            it.copy(
                settings = current,
                widthInput = current.defaultWidth.takeIf { w -> w > 0 }?.toString().orEmpty(),
                heightInput = current.defaultHeight.takeIf { h -> h > 0 }?.toString().orEmpty(),
                javaRequirements = getJavaRequirements(),
            )
        }

        viewModelScope.launch {
            observeSettings().collect { latest ->
                _uiState.update { it.copy(settings = latest) }
            }
        }

        loadAvailableJres()
    }

    private fun loadAvailableJres() {
        viewModelScope.launch {
            val remoteJres = runCatching {
                withContext(Dispatchers.IO) { getJreList() }
            }.getOrDefault(listOf(8, 17, 21))

            val options = buildList {
                add("Default")
                addAll(remoteJres.ifEmpty { listOf(8, 17, 21) }.map { it.toString() })
            }.distinct()

            _uiState.update { it.copy(jreOptions = options) }
        }
    }

    fun selectTab(tab: SettingsTab) {
        _uiState.update {
            it.copy(
                activeTab = tab,
                javaRequirements = if (tab == SettingsTab.JAVA) getJavaRequirements() else it.javaRequirements,
            )
        }
    }

    fun setTheme(theme: AppTheme) {
        updateSettings { it.copy(theme = theme) }
    }

    fun setDefaultRam(ramGb: Int) {
        updateSettings {
            it.copy(
                defaultRamGb = ramGb,
                defaultJvmArgs = AppConfig.buildDefaultJvmArgs(ramGb),
            )
        }
    }

    fun setDefaultJvmArgs(args: String) {
        updateSettings { it.copy(defaultJvmArgs = args) }
    }

    fun setDefaultJavaExec(javaExec: String) {
        updateSettings { it.copy(defaultJavaExec = javaExec) }
    }

    fun setDefaultWidth(value: String) {
        val digits = value.filter(Char::isDigit)
        _uiState.update { it.copy(widthInput = digits) }
        updateSettings { it.copy(defaultWidth = digits.toLongOrNull() ?: 0L) }
    }

    fun setDefaultHeight(value: String) {
        val digits = value.filter(Char::isDigit)
        _uiState.update { it.copy(heightInput = digits) }
        updateSettings { it.copy(defaultHeight = digits.toLongOrNull() ?: 0L) }
    }

    fun toggleDefaultFullWindow(enabled: Boolean) {
        updateSettings { it.copy(defaultFullWindow = enabled) }
    }

    fun toggleSnapshots(enabled: Boolean) {
        updateSettings { it.copy(enableSnapshots = enabled) }
    }

    fun toggleOldVersions(enabled: Boolean) {
        updateSettings { it.copy(enableOldVersions = enabled) }
    }

    fun toggleAutoCheckUpdates(enabled: Boolean) {
        updateSettings { it.copy(autoCheckUpdates = enabled) }
    }

    fun setCurseForgeApiKey(key: String) {
        updateSettings { it.copy(curseForgeApiKey = key.trim()) }
    }

    fun setMicrosoftClientId(clientId: String) {
        updateSettings { it.copy(microsoftClientId = clientId.trim()) }
    }

    fun downloadRequiredJava(majorVersion: Int) {
        _uiState.update { state ->
            state.copy(
                javaRequirements = state.javaRequirements.map {
                    if (it.majorVersion == majorVersion) it.copy(downloading = true) else it
                },
            )
        }

        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { installJre(majorVersion) }
            }
            _uiState.update { it.copy(javaRequirements = getJavaRequirements()) }
        }
    }

    fun checkUpdatesNow() {
        if (_uiState.value.checkingUpdate || _uiState.value.downloadingUpdate) return

        _uiState.update {
            it.copy(
                checkingUpdate = true,
                updateStatusMessage = "Consultando GitHub Releases (${AppConfig.GITHUB_OWNER}/${AppConfig.GITHUB_REPO})...",
            )
        }

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { checkForUpdates() }
            _uiState.update { state ->
                when (result) {
                    is UpdateCheckResult.UpdateAvailable -> state.copy(
                        checkingUpdate = false,
                        updateInfo = result.info,
                        updateStatusMessage = "Nueva version disponible: v${result.info.latestVersion}",
                    )

                    is UpdateCheckResult.UpToDate -> state.copy(
                        checkingUpdate = false,
                        updateInfo = null,
                        updateStatusMessage = "Estas al dia (v${result.currentVersion}).",
                    )

                    is UpdateCheckResult.Error -> state.copy(
                        checkingUpdate = false,
                        updateStatusMessage = "No se pudo verificar: ${result.message}",
                    )
                }
            }
        }
    }

    fun installAvailableUpdate() {
        val info = _uiState.value.updateInfo ?: return
        if (_uiState.value.downloadingUpdate) return

        _uiState.update {
            it.copy(
                downloadingUpdate = true,
                updateDownloadProgress = 0.05f,
                updateDownloadDetail = "Iniciando descarga...",
            )
        }

        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    installAppUpdate(info) { progress, detail ->
                        _uiState.update {
                            it.copy(
                                updateDownloadProgress = progress,
                                updateDownloadDetail = detail,
                            )
                        }
                    }
                }
            }

            _uiState.update { state ->
                if (result.isSuccess) {
                    state.copy(
                        downloadingUpdate = false,
                        updateDownloadProgress = 1f,
                        updateStatusMessage = "Actualizacion lista. Sigue el instalador para finalizar.",
                    )
                } else {
                    state.copy(
                        downloadingUpdate = false,
                        updateStatusMessage = "Error al actualizar: ${result.exceptionOrNull()?.message ?: "desconocido"}",
                    )
                }
            }
        }
    }
}
