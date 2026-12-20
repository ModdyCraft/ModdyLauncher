package com.moddy.moddylauncher.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.util.ColorHexUtil
import kotlin.math.roundToInt
import com.moddy.moddylauncher.domain.model.AppTheme
import com.moddy.moddylauncher.domain.model.ButtonStyleVariant
import com.moddy.moddylauncher.domain.model.InstalledLauncherAddon
import com.moddy.moddylauncher.domain.model.JavaRequirementInfo
import com.moddy.moddylauncher.domain.model.MemoryRam
import com.moddy.moddylauncher.presentation.components.L4DBadge
import com.moddy.moddylauncher.presentation.components.L4DButton
import com.moddy.moddylauncher.presentation.components.L4DButtonVariant
import com.moddy.moddylauncher.presentation.components.L4DDropdown
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.components.L4DPanel
import com.moddy.moddylauncher.presentation.components.L4DSegmentedChoice
import com.moddy.moddylauncher.presentation.components.L4DTextField
import com.moddy.moddylauncher.presentation.theme.ClassicPalette
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.L4DPalette
import com.moddy.moddylauncher.presentation.theme.L4DTheme
import com.moddy.moddylauncher.presentation.theme.ModernPalette
import com.moddy.moddylauncher.presentation.theme.tr
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.roundToInt

@Composable
fun SettingsPanel(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    SettingsPanelContent(
        uiState = uiState,
        onSelectTab = viewModel::selectTab,
        onSelectOfficialTheme = viewModel::setTheme,
        onSelectLanguage = viewModel::setLanguage,
        onOpenLanguagesFolder = viewModel::openLanguagesFolder,
        onExportTranslationTemplate = viewModel::exportTranslationTemplate,
        onReloadLanguages = viewModel::reloadLanguages,
        onSelectThemeAddon = viewModel::selectThemeAddon,
        onToggleVisualAddon = viewModel::toggleVisualAddon,
        onToggleOverrideStyle = viewModel::toggleOverrideVisualStyle,
        onSelectButtonStyle = viewModel::setButtonStyleVariant,
        onButtonRadiusChange = viewModel::setButtonCornerRadius,
        onPanelRadiusChange = viewModel::setPanelCornerRadius,
        onExportAddonNameChange = viewModel::onExportAddonNameChange,
        onExportStyleAsAddon = viewModel::exportCurrentStyleAsAddon,
        onImportAddon = viewModel::importAddonFromChooser,
        onOpenAddonsFolder = viewModel::openAddonsFolder,
        onOpenGameDirectory = viewModel::openGameDirectory,
        onReloadAddons = viewModel::reloadAddons,
        onDeleteAddon = viewModel::deleteAddon,
        onOpenLuaEditor = viewModel::openLuaEditor,
        onLuaCodeChange = viewModel::onLuaCodeChange,
        onSaveLuaScript = viewModel::saveEditingLuaScript,
        onCloseLuaEditor = viewModel::closeLuaEditor,
        onSelectRam = viewModel::setDefaultRam,
        onJvmArgsChange = viewModel::setDefaultJvmArgs,
        onJavaExecChange = viewModel::setDefaultJavaExec,
        onWidthChange = viewModel::setDefaultWidth,
        onHeightChange = viewModel::setDefaultHeight,
        onToggleFullWindow = viewModel::toggleDefaultFullWindow,
        onToggleSnapshots = viewModel::toggleSnapshots,
        onToggleOldVersions = viewModel::toggleOldVersions,
        onToggleAutoUpdates = viewModel::toggleAutoCheckUpdates,
        onCurseForgeApiKeyChange = viewModel::setCurseForgeApiKey,
        onMicrosoftClientIdChange = viewModel::setMicrosoftClientId,
        onDownloadJava = viewModel::downloadRequiredJava,
        onCheckUpdates = viewModel::checkUpdatesNow,
        onInstallUpdate = viewModel::installAvailableUpdate,
        onClose = onClose,
        modifier = modifier,
    )
}

