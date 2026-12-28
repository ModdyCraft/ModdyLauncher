package com.moddy.moddylauncher.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.process.SandboxEnvironmentInfo
import com.moddy.moddylauncher.core.process.SandboxMechanism
import com.moddy.moddylauncher.core.util.ColorHexUtil
import com.moddy.moddylauncher.domain.model.AccentColorPreset
import com.moddy.moddylauncher.domain.model.BorderIntensity
import com.moddy.moddylauncher.domain.model.CornerRadiusPreset
import com.moddy.moddylauncher.domain.model.JavaRequirementInfo
import com.moddy.moddylauncher.domain.model.LauncherSettings
import com.moddy.moddylauncher.domain.model.MemoryRam
import com.moddy.moddylauncher.domain.model.SidebarStyle
import com.moddy.moddylauncher.domain.model.UiScalePreset
import com.moddy.moddylauncher.presentation.components.L4DBadge
import com.moddy.moddylauncher.presentation.components.L4DButton
import com.moddy.moddylauncher.presentation.components.L4DButtonVariant
import com.moddy.moddylauncher.presentation.components.L4DDropdown
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.components.L4DSegmentedChoice
import com.moddy.moddylauncher.presentation.components.L4DTextField
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.L4DTheme
import com.moddy.moddylauncher.presentation.theme.contrastOn
import com.moddy.moddylauncher.presentation.theme.tr
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SettingsPanel(
    @Suppress("UNUSED_PARAMETER") onClose: () -> Unit = {},
    onLauncherReset: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    SettingsPanelContent(
        uiState = uiState,
        onSelectTab = viewModel::selectTab,
        onSelectLanguage = viewModel::setLanguage,
        onOpenLanguagesFolder = viewModel::openLanguagesFolder,
        onExportTranslationTemplate = viewModel::exportTranslationTemplate,
        onReloadLanguages = viewModel::reloadLanguages,
        onSelectAccentPreset = viewModel::selectAccentColorPreset,
        onConfirmCustomAccent = viewModel::confirmCustomAccentColor,
        onCustomAccentChange = viewModel::onCustomAccentInputChange,
        onSelectCornerRadius = viewModel::setCornerRadiusPreset,
        onSelectBorderIntensity = viewModel::setBorderIntensity,
        onTogglePureBlackOled = viewModel::togglePureBlackOled,
        onToggleCompactMode = viewModel::toggleCompactMode,
        onSelectUiScale = viewModel::setUiScale,
        onToggleReduceMotion = viewModel::toggleReduceMotion,
        onToggleModalBlur = viewModel::setEnableModalBlur,
        onSelectSidebarStyle = viewModel::setSidebarStyle,
        onToggleDiscordRichPresence = viewModel::toggleDiscordRichPresence,
        onResetPersonalization = viewModel::resetPersonalization,
        onToggleSandboxDefault = viewModel::toggleSandboxDefault,
        onToggleSandboxReadOnlyShared = viewModel::toggleSandboxReadOnlyShared,
        onToggleSandboxBlockNetwork = viewModel::toggleSandboxBlockNetwork,
        onRefreshSandbox = viewModel::refreshSandboxDetection,
        onOpenFactoryReset = viewModel::openFactoryResetDialog,
        onDismissFactoryReset = viewModel::dismissFactoryResetDialog,
        onToggleFactoryResetDeleteInstances = viewModel::toggleFactoryResetDeleteInstances,
        onConfirmFactoryReset = { viewModel.confirmFactoryReset(onLauncherReset) },
        onOpenGameDirectory = viewModel::openGameDirectory,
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
        onExportLogs = viewModel::exportLauncherLogs,
        onOpenLogsDirectory = viewModel::openLogsDirectory,
        modifier = modifier,
    )
}

