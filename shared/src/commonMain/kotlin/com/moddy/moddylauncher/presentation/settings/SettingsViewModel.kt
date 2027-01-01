package com.moddy.moddylauncher.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.process.SandboxEnvironmentInfo
import com.moddy.moddylauncher.core.process.SandboxLaunchWrapper
import com.moddy.moddylauncher.domain.model.*
import com.moddy.moddylauncher.domain.repository.LanguageInfo
import com.moddy.moddylauncher.domain.repository.TranslationRepository
import com.moddy.moddylauncher.domain.usecase.*
import com.moddy.moddylauncher.presentation.components.LauncherToastBus
import com.moddy.moddylauncher.presentation.components.LauncherToastKind
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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
    val savedSettings: LauncherSettings = LauncherSettings(),
    val settings: LauncherSettings = LauncherSettings(),
    val unsavedChangesWarning: String? = null,
    val availableLanguages: List<LanguageInfo> = emptyList(),
    val languageFeedback: String? = null,
    // Personalization feedback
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
    // Portable .moddyinst OS File Association
    val registeringAssociation: Boolean = false,
    val associationMessage: String? = null,
    val associationError: Boolean = false,
) {
    val hasUnsavedChanges: Boolean get() = settings != savedSettings
}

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
                savedSettings = current,
                settings = current,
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
                    if (state.hasUnsavedChanges) {
                        state.copy(savedSettings = latest)
                    } else {
                        state.copy(
                            savedSettings = latest,
                            settings = latest,
                            widthInput = latest.defaultWidth.takeIf { w -> w > 0 }?.toString().orEmpty(),
                            heightInput = latest.defaultHeight.takeIf { h -> h > 0 }?.toString().orEmpty(),
                        )
                    }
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

    private fun updateDraft(transform: (LauncherSettings) -> LauncherSettings) {
        _uiState.update { state ->
            val updated = transform(state.settings)
            state.copy(
                settings = updated,
                unsavedChangesWarning = if (updated == state.savedSettings) null else state.unsavedChangesWarning,
            )
        }
    }

    fun applyChanges() {
        val state = _uiState.value
        val draft = state.settings
        if (draft == state.savedSettings) {
            _uiState.update { it.copy(unsavedChangesWarning = null) }
            return
        }
        val languageChanged = draft.language != state.savedSettings.language
        updateSettings { draft }
        if (languageChanged) {
            translationRepository.setLanguage(draft.language)
        }
        val committed = observeSettings().value
        _uiState.update {
            it.copy(
                savedSettings = committed,
                settings = committed,
                widthInput = committed.defaultWidth.takeIf { w -> w > 0 }?.toString().orEmpty(),
                heightInput = committed.defaultHeight.takeIf { h -> h > 0 }?.toString().orEmpty(),
                unsavedChangesWarning = null,
            )
        }
        LauncherToastBus.show(
            title = "Settings",
            message = "Settings applied.",
            kind = LauncherToastKind.SUCCESS,
        )
    }

    fun discardChanges() {
        val saved = observeSettings().value
        _uiState.update {
            it.copy(
                savedSettings = saved,
                settings = saved,
                widthInput = saved.defaultWidth.takeIf { w -> w > 0 }?.toString().orEmpty(),
                heightInput = saved.defaultHeight.takeIf { h -> h > 0 }?.toString().orEmpty(),
                unsavedChangesWarning = null,
                personalizationFeedback = null,
                languageFeedback = null,
            )
        }
    }

    private fun loadAvailableJres() {
        viewModelScope.launch {
            val (remoteJres, systemJres) = withContext(Dispatchers.IO) {
                val remote = runCatching { getJreList() }.onFailure {
                    if (it is CancellationException) {
                        ensureActive()
                    }
                }.getOrDefault(listOf(8, 17, 21, 25))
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
        val current = _uiState.value
        if (tab == current.activeTab) return
        if (current.hasUnsavedChanges) {
            _uiState.update { it.copy(unsavedChangesWarning = "settings.unsaved_tab_warning") }
            LauncherToastBus.show(
                title = "Unsaved Changes",
                message = "Apply or discard your changes before switching tabs.",
                kind = LauncherToastKind.WARNING,
            )
            return
        }
        _uiState.update {
            it.copy(
                activeTab = tab,
                unsavedChangesWarning = null,
                javaRequirements = if (tab == SettingsTab.JAVA) getJavaRequirements() else it.javaRequirements,
                sandboxEnvironment = if (tab == SettingsTab.SANDBOX) SandboxLaunchWrapper.detectEnvironment() else it.sandboxEnvironment,
                personalizationFeedback = null,
            )
        }
    }

    // ---- Personalization ----

    fun setThemeMode(mode: ThemeMode) {
        updateDraft { it.copy(themeMode = mode) }
        _uiState.update { it.copy(personalizationFeedback = null) }
    }

    fun setCornerRadiusPreset(preset: CornerRadiusPreset) {
        updateDraft { it.copy(cornerRadiusPreset = preset) }
        _uiState.update { it.copy(personalizationFeedback = null) }
    }

    fun setEnableModalBlur(enabled: Boolean) {
        updateDraft { it.copy(enableModalBlur = enabled) }
        _uiState.update { it.copy(personalizationFeedback = null) }
    }

    fun togglePureBlackOled(enabled: Boolean) {
        updateDraft { it.copy(pureBlackOled = enabled) }
        _uiState.update { it.copy(personalizationFeedback = null) }
    }

    fun toggleCompactMode(enabled: Boolean) {
        updateDraft { it.copy(compactMode = enabled) }
        _uiState.update { it.copy(personalizationFeedback = null) }
    }

    fun toggleReduceMotion(enabled: Boolean) {
        updateDraft { it.copy(reduceMotion = enabled) }
        _uiState.update { it.copy(personalizationFeedback = null) }
    }

    fun setSidebarStyle(style: SidebarStyle) {
        updateDraft { it.copy(sidebarStyle = style) }
        _uiState.update { it.copy(personalizationFeedback = null) }
    }

    fun toggleDiscordRichPresence(enabled: Boolean) {
        updateDraft { it.copy(discordRichPresenceEnabled = enabled) }
        _uiState.update { it.copy(personalizationFeedback = null) }
    }

    fun resetPersonalization() {
        updateDraft { it.resetPersonalization() }
        _uiState.update {
            it.copy(personalizationFeedback = "personalization.reset_done")
        }
    }

    // ---- Sandbox Mode (Global Configuration) ----

    fun toggleSandboxDefault(enabled: Boolean) {
        updateDraft { it.copy(sandboxDefaultEnabled = enabled) }
    }

    fun toggleSandboxReadOnlyShared(enabled: Boolean) {
        updateDraft { it.copy(sandboxReadOnlySharedDirs = enabled) }
    }

    fun toggleSandboxBlockNetwork(enabled: Boolean) {
        updateDraft { it.copy(sandboxBlockNetwork = enabled) }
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
        updateDraft { it.copy(language = code) }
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
        val clamped = com.moddy.moddylauncher.core.system.SystemHardware.clampRamGb(ramGb)
        updateDraft {
            it.copy(
                defaultRamGb = clamped,
                defaultJvmArgs = AppConfig.buildDefaultJvmArgs(clamped),
            )
        }
    }

    fun setDefaultJvmArgs(args: String) {
        updateDraft { it.copy(defaultJvmArgs = args) }
    }

    fun setDefaultJavaExec(javaExec: String) {
        updateDraft { it.copy(defaultJavaExec = javaExec) }
    }

    fun setDefaultWidth(value: String) {
        val digits = value.filter(Char::isDigit)
        _uiState.update { it.copy(widthInput = digits) }
        updateDraft { it.copy(defaultWidth = digits.toLongOrNull() ?: 0L) }
    }

    fun setDefaultHeight(value: String) {
        val digits = value.filter(Char::isDigit)
        _uiState.update { it.copy(heightInput = digits) }
        updateDraft { it.copy(defaultHeight = digits.toLongOrNull() ?: 0L) }
    }

    fun toggleDefaultFullWindow(enabled: Boolean) {
        updateDraft { it.copy(defaultFullWindow = enabled) }
    }

    fun toggleSnapshots(enabled: Boolean) {
        updateDraft { it.copy(enableSnapshots = enabled) }
    }

    fun toggleOldVersions(enabled: Boolean) {
        updateDraft { it.copy(enableOldVersions = enabled) }
    }

    fun toggleAutoCheckUpdates(enabled: Boolean) {
        updateDraft { it.copy(autoCheckUpdates = enabled) }
    }

    fun setCurseForgeApiKey(key: String) {
        updateDraft { it.copy(curseForgeApiKey = key.trim()) }
    }

    fun setMicrosoftClientId(clientId: String) {
        updateDraft { it.copy(microsoftClientId = clientId.trim()) }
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
            }.onFailure {
                if (it is CancellationException) {
                    ensureActive()
                }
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

    fun registerFileAssociation() {
        if (_uiState.value.registeringAssociation) return
        _uiState.update {
            it.copy(
                registeringAssociation = true,
                associationMessage = null,
                associationError = false,
            )
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                com.moddy.moddylauncher.core.system.FileAssociationManager.registerUserAssociation()
            }
            _uiState.update {
                it.copy(
                    registeringAssociation = false,
                    associationMessage = result.message,
                    associationError = !result.success,
                )
            }
        }
    }
}