@Composable
fun SettingsPanelContent(
    uiState: SettingsUiState,
    onSelectTab: (SettingsTab) -> Unit,
    onSelectOfficialTheme: (AppTheme) -> Unit = {},
    onSelectLanguage: (String) -> Unit = {},
    onOpenLanguagesFolder: () -> Unit = {},
    onExportTranslationTemplate: () -> Unit = {},
    onReloadLanguages: () -> Unit = {},
    onSelectThemeAddon: (String) -> Unit = {},
    onToggleVisualAddon: (String, Boolean) -> Unit = { _, _ -> },
    onToggleOverrideStyle: (Boolean) -> Unit = {},
    onSelectButtonStyle: (ButtonStyleVariant) -> Unit = {},
    onButtonRadiusChange: (Float) -> Unit = {},
    onPanelRadiusChange: (Float) -> Unit = {},
    onExportAddonNameChange: (String) -> Unit = {},
    onExportStyleAsAddon: () -> Unit = {},
    onImportAddon: () -> Unit = {},
    onOpenAddonsFolder: () -> Unit = {},
    onOpenGameDirectory: () -> Unit = {},
    onReloadAddons: () -> Unit = {},
    onDeleteAddon: (String) -> Unit = {},
    onOpenLuaEditor: (InstalledLauncherAddon) -> Unit = {},
    onLuaCodeChange: (String) -> Unit = {},
    onSaveLuaScript: () -> Unit = {},
    onCloseLuaEditor: () -> Unit = {},
    onSelectRam: (Int) -> Unit,
    onJvmArgsChange: (String) -> Unit,
    onJavaExecChange: (String) -> Unit,
    onWidthChange: (String) -> Unit,
    onHeightChange: (String) -> Unit,
    onToggleFullWindow: (Boolean) -> Unit,
    onToggleSnapshots: (Boolean) -> Unit,
    onToggleOldVersions: (Boolean) -> Unit,
    onToggleAutoUpdates: (Boolean) -> Unit,
    onCurseForgeApiKeyChange: (String) -> Unit = {},
    onMicrosoftClientIdChange: (String) -> Unit = {},
    onDownloadJava: (Int) -> Unit,
    onCheckUpdates: () -> Unit,
    onInstallUpdate: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    val tabShape = RoundedCornerShape(L4DTheme.style.buttonCornerRadiusDp.coerceAtMost(12f).dp)

    val renderActiveSection: @Composable () -> Unit = {
        when (uiState.activeTab) {
            SettingsTab.GENERAL -> GeneralSettingsSection(
                uiState = uiState,
                onSelectOfficialTheme = onSelectOfficialTheme,
                onSelectLanguage = onSelectLanguage,
                onOpenLanguagesFolder = onOpenLanguagesFolder,
                onExportTranslationTemplate = onExportTranslationTemplate,
                onReloadLanguages = onReloadLanguages,
                onToggleSnapshots = onToggleSnapshots,
                onToggleOldVersions = onToggleOldVersions,
                onToggleAutoUpdates = onToggleAutoUpdates,
                onCurseForgeApiKeyChange = onCurseForgeApiKeyChange,
                onMicrosoftClientIdChange = onMicrosoftClientIdChange,
            )

            SettingsTab.ADDONS -> AddonsAndStyleSection(
                uiState = uiState,
                onSelectThemeAddon = onSelectThemeAddon,
                onToggleVisualAddon = onToggleVisualAddon,
                onToggleOverrideStyle = onToggleOverrideStyle,
                onSelectButtonStyle = onSelectButtonStyle,
                onButtonRadiusChange = onButtonRadiusChange,
                onPanelRadiusChange = onPanelRadiusChange,
                onExportAddonNameChange = onExportAddonNameChange,
                onExportStyleAsAddon = onExportStyleAsAddon,
                onImportAddon = onImportAddon,
                onOpenAddonsFolder = onOpenAddonsFolder,
                onReloadAddons = onReloadAddons,
                onDeleteAddon = onDeleteAddon,
                onOpenLuaEditor = onOpenLuaEditor,
                onLuaCodeChange = onLuaCodeChange,
                onSaveLuaScript = onSaveLuaScript,
                onCloseLuaEditor = onCloseLuaEditor,
            )

            SettingsTab.INSTANCES -> InstanceDefaultsSection(
                uiState = uiState,
                onSelectRam = onSelectRam,
                onJvmArgsChange = onJvmArgsChange,
                onJavaExecChange = onJavaExecChange,
                onWidthChange = onWidthChange,
                onHeightChange = onHeightChange,
                onToggleFullWindow = onToggleFullWindow,
                onOpenGameDirectory = onOpenGameDirectory,
            )

            SettingsTab.JAVA -> JavaRequirementsSection(
                requirements = uiState.javaRequirements,
                onDownloadJava = onDownloadJava,
            )

            SettingsTab.UPDATES -> UpdatesSection(
                uiState = uiState,
                onCheckUpdates = onCheckUpdates,
                onInstallUpdate = onInstallUpdate,
            )
        }
    }

    if (L4DTheme.isModern) {
        // Epic Games Launcher Two-Column Settings Layout
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 20.dp),
        ) {
            Text(
                text = tr("settings.title"),
                color = L4DColors.TextPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = tr("settings.subtitle"),
                color = L4DColors.TextSecondary,
                fontSize = 12.5.sp,
            )
            Spacer(Modifier.height(18.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                // Left Category Column
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .width(216.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(L4DColors.PanelBg)
                        .border(1.dp, L4DColors.Border, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                ) {
                    SettingsTab.entries.forEach { tab ->
                        val active = tab == uiState.activeTab
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (active) L4DColors.SurfaceElevated else androidx.compose.ui.graphics.Color.Transparent)
                                .clickable { onSelectTab(tab) }
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(16.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (active) L4DColors.Accent else androidx.compose.ui.graphics.Color.Transparent),
                            )
                            Text(
                                text = tr(tab.titleKey),
                                color = if (active) L4DColors.TextPrimary else L4DColors.TextSecondary,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(L4DColors.InputBg)
                            .border(1.dp, L4DColors.Border, RoundedCornerShape(8.dp))
                            .padding(10.dp),
                    ) {
                        Text(
                            text = tr("app.name"),
                            color = L4DColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "v${AppConfig.APP_VERSION}",
                            color = L4DColors.TextSecondary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }

                // Right Scrollable Settings Content Pane
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(10.dp))
                        .background(L4DColors.PanelBg)
                        .border(1.dp, L4DColors.Border, RoundedCornerShape(10.dp))
                        .verticalScroll(scrollState)
                        .padding(22.dp),
                ) {
                    renderActiveSection()
                }
            }
        }
        return
    }

    L4DPanel(
        title = tr("settings.title"),
        subtitle = tr("settings.subtitle"),
        modifier = modifier.fillMaxSize(),
        headerAction = {
            Icon(
                imageVector = L4DIcons.Close,
                contentDescription = tr("common.close"),
                tint = L4DColors.TextSecondary,
                modifier = Modifier
                    .size(20.dp)
                    .clickable(onClick = onClose)
                    .pointerHoverIcon(PointerIcon.Hand),
            )
        },
    ) {
        // 5-Tab Bar: General | Addons & Style | Instances | Java | Updates
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            SettingsTab.entries.forEach { tab ->
                val active = tab == uiState.activeTab
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(tabShape)
                        .background(
                            if (active) L4DColors.Accent.copy(alpha = 0.22f) else L4DColors.InputBg,
                        )
                        .border(
                            width = 1.dp,
                            color = if (active) L4DColors.Accent else L4DColors.Border,
                            shape = tabShape,
                        )
                        .clickable { onSelectTab(tab) }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .padding(horizontal = 3.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = tr(tab.titleKey).uppercase(),
                        color = if (active) L4DColors.AccentBright else L4DColors.TextMenuIdle,
                        fontSize = 9.5.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                        letterSpacing = 0.6.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            renderActiveSection()
        }
    }
}