@Composable
fun SettingsPanelContent(
    uiState: SettingsUiState,
    onSelectTab: (SettingsTab) -> Unit,
    onSelectLanguage: (String) -> Unit = {},
    onOpenLanguagesFolder: () -> Unit = {},
    onExportTranslationTemplate: () -> Unit = {},
    onReloadLanguages: () -> Unit = {},
    onSelectAccentPreset: (String) -> Unit = {},
    onConfirmCustomAccent: (String) -> Unit = {},
    onCustomAccentChange: (String) -> Unit = {},
    onSelectCornerRadius: (CornerRadiusPreset) -> Unit = {},
    onSelectBorderIntensity: (BorderIntensity) -> Unit = {},
    onTogglePureBlackOled: (Boolean) -> Unit = {},
    onToggleCompactMode: (Boolean) -> Unit = {},
    onSelectUiScale: (UiScalePreset) -> Unit = {},
    onToggleReduceMotion: (Boolean) -> Unit = {},
    onToggleModalBlur: (Boolean) -> Unit = {},
    onSelectSidebarStyle: (SidebarStyle) -> Unit = {},
    onToggleDiscordRichPresence: (Boolean) -> Unit = {},
    onResetPersonalization: () -> Unit = {},
    onToggleSandboxDefault: (Boolean) -> Unit = {},
    onToggleSandboxReadOnlyShared: (Boolean) -> Unit = {},
    onToggleSandboxBlockNetwork: (Boolean) -> Unit = {},
    onRefreshSandbox: () -> Unit = {},
    onOpenFactoryReset: () -> Unit = {},
    onDismissFactoryReset: () -> Unit = {},
    onToggleFactoryResetDeleteInstances: (Boolean) -> Unit = {},
    onConfirmFactoryReset: () -> Unit = {},
    onOpenGameDirectory: () -> Unit = {},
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
    onExportLogs: () -> Unit = {},
    onOpenLogsDirectory: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val style = L4DTheme.style
    val scrollState = rememberScrollState()
    val panelShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
    val itemShape = RoundedCornerShape(style.buttonCornerRadiusDp.dp)
    val outerHPad = (28f * style.spacingScale).dp
    val outerVPad = (20f * style.spacingScale).dp

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = outerHPad, vertical = outerVPad),
    ) {
        Text(
            text = tr("settings.title"),
            color = L4DColors.TextPrimary,
            fontSize = (26f * style.fontScale).sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = tr("settings.subtitle"),
            color = L4DColors.TextSecondary,
            fontSize = (12.5f * style.fontScale).sp,
        )
        Spacer(Modifier.height((18f * style.spacingScale).dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy((20f * style.spacingScale).dp),
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            // Left Category Column (fixed 224.dp width, flat #1B1E22 surface, #FF7719 active tint)
            Column(
                verticalArrangement = Arrangement.spacedBy(if (style.compactMode) 2.dp else 4.dp),
                modifier = Modifier
                    .width(224.dp)
                    .clip(panelShape)
                    .background(L4DColors.InputBg)
                    .padding(10.dp),
            ) {
                SettingsTab.entries.forEach { tab ->
                    val active = tab == uiState.activeTab
                    val isDangerTab = tab == SettingsTab.ADVANCED
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(itemShape)
                            .background(
                                when {
                                    active && isDangerTab -> L4DColors.Danger.copy(alpha = 0.16f)
                                    active -> L4DColors.Accent.copy(alpha = 0.16f)
                                    else -> Color.Transparent
                                },
                            )
                            .clickable { onSelectTab(tab) }
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(horizontal = 10.dp, vertical = if (style.compactMode) 8.dp else 10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(16.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    when {
                                        active && isDangerTab -> L4DColors.DangerBright
                                        active -> L4DColors.Accent
                                        else -> Color.Transparent
                                    },
                                ),
                        )
                        Text(
                            text = tr(tab.titleKey),
                            color = when {
                                active && isDangerTab -> L4DColors.DangerBright
                                active -> L4DColors.TextPrimary
                                else -> L4DColors.TextSecondary
                            },
                            fontSize = (13f * style.fontScale).sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (tab == SettingsTab.SANDBOX && uiState.settings.sandboxDefaultEnabled) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(L4DColors.StatusReady),
                            )
                        }
                    }
                }

                Spacer(Modifier.weight(1f))

                val verCardShape = RoundedCornerShape(style.inputCornerRadiusDp.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(verCardShape)
                        .background(L4DColors.InputBg)
                        .then(
                            if (style.showBorders) {
                                Modifier.border(style.borderWidthDp.dp, L4DColors.Border, verCardShape)
                            } else {
                                Modifier
                            },
                        )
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
                verticalArrangement = Arrangement.spacedBy((14f * style.spacingScale).dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(panelShape)
                    .background(L4DColors.PanelBg)
                    .then(
                        if (style.showBorders) {
                            Modifier.border(style.borderWidthDp.dp, L4DColors.Border, panelShape)
                        } else {
                            Modifier
                        },
                    )
                    .verticalScroll(scrollState)
                    .padding((22f * style.spacingScale).dp),
            ) {
                when (uiState.activeTab) {
                    SettingsTab.GENERAL -> GeneralSettingsSection(
                        uiState = uiState,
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

                    SettingsTab.PERSONALIZATION -> PersonalizationSection(
                        uiState = uiState,
                        onSelectAccentPreset = onSelectAccentPreset,
                        onConfirmCustomAccent = onConfirmCustomAccent,
                        onCustomAccentChange = onCustomAccentChange,
                        onSelectCornerRadius = onSelectCornerRadius,
                        onSelectBorderIntensity = onSelectBorderIntensity,
                        onTogglePureBlackOled = onTogglePureBlackOled,
                        onToggleCompactMode = onToggleCompactMode,
                        onSelectUiScale = onSelectUiScale,
                        onToggleReduceMotion = onToggleReduceMotion,
                        onToggleModalBlur = onToggleModalBlur,
                        onSelectSidebarStyle = onSelectSidebarStyle,
                        onToggleDiscordRichPresence = onToggleDiscordRichPresence,
                        onResetPersonalization = onResetPersonalization,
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

                    SettingsTab.SANDBOX -> SandboxSettingsSection(
                        uiState = uiState,
                        onToggleSandboxDefault = onToggleSandboxDefault,
                        onToggleReadOnlyShared = onToggleSandboxReadOnlyShared,
                        onToggleBlockNetwork = onToggleSandboxBlockNetwork,
                        onRefreshDetection = onRefreshSandbox,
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

                    SettingsTab.ADVANCED -> AdvancedDangerZoneSection(
                        uiState = uiState,
                        onOpenFactoryReset = onOpenFactoryReset,
                        onOpenGameDirectory = onOpenGameDirectory,
                        onExportLogs = onExportLogs,
                        onOpenLogsDirectory = onOpenLogsDirectory,
                    )
                }
            }
        }
    }

    if (uiState.showFactoryResetDialog) {
        FactoryResetConfirmationDialog(
            deleteInstances = uiState.factoryResetDeleteInstances,
            resetting = uiState.resettingLauncher,
            error = uiState.factoryResetError,
            onToggleDeleteInstances = onToggleFactoryResetDeleteInstances,
            onDismiss = onDismissFactoryReset,
            onConfirm = onConfirmFactoryReset,
        )
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String? = null) {
    val style = L4DTheme.style
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            color = L4DColors.TextPrimary,
            fontSize = (15f * style.fontScale).sp,
            fontWeight = FontWeight.Bold,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                color = L4DColors.TextSecondary,
                fontSize = (12f * style.fontScale).sp,
                lineHeight = 16.sp,
            )
        }
    }
}

@Composable
private fun SettingsCard(
    modifier: Modifier = Modifier,
    borderColor: Color = L4DColors.Border,
    content: @Composable () -> Unit,
) {
    val style = L4DTheme.style
    val cardShape = RoundedCornerShape(style.inputCornerRadiusDp.dp)
    Column(
        verticalArrangement = Arrangement.spacedBy((10f * style.spacingScale).dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(L4DColors.InputBg)
            .then(
                if (style.showBorders || borderColor != L4DColors.Border) {
                    Modifier.border(style.borderWidthDp.coerceAtLeast(1f).dp, borderColor, cardShape)
                } else {
                    Modifier
                },
            )
            .padding((14f * style.spacingScale).dp),
    ) {
        content()
    }
}

// =========================================================================
// 1. GENERAL SETTINGS
// =========================================================================

@Composable
private fun GeneralSettingsSection(
    uiState: SettingsUiState,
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
    SectionHeader(
        title = tr("settings.language_section"),
        subtitle = tr("settings.language_hint"),
    )

    SettingsCard {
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

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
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

    HorizontalDivider(color = L4DColors.Border, thickness = 1.dp)

    SectionHeader(title = tr("settings.version_filters"))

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

    HorizontalDivider(color = L4DColors.Border, thickness = 1.dp)

    SectionHeader(title = tr("settings.integrations"))

    val hasBuiltInCurseForge = AppConfig.HAS_BUILT_IN_CURSEFORGE_KEY
    var showCurseForgeOverride by remember(hasBuiltInCurseForge) {
        mutableStateOf(!hasBuiltInCurseForge || uiState.settings.curseForgeApiKey.isNotBlank())
    }

    if (hasBuiltInCurseForge) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(L4DTheme.style.inputCornerRadiusDp.dp))
                .background(L4DColors.PanelBg)
                .border(1.dp, L4DColors.Border, RoundedCornerShape(L4DTheme.style.inputCornerRadiusDp.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                L4DBadge(text = "CURSEFORGE", accentColor = L4DColors.StatusReady)
                Text(
                    text = "Built-in API access enabled",
                    color = L4DColors.TextSecondary,
                    fontSize = 12.sp,
                )
            }
            L4DButton(
                text = if (showCurseForgeOverride) "Hide override" else "Custom key",
                variant = L4DButtonVariant.Ghost,
                onClick = { showCurseForgeOverride = !showCurseForgeOverride },
            )
        }
    }

    if (showCurseForgeOverride) {
        L4DTextField(
            value = uiState.settings.curseForgeApiKey,
            onValueChange = onCurseForgeApiKeyChange,
            label = tr("settings.curseforge_key"),
            placeholder = if (hasBuiltInCurseForge) "Optional override key" else "x-api-key (console.curseforge.com)",
            monospace = true,
        )
    }

    L4DTextField(
        value = uiState.settings.microsoftClientId,
        onValueChange = onMicrosoftClientIdChange,
        label = tr("settings.ms_client_id"),
        placeholder = "Azure Entra ID Application Client ID",
        monospace = true,
    )
}

// =========================================================================
// 2. PERSONALIZATION SECTION
// =========================================================================

@Composable
private fun PersonalizationSection(
    uiState: SettingsUiState,
    onSelectAccentPreset: (String) -> Unit,
    onConfirmCustomAccent: (String) -> Unit,
    onCustomAccentChange: (String) -> Unit,
    onSelectCornerRadius: (CornerRadiusPreset) -> Unit,
    onSelectBorderIntensity: (BorderIntensity) -> Unit,
    onTogglePureBlackOled: (Boolean) -> Unit,
    onToggleCompactMode: (Boolean) -> Unit,
    onSelectUiScale: (UiScalePreset) -> Unit,
    onToggleReduceMotion: (Boolean) -> Unit,
    onToggleModalBlur: (Boolean) -> Unit,
    onSelectSidebarStyle: (SidebarStyle) -> Unit,
    onToggleDiscordRichPresence: (Boolean) -> Unit,
    onResetPersonalization: () -> Unit,
) {
    val settings = uiState.settings
    val style = L4DTheme.style
    var colorPickerOpen by remember { mutableStateOf(false) }
    var draftPickerHex by remember { mutableStateOf(settings.accentColorHex) }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        if (maxWidth < 600.dp) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                SectionHeader(
                    title = tr("personalization.title"),
                    subtitle = tr("personalization.subtitle"),
                )
                L4DButton(
                    text = tr("personalization.reset_button"),
                    icon = L4DIcons.Refresh,
                    variant = L4DButtonVariant.Secondary,
                    onClick = onResetPersonalization,
                )
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                    SectionHeader(
                        title = tr("personalization.title"),
                        subtitle = tr("personalization.subtitle"),
                    )
                }
                L4DButton(
                    text = tr("personalization.reset_button"),
                    icon = L4DIcons.Refresh,
                    variant = L4DButtonVariant.Secondary,
                    onClick = onResetPersonalization,
                )
            }
        }
    }

    if (!uiState.personalizationFeedback.isNullOrBlank()) {
        Text(
            text = tr(uiState.personalizationFeedback),
            color = L4DColors.StatusReady,
            fontSize = 11.5.sp,
            fontFamily = FontFamily.Monospace,
        )
    }

    // Card 1: Accent Color (Presets + "+ Add Color" trigger button + Recent Colors [max 3])
    SettingsCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = tr("personalization.accent_title"),
                color = L4DColors.TextPrimary,
                fontSize = (13.5f * style.fontScale).sp,
                fontWeight = FontWeight.SemiBold,
            )
            L4DBadge(
                text = settings.accentColorHex.uppercase(),
                accentColor = L4DColors.AccentBright,
            )
        }

        // Default Presets + Prominent "+" Add Color Button
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            AccentColorPreset.Presets.forEach { preset ->
                val swatch = ColorHexUtil.parseHexColor(preset.hex) ?: L4DColors.Accent
                val selected = settings.accentColorHex.equals(preset.hex, ignoreCase = true)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clickable { onSelectAccentPreset(preset.hex) }
                        .pointerHoverIcon(PointerIcon.Hand),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) L4DColors.TextPrimary else L4DColors.BorderStrong,
                                shape = CircleShape,
                            ),
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = L4DIcons.Check,
                                contentDescription = preset.label,
                                tint = contrastOn(swatch),
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                    Text(
                        text = preset.label,
                        color = if (selected) L4DColors.TextPrimary else L4DColors.TextDim,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }

            // Clearly visible "+" Add Color trigger button opening the Circular Color Picker
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clickable {
                        draftPickerHex = settings.accentColorHex
                        colorPickerOpen = true
                    }
                    .pointerHoverIcon(PointerIcon.Hand),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(L4DColors.SurfaceElevated)
                        .border(1.5.dp, L4DColors.Accent, CircleShape),
                ) {
                    Icon(
                        imageVector = L4DIcons.Add,
                        contentDescription = "Add color",
                        tint = L4DColors.AccentBright,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = "Add color",
                    color = L4DColors.AccentBright,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // Separate Recent Colors Row (persisted, max 3 FIFO)
        val recentColors = settings.recentAccentColors.takeLast(LauncherSettings.MAX_RECENT_ACCENT_COLORS)
        if (recentColors.isNotEmpty()) {
            HorizontalDivider(color = L4DColors.Border.copy(alpha = 0.6f))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "RECENT COLORS (${recentColors.size}/${LauncherSettings.MAX_RECENT_ACCENT_COLORS})",
                    color = L4DColors.TextDim,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    recentColors.reversed().forEach { hex ->
                        val swatch = ColorHexUtil.parseHexColor(hex) ?: L4DColors.Accent
                        val selected = settings.accentColorHex.equals(hex, ignoreCase = true)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clickable { onSelectAccentPreset(hex) }
                                .pointerHoverIcon(PointerIcon.Hand),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) L4DColors.TextPrimary else L4DColors.BorderStrong,
                                        shape = CircleShape,
                                    ),
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = L4DIcons.Check,
                                        contentDescription = hex,
                                        tint = contrastOn(swatch),
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                            Text(
                                text = hex.uppercase(),
                                color = if (selected) L4DColors.TextPrimary else L4DColors.TextDim,
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }
        }
    }

    // Circular Color Picker Modal Dialog
    if (colorPickerOpen) {
        val modalShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
        val parsedDraft = ColorHexUtil.parseHexColor(draftPickerHex)
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { colorPickerOpen = false },
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(340.dp)
                    .clip(modalShape)
                    .background(L4DColors.PanelBg)
                    .border(1.dp, L4DColors.BorderStrong, modalShape)
                    .padding(20.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = tr("personalization.accent_title"),
                        color = L4DColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    L4DBadge(
                        text = draftPickerHex.uppercase(),
                        accentColor = parsedDraft ?: L4DColors.AccentBright,
                    )
                }

                com.moddy.moddylauncher.presentation.components.CircularColorPicker(
                    selectedHex = draftPickerHex,
                    onColorSelected = { pickedHex ->
                        draftPickerHex = pickedHex
                    },
                    wheelSize = 190.dp,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 2.dp)
                            .size(36.dp)
                            .clip(RoundedCornerShape(style.buttonCornerRadiusDp.dp))
                            .background(parsedDraft ?: L4DColors.Accent)
                            .border(1.dp, L4DColors.BorderStrong, RoundedCornerShape(style.buttonCornerRadiusDp.dp)),
                    )
                    L4DTextField(
                        value = draftPickerHex,
                        onValueChange = { raw -> draftPickerHex = raw.trim().take(7) },
                        label = tr("personalization.accent_custom_label"),
                        placeholder = "#FF7719",
                        monospace = true,
                        errorText = if (parsedDraft == null) tr("personalization.accent_invalid_hex") else null,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    L4DButton(
                        text = tr("common.cancel"),
                        variant = L4DButtonVariant.Ghost,
                        onClick = { colorPickerOpen = false },
                        modifier = Modifier.weight(1f),
                    )
                    L4DButton(
                        text = tr("common.save"),
                        icon = L4DIcons.Check,
                        variant = L4DButtonVariant.Primary,
                        enabled = parsedDraft != null,
                        onClick = {
                            if (parsedDraft != null) {
                                onConfirmCustomAccent(ColorHexUtil.toHex(parsedDraft))
                                colorPickerOpen = false
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    // Card 2: Appearance & Layout (essential toggles + clean segmented choices)
    SettingsCard {
        Text(
            text = tr("personalization.surfaces_title"),
            color = L4DColors.TextPrimary,
            fontSize = (13.5f * style.fontScale).sp,
            fontWeight = FontWeight.SemiBold,
        )

        SettingsToggleRow(
            title = tr("personalization.pure_black_title"),
            subtitle = tr("personalization.pure_black_desc"),
            checked = settings.pureBlackOled,
            onCheckedChange = onTogglePureBlackOled,
        )

        SettingsToggleRow(
            title = tr("personalization.compact_mode_title"),
            subtitle = tr("personalization.compact_mode_desc"),
            checked = settings.compactMode,
            onCheckedChange = onToggleCompactMode,
        )

        SettingsToggleRow(
            title = tr("personalization.reduce_motion_title"),
            subtitle = tr("personalization.reduce_motion_desc"),
            checked = settings.reduceMotion,
            onCheckedChange = onToggleReduceMotion,
        )

        SettingsToggleRow(
            title = tr("personalization.blur_title"),
            subtitle = tr("personalization.blur_desc"),
            checked = settings.enableModalBlur,
            onCheckedChange = onToggleModalBlur,
        )

        L4DSegmentedChoice(
            label = tr("personalization.corner_radius_label"),
            options = listOf(
                CornerRadiusPreset.SHARP.name to tr("personalization.radius_sharp"),
                CornerRadiusPreset.BALANCED.name to tr("personalization.radius_balanced"),
                CornerRadiusPreset.ROUNDED.name to tr("personalization.radius_rounded"),
            ),
            selectedKey = settings.cornerRadiusPreset.name,
            onSelect = { key -> onSelectCornerRadius(CornerRadiusPreset.valueOf(key)) },
        )

        L4DSegmentedChoice(
            label = tr("personalization.sidebar_style_label"),
            options = listOf(
                SidebarStyle.STANDARD.name to tr("personalization.sidebar_standard"),
                SidebarStyle.COMPACT.name to tr("personalization.sidebar_compact"),
                SidebarStyle.SLIM_ICONS.name to tr("personalization.sidebar_slim_icons"),
            ),
            selectedKey = settings.sidebarStyle.name,
            onSelect = { key -> onSelectSidebarStyle(SidebarStyle.valueOf(key)) },
        )
    }

    // Card 3: Discord Rich Presence
    SettingsCard {
        Text(
            text = tr("personalization.discord_section_title"),
            color = L4DColors.TextPrimary,
            fontSize = (13.5f * style.fontScale).sp,
            fontWeight = FontWeight.SemiBold,
        )

        SettingsToggleRow(
            title = tr("personalization.discord_rpc_title"),
            subtitle = tr("personalization.discord_rpc_desc"),
            checked = settings.discordRichPresenceEnabled,
            onCheckedChange = onToggleDiscordRichPresence,
        )
    }
}

// =========================================================================
// 3. INSTANCE DEFAULTS
// =========================================================================

@Composable
private fun InstanceDefaultsSection(
    uiState: SettingsUiState,
    onSelectRam: (Int) -> Unit,
    onJvmArgsChange: (String) -> Unit,
    onJavaExecChange: (String) -> Unit,
    onWidthChange: (String) -> Unit,
    onHeightChange: (String) -> Unit,
    onToggleFullWindow: (Boolean) -> Unit,
    onOpenGameDirectory: () -> Unit,
) {
    SectionHeader(title = tr("settings.ram_label"))

    L4DSegmentedChoice(
        label = tr("settings.ram_label"),
        options = MemoryRam.entries.map { it.gb.toString() to "${it.gb} GB" },
        selectedKey = uiState.settings.defaultRamGb.toString(),
        onSelect = { key -> key.toIntOrNull()?.let(onSelectRam) },
    )

    L4DDropdown(
        label = tr("settings.java_default"),
        options = uiState.jreOptions,
        selectedOption = uiState.settings.defaultJavaExec,
        onSelect = onJavaExecChange,
    )

    L4DTextField(
        value = uiState.settings.defaultJvmArgs,
        onValueChange = onJvmArgsChange,
        label = tr("settings.jvm_args"),
        placeholder = AppConfig.DEFAULT_JVM_ARGS,
        monospace = true,
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        L4DTextField(
            value = uiState.widthInput,
            onValueChange = onWidthChange,
            label = tr("settings.width"),
            placeholder = "Auto",
            enabled = !uiState.settings.defaultFullWindow,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
        )
        L4DTextField(
            value = uiState.heightInput,
            onValueChange = onHeightChange,
            label = tr("settings.height"),
            placeholder = "Auto",
            enabled = !uiState.settings.defaultFullWindow,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
        )
    }

    SettingsToggleRow(
        title = tr("settings.fullscreen"),
        subtitle = tr("settings.fullscreen_desc"),
        checked = uiState.settings.defaultFullWindow,
        onCheckedChange = onToggleFullWindow,
    )

    SettingsCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = tr("settings.game_dir_title"),
                    color = L4DColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = LauncherPaths.launcher.absolutePath,
                    color = L4DColors.TextDim,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            L4DButton(
                text = tr("settings.open_game_dir"),
                icon = L4DIcons.Folder,
                variant = L4DButtonVariant.Secondary,
                onClick = onOpenGameDirectory,
            )
        }
    }
}

// =========================================================================
// 4. OPTIONAL SANDBOXED LAUNCH MODE (GLOBAL CONFIG ONLY)
// =========================================================================

@Composable
private fun SandboxSettingsSection(
    uiState: SettingsUiState,
    onToggleSandboxDefault: (Boolean) -> Unit,
    onToggleReadOnlyShared: (Boolean) -> Unit,
    onToggleBlockNetwork: (Boolean) -> Unit,
    onRefreshDetection: () -> Unit,
) {
    val env = uiState.sandboxEnvironment
    val settings = uiState.settings

    SectionHeader(
        title = tr("sandbox.title"),
        subtitle = tr("sandbox.subtitle"),
    )

    // Platform Mechanism & Tool Detection Status Card
    SandboxEnvironmentCard(
        env = env,
        onRefresh = onRefreshDetection,
    )

    // Honest Performance & Platform Limitations Notice
    SettingsCard(borderColor = L4DColors.Accent.copy(alpha = 0.55f)) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = L4DIcons.Warning,
                contentDescription = null,
                tint = L4DColors.AccentBright,
                modifier = Modifier.padding(top = 2.dp).size(18.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = tr("sandbox.perf_warning_title"),
                    color = L4DColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = tr("sandbox.perf_warning_body"),
                    color = L4DColors.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }
        }
    }

    // Global Default Toggle
    SettingsToggleRow(
        title = tr("sandbox.enable_default_title"),
        subtitle = tr("sandbox.enable_default_desc"),
        checked = settings.sandboxDefaultEnabled,
        onCheckedChange = onToggleSandboxDefault,
    )

    // Platform-aware Isolation Options
    SettingsToggleRow(
        title = tr("sandbox.readonly_shared_title"),
        subtitle = tr("sandbox.readonly_shared_desc"),
        checked = settings.sandboxReadOnlySharedDirs,
        onCheckedChange = onToggleReadOnlyShared,
    )

    if (env.supportsNetworkIsolation) {
        SettingsToggleRow(
            title = tr("sandbox.block_network_title"),
            subtitle = tr("sandbox.block_network_desc"),
            checked = settings.sandboxBlockNetwork,
            onCheckedChange = onToggleBlockNetwork,
        )
    }
}

