package com.moddy.moddylauncher.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.data.local.AddonRepositoryImpl
import com.moddy.moddylauncher.domain.model.AppTheme
import com.moddy.moddylauncher.domain.model.ButtonStyleVariant
import com.moddy.moddylauncher.domain.model.InstalledLauncherAddon
import com.moddy.moddylauncher.domain.model.JavaRequirementInfo
import com.moddy.moddylauncher.domain.model.LauncherSettings
import com.moddy.moddylauncher.domain.model.UpdateCheckResult
import com.moddy.moddylauncher.domain.model.UpdateInfo
import com.moddy.moddylauncher.domain.repository.AddonRepository
import com.moddy.moddylauncher.domain.repository.LanguageInfo
import com.moddy.moddylauncher.domain.repository.TranslationRepository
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
import java.awt.Desktop
import java.io.File
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

enum class SettingsTab(val titleKey: String) {
    GENERAL("settings.tab_general"),
    ADDONS("settings.tab_addons"),
    INSTANCES("settings.tab_instances"),
    JAVA("settings.tab_java"),
    UPDATES("settings.tab_updates"),
}

data class SettingsUiState(
    val activeTab: SettingsTab = SettingsTab.GENERAL,
    val settings: LauncherSettings = LauncherSettings(),
    val availableLanguages: List<LanguageInfo> = emptyList(),
    val installedAddons: List<InstalledLauncherAddon> = emptyList(),
    val activeThemeAddonId: String = "modern",
    val luaErrors: Map<String, String> = emptyMap(),
    val luaLogs: Map<String, List<String>> = emptyMap(),
    val editingLuaAddonId: String? = null,
    val editingLuaCode: String = "",
    val exportAddonName: String = "",
    val addonFeedback: String? = null,
    val languageFeedback: String? = null,
    val jreOptions: List<String> = listOf("Default", "8", "17", "21"),
    val javaRequirements: List<JavaRequirementInfo> = emptyList(),
    val widthInput: String = "",
    val heightInput: String = "",
    val checkingUpdate: Boolean = false,
    val updateInfo: UpdateInfo? = null,
    val updateStatusMessage: String = "v${AppConfig.APP_VERSION}",
    val downloadingUpdate: Boolean = false,
    val updateDownloadProgress: Float = 0f,
    val updateDownloadDetail: String = "",
)