@Composable
private fun GeneralSettingsSection(
    uiState: SettingsUiState,
    onSelectOfficialTheme: (AppTheme) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onOpenLanguagesFolder: () -> Unit,
    onExportTranslationTemplate: () -> Unit,
    onReloadLanguages: () -> Unit,
    onToggleSnapshots: (Boolean) -> Unit,
    onToggleOldVersions: (Boolean) -> Unit,
    onToggleAutoUpdates: (Boolean) -> Unit,
    onCurseForgeApiKeyChange: (String) -> Unit,
    onMicrosoftClientIdChange: (String) -> Unit,
) {
    val cardShape = RoundedCornerShape(L4DTheme.style.inputCornerRadiusDp.dp)
    val isModernSelected = uiState.activeThemeAddonId == "modern"
    val isOldSelected = uiState.activeThemeAddonId == "old" || uiState.activeThemeAddonId == "l4d_classic"

    // Official Theme Selector: Modern (Default - Epic Games) & Old (Legacy - Left 4 Dead)
    Text(
        text = if (L4DTheme.isModern) tr("theme.section_official") else tr("theme.section_official").uppercase(),
        color = L4DColors.TextSecondary,
        fontSize = if (L4DTheme.isModern) 12.sp else 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = if (L4DTheme.isModern) 0.1.sp else 1.4.sp,
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        OfficialThemePresetCard(
            title = tr("theme.modern_title"),
            badge = tr("theme.modern_badge"),
            description = tr("theme.modern_desc"),
            previewPalette = ModernPalette,
            selected = isModernSelected,
            onClick = { onSelectOfficialTheme(AppTheme.MODERN) },
            modifier = Modifier.weight(1f),
        )
        OfficialThemePresetCard(
            title = tr("theme.old_title"),
            badge = tr("theme.old_badge"),
            description = tr("theme.old_desc"),
            previewPalette = ClassicPalette,
            selected = isOldSelected,
            onClick = { onSelectOfficialTheme(AppTheme.OLD) },
            modifier = Modifier.weight(1f),
        )
    }

    // Language selector (XML i18n, default English)
    Text(
        text = if (L4DTheme.isModern) tr("settings.language_section") else tr("settings.language_section").uppercase(),
        color = L4DColors.TextSecondary,
        fontSize = if (L4DTheme.isModern) 12.sp else 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = if (L4DTheme.isModern) 0.1.sp else 1.4.sp,
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(L4DColors.InputBg)
            .border(1.dp, L4DColors.Border, cardShape)
            .padding(12.dp),
    ) {
        val languages = uiState.availableLanguages
        val options = languages.map { "${it.displayName} (${it.code})" }
        val activeLang = languages.firstOrNull { it.code.equals(uiState.settings.language, ignoreCase = true) }
            ?: languages.firstOrNull()
        val selectedLabel = activeLang?.let { "${it.displayName} (${it.code})" } ?: "English (en)"

        L4DDropdown(
            label = tr("settings.language_label"),
            options = options.ifEmpty { listOf("English (en)", "Español (es)") },
            selectedOption = selectedLabel,
            onSelect = { chosen ->
                val matched = languages.firstOrNull { "${it.displayName} (${it.code})" == chosen }
                if (matched != null) onSelectLanguage(matched.code)
            },
        )

        Text(
            text = tr("settings.language_hint"),
            color = L4DColors.TextDim,
            fontSize = 11.sp,
            lineHeight = 15.sp,
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            L4DButton(
                text = tr("settings.language_open_folder"),
                icon = L4DIcons.Folder,
                variant = L4DButtonVariant.Secondary,
                onClick = onOpenLanguagesFolder,
                modifier = Modifier.weight(1f),
            )
            L4DButton(
                text = tr("settings.language_export_template"),
                icon = L4DIcons.Download,
                variant = L4DButtonVariant.Secondary,
                onClick = onExportTranslationTemplate,
                modifier = Modifier.weight(1f),
            )
            L4DButton(
                text = tr("settings.language_reload"),
                icon = L4DIcons.Refresh,
                variant = L4DButtonVariant.Ghost,
                onClick = onReloadLanguages,
            )
        }

        if (!uiState.languageFeedback.isNullOrBlank()) {
            Text(
                text = uiState.languageFeedback,
                color = L4DColors.StatusReady,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
    }

    Text(
        text = tr("settings.version_filters").uppercase(),
        color = L4DColors.TextSecondary,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.4.sp,
    )

    SettingsToggleRow(
        title = tr("settings.enable_snapshots"),
        subtitle = tr("settings.enable_snapshots_desc"),
        checked = uiState.settings.enableSnapshots,
        onCheckedChange = onToggleSnapshots,
    )

    SettingsToggleRow(
        title = tr("settings.enable_old"),
        subtitle = tr("settings.enable_old_desc"),
        checked = uiState.settings.enableOldVersions,
        onCheckedChange = onToggleOldVersions,
    )

    SettingsToggleRow(
        title = tr("settings.auto_updates"),
        subtitle = tr("settings.auto_updates_desc"),
        checked = uiState.settings.autoCheckUpdates,
        onCheckedChange = onToggleAutoUpdates,
    )

    Text(
        text = tr("settings.integrations").uppercase(),
        color = L4DColors.TextSecondary,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.4.sp,
    )

    L4DTextField(
        value = uiState.settings.curseForgeApiKey,
        onValueChange = onCurseForgeApiKeyChange,
        label = tr("settings.curseforge_key"),
        placeholder = "x-api-key (console.curseforge.com)",
        monospace = true,
    )

    L4DTextField(
        value = uiState.settings.microsoftClientId,
        onValueChange = onMicrosoftClientIdChange,
        label = tr("settings.ms_client_id"),
        placeholder = "Azure Entra ID Application Client ID",
        monospace = true,
    )
}

@Composable
private fun OfficialThemePresetCard(
    title: String,
    badge: String,
    description: String,
    previewPalette: L4DPalette,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(L4DTheme.style.panelCornerRadiusDp.coerceAtMost(12f).dp)
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .clip(cardShape)
            .background(if (selected) L4DColors.SurfaceElevated else L4DColors.InputBg)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) L4DColors.Accent else L4DColors.Border,
                shape = cardShape,
            )
            .clickable(onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(14.dp),
    ) {
        // Mini visual swatch bar representing the theme surfaces + accent
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(previewPalette.background)
                .border(1.dp, previewPalette.border, RoundedCornerShape(6.dp))
                .padding(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(24.dp)
                    .height(22.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(previewPalette.panelBg)
                    .border(1.dp, previewPalette.border, RoundedCornerShape(4.dp)),
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(22.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(previewPalette.surfaceElevated)
                    .border(1.dp, previewPalette.border, RoundedCornerShape(4.dp)),
            )
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(previewPalette.accent),
            )
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(previewPalette.statusReady),
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = title,
                    color = L4DColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                L4DBadge(
                    text = badge,
                    accentColor = if (selected) L4DColors.AccentBright else L4DColors.TextSecondary,
                )
            }
            if (selected) {
                Icon(
                    imageVector = L4DIcons.Check,
                    contentDescription = tr("common.active"),
                    tint = L4DColors.AccentBright,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        Text(
            text = description,
            color = L4DColors.TextSecondary,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AddonsAndStyleSection(
    uiState: SettingsUiState,
    onSelectThemeAddon: (String) -> Unit,
    onToggleVisualAddon: (String, Boolean) -> Unit,
    onToggleOverrideStyle: (Boolean) -> Unit,
    onSelectButtonStyle: (ButtonStyleVariant) -> Unit,
    onButtonRadiusChange: (Float) -> Unit,
    onPanelRadiusChange: (Float) -> Unit,
    onExportAddonNameChange: (String) -> Unit,
    onExportStyleAsAddon: () -> Unit,
    onImportAddon: () -> Unit,
    onOpenAddonsFolder: () -> Unit,
    onReloadAddons: () -> Unit,
    onDeleteAddon: (String) -> Unit,
    onOpenLuaEditor: (InstalledLauncherAddon) -> Unit,
    onLuaCodeChange: (String) -> Unit,
    onSaveLuaScript: () -> Unit,
    onCloseLuaEditor: () -> Unit,
) {
    val cardShape = RoundedCornerShape(L4DTheme.style.inputCornerRadiusDp.dp)
    val themeAddons = uiState.installedAddons.filter { it.manifest.isTheme }
    val visualOverlayAddons = uiState.installedAddons.filter { !it.manifest.isTheme }

    // Top Addon Action Toolbar
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        L4DButton(
            text = tr("addons.import"),
            icon = L4DIcons.Upload,
            variant = L4DButtonVariant.Primary,
            onClick = onImportAddon,
            modifier = Modifier.weight(1f),
        )
        L4DButton(
            text = tr("addons.open_folder"),
            icon = L4DIcons.Folder,
            variant = L4DButtonVariant.Secondary,
            onClick = onOpenAddonsFolder,
        )
        L4DButton(
            text = tr("addons.reload"),
            icon = L4DIcons.Refresh,
            variant = L4DButtonVariant.Ghost,
            onClick = onReloadAddons,
        )
    }

    if (!uiState.addonFeedback.isNullOrBlank()) {
        Text(
            text = uiState.addonFeedback,
            color = if (uiState.addonFeedback.contains("error", ignoreCase = true)) L4DColors.DangerBright else L4DColors.StatusReady,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
        )
    }

    // 1. Installed Theme Addons (includes exported built-in themes + custom theme addons)
    Text(
        text = tr("addons.themes_section").uppercase(),
        color = L4DColors.TextSecondary,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.4.sp,
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        themeAddons.chunked(2).forEach { pair ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                pair.forEach { addon ->
                    val active = addon.id == uiState.activeThemeAddonId
                    val swatchColor = ColorHexUtil.parseHexColor(addon.manifest.palette?.accent) ?: L4DColors.Accent
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .clip(cardShape)
                            .background(if (active) L4DColors.SurfaceHover else L4DColors.InputBg)
                            .border(
                                width = if (active) 1.5.dp else 1.dp,
                                color = if (active) L4DColors.Accent else L4DColors.Border,
                                shape = cardShape,
                            )
                            .clickable { onSelectThemeAddon(addon.id) }
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(1.dp, L4DColors.TextPrimary.copy(alpha = 0.4f), CircleShape),
                        )
                        Spacer(Modifier.width(9.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    text = addon.manifest.name.uppercase(),
                                    color = if (active) L4DColors.TextPrimary else L4DColors.TextMenuIdle,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.9.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (addon.hasLua) {
                                    L4DBadge(text = tr("format.lua"), accentColor = L4DColors.Info)
                                }
                            }
                            if (addon.manifest.description.isNotBlank()) {
                                Text(
                                    text = addon.manifest.description,
                                    color = L4DColors.TextDim,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (!addon.manifest.builtIn) {
                            Icon(
                                imageVector = L4DIcons.Delete,
                                contentDescription = tr("common.delete"),
                                tint = L4DColors.DangerBright,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { onDeleteAddon(addon.id) }
                                    .pointerHoverIcon(PointerIcon.Hand),
                            )
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }

    // 2. Button Style & Corner Radius Customization
    Text(
        text = tr("addons.button_style_section").uppercase(),
        color = L4DColors.TextSecondary,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.4.sp,
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(L4DColors.InputBg)
            .border(1.dp, L4DColors.Border, cardShape)
            .padding(12.dp),
    ) {
        SettingsToggleRow(
            title = tr("addons.override_toggle"),
            subtitle = tr("addons.override_desc"),
            checked = uiState.settings.overrideVisualStyle,
            onCheckedChange = onToggleOverrideStyle,
        )

        L4DSegmentedChoice(
            label = tr("addons.button_variant"),
            options = listOf(
                ButtonStyleVariant.SOLID.name to tr("addons.style_solid"),
                ButtonStyleVariant.OUTLINE.name to tr("addons.style_outline"),
                ButtonStyleVariant.GLASS.name to tr("addons.style_glass"),
                ButtonStyleVariant.GRADIENT.name to tr("addons.style_gradient"),
                ButtonStyleVariant.SOFT.name to tr("addons.style_soft"),
            ),
            selectedKey = L4DTheme.style.buttonStyle.name,
            onSelect = { key -> onSelectButtonStyle(ButtonStyleVariant.fromName(key)) },
        )

        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = tr("addons.button_radius", L4DTheme.style.buttonCornerRadiusDp.roundToInt()),
                    color = L4DColors.TextPrimary,
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(0, 3, 8, 16, 24).forEach { preset ->
                        val active = L4DTheme.style.buttonCornerRadiusDp.roundToInt() == preset
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (active) L4DColors.Accent.copy(alpha = 0.25f) else L4DColors.SurfaceElevated)
                                .border(1.dp, if (active) L4DColors.Accent else L4DColors.Border, RoundedCornerShape(3.dp))
                                .clickable { onButtonRadiusChange(preset.toFloat()) }
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "${preset}dp",
                                color = if (active) L4DColors.AccentBright else L4DColors.TextSecondary,
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }
            }
            Slider(
                value = L4DTheme.style.buttonCornerRadiusDp,
                onValueChange = { onButtonRadiusChange(it.roundToInt().toFloat()) },
                valueRange = 0f..24f,
                colors = SliderDefaults.colors(
                    thumbColor = L4DColors.AccentBright,
                    activeTrackColor = L4DColors.Accent,
                    inactiveTrackColor = L4DColors.SurfaceElevated,
                ),
            )
        }

        Column {
            Text(
                text = tr("addons.panel_radius", L4DTheme.style.panelCornerRadiusDp.roundToInt()),
                color = L4DColors.TextPrimary,
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
            )
            Slider(
                value = L4DTheme.style.panelCornerRadiusDp,
                onValueChange = { onPanelRadiusChange(it.roundToInt().toFloat()) },
                valueRange = 0f..24f,
                colors = SliderDefaults.colors(
                    thumbColor = L4DColors.AccentBright,
                    activeTrackColor = L4DColors.Accent,
                    inactiveTrackColor = L4DColors.SurfaceElevated,
                ),
            )
        }

        // Export current style as a reusable addon
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            L4DTextField(
                value = uiState.exportAddonName,
                onValueChange = onExportAddonNameChange,
                label = tr("addons.export_name_label"),
                placeholder = tr("addons.export_placeholder"),
                modifier = Modifier.weight(1f),
            )
            L4DButton(
                text = tr("addons.export_current"),
                icon = L4DIcons.Check,
                variant = L4DButtonVariant.Secondary,
                onClick = onExportStyleAsAddon,
            )
        }
    }

    // 3. Visual & Lua Overlay Addons (Visual-only sandbox)
    Text(
        text = tr("addons.visual_section").uppercase(),
        color = L4DColors.TextSecondary,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.4.sp,
    )

    visualOverlayAddons.forEach { addon ->
        val enabled = addon.id in uiState.settings.enabledVisualAddonIds
        val luaError = uiState.luaErrors[addon.id]
        val luaLogs = uiState.luaLogs[addon.id].orEmpty()

        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(if (enabled) L4DColors.SurfaceHover.copy(alpha = 0.7f) else L4DColors.InputBg)
                .border(1.dp, if (enabled) L4DColors.Accent else L4DColors.Border, cardShape)
                .padding(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = addon.manifest.name,
                            color = L4DColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        if (addon.hasLua) {
                            L4DBadge(text = tr("addons.badge_lua"), accentColor = L4DColors.Info)
                        }
                        L4DBadge(
                            text = if (addon.manifest.builtIn) tr("addons.badge_builtin") else tr("addons.badge_custom"),
                            accentColor = L4DColors.TextSecondary,
                        )
                    }
                    if (addon.manifest.description.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = addon.manifest.description,
                            color = L4DColors.TextDim,
                            fontSize = 11.sp,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (addon.hasLua) {
                        L4DButton(
                            text = tr("addons.edit_lua"),
                            variant = L4DButtonVariant.Secondary,
                            onClick = { onOpenLuaEditor(addon) },
                        )
                    }
                    if (!addon.manifest.builtIn) {
                        Icon(
                            imageVector = L4DIcons.Delete,
                            contentDescription = tr("common.delete"),
                            tint = L4DColors.DangerBright,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { onDeleteAddon(addon.id) }
                                .pointerHoverIcon(PointerIcon.Hand),
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { onToggleVisualAddon(addon.id, it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = L4DColors.Background,
                            checkedTrackColor = L4DColors.Accent,
                            uncheckedThumbColor = L4DColors.TextSecondary,
                            uncheckedTrackColor = L4DColors.SurfaceElevated,
                            uncheckedBorderColor = L4DColors.BorderStrong,
                        ),
                    )
                }
            }

            if (!luaError.isNullOrBlank()) {
                Text(
                    text = "Lua Error: $luaError",
                    color = L4DColors.DangerBright,
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
            if (luaLogs.isNotEmpty()) {
                Text(
                    text = luaLogs.joinToString("\n"),
                    color = L4DColors.StatusReady,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }

    // Inline Visual-Only Lua Editor when editing a Lua addon
    if (uiState.editingLuaAddonId != null) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(L4DColors.SurfaceElevated)
                .border(1.dp, L4DColors.Accent, cardShape)
                .padding(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${tr("addons.lua_editor_title")} (${uiState.editingLuaAddonId})",
                    color = L4DColors.AccentBright,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                )
                Icon(
                    imageVector = L4DIcons.Close,
                    contentDescription = tr("common.close"),
                    tint = L4DColors.TextSecondary,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(onClick = onCloseLuaEditor)
                        .pointerHoverIcon(PointerIcon.Hand),
                )
            }

            Text(
                text = tr("addons.lua_editor_hint"),
                color = L4DColors.TextDim,
                fontSize = 10.5.sp,
                lineHeight = 14.sp,
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(L4DColors.Background)
                    .border(1.dp, L4DColors.BorderStrong, RoundedCornerShape(4.dp))
                    .padding(10.dp),
            ) {
                BasicTextField(
                    value = uiState.editingLuaCode,
                    onValueChange = onLuaCodeChange,
                    cursorBrush = SolidColor(L4DColors.Accent),
                    textStyle = TextStyle(
                        color = L4DColors.TextPrimary,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 16.sp,
                    ),
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth(),
            ) {
                L4DButton(
                    text = tr("addons.lua_apply"),
                    icon = L4DIcons.Check,
                    variant = L4DButtonVariant.Primary,
                    onClick = onSaveLuaScript,
                )
            }
        }
    }
}

@Composable
private fun InstanceDefaultsSection(
    uiState: SettingsUiState,
    onSelectRam: (Int) -> Unit,
    onJvmArgsChange: (String) -> Unit,
    onJavaExecChange: (String) -> Unit,
    onWidthChange: (String) -> Unit,
    onHeightChange: (String) -> Unit,
    onToggleFullWindow: (Boolean) -> Unit,
    onOpenGameDirectory: () -> Unit = {},
) {
    val cardShape = RoundedCornerShape(L4DTheme.style.inputCornerRadiusDp.dp)

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(L4DColors.InputBg)
            .border(1.dp, L4DColors.Border, cardShape)
            .padding(14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = tr("epic.settings_ram_slider").uppercase(),
                color = L4DColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp,
            )
            L4DBadge(
                text = "${uiState.settings.defaultRamGb} GB",
                accentColor = L4DColors.Accent,
            )
        }
        Slider(
            value = uiState.settings.defaultRamGb.coerceIn(2, 16).toFloat(),
            onValueChange = { onSelectRam(it.roundToInt().coerceIn(2, 16)) },
            valueRange = 2f..16f,
            steps = 13,
            colors = SliderDefaults.colors(
                thumbColor = L4DColors.Accent,
                activeTrackColor = L4DColors.Accent,
                inactiveTrackColor = L4DColors.Border,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        L4DSegmentedChoice(
            label = tr("detail.ram_label"),
            options = listOf(MemoryRam.G2, MemoryRam.G4, MemoryRam.G6, MemoryRam.G8, MemoryRam.G12)
                .map { it.gb.toString() to it.flagValue },
            selectedKey = uiState.settings.defaultRamGb.toString(),
            onSelect = { key -> key.toIntOrNull()?.let(onSelectRam) },
        )
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(L4DColors.InputBg)
            .border(1.dp, L4DColors.Border, cardShape)
            .padding(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tr("epic.settings_game_dir").uppercase(),
                color = L4DColors.TextSecondary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = LauncherPaths.launcher.absolutePath,
                color = L4DColors.TextPrimary,
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        L4DButton(
            text = tr("epic.settings_open_dir"),
            icon = L4DIcons.Folder,
            variant = L4DButtonVariant.Secondary,
            onClick = onOpenGameDirectory,
        )
    }

    L4DDropdown(
        label = tr("detail.java_exec"),
        options = uiState.jreOptions,
        selectedOption = uiState.settings.defaultJavaExec,
        onSelect = onJavaExecChange,
    )

    L4DTextField(
        value = uiState.settings.defaultJvmArgs,
        onValueChange = onJvmArgsChange,
        label = tr("detail.jvm_args"),
        monospace = true,
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        L4DTextField(
            value = uiState.widthInput,
            onValueChange = onWidthChange,
            label = "${tr("detail.resolution")} (W)",
            placeholder = "Auto",
            enabled = !uiState.settings.defaultFullWindow,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
        )
        L4DTextField(
            value = uiState.heightInput,
            onValueChange = onHeightChange,
            label = "${tr("detail.resolution")} (H)",
            placeholder = "Auto",
            enabled = !uiState.settings.defaultFullWindow,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
        )
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clickable { onToggleFullWindow(!uiState.settings.defaultFullWindow) }
            .pointerHoverIcon(PointerIcon.Hand),
    ) {
        Checkbox(
            checked = uiState.settings.defaultFullWindow,
            onCheckedChange = onToggleFullWindow,
            colors = CheckboxDefaults.colors(
                checkedColor = L4DColors.Accent,
                uncheckedColor = L4DColors.BorderStrong,
                checkmarkColor = L4DColors.Background,
            ),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = tr("detail.fullscreen"),
            color = L4DColors.TextPrimary,
            fontSize = 13.sp,
        )
    }
}

@Composable
private fun JavaRequirementsSection(
    requirements: List<JavaRequirementInfo>,
    onDownloadJava: (Int) -> Unit,
) {
    val cardShape = RoundedCornerShape(L4DTheme.style.inputCornerRadiusDp.dp)

    Text(
        text = tr("java.section_title").uppercase(),
        color = L4DColors.TextSecondary,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.4.sp,
    )

    requirements.forEach { req ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(L4DColors.InputBg)
                .border(1.dp, L4DColors.Border, cardShape)
                .padding(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (req.installed) L4DColors.StatusReady else L4DColors.Accent),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = req.label,
                        color = L4DColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = req.minecraftRange,
                    color = L4DColors.TextSecondary,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }

            Spacer(Modifier.width(12.dp))

            if (req.installed) {
                Text(
                    text = tr("java.installed").uppercase(),
                    color = L4DColors.StatusReady,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                )
            } else {
                L4DButton(
                    text = if (req.downloading) tr("common.downloading") else tr("java.install"),
                    icon = L4DIcons.Download,
                    variant = L4DButtonVariant.Secondary,
                    enabled = !req.downloading,
                    onClick = { onDownloadJava(req.majorVersion) },
                )
            }
        }
    }
}

@Composable
private fun UpdatesSection(
    uiState: SettingsUiState,
    onCheckUpdates: () -> Unit,
    onInstallUpdate: () -> Unit,
) {
    val cardShape = RoundedCornerShape(L4DTheme.style.inputCornerRadiusDp.dp)

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(L4DColors.InputBg)
            .border(1.dp, L4DColors.Border, cardShape)
            .padding(16.dp),
    ) {
        Text(
            text = tr("updates.section_title").uppercase(),
            color = L4DColors.Accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.6.sp,
        )

        Text(
            text = "${AppConfig.GITHUB_OWNER}/${AppConfig.GITHUB_REPO}  •  ${tr("updates.current_version", AppConfig.APP_VERSION)}",
            color = L4DColors.TextSecondary,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
        )

        Text(
            text = uiState.updateStatusMessage,
            color = L4DColors.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )

        uiState.updateInfo?.let { info ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(L4DColors.SurfaceElevated)
                    .border(1.dp, L4DColors.Border, cardShape)
                    .padding(12.dp),
            ) {
                Text(
                    text = "${info.releaseName} (v${info.latestVersion})",
                    color = L4DColors.AccentBright,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = info.releaseNotes.take(280),
                    color = L4DColors.TextMenuIdle,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                )
            }
        }

        if (uiState.downloadingUpdate) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(L4DColors.SurfaceElevated),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(uiState.updateDownloadProgress.coerceIn(0f, 1f))
                            .background(L4DColors.Accent),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = uiState.updateDownloadDetail,
                    color = L4DColors.TextSecondary,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            L4DButton(
                text = if (uiState.checkingUpdate) tr("common.loading") else tr("updates.check_now"),
                icon = L4DIcons.Refresh,
                variant = L4DButtonVariant.Secondary,
                enabled = !uiState.checkingUpdate && !uiState.downloadingUpdate,
                onClick = onCheckUpdates,
            )

            if (uiState.updateInfo != null) {
                L4DButton(
                    text = if (uiState.downloadingUpdate) tr("common.downloading") else tr("updates.install_now"),
                    icon = L4DIcons.Download,
                    variant = L4DButtonVariant.Primary,
                    enabled = !uiState.downloadingUpdate,
                    onClick = onInstallUpdate,
                )
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val rowShape = RoundedCornerShape(L4DTheme.style.inputCornerRadiusDp.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(L4DColors.InputBg)
            .border(1.dp, L4DColors.Border, rowShape)
            .clickable { onCheckedChange(!checked) }
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                color = L4DColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                color = L4DColors.TextDim,
                fontSize = 11.sp,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = L4DColors.Background,
                checkedTrackColor = L4DColors.Accent,
                uncheckedThumbColor = L4DColors.TextSecondary,
                uncheckedTrackColor = L4DColors.SurfaceElevated,
                uncheckedBorderColor = L4DColors.BorderStrong,
            ),
        )
    }
}