@Composable
private fun SandboxEnvironmentCard(
    env: SandboxEnvironmentInfo,
    onRefresh: () -> Unit,
) {
    val mechanismLabel = when (env.mechanism) {
        SandboxMechanism.LINUX_BUBBLEWRAP -> tr("sandbox.mech_bwrap")
        SandboxMechanism.LINUX_FIREJAIL -> tr("sandbox.mech_firejail")
        SandboxMechanism.WINDOWS_JOB_OBJECT -> tr("sandbox.mech_windows_job")
        SandboxMechanism.MACOS_SANDBOX_EXEC -> tr("sandbox.mech_macos")
        SandboxMechanism.ENV_ISOLATION_FALLBACK -> tr("sandbox.mech_fallback")
    }
    val mechanismDesc = when (env.mechanism) {
        SandboxMechanism.LINUX_BUBBLEWRAP -> tr("sandbox.mech_bwrap_desc")
        SandboxMechanism.LINUX_FIREJAIL -> tr("sandbox.mech_firejail_desc")
        SandboxMechanism.WINDOWS_JOB_OBJECT -> tr("sandbox.mech_windows_job_desc")
        SandboxMechanism.MACOS_SANDBOX_EXEC -> tr("sandbox.mech_macos_desc")
        SandboxMechanism.ENV_ISOLATION_FALLBACK -> tr("sandbox.mech_fallback_desc")
    }

    SettingsCard(
        borderColor = if (env.toolAvailable) L4DColors.StatusReady.copy(alpha = 0.45f) else L4DColors.Danger.copy(alpha = 0.55f),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = "${env.platformName}: $mechanismLabel",
                    color = L4DColors.TextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                L4DBadge(
                    text = if (env.toolAvailable) tr("sandbox.status_ready") else tr("sandbox.status_missing_tool"),
                    accentColor = if (env.toolAvailable) L4DColors.StatusReady else L4DColors.DangerBright,
                )
            }
            L4DButton(
                text = tr("common.refresh"),
                icon = L4DIcons.Refresh,
                variant = L4DButtonVariant.Ghost,
                onClick = onRefresh,
            )
        }

        Text(
            text = mechanismDesc,
            color = L4DColors.TextSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp,
        )

        if (!env.toolPath.isNullOrBlank()) {
            Text(
                text = env.toolPath,
                color = L4DColors.TextDim,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}

// =========================================================================
// 5. JAVA RUNTIMES
// =========================================================================

@Composable
private fun JavaRequirementsSection(
    requirements: List<JavaRequirementInfo>,
    onDownloadJava: (Int) -> Unit,
) {
    SectionHeader(
        title = tr("settings.tab_java"),
        subtitle = tr("settings.java_hint"),
    )

    requirements.forEach { req ->
        SettingsCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = req.label,
                            color = L4DColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        L4DBadge(
                            text = if (req.installed) tr("settings.java_installed") else tr("settings.java_missing"),
                            accentColor = if (req.installed) L4DColors.StatusReady else L4DColors.AccentBright,
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = req.minecraftRange,
                        color = L4DColors.TextSecondary,
                        fontSize = 11.5.sp,
                    )
                }

                L4DButton(
                    text = when {
                        req.downloading -> tr("common.downloading")
                        req.installed -> tr("settings.java_reinstall")
                        else -> tr("common.install")
                    },
                    icon = if (req.installed) L4DIcons.Refresh else L4DIcons.Download,
                    variant = if (req.installed) L4DButtonVariant.Secondary else L4DButtonVariant.Primary,
                    enabled = !req.downloading,
                    onClick = { onDownloadJava(req.majorVersion) },
                )
            }
        }
    }
}

