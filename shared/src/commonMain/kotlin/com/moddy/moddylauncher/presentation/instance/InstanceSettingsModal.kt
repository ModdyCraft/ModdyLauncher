package com.moddy.moddylauncher.presentation.instance

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import com.moddy.moddylauncher.core.files.FilePickerController
import com.moddy.moddylauncher.core.files.FilePickerFilter
import com.moddy.moddylauncher.core.files.FilePickerMode
import com.moddy.moddylauncher.core.icon.InstanceIconManager
import com.moddy.moddylauncher.core.java.JavaRuntimeDetector
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstanceIcon
import com.moddy.moddylauncher.presentation.components.*
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
import com.moddy.moddylauncher.presentation.theme.contrastOn
import com.moddy.moddylauncher.presentation.theme.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private enum class InstanceSettingsCategory(
    val labelKey: String,
    val isGameGroup: Boolean,
    val betaBadge: Boolean = false
) {
    GENERAL("inst_settings.cat_general", false),
    INSTALLATION("inst_settings.cat_installation", false),
    TROUBLESHOOTING("inst_settings.cat_troubleshooting", false),
    SANDBOX("inst_settings.cat_sandbox", true, betaBadge = true),
    JAVA_MEMORY("inst_settings.cat_java", true),
    WINDOW("inst_settings.cat_window", true),
    LAUNCH_HOOKS("inst_settings.cat_hooks", true),
    SYNCHRONIZATION("inst_settings.cat_sync", true),
}

/**
 * Modrinth-style Categorized Instance Settings Modal Overlay with #FF7719 orange accent,
 * flat borderless charcoal surfaces (#16181C / #1B1E22 / #22252A / #2A2E35), and full wiring
 * to ModdyLauncher's existing instance backend.
 */
