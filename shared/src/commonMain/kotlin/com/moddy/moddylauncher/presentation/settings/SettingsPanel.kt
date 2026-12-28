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
import com.moddy.moddylauncher.domain.model.CornerRadiusPreset
import com.moddy.moddylauncher.domain.model.JavaRequirementInfo
import com.moddy.moddylauncher.domain.model.LauncherSettings
import com.moddy.moddylauncher.domain.model.MemoryRam
import com.moddy.moddylauncher.domain.model.SidebarStyle
import com.moddy.moddylauncher.domain.model.ThemeMode
import com.moddy.moddylauncher.presentation.components.ModdyBadge
import com.moddy.moddylauncher.presentation.components.ModdyButton
import com.moddy.moddylauncher.presentation.components.ModdyButtonVariant
import com.moddy.moddylauncher.presentation.components.ModdyDropdown
import com.moddy.moddylauncher.presentation.components.ModdyIcons
import com.moddy.moddylauncher.presentation.components.ModdySegmentedChoice
import com.moddy.moddylauncher.presentation.components.ModdyTextField
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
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
        onSelectThemeMode = viewModel::setThemeMode,
        onSelectCornerRadius = viewModel::setCornerRadiusPreset,
        onTogglePureBlackOled = viewModel::togglePureBlackOled,
        onToggleCompactMode = viewModel::toggleCompactMode,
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
        onRegisterFileAssociation = viewModel::registerFileAssociation,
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
    onSelectThemeMode: (ThemeMode) -> Unit = {},
    onSelectCornerRadius: (CornerRadiusPreset) -> Unit = {},
    onTogglePureBlackOled: (Boolean) -> Unit = {},
    onToggleCompactMode: (Boolean) -> Unit = {},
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
    onRegisterFileAssociation: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val style = ModdyTheme.style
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
            color = ModdyColors.TextPrimary,
            fontSize = (26f * style.fontScale).sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = tr("settings.subtitle"),
            color = ModdyColors.TextSecondary,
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
                    .background(ModdyColors.InputBg)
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
                                    active && isDangerTab -> ModdyColors.Danger.copy(alpha = 0.16f)
                                    active -> ModdyColors.Accent.copy(alpha = 0.16f)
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
                                        active && isDangerTab -> ModdyColors.DangerBright
                                        active -> ModdyColors.Accent
                                        else -> Color.Transparent
                                    },
                                ),
                        )
                        Text(
                            text = tr(tab.titleKey),
                            color = when {
                                active && isDangerTab -> ModdyColors.DangerBright
                                active -> ModdyColors.TextPrimary
                                else -> ModdyColors.TextSecondary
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
                                    .background(ModdyColors.StatusReady),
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
                        .background(ModdyColors.InputBg)
                        .then(
                            if (style.showBorders) {
                                Modifier.border(style.borderWidthDp.dp, ModdyColors.Border, verCardShape)
                            } else {
                                Modifier
                            },
                        )
                        .padding(10.dp),
                ) {
                    Text(
                        text = tr("app.name"),
                        color = ModdyColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "v${AppConfig.APP_VERSION}",
                        color = ModdyColors.TextSecondary,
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
                    .background(ModdyColors.PanelBg)
                    .then(
                        if (style.showBorders) {
                            Modifier.border(style.borderWidthDp.dp, ModdyColors.Border, panelShape)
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
                        onSelectThemeMode = onSelectThemeMode,
                        onSelectCornerRadius = onSelectCornerRadius,
                        onTogglePureBlackOled = onTogglePureBlackOled,
                        onToggleCompactMode = onToggleCompactMode,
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
                        onRegisterFileAssociation = onRegisterFileAssociation,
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
internal fun SectionHeader(title: String, subtitle: String? = null) {
    val style = ModdyTheme.style
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            color = ModdyColors.TextPrimary,
            fontSize = (15f * style.fontScale).sp,
            fontWeight = FontWeight.Bold,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                color = ModdyColors.TextSecondary,
                fontSize = (12f * style.fontScale).sp,
                lineHeight = 16.sp,
            )
        }
    }
}

@Composable
internal fun SettingsCard(
    modifier: Modifier = Modifier,
    borderColor: Color = ModdyColors.Border,
    content: @Composable () -> Unit,
) {
    val style = ModdyTheme.style
    val cardShape = RoundedCornerShape(style.inputCornerRadiusDp.dp)
    Column(
        verticalArrangement = Arrangement.spacedBy((10f * style.spacingScale).dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(ModdyColors.InputBg)
            .then(
                if (style.showBorders || borderColor != ModdyColors.Border) {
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

        ModdyDropdown(
            label = tr("settings.language_label"),
            options = options.ifEmpty { listOf("English (en)", "Espa\u00F1ol (es)") },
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
            ModdyButton(
                text = tr("settings.language_open_folder"),
                icon = ModdyIcons.Folder,
                variant = ModdyButtonVariant.Secondary,
                onClick = onOpenLanguagesFolder,
                modifier = Modifier.weight(1f),
            )
            ModdyButton(
                text = tr("settings.language_export_template"),
                icon = ModdyIcons.Download,
                variant = ModdyButtonVariant.Secondary,
                onClick = onExportTranslationTemplate,
                modifier = Modifier.weight(1f),
            )
            ModdyButton(
                text = tr("settings.language_reload"),
                icon = ModdyIcons.Refresh,
                variant = ModdyButtonVariant.Ghost,
                onClick = onReloadLanguages,
            )
        }

        if (!uiState.languageFeedback.isNullOrBlank()) {
            Text(
                text = uiState.languageFeedback,
                color = ModdyColors.StatusReady,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
    }

    HorizontalDivider(color = ModdyColors.Border, thickness = 1.dp)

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

    HorizontalDivider(color = ModdyColors.Border, thickness = 1.dp)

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
                .clip(RoundedCornerShape(ModdyTheme.style.inputCornerRadiusDp.dp))
                .background(ModdyColors.PanelBg)
                .border(1.dp, ModdyColors.Border, RoundedCornerShape(ModdyTheme.style.inputCornerRadiusDp.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ModdyBadge(text = "CURSEFORGE", accentColor = ModdyColors.StatusReady)
                Text(
                    text = "Built-in API access enabled",
                    color = ModdyColors.TextSecondary,
                    fontSize = 12.sp,
                )
            }
            ModdyButton(
                text = if (showCurseForgeOverride) "Hide override" else "Custom key",
                variant = ModdyButtonVariant.Ghost,
                onClick = { showCurseForgeOverride = !showCurseForgeOverride },
            )
        }
    }

    if (showCurseForgeOverride) {
        ModdyTextField(
            value = uiState.settings.curseForgeApiKey,
            onValueChange = onCurseForgeApiKeyChange,
            label = tr("settings.curseforge_key"),
            placeholder = if (hasBuiltInCurseForge) "Optional override key" else "x-api-key (console.curseforge.com)",
            monospace = true,
        )
    }

    ModdyTextField(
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

    ModdySegmentedChoice(
        label = tr("settings.ram_label"),
        options = MemoryRam.entries.map { it.gb.toString() to "${it.gb} GB" },
        selectedKey = uiState.settings.defaultRamGb.toString(),
        onSelect = { key -> key.toIntOrNull()?.let(onSelectRam) },
    )

    ModdyDropdown(
        label = tr("settings.java_default"),
        options = uiState.jreOptions,
        selectedOption = uiState.settings.defaultJavaExec,
        onSelect = onJavaExecChange,
    )

    ModdyTextField(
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
        ModdyTextField(
            value = uiState.widthInput,
            onValueChange = onWidthChange,
            label = tr("settings.width"),
            placeholder = "Auto",
            enabled = !uiState.settings.defaultFullWindow,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
        )
        ModdyTextField(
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
                    color = ModdyColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = LauncherPaths.launcher.absolutePath,
                    color = ModdyColors.TextDim,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            ModdyButton(
                text = tr("settings.open_game_dir"),
                icon = ModdyIcons.Folder,
                variant = ModdyButtonVariant.Secondary,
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
    SettingsCard(borderColor = ModdyColors.Accent.copy(alpha = 0.55f)) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = ModdyIcons.Warning,
                contentDescription = null,
                tint = ModdyColors.AccentBright,
                modifier = Modifier.padding(top = 2.dp).size(18.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = tr("sandbox.perf_warning_title"),
                    color = ModdyColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = tr("sandbox.perf_warning_body"),
                    color = ModdyColors.TextSecondary,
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
        borderColor = if (env.toolAvailable) ModdyColors.StatusReady.copy(alpha = 0.45f) else ModdyColors.Danger.copy(alpha = 0.55f),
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
                    color = ModdyColors.TextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                ModdyBadge(
                    text = if (env.toolAvailable) tr("sandbox.status_ready") else tr("sandbox.status_missing_tool"),
                    accentColor = if (env.toolAvailable) ModdyColors.StatusReady else ModdyColors.DangerBright,
                )
            }
            ModdyButton(
                text = tr("common.refresh"),
                icon = ModdyIcons.Refresh,
                variant = ModdyButtonVariant.Ghost,
                onClick = onRefresh,
            )
        }

        Text(
            text = mechanismDesc,
            color = ModdyColors.TextSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp,
        )

        if (!env.toolPath.isNullOrBlank()) {
            Text(
                text = env.toolPath,
                color = ModdyColors.TextDim,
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
                            color = ModdyColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        ModdyBadge(
                            text = if (req.installed) tr("settings.java_installed") else tr("settings.java_missing"),
                            accentColor = if (req.installed) ModdyColors.StatusReady else ModdyColors.AccentBright,
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = req.minecraftRange,
                        color = ModdyColors.TextSecondary,
                        fontSize = 11.5.sp,
                    )
                }

                ModdyButton(
                    text = when {
                        req.downloading -> tr("common.downloading")
                        req.installed -> tr("settings.java_reinstall")
                        else -> tr("common.install")
                    },
                    icon = if (req.installed) ModdyIcons.Refresh else ModdyIcons.Download,
                    variant = if (req.installed) ModdyButtonVariant.Secondary else ModdyButtonVariant.Primary,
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
                    color = ModdyColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = uiState.updateStatusMessage,
                    color = ModdyColors.TextSecondary,
                    fontSize = 12.sp,
                )
            }
            ModdyButton(
                text = if (uiState.checkingUpdate) tr("updates.checking") else tr("updates.check_now"),
                icon = ModdyIcons.Refresh,
                variant = ModdyButtonVariant.Secondary,
                enabled = !uiState.checkingUpdate && !uiState.downloadingUpdate,
                onClick = onCheckUpdates,
            )
        }

        uiState.updateInfo?.let { info ->
            HorizontalDivider(color = ModdyColors.Border, thickness = 1.dp)
            Text(
                text = tr("updates.banner_available", info.latestVersion),
                color = ModdyColors.AccentBright,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            if (info.releaseNotes.isNotBlank()) {
                Text(
                    text = info.releaseNotes.take(400),
                    color = ModdyColors.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }
            if (uiState.downloadingUpdate) {
                LinearProgressIndicator(
                    progress = { uiState.updateDownloadProgress.coerceIn(0f, 1f) },
                    color = ModdyColors.Accent,
                    trackColor = ModdyColors.SurfaceElevated,
                    modifier = Modifier.fillMaxWidth().height(4.dp),
                )
                if (uiState.updateDownloadDetail.isNotBlank()) {
                    Text(
                        text = uiState.updateDownloadDetail,
                        color = ModdyColors.TextDim,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
            ModdyButton(
                text = if (uiState.downloadingUpdate) tr("common.downloading") else tr("updates.install_now"),
                icon = ModdyIcons.Download,
                variant = ModdyButtonVariant.Primary,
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
    onRegisterFileAssociation: () -> Unit,
) {
    SectionHeader(
        title = tr("reset.section_title"),
        subtitle = tr("reset.section_subtitle"),
    )

    // Portable OS File Association (.moddyinst) Card
    SettingsCard {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val stackAssoc = maxWidth < 600.dp
            val assocText: @Composable (Modifier) -> Unit = { mod ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = mod) {
                    Text(
                        text = tr("moddyinst.assoc_title"),
                        color = ModdyColors.TextPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = tr("moddyinst.assoc_desc"),
                        color = ModdyColors.TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
            }
            val assocBtn: @Composable () -> Unit = {
                ModdyButton(
                    text = if (uiState.registeringAssociation) tr("common.loading") else tr("moddyinst.assoc_button"),
                    icon = ModdyIcons.Check,
                    variant = ModdyButtonVariant.Secondary,
                    enabled = !uiState.registeringAssociation,
                    onClick = onRegisterFileAssociation,
                )
            }
            if (stackAssoc) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    assocText(Modifier.fillMaxWidth())
                    assocBtn()
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    assocText(Modifier.weight(1f).padding(end = 16.dp))
                    assocBtn()
                }
            }
        }
        if (!uiState.associationMessage.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = uiState.associationMessage,
                color = if (uiState.associationError) ModdyColors.DangerBright else ModdyColors.StatusReady,
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
    }

    SettingsCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = tr("settings.game_dir_title"),
                    color = ModdyColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = LauncherPaths.launcher.absolutePath,
                    color = ModdyColors.TextDim,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            ModdyButton(
                text = tr("settings.open_game_dir"),
                icon = ModdyIcons.Folder,
                variant = ModdyButtonVariant.Secondary,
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
                            imageVector = ModdyIcons.Terminal,
                            contentDescription = null,
                            tint = ModdyColors.AccentBright,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = tr("logs.section_title"),
                            color = ModdyColors.TextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = tr("logs.section_desc"),
                        color = ModdyColors.TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                    Text(
                        text = LauncherPaths.launcherLogs.absolutePath,
                        color = ModdyColors.TextDim,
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
                    ModdyButton(
                        text = tr("logs.open_folder"),
                        icon = ModdyIcons.Folder,
                        variant = ModdyButtonVariant.Secondary,
                        onClick = onOpenLogsDirectory,
                    )
                    ModdyButton(
                        text = if (uiState.exportingLogs) tr("common.loading") else tr("logs.export_button"),
                        icon = ModdyIcons.Download,
                        variant = ModdyButtonVariant.Primary,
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
                color = if (uiState.logsExportError) ModdyColors.DangerBright else ModdyColors.StatusReady,
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
    }

    SettingsCard(borderColor = ModdyColors.Danger.copy(alpha = 0.65f)) {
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
                            imageVector = ModdyIcons.Warning,
                            contentDescription = null,
                            tint = ModdyColors.DangerBright,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = tr("reset.card_title"),
                            color = ModdyColors.DangerBright,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = tr("reset.card_desc"),
                        color = ModdyColors.TextSecondary,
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
                    ModdyButton(
                        text = tr("reset.button"),
                        icon = ModdyIcons.Delete,
                        variant = ModdyButtonVariant.Danger,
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
                    ModdyButton(
                        text = tr("reset.button"),
                        icon = ModdyIcons.Delete,
                        variant = ModdyButtonVariant.Danger,
                        onClick = onOpenFactoryReset,
                    )
                }
            }
        }
    }
}

@Composable
internal fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val style = ModdyTheme.style
    val rowShape = RoundedCornerShape(style.inputCornerRadiusDp.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(ModdyColors.InputBg)
            .then(
                if (style.showBorders) {
                    Modifier.border(style.borderWidthDp.dp, ModdyColors.Border, rowShape)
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
                color = ModdyColors.TextPrimary,
                fontSize = (13f * style.fontScale).sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = ModdyColors.TextSecondary,
                fontSize = (11.5f * style.fontScale).sp,
                lineHeight = 16.sp,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = contrastOn(ModdyColors.Accent),
                checkedTrackColor = ModdyColors.Accent,
                uncheckedThumbColor = ModdyColors.TextSecondary,
                uncheckedTrackColor = ModdyColors.SurfaceElevated,
                uncheckedBorderColor = ModdyColors.BorderStrong,
            ),
        )
    }
}