// =========================================================================
// 6. UPDATES
// =========================================================================

@Composable
private fun UpdatesSection(
    uiState: SettingsUiState,
    onCheckUpdates: () -> Unit,
    onInstallUpdate: () -> Unit,
) {
    SectionHeader(
        title = tr("settings.tab_updates"),
        subtitle = "${AppConfig.GITHUB_OWNER}/${AppConfig.GITHUB_REPO}",
    )

    SettingsCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${AppConfig.APP_NAME} v${AppConfig.APP_VERSION}",
                    color = L4DColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = uiState.updateStatusMessage,
                    color = L4DColors.TextSecondary,
                    fontSize = 12.sp,
                )
            }
            L4DButton(
                text = if (uiState.checkingUpdate) tr("updates.checking") else tr("updates.check_now"),
                icon = L4DIcons.Refresh,
                variant = L4DButtonVariant.Secondary,
                enabled = !uiState.checkingUpdate && !uiState.downloadingUpdate,
                onClick = onCheckUpdates,
            )
        }

        uiState.updateInfo?.let { info ->
            HorizontalDivider(color = L4DColors.Border, thickness = 1.dp)
            Text(
                text = tr("updates.banner_available", info.latestVersion),
                color = L4DColors.AccentBright,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            if (info.releaseNotes.isNotBlank()) {
                Text(
                    text = info.releaseNotes.take(400),
                    color = L4DColors.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }
            if (uiState.downloadingUpdate) {
                LinearProgressIndicator(
                    progress = { uiState.updateDownloadProgress.coerceIn(0f, 1f) },
                    color = L4DColors.Accent,
                    trackColor = L4DColors.SurfaceElevated,
                    modifier = Modifier.fillMaxWidth().height(4.dp),
                )
                if (uiState.updateDownloadDetail.isNotBlank()) {
                    Text(
                        text = uiState.updateDownloadDetail,
                        color = L4DColors.TextDim,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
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

// =========================================================================
// 7. ADVANCED & DANGER ZONE (FACTORY RESET)
// =========================================================================

@Composable
private fun AdvancedDangerZoneSection(
    uiState: SettingsUiState,
    onOpenFactoryReset: () -> Unit,
    onOpenGameDirectory: () -> Unit,
    onExportLogs: () -> Unit,
    onOpenLogsDirectory: () -> Unit,
) {
    SectionHeader(
        title = tr("reset.section_title"),
        subtitle = tr("reset.section_subtitle"),
    )

    SettingsCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = tr("settings.game_dir_title"),
                    color = L4DColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = LauncherPaths.launcher.absolutePath,
                    color = L4DColors.TextDim,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            L4DButton(
                text = tr("settings.open_game_dir"),
                icon = L4DIcons.Folder,
                variant = L4DButtonVariant.Secondary,
                onClick = onOpenGameDirectory,
            )
        }
    }

    // Activity Logs & Export Card
    SettingsCard {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val stackLogsActions = maxWidth < 680.dp
            val logsTextBlock: @Composable (Modifier) -> Unit = { mod ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = mod,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = L4DIcons.Terminal,
                            contentDescription = null,
                            tint = L4DColors.AccentBright,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = tr("logs.section_title"),
                            color = L4DColors.TextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = tr("logs.section_desc"),
                        color = L4DColors.TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                    Text(
                        text = LauncherPaths.launcherLogs.absolutePath,
                        color = L4DColors.TextDim,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            val logsActionButtons: @Composable () -> Unit = {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    L4DButton(
                        text = tr("logs.open_folder"),
                        icon = L4DIcons.Folder,
                        variant = L4DButtonVariant.Secondary,
                        onClick = onOpenLogsDirectory,
                    )
                    L4DButton(
                        text = if (uiState.exportingLogs) tr("common.loading") else tr("logs.export_button"),
                        icon = L4DIcons.Download,
                        variant = L4DButtonVariant.Primary,
                        enabled = !uiState.exportingLogs,
                        onClick = onExportLogs,
                    )
                }
            }

            if (stackLogsActions) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    logsTextBlock(Modifier.fillMaxWidth())
                    logsActionButtons()
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    logsTextBlock(Modifier.weight(1f).padding(end = 16.dp))
                    logsActionButtons()
                }
            }
        }
        if (!uiState.logsExportMessage.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (uiState.logsExportError) {
                    uiState.logsExportMessage
                } else {
                    tr("logs.export_success", uiState.logsExportMessage)
                },
                color = if (uiState.logsExportError) L4DColors.DangerBright else L4DColors.StatusReady,
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
    }

    SettingsCard(borderColor = L4DColors.Danger.copy(alpha = 0.65f)) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val stackReset = maxWidth < 600.dp
            val resetTextBlock: @Composable (Modifier) -> Unit = { mod ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = mod,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = L4DIcons.Warning,
                            contentDescription = null,
                            tint = L4DColors.DangerBright,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = tr("reset.card_title"),
                            color = L4DColors.DangerBright,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = tr("reset.card_desc"),
                        color = L4DColors.TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
            }
            if (stackReset) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    resetTextBlock(Modifier.fillMaxWidth())
                    L4DButton(
                        text = tr("reset.button"),
                        icon = L4DIcons.Delete,
                        variant = L4DButtonVariant.Danger,
                        onClick = onOpenFactoryReset,
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    resetTextBlock(Modifier.weight(1f).padding(end = 16.dp))
                    L4DButton(
                        text = tr("reset.button"),
                        icon = L4DIcons.Delete,
                        variant = L4DButtonVariant.Danger,
                        onClick = onOpenFactoryReset,
                    )
                }
            }
        }
    }
}