@Composable
fun InstanceSettingsModal(
    uiState: InstanceDetailUiState,
    isRunning: Boolean,
    isDownloading: Boolean,
    onNameChange: (String) -> Unit,
    onIconSelect: (String) -> Unit,
    onClientFilterChange: (String) -> Unit,
    onLoaderVersionChange: (String) -> Unit,
    onVersionFilterChange: (String) -> Unit = {},
    onVersionChange: (String) -> Unit = {},
    onToggleUnstableLoaders: (Boolean) -> Unit = {},
    onSelectRamGb: (Int) -> Unit,
    onJavaChange: (String) -> Unit,
    onJvmArgsChange: (String) -> Unit,
    onWidthChange: (String) -> Unit,
    onHeightChange: (String) -> Unit,
    onToggleFullWindow: (Boolean) -> Unit,
    onToggleInstanceSandbox: (Boolean) -> Unit,
    onDuplicateInstance: () -> Unit,
    onRepairInstance: () -> Unit,
    onUpdateLoader: () -> Unit,
    onSaveChanges: () -> Unit,
    onDiscardChanges: () -> Unit = {},
    onRequestDeleteInstance: () -> Unit,
    onCancelDeleteInstance: () -> Unit,
    onConfirmDeleteInstance: () -> Unit,
    onOpenGlobalSettings: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val instance = uiState.instance ?: return
    val scope = rememberCoroutineScope()
    var activeCategory by remember { mutableStateOf(InstanceSettingsCategory.GENERAL) }
    var unsavedTabWarning by remember { mutableStateOf<String?>(null) }
    var skipDiscardOnClose by remember { mutableStateOf(false) }
    var updateChannel by remember { mutableStateOf("Stable") }
    var useCustomGameSettings by remember { mutableStateOf(true) }
    var sandboxNetwork by remember { mutableStateOf(true) }
    var sandboxDownloadsRo by remember { mutableStateOf(true) }
    var sandboxDocumentsRo by remember { mutableStateOf(true) }
    var sandboxOtherFolders by remember { mutableStateOf(false) }
    var envVarsInput by remember { mutableStateOf("") }
    var preLaunchHook by remember { mutableStateOf("") }
    var wrapperHook by remember { mutableStateOf("") }
    var postExitHook by remember { mutableStateOf("") }
    var syncOptions by remember { mutableStateOf(false) }
    var syncServers by remember { mutableStateOf(false) }
    var syncResourcePacks by remember { mutableStateOf(false) }
    var syncCommandHistory by remember { mutableStateOf(false) }
    var syncHotbars by remember { mutableStateOf(false) }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(uiState.hasUnsavedConfigChanges) {
        if (!uiState.hasUnsavedConfigChanges) {
            unsavedTabWarning = null
        }
    }

    val style = ModdyTheme.style
    val panelShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
    val outerHPad = (28f * style.spacingScale).dp
    val outerVPad = (20f * style.spacingScale).dp
    val displayName = uiState.instanceName.ifBlank { instance.instanceName }

    fun attemptSelectCategory(target: InstanceSettingsCategory) {
        if (target == activeCategory) return
        if (uiState.hasUnsavedConfigChanges) {
            unsavedTabWarning = "settings.unsaved_tab_warning"
            LauncherToastBus.show(
                title = "Unsaved Changes",
                message = "Apply or discard your changes before switching tabs.",
                kind = LauncherToastKind.WARNING,
            )
            return
        }
        unsavedTabWarning = null
        activeCategory = target
    }

    SettingsModalShell(
        onDismiss = {
            if (!skipDiscardOnClose) {
                onDiscardChanges()
            }
            onDismiss()
        },
        headerContent = {
            Text(
                text = displayName,
                color = ModdyColors.TextSecondary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = ModdyIcons.ChevronRight,
                contentDescription = null,
                tint = ModdyColors.TextDim,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = tr("detail.tab_config"),
                color = ModdyColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
        },
    ) { requestClose ->
        // Inner Modal Stage (matches Global Settings: Header + Floating Sidebar Card + Floating Content Card)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = outerHPad, vertical = outerVPad),
        ) {
            Text(
                text = displayName,
                color = ModdyColors.TextPrimary,
                fontSize = (24f * style.fontScale).sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${uiState.clientFilter.displayName} ${uiState.version.ifBlank { instance.version }}  \u2022  ${
                    tr(
                        activeCategory.labelKey
                    )
                }",
                color = ModdyColors.TextSecondary,
                fontSize = (12.5f * style.fontScale).sp,
            )
            Spacer(Modifier.height((18f * style.spacingScale).dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy((20f * style.spacingScale).dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                // Left Floating Rounded Category Sidebar Card (matches Global Settings)
                Column(
                    verticalArrangement = Arrangement.spacedBy(if (style.compactMode) 2.dp else 4.dp),
                    modifier = Modifier
                        .width(224.dp)
                        .fillMaxHeight()
                        .clip(panelShape)
                        .background(ModdyColors.InputBg)
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp),
                ) {
                    SettingsSidebarGroupTitle(tr("inst_settings.group_instance"))
                    InstanceSettingsCategory.entries.filterNot { it.isGameGroup }.forEach { cat ->
                        SettingsModalNavItem(
                            label = tr(cat.labelKey),
                            active = activeCategory == cat,
                            betaBadge = cat.betaBadge,
                            onClick = { attemptSelectCategory(cat) },
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    SettingsSidebarGroupTitle(tr("inst_settings.group_game"))
                    InstanceSettingsCategory.entries.filter { it.isGameGroup }.forEach { cat ->
                        SettingsModalNavItem(
                            label = tr(cat.labelKey),
                            active = activeCategory == cat,
                            betaBadge = cat.betaBadge,
                            onClick = { attemptSelectCategory(cat) },
                        )
                    }
                }

                // Right Floating Rounded Content Container Card (matches Global Settings)
                Column(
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
                        ),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy((14f * style.spacingScale).dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding((22f * style.spacingScale).dp),
                    ) {
                        if (!unsavedTabWarning.isNullOrBlank()) {
                            val warnShape = RoundedCornerShape(style.inputCornerRadiusDp.dp)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(warnShape)
                                    .background(ModdyColors.Accent.copy(alpha = 0.14f))
                                    .border(1.dp, ModdyColors.AccentBright.copy(alpha = 0.55f), warnShape)
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                            ) {
                                Icon(
                                    imageVector = ModdyIcons.Warning,
                                    contentDescription = null,
                                    tint = ModdyColors.AccentBright,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = tr(unsavedTabWarning!!),
                                    color = ModdyColors.AccentBright,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        if (!feedbackBanner.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(style.inputCornerRadiusDp.dp))
                                    .background(ModdyColors.Accent.copy(alpha = 0.16f))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = feedbackBanner!!,
                                    color = ModdyColors.AccentBright,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        // Top "Using default app settings" override banner on GAME categories
                        if (activeCategory.isGameGroup) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(style.inputCornerRadiusDp.dp))
                                    .background(ModdyColors.InputBg)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = if (useCustomGameSettings) "Using custom instance settings" else "Using default app settings",
                                    color = ModdyColors.TextPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ModdyButton(
                                        text = "App settings",
                                        variant = ModdyButtonVariant.Secondary,
                                        onClick = {
                                            requestClose()
                                            onOpenGlobalSettings()
                                        },
                                    )
                                    ModdyButton(
                                        text = if (useCustomGameSettings) "Use defaults" else "Customize",
                                        variant = ModdyButtonVariant.Primary,
                                        onClick = { useCustomGameSettings = !useCustomGameSettings },
                                    )
                                }
                            }
                        }

                        when (activeCategory) {
                            InstanceSettingsCategory.GENERAL -> {
                                // Identity Card: Name + Icon + Equal-width Upload / Randomize buttons
                                SettingsModalCard {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Text(
                                                text = "Name",
                                                color = ModdyColors.TextPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            ModdyTextField(
                                                value = uiState.instanceName,
                                                onValueChange = onNameChange,
                                                label = "",
                                                placeholder = "Instance name",
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            InstanceIconImage(
                                                iconKey = uiState.iconKey,
                                                contentDescription = uiState.instanceName,
                                                modifier = Modifier
                                                    .size(76.dp)
                                                    .clip(RoundedCornerShape(12.dp)),
                                            )
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.width(126.dp),
                                            ) {
                                                ModdyButton(
                                                    text = "Upload",
                                                    icon = ModdyIcons.Upload,
                                                    variant = ModdyButtonVariant.Secondary,
                                                    onClick = {
                                                        scope.launch {
                                                            val chosen = FilePickerController.pick(
                                                                mode = FilePickerMode.OPEN_FILE,
                                                                title = "Choose Instance Icon",
                                                                filters = listOf(
                                                                    FilePickerFilter(
                                                                        "Images (*.png, *.jpg)",
                                                                        listOf("png", "jpg", "jpeg", "webp")
                                                                    )
                                                                ),
                                                            ) ?: return@launch
                                                            val importedKey = withContext(Dispatchers.IO) {
                                                                InstanceIconManager.importCustomIconFromFile(chosen)
                                                                    .getOrNull()
                                                            }
                                                            if (importedKey != null) {
                                                                onIconSelect(importedKey)
                                                            }
                                                        }
                                                    },
                                                    modifier = Modifier.fillMaxWidth(),
                                                )
                                                ModdyButton(
                                                    text = "Randomize",
                                                    icon = ModdyIcons.Refresh,
                                                    variant = ModdyButtonVariant.Secondary,
                                                    onClick = {
                                                        val randomIcon = InstanceIcon.entries.random()
                                                        onIconSelect(randomIcon.key)
                                                    },
                                                    modifier = Modifier.fillMaxWidth(),
                                                )
                                            }
                                        }
                                    }
                                }

                                // Duplicate section
                                FlatSettingsSection(
                                    title = "Duplicate",
                                    description = "Create a full copy of this instance including worlds, mods, configs, and settings.",
                                ) {
                                    ModdyButton(
                                        text = "Duplicate",
                                        icon = ModdyIcons.Copy,
                                        variant = ModdyButtonVariant.Secondary,
                                        onClick = {
                                            onDuplicateInstance()
                                            onDismiss()
                                        },
                                    )
                                }

                                // Update channel segmented pills
                                FlatSettingsSection(
                                    title = "Update channel",
                                    description = "Choose which release stability channel to prefer when updating loaders and mods.",
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("Stable", "Beta", "Alpha").forEach { channel ->
                                            val selected = updateChannel == channel
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(if (selected) ModdyColors.Accent else ModdyColors.SurfaceElevated)
                                                    .clickable { updateChannel = channel }
                                                    .pointerHoverIcon(PointerIcon.Hand)
                                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                                            ) {
                                                Text(
                                                    text = channel,
                                                    color = if (selected) Color.White else ModdyColors.TextSecondary,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                            }
                                        }
                                    }
                                }

                                // Delete instance section
                                FlatSettingsSection(
                                    title = "Delete instance",
                                    description = "Permanently deletes this instance and all of its worlds, mods, and configs from disk.",
                                ) {
                                    if (uiState.confirmingDeleteInstance) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            ModdyButton(
                                                text = "Confirm delete",
                                                icon = ModdyIcons.Delete,
                                                variant = ModdyButtonVariant.Danger,
                                                onClick = {
                                                    onConfirmDeleteInstance()
                                                    onDismiss()
                                                },
                                            )
                                            ModdyButton(
                                                text = tr("common.cancel"),
                                                variant = ModdyButtonVariant.Secondary,
                                                onClick = onCancelDeleteInstance,
                                            )
                                        }
                                    } else {
                                        ModdyButton(
                                            text = "Delete instance",
                                            icon = ModdyIcons.Delete,
                                            variant = ModdyButtonVariant.Danger,
                                            enabled = !isRunning,
                                            onClick = onRequestDeleteInstance,
                                        )
                                    }
                                }
                            }

                            InstanceSettingsCategory.INSTALLATION -> {
                                // Installation summary card
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(ModdyColors.PanelBg)
                                        .padding(16.dp),
                                ) {
                                    Text(
                                        "Installation information",
                                        color = ModdyColors.TextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    KeyValueRow("Platform", uiState.clientFilter.displayName)
                                    KeyValueRow("Game version", uiState.version)
                                    KeyValueRow("Loader version", uiState.loaderVersion.ifBlank { "Default / Vanilla" })
                                }

                                val versionOptions = remember(uiState.versions, uiState.version) {
                                    buildList {
                                        if (uiState.version.isNotBlank() && uiState.version !in uiState.versions) {
                                            add(uiState.version)
                                        }
                                        addAll(uiState.versions)
                                    }
                                }
                                val versionChanged = uiState.version.isNotBlank() && uiState.version != instance.version
                                val loaderChanged = uiState.clientFilter != ClientType.fromName(instance.clientFilter)

                                FlatSettingsSection(
                                    title = tr("inst_settings.mc_version_title"),
                                    description = tr("inst_settings.mc_version_desc"),
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (uiState.availableVersionTypes.size > 1) {
                                            ModdyDropdown(
                                                label = tr("inst_settings.mc_channel_label"),
                                                options = uiState.availableVersionTypes.map { it.displayName },
                                                selectedOption = uiState.versionFilter.displayName,
                                                onSelect = { chosen ->
                                                    uiState.availableVersionTypes
                                                        .find { it.displayName == chosen }
                                                        ?.let { onVersionFilterChange(it.id) }
                                                },
                                                enabled = !isRunning && !isDownloading && !uiState.loading,
                                                modifier = Modifier.weight(0.75f),
                                            )
                                        }
                                        ModdyDropdown(
                                            label = tr("editor.mc_version"),
                                            options = versionOptions,
                                            selectedOption = uiState.version.ifBlank { versionOptions.firstOrNull().orEmpty() },
                                            onSelect = onVersionChange,
                                            enabled = !isRunning && !isDownloading && !uiState.loading && versionOptions.isNotEmpty(),
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    if (versionChanged) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = tr("inst_settings.mc_version_change_hint"),
                                            color = ModdyColors.AccentBright,
                                            fontSize = 11.5.sp,
                                            lineHeight = 16.sp,
                                        )
                                    }
                                }

                                FlatSettingsSection(
                                    title = "Mod Loader & Version",
                                    description = "Switch loader or update to the latest compatible build for Minecraft ${uiState.version}.",
                                ) {
                                    val visibleLoaderVersions = remember(uiState.visibleLoaderEntries, uiState.loaderVersions) {
                                        uiState.visibleLoaderEntries.map { it.version }.ifEmpty { uiState.loaderVersions }
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ModdyDropdown(
                                            label = "Loader",
                                            options = listOf("Vanilla", "Fabric", "Forge", "NeoForge", "Quilt"),
                                            selectedOption = uiState.clientFilter.displayName,
                                            onSelect = onClientFilterChange,
                                            enabled = !isRunning && !isDownloading,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (uiState.needsLoaderVersion) {
                                            ModdyDropdown(
                                                label = "Loader Version",
                                                options = visibleLoaderVersions,
                                                selectedOption = uiState.loaderVersion.ifBlank {
                                                    visibleLoaderVersions.firstOrNull().orEmpty()
                                                },
                                                onSelect = onLoaderVersionChange,
                                                enabled = !isRunning && !isDownloading && !uiState.loadingLoaderVersions && visibleLoaderVersions.isNotEmpty(),
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }
                                    if (uiState.needsLoaderVersion && uiState.hasUnstableLoaderBuilds) {
                                        Spacer(Modifier.height(6.dp))
                                        OrangeSwitchRow(
                                            title = tr("loader.show_beta_toggle"),
                                            description = "Include beta and alpha loader builds for Minecraft ${uiState.version}.",
                                            checked = uiState.showUnstableLoaders,
                                            onCheckedChange = onToggleUnstableLoaders,
                                        )
                                    }
                                    if (uiState.needsLoaderVersion && !uiState.loadingLoaderVersions && visibleLoaderVersions.isEmpty()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = tr("inst_settings.loader_incompatible_hint", uiState.clientFilter.displayName, uiState.version),
                                            color = ModdyColors.DangerBright,
                                            fontSize = 11.5.sp,
                                            lineHeight = 16.sp,
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (uiState.clientFilter != ClientType.Vanilla) {
                                            ModdyButton(
                                                text = "Update loader",
                                                icon = ModdyIcons.Refresh,
                                                variant = ModdyButtonVariant.Primary,
                                                enabled = !isRunning && !isDownloading && !uiState.updatingLoader && !versionChanged && !loaderChanged,
                                                onClick = onUpdateLoader,
                                            )
                                        }
                                        ModdyButton(
                                            text = if (uiState.repairing) tr("repair.in_progress") else "Repair instance",
                                            icon = ModdyIcons.Refresh,
                                            variant = ModdyButtonVariant.Secondary,
                                            enabled = !isRunning && !isDownloading && !uiState.repairing && !uiState.syncingResources,
                                            onClick = {
                                                onRepairInstance()
                                                requestClose()
                                            },
                                        )
                                    }
                                }
                            }

                            InstanceSettingsCategory.TROUBLESHOOTING -> {
                                FlatSettingsSection(
                                    title = "Content list",
                                    description = "Copy a formatted list of all installed mods and resources for bug reports or sharing.",
                                ) {
                                    ModdyButton(
                                        text = "Copy content list",
                                        icon = ModdyIcons.Copy,
                                        variant = ModdyButtonVariant.Secondary,
                                        onClick = {
                                            val listText = buildString {
                                                appendLine("${instance.instanceName} (MC ${instance.version} \u2022 ${uiState.clientFilter.displayName} ${uiState.loaderVersion})")
                                                uiState.installedResources.forEach { mod ->
                                                    appendLine("- ${mod.displayName} (${mod.fileName})${if (!mod.enabled) " [disabled]" else ""}")
                                                }
                                            }
                                            runCatching {
                                                Toolkit.getDefaultToolkit().systemClipboard.setContents(
                                                    StringSelection(
                                                        listText
                                                    ), null
                                                )
                                                feedbackBanner =
                                                    "Copied ${uiState.installedResources.size} items to clipboard."
                                            }
                                        },
                                    )
                                }

                                FlatSettingsSection(
                                    title = "Debug information",
                                    description = "Export instance logs, crash reports, and environment summary into a single .zip archive.",
                                ) {
                                    ModdyButton(
                                        text = "Export debug information",
                                        icon = ModdyIcons.Download,
                                        variant = ModdyButtonVariant.Secondary,
                                        onClick = {
                                            scope.launch {
                                                val target = FilePickerController.pick(
                                                    mode = FilePickerMode.SAVE_FILE,
                                                    title = "Export Debug Info",
                                                    defaultFileName = "${
                                                        instance.instanceName.replace(
                                                            Regex("[^A-Za-z0-9_-]"),
                                                            "_"
                                                        )
                                                    }_debug.zip",
                                                    filters = listOf(
                                                        FilePickerFilter(
                                                            "ZIP Archive (*.zip)",
                                                            listOf("zip")
                                                        )
                                                    ),
                                                ) ?: return@launch
                                                val ok = withContext(Dispatchers.IO) {
                                                    runCatching {
                                                        val profileRoot =
                                                            com.moddy.moddylauncher.core.config.InstancePaths.resolveProfileDir(
                                                                instance
                                                            )
                                                        ZipOutputStream(FileOutputStream(target).buffered()).use { zos ->
                                                            listOf("logs", "crash-reports").forEach { sub ->
                                                                val dir = File(profileRoot, sub)
                                                                if (dir.isDirectory) {
                                                                    dir.listFiles()?.filter { it.isFile }
                                                                        ?.forEach { f ->
                                                                            zos.putNextEntry(ZipEntry("$sub/${f.name}"))
                                                                            f.inputStream().buffered()
                                                                                .use { it.copyTo(zos) }
                                                                            zos.closeEntry()
                                                                        }
                                                                }
                                                            }
                                                        }
                                                        true
                                                    }.getOrDefault(false)
                                                }
                                                feedbackBanner =
                                                    if (ok) "Exported debug archive to ${target.name}." else "Failed to export debug archive."
                                            }
                                        },
                                    )
                                }
                            }

                            InstanceSettingsCategory.SANDBOX -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(ModdyColors.Accent.copy(alpha = 0.12f))
                                        .padding(14.dp),
                                ) {
                                    Text(
                                        text = "Sandboxing restricts Minecraft and mods from accessing sensitive files outside this instance profile.",
                                        color = ModdyColors.TextPrimary,
                                        fontSize = 12.sp,
                                        lineHeight = 18.sp,
                                    )
                                }

                                OrangeSwitchRow(
                                    title = "Sandbox instance",
                                    description = "Run this instance inside an OS-level isolated sandbox.",
                                    checked = uiState.sandboxEnabled,
                                    onCheckedChange = onToggleInstanceSandbox,
                                )
                                OrangeSwitchRow(
                                    "Network access",
                                    "Allow multiplayer and mod update checks.",
                                    sandboxNetwork
                                ) { sandboxNetwork = it }
                                OrangeSwitchRow(
                                    "Read-only access to Downloads folder",
                                    "Allow reading files from Downloads without modifying them.",
                                    sandboxDownloadsRo
                                ) { sandboxDownloadsRo = it }
                                OrangeSwitchRow(
                                    "Read-only access to Documents folder",
                                    "Allow reading files from Documents without modifying them.",
                                    sandboxDocumentsRo
                                ) { sandboxDocumentsRo = it }
                                OrangeSwitchRow(
                                    "Access other folders",
                                    "Grant access to additional user directories.",
                                    sandboxOtherFolders
                                ) { sandboxOtherFolders = it }
                            }

                            InstanceSettingsCategory.JAVA_MEMORY -> {
                                FlatSettingsSection(
                                    title = "Memory allocation",
                                    description = "Adjust the maximum RAM allocated to this Minecraft instance.",
                                ) {
                                    RamAllocationSlider(
                                        selectedRamGb = uiState.ramGb,
                                        onSelectRamGb = onSelectRamGb,
                                    )
                                }

                                FlatSettingsSection(
                                    title = "Java installation",
                                    description = "Select a managed Adoptium runtime or detect a local JDK/JRE.",
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        ModdyDropdown(
                                            label = "",
                                            options = uiState.jreList.ifEmpty {
                                                listOf(
                                                    "Default",
                                                    "8",
                                                    "17",
                                                    "21",
                                                    "25"
                                                )
                                            },
                                            selectedOption = uiState.javaExecutable.ifBlank { "Default" },
                                            onSelect = onJavaChange,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = "Valid",
                                            color = ModdyColors.Accent,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        ModdyButton(
                                            text = "Detect",
                                            icon = ModdyIcons.Search,
                                            variant = ModdyButtonVariant.Secondary,
                                            onClick = {
                                                scope.launch {
                                                    val found = withContext(Dispatchers.IO) {
                                                        JavaRuntimeDetector.detectAll(forceRefresh = true)
                                                    }
                                                    feedbackBanner = if (found.isNotEmpty()) {
                                                        "Detected ${found.size} Java runtime(s). Latest: Java ${found.first().majorVersion} (${found.first().vendor})."
                                                    } else {
                                                        "No additional system Java runtimes detected; Default managed Adoptium JRE will be used."
                                                    }
                                                }
                                            },
                                        )
                                    }
                                }

                                FlatSettingsSection(
                                    title = "Java arguments",
                                    description = "Additional JVM flags passed when launching Minecraft."
                                ) {
                                    ModdyTextField(
                                        value = uiState.jvmArgs,
                                        onValueChange = onJvmArgsChange,
                                        label = "",
                                        placeholder = "-Xms2G -Xmx4G",
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }

                                FlatSettingsSection(
                                    title = "Environment variables",
                                    description = "Optional KEY=VALUE pairs for the game process."
                                ) {
                                    ModdyTextField(
                                        value = envVarsInput,
                                        onValueChange = { envVarsInput = it },
                                        label = "",
                                        placeholder = "MANGOHUD=1",
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }

                            InstanceSettingsCategory.WINDOW -> {
                                OrangeSwitchRow(
                                    title = "Fullscreen",
                                    description = "Launch Minecraft directly into fullscreen mode.",
                                    checked = uiState.fullWindow,
                                    onCheckedChange = onToggleFullWindow,
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    ModdyTextField(
                                        value = uiState.width,
                                        onValueChange = onWidthChange,
                                        label = "Width",
                                        placeholder = "854",
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f),
                                    )
                                    ModdyTextField(
                                        value = uiState.height,
                                        onValueChange = onHeightChange,
                                        label = "Height",
                                        placeholder = "480",
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }

                            InstanceSettingsCategory.LAUNCH_HOOKS -> {
                                FlatSettingsSection(
                                    title = "Pre-launch",
                                    description = "Command executed before Minecraft starts."
                                ) {
                                    ModdyTextField(
                                        value = preLaunchHook,
                                        onValueChange = { preLaunchHook = it },
                                        label = "",
                                        placeholder = "Enter pre-launch command...",
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                FlatSettingsSection(
                                    title = "Wrapper",
                                    description = "Command wrapping the Java executable (e.g. gamemoderun)."
                                ) {
                                    ModdyTextField(
                                        value = wrapperHook,
                                        onValueChange = { wrapperHook = it },
                                        label = "",
                                        placeholder = "Enter wrapper command...",
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                FlatSettingsSection(
                                    title = "Post-exit",
                                    description = "Command executed after Minecraft exits."
                                ) {
                                    ModdyTextField(
                                        value = postExitHook,
                                        onValueChange = { postExitHook = it },
                                        label = "",
                                        placeholder = "Enter post-exit command...",
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(ModdyColors.PanelBg)
                                        .padding(14.dp),
                                ) {
                                    Text(
                                        "Available variables",
                                        color = ModdyColors.TextPrimary,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    listOf(
                                        $$"$INST_NAME \u2014 Instance display name",
                                        $$"$INST_ID \u2014 Instance numeric identifier",
                                        $$"$INST_DIR \u2014 Instance profile directory",
                                        $$"$INST_MC_DIR \u2014 Minecraft game directory",
                                        $$"$INST_JAVA \u2014 Resolved Java executable path",
                                        $$"$INST_JAVA_ARGS \u2014 Resolved JVM arguments",
                                    ).forEach { line ->
                                        Text(
                                            "\u2022 $line",
                                            color = ModdyColors.TextSecondary,
                                            fontSize = 11.5.sp,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                }
                            }

                            InstanceSettingsCategory.SYNCHRONIZATION -> {
                                OrangeSwitchRow(
                                    "Sync game settings (options.txt)",
                                    "Share keybinds and video settings across synced instances.",
                                    syncOptions
                                ) { syncOptions = it }
                                OrangeSwitchRow(
                                    "Sync multiplayer servers",
                                    "Keep your servers.dat list synchronized.",
                                    syncServers
                                ) { syncServers = it }
                                OrangeSwitchRow(
                                    "Sync resource packs",
                                    "Share resource packs across synced instances.",
                                    syncResourcePacks
                                ) { syncResourcePacks = it }
                                OrangeSwitchRow(
                                    "Sync command history",
                                    "Share chat & command history.",
                                    syncCommandHistory
                                ) { syncCommandHistory = it }
                                OrangeSwitchRow(
                                    "Sync saved creative hotbars",
                                    "Share hotbar.nbt creative toolbars.",
                                    syncHotbars
                                ) { syncHotbars = it }
                            }
                        }
                    }

                    // Bottom Action Bar aligned cleanly inside the right floating content card
                    HorizontalDivider(color = ModdyColors.Border, thickness = 1.dp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 14.dp),
                    ) {
                        when {
                            uiState.syncingResources -> Text(
                                text = tr("inst_settings.syncing_resources"),
                                color = ModdyColors.Info,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            uiState.hasUnsavedConfigChanges -> Text(
                                text = tr("settings.unsaved_changes_label"),
                                color = ModdyColors.AccentBright,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            else -> Spacer(Modifier.width(1.dp))
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val canSave = !uiState.loading &&
                                !uiState.loadingLoaderVersions &&
                                !uiState.saving &&
                                !uiState.syncingResources &&
                                !isRunning &&
                                uiState.hasUnsavedConfigChanges &&
                                uiState.version.isNotBlank() &&
                                (!uiState.needsLoaderVersion || uiState.loaderVersion.isNotBlank())

                            if (uiState.hasVersionOrLoaderChange) {
                                ModdyButton(
                                    text = tr("inst_settings.save_update_sync"),
                                    icon = ModdyIcons.Refresh,
                                    variant = ModdyButtonVariant.Primary,
                                    enabled = canSave,
                                    onClick = {
                                        skipDiscardOnClose = true
                                        unsavedTabWarning = null
                                        onSaveChanges()
                                        requestClose()
                                    },
                                )
                            } else {
                                if (uiState.hasUnsavedConfigChanges) {
                                    ModdyButton(
                                        text = tr("settings.discard"),
                                        variant = ModdyButtonVariant.Ghost,
                                        onClick = {
                                            unsavedTabWarning = null
                                            onDiscardChanges()
                                        },
                                    )
                                }
                                ModdyButton(
                                    text = tr("common.close"),
                                    variant = ModdyButtonVariant.Secondary,
                                    onClick = {
                                        onDiscardChanges()
                                        requestClose()
                                    },
                                )
                                ModdyButton(
                                    text = tr("settings.apply"),
                                    icon = ModdyIcons.Check,
                                    variant = ModdyButtonVariant.Primary,
                                    enabled = canSave,
                                    onClick = {
                                        unsavedTabWarning = null
                                        onSaveChanges()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSidebarGroupTitle(title: String) {
    Text(
        text = title,
        color = ModdyColors.TextDim,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
private fun FlatSettingsSection(
    title: String,
    description: String,
    content: @Composable () -> Unit,
) {
    val style = ModdyTheme.style
    SettingsModalCard {
        Text(
            text = title,
            color = ModdyColors.TextPrimary,
            fontSize = (13.5f * style.fontScale).sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = description,
            color = ModdyColors.TextSecondary,
            fontSize = (12f * style.fontScale).sp,
            lineHeight = 17.sp,
        )
        Spacer(Modifier.height(2.dp))
        content()
    }
}

@Composable
private fun KeyValueRow(key: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(text = key, color = ModdyColors.TextSecondary, fontSize = 12.5.sp)
        Text(text = value, color = ModdyColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun OrangeSwitchRow(
    title: String,
    description: String,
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
            .clickable { onCheckedChange(!checked) }
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 14.dp, vertical = if (style.compactMode) 8.dp else 11.dp),
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
            Text(
                text = title,
                color = ModdyColors.TextPrimary,
                fontSize = (13f * style.fontScale).sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = description,
                color = ModdyColors.TextSecondary,
                fontSize = (11.5f * style.fontScale).sp,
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
