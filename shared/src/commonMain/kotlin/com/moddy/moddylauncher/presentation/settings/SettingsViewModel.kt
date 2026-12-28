package com.moddy.moddylauncher.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.process.SandboxEnvironmentInfo
import com.moddy.moddylauncher.core.process.SandboxLaunchWrapper
import com.moddy.moddylauncher.core.util.ColorHexUtil
import com.moddy.moddylauncher.domain.model.BorderIntensity
import com.moddy.moddylauncher.domain.model.CornerRadiusPreset
import com.moddy.moddylauncher.domain.model.JavaRequirementInfo
import com.moddy.moddylauncher.domain.model.LauncherSettings
import com.moddy.moddylauncher.domain.model.SidebarStyle
import com.moddy.moddylauncher.domain.model.UiScalePreset
import com.moddy.moddylauncher.domain.model.UpdateCheckResult
import com.moddy.moddylauncher.domain.model.UpdateInfo
import com.moddy.moddylauncher.domain.repository.LanguageInfo
import com.moddy.moddylauncher.domain.repository.TranslationRepository
import com.moddy.moddylauncher.domain.usecase.CheckForUpdatesUseCase
import com.moddy.moddylauncher.domain.usecase.FactoryResetLauncherUseCase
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
import java.awt.Desktop
import java.io.File

enum class SettingsTab(val titleKey: String) {
    GENERAL("settings.tab_general"),
    PERSONALIZATION("settings.tab_personalization"),
    INSTANCES("settings.tab_instances"),
    SANDBOX("settings.tab_sandbox"),
    JAVA("settings.tab_java"),
    UPDATES("settings.tab_updates"),
    ADVANCED("settings.tab_advanced"),
}

data class SettingsUiState(
    val activeTab: SettingsTab = SettingsTab.GENERAL,
    val settings: LauncherSettings = LauncherSettings(),
    val availableLanguages: List<LanguageInfo> = emptyList(),
    val languageFeedback: String? = null,
    // Personalization custom hex input
    val customAccentInput: String = LauncherSettings().accentColorHex,
    val customAccentError: Boolean = false,
    val personalizationFeedback: String? = null,
    // Sandbox environment detection
    val sandboxEnvironment: SandboxEnvironmentInfo = SandboxLaunchWrapper.detectEnvironment(),
    // Factory Reset confirmation dialog
    val showFactoryResetDialog: Boolean = false,
    val factoryResetDeleteInstances: Boolean = false,
    val resettingLauncher: Boolean = false,
    val factoryResetError: String? = null,
    // Instance defaults & Java
    val jreOptions: List<String> = listOf("Default", "8", "17", "21", "25"),
    val javaRequirements: List<JavaRequirementInfo> = emptyList(),
    val widthInput: String = "",
    val heightInput: String = "",
    // Updates
    val checkingUpdate: Boolean = false,
    val updateInfo: UpdateInfo? = null,
    val updateStatusMessage: String = "v${AppConfig.APP_VERSION}",
    val downloadingUpdate: Boolean = false,
    val updateDownloadProgress: Float = 0f,
    val updateDownloadDetail: String = "",
    // Activity Logs Export
    val exportingLogs: Boolean = false,
    val logsExportMessage: String? = null,
    val logsExportError: Boolean = false,
)