@Composable
private fun FactoryResetConfirmationDialog(
    deleteInstances: Boolean,
    resetting: Boolean,
    error: String?,
    onToggleDeleteInstances: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val style = L4DTheme.style
    val modalShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
    val boxShape = RoundedCornerShape(style.inputCornerRadiusDp.dp)

    Dialog(onDismissRequest = { if (!resetting) onDismiss() }) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .widthIn(min = 460.dp, max = 560.dp)
                .clip(modalShape)
                .background(L4DColors.PanelBg)
                .border(1.dp, L4DColors.Danger.copy(alpha = 0.7f), modalShape)
                .padding(22.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = L4DIcons.Warning,
                    contentDescription = null,
                    tint = L4DColors.DangerBright,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = tr("reset.dialog_title"),
                    color = L4DColors.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            Text(
                text = tr("reset.dialog_warning"),
                color = L4DColors.TextSecondary,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
            )

            // Summary list of what will be wiped
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(boxShape)
                    .background(L4DColors.InputBg)
                    .border(1.dp, L4DColors.Border, boxShape)
                    .padding(12.dp),
            ) {
                listOf(
                    tr("reset.wipe_settings"),
                    tr("reset.wipe_sessions"),
                    tr("reset.wipe_caches"),
                ).forEach { bullet ->
                    Text(
                        text = "•  $bullet",
                        color = L4DColors.TextMenuIdle,
                        fontSize = 12.sp,
                    )
                }
            }

            // Optional checkbox: keep or delete Minecraft instances & worlds
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(boxShape)
                    .background(
                        if (deleteInstances) L4DColors.Danger.copy(alpha = 0.14f) else L4DColors.SurfaceElevated,
                    )
                    .border(
                        width = 1.dp,
                        color = if (deleteInstances) L4DColors.DangerBright else L4DColors.Border,
                        shape = boxShape,
                    )
                    .clickable(enabled = !resetting) { onToggleDeleteInstances(!deleteInstances) }
                    .pointerHoverIcon(PointerIcon.Hand)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Checkbox(
                    checked = deleteInstances,
                    onCheckedChange = { if (!resetting) onToggleDeleteInstances(it) },
                    colors = CheckboxDefaults.colors(
                        checkedColor = L4DColors.Danger,
                        uncheckedColor = L4DColors.TextSecondary,
                        checkmarkColor = Color.White,
                    ),
                )
                Spacer(Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("reset.delete_instances_checkbox"),
                        color = if (deleteInstances) L4DColors.DangerBright else L4DColors.TextPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = tr("reset.delete_instances_hint"),
                        color = L4DColors.TextSecondary,
                        fontSize = 11.sp,
                    )
                }
            }

            if (!error.isNullOrBlank()) {
                Text(
                    text = error,
                    color = L4DColors.DangerBright,
                    fontSize = 11.5.sp,
                )
            }

            if (resetting) {
                LinearProgressIndicator(
                    color = L4DColors.DangerBright,
                    trackColor = L4DColors.SurfaceElevated,
                    modifier = Modifier.fillMaxWidth().height(3.dp),
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                modifier = Modifier.fillMaxWidth(),
            ) {
                L4DButton(
                    text = tr("common.cancel"),
                    variant = L4DButtonVariant.Secondary,
                    enabled = !resetting,
                    onClick = onDismiss,
                )
                L4DButton(
                    text = if (resetting) tr("reset.in_progress") else tr("reset.confirm_button"),
                    icon = L4DIcons.Delete,
                    variant = L4DButtonVariant.Danger,
                    enabled = !resetting,
                    onClick = onConfirm,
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
    val style = L4DTheme.style
    val rowShape = RoundedCornerShape(style.inputCornerRadiusDp.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(L4DColors.InputBg)
            .then(
                if (style.showBorders) {
                    Modifier.border(style.borderWidthDp.dp, L4DColors.Border, rowShape)
                } else {
                    Modifier
                },
            )
            .clickable { onCheckedChange(!checked) }
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 14.dp, vertical = if (style.compactMode) 8.dp else 11.dp),
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                color = L4DColors.TextPrimary,
                fontSize = (13f * style.fontScale).sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = L4DColors.TextSecondary,
                fontSize = (11.5f * style.fontScale).sp,
                lineHeight = 16.sp,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = contrastOn(L4DColors.Accent),
                checkedTrackColor = L4DColors.Accent,
                uncheckedThumbColor = L4DColors.TextSecondary,
                uncheckedTrackColor = L4DColors.SurfaceElevated,
                uncheckedBorderColor = L4DColors.BorderStrong,
            ),
        )
    }
}