class SettingsViewModel(
    private val observeSettings: ObserveSettingsUseCase,
    private val updateSettings: UpdateSettingsUseCase,
    private val addonRepository: AddonRepository,
    private val translationRepository: TranslationRepository,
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
        val addons = addonRepository.observeAddons().value
        val resolved = addonRepository.resolveAppearance(current)
        _uiState.update {
            it.copy(
                settings = current,
                availableLanguages = translationRepository.observeAvailableLanguages().value,
                installedAddons = addons,
                activeThemeAddonId = resolved.activeThemeAddonId,
                luaErrors = resolved.luaErrors,
                luaLogs = resolved.luaLogs,
                widthInput = current.defaultWidth.takeIf { w -> w > 0 }?.toString().orEmpty(),
                heightInput = current.defaultHeight.takeIf { h -> h > 0 }?.toString().orEmpty(),
                javaRequirements = getJavaRequirements(),
            )
        }

        viewModelScope.launch {
            observeSettings().collect { latest ->
                val appearance = addonRepository.resolveAppearance(latest)
                _uiState.update {
                    it.copy(
                        settings = latest,
                        activeThemeAddonId = appearance.activeThemeAddonId,
                        luaErrors = appearance.luaErrors,
                        luaLogs = appearance.luaLogs,
                    )
                }
            }
        }

        viewModelScope.launch {
            addonRepository.observeAddons().collect { latestAddons ->
                val appearance = addonRepository.resolveAppearance(_uiState.value.settings)
                _uiState.update {
                    it.copy(
                        installedAddons = latestAddons,
                        activeThemeAddonId = appearance.activeThemeAddonId,
                        luaErrors = appearance.luaErrors,
                        luaLogs = appearance.luaLogs,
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

    // ---- Themes, Addons & Visual Lua ----

    fun setTheme(theme: AppTheme) {
        val addonId = AddonRepositoryImpl.addonIdFor(theme)
        updateSettings { it.copy(theme = theme, activeThemeAddonId = addonId) }
    }

    fun selectThemeAddon(addonId: String) {
        val mappedTheme = AddonRepositoryImpl.appThemeForAddonId(addonId) ?: _uiState.value.settings.theme
        updateSettings {
            it.copy(
                theme = mappedTheme,
                activeThemeAddonId = addonId,
            )
        }
    }

    fun toggleVisualAddon(addonId: String, enabled: Boolean) {
        updateSettings { current ->
            val updated = if (enabled) {
                (current.enabledVisualAddonIds + addonId).distinct()
            } else {
                current.enabledVisualAddonIds.filterNot { it == addonId }
            }
            current.copy(enabledVisualAddonIds = updated)
        }
    }

    fun toggleOverrideVisualStyle(enabled: Boolean) {
        updateSettings { it.copy(overrideVisualStyle = enabled) }
    }

    fun setButtonStyleVariant(variant: ButtonStyleVariant) {
        updateSettings {
            it.copy(
                overrideVisualStyle = true,
                buttonStyleVariant = variant,
            )
        }
    }

    fun setButtonCornerRadius(radiusDp: Float) {
        updateSettings {
            it.copy(
                overrideVisualStyle = true,
                buttonCornerRadiusDp = radiusDp.coerceIn(0f, 24f),
            )
        }
    }

    fun setPanelCornerRadius(radiusDp: Float) {
        updateSettings {
            it.copy(
                overrideVisualStyle = true,
                panelCornerRadiusDp = radiusDp.coerceIn(0f, 24f),
            )
        }
    }

    fun onExportAddonNameChange(name: String) {
        _uiState.update { it.copy(exportAddonName = name) }
    }

    fun exportCurrentStyleAsAddon() {
        val name = _uiState.value.exportAddonName.trim().ifBlank { "Custom Theme" }
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val appearance = addonRepository.resolveAppearance(_uiState.value.settings)
                    addonRepository.exportStyleAsAddon(
                        name = name,
                        description = "Custom exported style (${appearance.style.buttonStyle.name}, ${appearance.style.buttonCornerRadiusDp.toInt()}dp radius)",
                        palette = appearance.palette,
                        style = appearance.style,
                    )
                }
            }
            result.onSuccess { created ->
                selectThemeAddon(created.id)
                updateSettings { it.copy(overrideVisualStyle = false) }
                _uiState.update {
                    it.copy(
                        exportAddonName = "",
                        addonFeedback = "Addon saved: ${created.manifest.name}",
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(addonFeedback = "Error: ${err.message}") }
            }
        }
    }

    fun openLuaEditor(addon: InstalledLauncherAddon) {
        _uiState.update {
            it.copy(
                editingLuaAddonId = addon.id,
                editingLuaCode = addon.luaSource.orEmpty(),
                addonFeedback = null,
            )
        }
    }

    fun onLuaCodeChange(code: String) {
        _uiState.update { it.copy(editingLuaCode = code) }
    }

    fun closeLuaEditor() {
        _uiState.update { it.copy(editingLuaAddonId = null, editingLuaCode = "") }
    }

    fun saveEditingLuaScript() {
        val addonId = _uiState.value.editingLuaAddonId ?: return
        val script = _uiState.value.editingLuaCode
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    addonRepository.saveLuaScript(addonId, script)
                }
            }
            result.onSuccess {
                // Ensure the visual addon is enabled so changes apply live
                if (!it.manifest.isTheme && addonId !in _uiState.value.settings.enabledVisualAddonIds) {
                    toggleVisualAddon(addonId, true)
                }
                val appearance = addonRepository.resolveAppearance(_uiState.value.settings)
                val err = appearance.luaErrors[addonId]
                _uiState.update { state ->
                    state.copy(
                        luaErrors = appearance.luaErrors,
                        luaLogs = appearance.luaLogs,
                        addonFeedback = if (err != null) "Lua error: $err" else "Lua visual script applied!",
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(addonFeedback = "Failed to save Lua: ${err.message}") }
            }
        }
    }

    fun importAddonFromChooser() {
        javax.swing.SwingUtilities.invokeLater {
            val chooser = JFileChooser().apply {
                dialogTitle = "Import Launcher Addon (.zip, .json, .lua)"
                fileFilter = FileNameExtensionFilter("Launcher Addons (*.zip, *.json, *.lua)", "zip", "json", "lua")
            }
            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                val chosen = chooser.selectedFile ?: return@invokeLater
                viewModelScope.launch {
                    val result = runCatching {
                        withContext(Dispatchers.IO) { addonRepository.importAddon(chosen) }
                    }
                    result.onSuccess { imported ->
                        if (imported.manifest.isTheme) {
                            selectThemeAddon(imported.id)
                        } else {
                            toggleVisualAddon(imported.id, true)
                        }
                        _uiState.update { it.copy(addonFeedback = "Imported addon: ${imported.manifest.name}") }
                    }.onFailure { err ->
                        _uiState.update { it.copy(addonFeedback = "Import error: ${err.message}") }
                    }
                }
            }
        }
    }

    fun reloadAddons() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { addonRepository.reloadAddons() }
            _uiState.update { it.copy(addonFeedback = "Reloaded ${list.size} addons") }
        }
    }

    fun deleteAddon(addonId: String) {
        viewModelScope.launch {
            val deleted = withContext(Dispatchers.IO) { addonRepository.deleteAddon(addonId) }
            if (deleted) {
                updateSettings { current ->
                    current.copy(
                        theme = if (current.activeThemeAddonId == addonId) AppTheme.MODERN else current.theme,
                        activeThemeAddonId = if (current.activeThemeAddonId == addonId) {
                            AddonRepositoryImpl.addonIdFor(AppTheme.MODERN)
                        } else {
                            current.activeThemeAddonId
                        },
                        enabledVisualAddonIds = current.enabledVisualAddonIds.filterNot { it == addonId },
                    )
                }
                _uiState.update {
                    it.copy(
                        editingLuaAddonId = if (it.editingLuaAddonId == addonId) null else it.editingLuaAddonId,
                        addonFeedback = "Addon deleted",
                    )
                }
            }
        }
    }

    fun openAddonsFolder() {
        openFolder(LauncherPaths.addonsDir)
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
}