class SettingsViewModel(
    private val observeSettings: ObserveSettingsUseCase,
    private val updateSettings: UpdateSettingsUseCase,
    private val translationRepository: TranslationRepository,
    private val getJavaRequirements: GetJavaRequirementsUseCase,
    private val getJreList: GetJreListUseCase,
    private val installJre: InstallJreUseCase,
    private val checkForUpdates: CheckForUpdatesUseCase,
    private val installAppUpdate: InstallAppUpdateUseCase,
    private val factoryResetLauncher: FactoryResetLauncherUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        val current = observeSettings().value
        _uiState.update {
            it.copy(
                settings = current,
                customAccentInput = current.accentColorHex,
                availableLanguages = translationRepository.observeAvailableLanguages().value,
                widthInput = current.defaultWidth.takeIf { w -> w > 0 }?.toString().orEmpty(),
                heightInput = current.defaultHeight.takeIf { h -> h > 0 }?.toString().orEmpty(),
            )
        }

        viewModelScope.launch {
            val (reqs, sandboxEnv) = withContext(Dispatchers.IO) {
                getJavaRequirements() to SandboxLaunchWrapper.detectEnvironment()
            }
            _uiState.update {
                it.copy(
                    javaRequirements = reqs,
                    sandboxEnvironment = sandboxEnv,
                )
            }
        }

        viewModelScope.launch {
            observeSettings().collect { latest ->
                _uiState.update { state ->
                    state.copy(
                        settings = latest,
                        customAccentInput = if (!state.customAccentError) latest.accentColorHex else state.customAccentInput,
                    )
                }
            }
        }

        viewModelScope.launch {
            translationRepository.observeAvailableLanguages().collect { langs ->
                _uiState.update { it.copy(availableLanguages = langs) }
            }
        }

        loadAvailableJres()
    }

    private fun loadAvailableJres() {
        viewModelScope.launch {
            val (remoteJres, systemJres) = withContext(Dispatchers.IO) {
                val remote = runCatching { getJreList() }.getOrDefault(listOf(8, 17, 21, 25))
                val detected = runCatching {
                    com.moddy.moddylauncher.core.java.JavaRuntimeDetector.detectAll()
                        .filterNot { it.isManaged }
                        .map { it.executablePath }
                }.getOrDefault(emptyList())
                remote to detected
            }

            val options = buildList {
                add("Default")
                addAll(remoteJres.ifEmpty { listOf(8, 17, 21, 25) }.map { it.toString() })
                addAll(systemJres)
            }.distinct()

            _uiState.update { it.copy(jreOptions = options) }
        }
    }

    fun selectTab(tab: SettingsTab) {
        _uiState.update {
            it.copy(
                activeTab = tab,
                javaRequirements = if (tab == SettingsTab.JAVA) getJavaRequirements() else it.javaRequirements,
                sandboxEnvironment = if (tab == SettingsTab.SANDBOX) SandboxLaunchWrapper.detectEnvironment() else it.sandboxEnvironment,
                personalizationFeedback = null,
            )
        }
    }

    // ---- Personalization ----

    fun selectAccentColorPreset(hex: String) {
        val normalized = normalizeHex(hex) ?: return
        _uiState.update {
            it.copy(
                customAccentInput = normalized,
                customAccentError = false,
                personalizationFeedback = null,
            )
        }
        updateSettings { it.copy(accentColorHex = normalized) }
    }

    fun confirmCustomAccentColor(hex: String) {
        val normalized = normalizeHex(hex) ?: return
        _uiState.update {
            it.copy(
                customAccentInput = normalized,
                customAccentError = false,
                personalizationFeedback = null,
            )
        }
        updateSettings { it.withCustomAccentColor(normalized) }
    }

    fun onCustomAccentInputChange(raw: String) {
        val cleaned = raw.trim().take(7)
        val parsed = ColorHexUtil.parseHexColor(cleaned)
        if (parsed != null) {
            val formatted = ColorHexUtil.toHex(parsed)
            _uiState.update {
                it.copy(
                    customAccentInput = cleaned,
                    customAccentError = false,
                    personalizationFeedback = null,
                )
            }
            updateSettings { it.copy(accentColorHex = formatted) }
        } else {
            _uiState.update {
                it.copy(
                    customAccentInput = cleaned,
                    customAccentError = cleaned.isNotBlank(),
                )
            }
        }
    }

    fun setCornerRadiusPreset(preset: CornerRadiusPreset) {
        updateSettings { it.copy(cornerRadiusPreset = preset) }
        _uiState.update { it.copy(personalizationFeedback = null) }
    }

    fun setBorderIntensity(intensity: BorderIntensity) {
        updateSettings { it.copy(borderIntensity = intensity) }
        _uiState.update { it.copy(personalizationFeedback = null) }
    }

    fun setEnableModalBlur(enabled: Boolean) {
        updateSettings { it.copy(enableModalBlur = enabled) }
        _uiState.update { it.copy(personalizationFeedback = null) }
    }

    fun togglePureBlackOled(enabled: Boolean) {
        updateSettings { it.copy(pureBlackOled = enabled) }
        _uiState.update { it.copy(personalizationFeedback = null) }
    }

    fun toggleCompactMode(enabled: Boolean) {
        updateSettings { it.copy(compactMode = enabled) }
        _uiState.update { it.copy(personalizationFeedback = null) }
    }

    fun setUiScale(scale: UiScalePreset) {
        updateSettings { it.copy(uiScale = scale) }
        _uiState.update { it.copy(personalizationFeedback = null) }
    }

    fun toggleReduceMotion(enabled: Boolean) {
        updateSettings { it.copy(reduceMotion = enabled) }
        _uiState.update { it.copy(personalizationFeedback = null) }
    }

    fun setSidebarStyle(style: SidebarStyle) {
        updateSettings { it.copy(sidebarStyle = style) }
        _uiState.update { it.copy(personalizationFeedback = null) }
    }

    fun toggleDiscordRichPresence(enabled: Boolean) {
        updateSettings { it.copy(discordRichPresenceEnabled = enabled) }
        _uiState.update { it.copy(personalizationFeedback = null) }
    }

    fun resetPersonalization() {
        val updated = updateSettings { it.resetPersonalization() }
        _uiState.update {
            it.copy(
                customAccentInput = updated.accentColorHex,
                customAccentError = false,
                personalizationFeedback = "personalization.reset_done",
            )
        }
    }

    // ---- Sandbox Mode (Global Configuration) ----

    fun toggleSandboxDefault(enabled: Boolean) {
        updateSettings { it.copy(sandboxDefaultEnabled = enabled) }
    }

    fun toggleSandboxReadOnlyShared(enabled: Boolean) {
        updateSettings { it.copy(sandboxReadOnlySharedDirs = enabled) }
    }

    fun toggleSandboxBlockNetwork(enabled: Boolean) {
        updateSettings { it.copy(sandboxBlockNetwork = enabled) }
    }

    fun refreshSandboxDetection() {
        _uiState.update { it.copy(sandboxEnvironment = SandboxLaunchWrapper.detectEnvironment()) }
    }

    // ---- Factory Reset ----

    fun openFactoryResetDialog() {
        _uiState.update {
            it.copy(
                showFactoryResetDialog = true,
                factoryResetDeleteInstances = false,
                factoryResetError = null,
            )
        }
    }

    fun dismissFactoryResetDialog() {
        if (_uiState.value.resettingLauncher) return
        _uiState.update {
            it.copy(
                showFactoryResetDialog = false,
                factoryResetError = null,
            )
        }
    }

    fun toggleFactoryResetDeleteInstances(deleteInstances: Boolean) {
        _uiState.update { it.copy(factoryResetDeleteInstances = deleteInstances) }
    }

    fun confirmFactoryReset(onResetComplete: () -> Unit) {
        if (_uiState.value.resettingLauncher) return
        val deleteInstances = _uiState.value.factoryResetDeleteInstances

        _uiState.update { it.copy(resettingLauncher = true, factoryResetError = null) }

        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    factoryResetLauncher(deleteInstancesAndWorlds = deleteInstances)
                }
            }

            if (result.isSuccess) {
                _uiState.update {
                    it.copy(
                        resettingLauncher = false,
                        showFactoryResetDialog = false,
                        factoryResetDeleteInstances = false,
                        factoryResetError = null,
                    )
                }
                onResetComplete()
            } else {
                _uiState.update {
                    it.copy(
                        resettingLauncher = false,
                        factoryResetError = result.exceptionOrNull()?.message ?: "Reset failed.",
                    )
                }
            }
        }
    }

    // ---- Language / XML i18n ----

    fun setLanguage(code: String) {
        translationRepository.setLanguage(code)
        _uiState.update { it.copy(languageFeedback = null) }
    }

    fun reloadLanguages() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { translationRepository.reloadLanguages() }
            _uiState.update {
                it.copy(languageFeedback = "XML reloaded (${it.availableLanguages.size} languages)")
            }
        }
    }

    fun openLanguagesFolder() {
        openFolder(LauncherPaths.languagesDir)
    }

    fun exportTranslationTemplate() {
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val out = File(LauncherPaths.languagesDir, "strings_template.xml")
                    translationRepository.exportTranslationTemplate(out)
                }
            }
            _uiState.update {
                it.copy(
                    languageFeedback = result.fold(
                        onSuccess = { file -> "Template saved: ${file.name}" },
                        onFailure = { err -> "Export failed: ${err.message}" },
                    ),
                )
            }
        }
    }

    fun openGameDirectory() {
        openFolder(LauncherPaths.launcher)
    }

    private fun openFolder(dir: File) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                dir.mkdirs()
                if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                    Desktop.getDesktop().open(dir)
                }
            }
        }
    }

    // ---- Instance defaults, Java & Updates ----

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
                updateStatusMessage = "Checking GitHub Releases (${AppConfig.GITHUB_OWNER}/${AppConfig.GITHUB_REPO})...",
            )
        }

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { checkForUpdates() }
            _uiState.update { state ->
                when (result) {
                    is UpdateCheckResult.UpdateAvailable -> state.copy(
                        checkingUpdate = false,
                        updateInfo = result.info,
                        updateStatusMessage = "New version available: v${result.info.latestVersion}",
                    )

                    is UpdateCheckResult.UpToDate -> state.copy(
                        checkingUpdate = false,
                        updateInfo = null,
                        updateStatusMessage = "Up to date (v${result.currentVersion}).",
                    )

                    is UpdateCheckResult.Error -> state.copy(
                        checkingUpdate = false,
                        updateStatusMessage = "Update check failed: ${result.message}",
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
                updateDownloadDetail = "Starting download...",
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
                        updateStatusMessage = "Update ready. Follow the installer to finish.",
                    )
                } else {
                    state.copy(
                        downloadingUpdate = false,
                        updateStatusMessage = "Update failed: ${result.exceptionOrNull()?.message ?: "unknown"}",
                    )
                }
            }
        }
    }

    fun exportLauncherLogs() {
        if (_uiState.value.exportingLogs) return
        viewModelScope.launch {
            val today = java.time.LocalDate.now().toString()
            val destination = com.moddy.moddylauncher.core.files.FilePickerController.pick(
                mode = com.moddy.moddylauncher.core.files.FilePickerMode.SAVE_FILE,
                title = "Export Launcher Logs",
                defaultFileName = "moddylauncher-logs-$today.zip",
                filters = listOf(
                    com.moddy.moddylauncher.core.files.FilePickerFilter("ZIP Archive (*.zip)", listOf("zip")),
                    com.moddy.moddylauncher.core.files.FilePickerFilter("Log File (*.log)", listOf("log")),
                ),
            ) ?: return@launch

            _uiState.update { it.copy(exportingLogs = true, logsExportMessage = null, logsExportError = false) }
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    com.moddy.moddylauncher.core.logging.LauncherActivityLogger.exportLogs(destination)
                }
            }
            _uiState.update { state ->
                result.fold(
                    onSuccess = { outFile ->
                        state.copy(
                            exportingLogs = false,
                            logsExportMessage = outFile.absolutePath,
                            logsExportError = false,
                        )
                    },
                    onFailure = { err ->
                        state.copy(
                            exportingLogs = false,
                            logsExportMessage = err.message ?: "Failed to export logs.",
                            logsExportError = true,
                        )
                    },
                )
            }
        }
    }

    fun openLogsDirectory() {
        runCatching {
            LauncherPaths.launcherLogs.mkdirs()
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(LauncherPaths.launcherLogs)
            }
        }
    }

    private fun normalizeHex(raw: String): String? {
        val parsed = ColorHexUtil.parseHexColor(raw) ?: return null
        return ColorHexUtil.toHex(parsed)
    }
}
