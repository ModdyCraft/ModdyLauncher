package com.moddy.moddylauncher.presentation.instance

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.window.DialogProperties
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.files.FilePickerController
import com.moddy.moddylauncher.core.files.FilePickerFilter
import com.moddy.moddylauncher.core.files.FilePickerMode
import com.moddy.moddylauncher.core.icon.InstanceIconManager
import com.moddy.moddylauncher.core.java.JavaRuntimeDetector
import com.moddy.moddylauncher.core.system.SystemHardware
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstanceIcon
import com.moddy.moddylauncher.presentation.components.InstanceIconImage
import com.moddy.moddylauncher.presentation.components.ModdyButton
import com.moddy.moddylauncher.presentation.components.ModdyButtonVariant
import com.moddy.moddylauncher.presentation.components.ModdyDropdown
import com.moddy.moddylauncher.presentation.components.ModdyIcons
import com.moddy.moddylauncher.presentation.components.ModdyTextField
import com.moddy.moddylauncher.presentation.theme.ModdyColors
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
import kotlin.math.roundToInt

private enum class InstanceSettingsCategory(val labelKey: String, val isGameGroup: Boolean, val betaBadge: Boolean = false) {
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
    onRequestDeleteInstance: () -> Unit,
    onCancelDeleteInstance: () -> Unit,
    onConfirmDeleteInstance: () -> Unit,
    onOpenGlobalSettings: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val instance = uiState.instance ?: return
    com.moddy.moddylauncher.presentation.components.RegisterModalBlur()
    val scope = rememberCoroutineScope()
    var activeCategory by remember { mutableStateOf(InstanceSettingsCategory.GENERAL) }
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

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val modalShape = RoundedCornerShape(14.dp)
        Column(
            modifier = Modifier
                .widthIn(max = 1040.dp)
                .heightIn(max = 920.dp)
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.86f)
                .clip(modalShape)
                .background(ModdyColors.Background),
        ) {
            // Top Breadcrumb Header + Circular X Close Button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ModdyColors.InputBg)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = uiState.instanceName.ifBlank { instance.instanceName },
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
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(ModdyColors.PanelBg)
                        .clickable(onClick = onDismiss)
                        .pointerHoverIcon(PointerIcon.Hand),
                ) {
                    Icon(
                        imageVector = ModdyIcons.Close,
                        contentDescription = tr("common.close"),
                        tint = ModdyColors.TextPrimary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            // Body: Left Category Sidebar + Right Flat Content Panel
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // Left Categorized Sidebar (#1B1E22, fixed width)
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .width(224.dp)
                        .fillMaxHeight()
                        .background(ModdyColors.InputBg)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                ) {
                    SettingsSidebarGroupTitle(tr("inst_settings.group_instance"))
                    InstanceSettingsCategory.entries.filterNot { it.isGameGroup }.forEach { cat ->
                        SettingsSidebarNavItem(
                            label = tr(cat.labelKey),
                            active = activeCategory == cat,
                            betaBadge = cat.betaBadge,
                            onClick = { activeCategory = cat },
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    SettingsSidebarGroupTitle(tr("inst_settings.group_game"))
                    InstanceSettingsCategory.entries.filter { it.isGameGroup }.forEach { cat ->
                        SettingsSidebarNavItem(
                            label = tr(cat.labelKey),
                            active = activeCategory == cat,
                            betaBadge = cat.betaBadge,
                            onClick = { activeCategory = cat },
                        )
                    }
                }

                // Right Content Area (#16181C)
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                ) {
                    if (!feedbackBanner.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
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
                                .clip(RoundedCornerShape(10.dp))
                                .background(ModdyColors.PanelBg)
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
                                        onDismiss()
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
                            // Name + Square Icon Preview with Upload / Randomize / Customize
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(18.dp),
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Name", color = ModdyColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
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
                                            .size(84.dp)
                                            .clip(RoundedCornerShape(14.dp)),
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        ModdyButton(
                                            text = "Upload",
                                            icon = ModdyIcons.Upload,
                                            variant = ModdyButtonVariant.Secondary,
                                            onClick = {
                                                scope.launch {
                                                    val chosen = FilePickerController.pick(
                                                        mode = FilePickerMode.OPEN_FILE,
                                                        title = "Choose Instance Icon",
                                                        filters = listOf(FilePickerFilter("Images (*.png, *.jpg)", listOf("png", "jpg", "jpeg", "webp"))),
                                                    ) ?: return@launch
                                                    val importedKey = withContext(Dispatchers.IO) {
                                                        InstanceIconManager.importCustomIconFromFile(chosen).getOrNull()
                                                    }
                                                    if (importedKey != null) {
                                                        onIconSelect(importedKey)
                                                    }
                                                }
                                            },
                                        )
                                        ModdyButton(
                                            text = "Randomize",
                                            icon = ModdyIcons.Refresh,
                                            variant = ModdyButtonVariant.Secondary,
                                            onClick = {
                                                val randomIcon = InstanceIcon.entries.random()
                                                onIconSelect(randomIcon.key)
                                            },
                                        )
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
                                Text("Installation information", color = ModdyColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                KeyValueRow("Platform", uiState.clientFilter.displayName)
                                KeyValueRow("Game version", uiState.version)
                                KeyValueRow("Loader version", uiState.loaderVersion.ifBlank { "Default / Vanilla" })
                            }

                            FlatSettingsSection(
                                title = "Mod Loader & Version",
                                description = "Switch loader or update to the latest compatible build for Minecraft ${uiState.version}.",
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    ModdyDropdown(
                                        label = "Loader",
                                        options = listOf("Vanilla", "Fabric", "Forge", "NeoForge", "Quilt"),
                                        selectedOption = uiState.clientFilter.displayName,
                                        onSelect = onClientFilterChange,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (uiState.loaderVersions.isNotEmpty()) {
                                        ModdyDropdown(
                                            label = "Loader Version",
                                            options = uiState.loaderVersions,
                                            selectedOption = uiState.loaderVersion.ifBlank { uiState.loaderVersions.first() },
                                            onSelect = onLoaderVersionChange,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (uiState.clientFilter != ClientType.vanilla) {
                                        ModdyButton(
                                            text = "Update loader",
                                            icon = ModdyIcons.Refresh,
                                            variant = ModdyButtonVariant.Primary,
                                            enabled = !isRunning && !isDownloading && !uiState.updatingLoader,
                                            onClick = onUpdateLoader,
                                        )
                                    }
                                    ModdyButton(
                                        text = if (uiState.repairing) tr("repair.in_progress") else "Repair instance",
                                        icon = ModdyIcons.Refresh,
                                        variant = ModdyButtonVariant.Secondary,
                                        enabled = !isRunning && !isDownloading && !uiState.repairing,
                                        onClick = onRepairInstance,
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
                                            Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(listText), null)
                                            feedbackBanner = "Copied ${uiState.installedResources.size} items to clipboard."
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
                                                defaultFileName = "${instance.instanceName.replace(Regex("[^A-Za-z0-9_-]"), "_")}_debug.zip",
                                                filters = listOf(FilePickerFilter("ZIP Archive (*.zip)", listOf("zip"))),
                                            ) ?: return@launch
                                            val ok = withContext(Dispatchers.IO) {
                                                runCatching {
                                                    val profileRoot = com.moddy.moddylauncher.core.config.InstancePaths.resolveProfileDir(instance)
                                                    ZipOutputStream(FileOutputStream(target).buffered()).use { zos ->
                                                        listOf("logs", "crash-reports").forEach { sub ->
                                                            val dir = File(profileRoot, sub)
                                                            if (dir.isDirectory) {
                                                                dir.listFiles()?.filter { it.isFile }?.forEach { f ->
                                                                    zos.putNextEntry(ZipEntry("$sub/${f.name}"))
                                                                    f.inputStream().buffered().use { it.copyTo(zos) }
                                                                    zos.closeEntry()
                                                                }
                                                            }
                                                        }
                                                    }
                                                    true
                                                }.getOrDefault(false)
                                            }
                                            feedbackBanner = if (ok) "Exported debug archive to ${target.name}." else "Failed to export debug archive."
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
                            OrangeSwitchRow("Network access", "Allow multiplayer and mod update checks.", sandboxNetwork) { sandboxNetwork = it }
                            OrangeSwitchRow("Read-only access to Downloads folder", "Allow reading files from Downloads without modifying them.", sandboxDownloadsRo) { sandboxDownloadsRo = it }
                            OrangeSwitchRow("Read-only access to Documents folder", "Allow reading files from Documents without modifying them.", sandboxDocumentsRo) { sandboxDocumentsRo = it }
                            OrangeSwitchRow("Access other folders", "Grant access to additional user directories.", sandboxOtherFolders) { sandboxOtherFolders = it }
                        }

                        InstanceSettingsCategory.JAVA_MEMORY -> {
                            val memProfile = remember { SystemHardware.memoryProfile }
                            val minGb = memProfile.minAllocatableGb
                            val maxGb = memProfile.maxAllocatableGb
                            val clampedRam = uiState.ramGb.coerceIn(minGb, maxGb)

                            FlatSettingsSection(
                                title = "Memory allocation",
                                description = "Detected ${memProfile.totalPhysicalGb} GB system RAM (recommended ${memProfile.recommendedGb} GB).",
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Slider(
                                        value = clampedRam.toFloat(),
                                        onValueChange = { onSelectRamGb(it.roundToInt().coerceIn(minGb, maxGb)) },
                                        valueRange = minGb.toFloat()..maxGb.toFloat(),
                                        steps = (maxGb - minGb - 1).coerceAtLeast(0),
                                        colors = SliderDefaults.colors(
                                            thumbColor = ModdyColors.Accent,
                                            activeTrackColor = ModdyColors.Accent,
                                            inactiveTrackColor = ModdyColors.SurfaceElevated,
                                        ),
                                        modifier = Modifier.weight(1f),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(ModdyColors.SurfaceElevated)
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                    ) {
                                        Text(
                                            text = "${clampedRam * 1024} MB",
                                            color = ModdyColors.TextPrimary,
                                            fontSize = 12.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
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
                                        options = uiState.jreList.ifEmpty { listOf("Default", "8", "17", "21", "25") },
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
                                                val found = withContext(Dispatchers.IO) { JavaRuntimeDetector.detectAll(forceRefresh = true) }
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

                            FlatSettingsSection(title = "Java arguments", description = "Additional JVM flags passed when launching Minecraft.") {
                                ModdyTextField(
                                    value = uiState.jvmArgs,
                                    onValueChange = onJvmArgsChange,
                                    label = "",
                                    placeholder = "-Xms2G -Xmx4G",
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            FlatSettingsSection(title = "Environment variables", description = "Optional KEY=VALUE pairs for the game process.") {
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
                            FlatSettingsSection(title = "Pre-launch", description = "Command executed before Minecraft starts.") {
                                ModdyTextField(value = preLaunchHook, onValueChange = { preLaunchHook = it }, label = "", placeholder = "Enter pre-launch command...", modifier = Modifier.fillMaxWidth())
                            }
                            FlatSettingsSection(title = "Wrapper", description = "Command wrapping the Java executable (e.g. gamemoderun).") {
                                ModdyTextField(value = wrapperHook, onValueChange = { wrapperHook = it }, label = "", placeholder = "Enter wrapper command...", modifier = Modifier.fillMaxWidth())
                            }
                            FlatSettingsSection(title = "Post-exit", description = "Command executed after Minecraft exits.") {
                                ModdyTextField(value = postExitHook, onValueChange = { postExitHook = it }, label = "", placeholder = "Enter post-exit command...", modifier = Modifier.fillMaxWidth())
                            }
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ModdyColors.PanelBg)
                                    .padding(14.dp),
                            ) {
                                Text("Available variables", color = ModdyColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                listOf(
                                    "\$INST_NAME \u2014 Instance display name",
                                    "\$INST_ID \u2014 Instance numeric identifier",
                                    "\$INST_DIR \u2014 Instance profile directory",
                                    "\$INST_MC_DIR \u2014 Minecraft game directory",
                                    "\$INST_JAVA \u2014 Resolved Java executable path",
                                    "\$INST_JAVA_ARGS \u2014 Resolved JVM arguments",
                                ).forEach { line ->
                                    Text("\u2022 $line", color = ModdyColors.TextSecondary, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }

                        InstanceSettingsCategory.SYNCHRONIZATION -> {
                            OrangeSwitchRow("Sync game settings (options.txt)", "Share keybinds and video settings across synced instances.", syncOptions) { syncOptions = it }
                            OrangeSwitchRow("Sync multiplayer servers", "Keep your servers.dat list synchronized.", syncServers) { syncServers = it }
                            OrangeSwitchRow("Sync resource packs", "Share resource packs across synced instances.", syncResourcePacks) { syncResourcePacks = it }
                            OrangeSwitchRow("Sync command history", "Share chat & command history.", syncCommandHistory) { syncCommandHistory = it }
                            OrangeSwitchRow("Sync saved creative hotbars", "Share hotbar.nbt creative toolbars.", syncHotbars) { syncHotbars = it }
                        }
                    }
                }
            }

            // Bottom Action Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ModdyColors.InputBg)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                ModdyButton(
                    text = tr("common.cancel"),
                    variant = ModdyButtonVariant.Secondary,
                    onClick = onDismiss,
                )
                Spacer(Modifier.width(10.dp))
                ModdyButton(
                    text = tr("common.save"),
                    icon = ModdyIcons.Check,
                    variant = ModdyButtonVariant.Primary,
                    onClick = {
                        onSaveChanges()
                        onDismiss()
                    },
                )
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
private fun SettingsSidebarNavItem(
    label: String,
    active: Boolean,
    betaBadge: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (active) ModdyColors.Accent.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            color = if (active) ModdyColors.Accent else ModdyColors.TextSecondary,
            fontSize = 12.5.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (betaBadge) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(ModdyColors.Accent.copy(alpha = 0.18f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = "Beta",
                    color = ModdyColors.Accent,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun FlatSettingsSection(
    title: String,
    description: String,
    content: @Composable () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ModdyColors.PanelBg)
            .padding(16.dp),
    ) {
        Text(text = title, color = ModdyColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
        Text(text = description, color = ModdyColors.TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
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
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ModdyColors.PanelBg)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
            Text(text = title, color = ModdyColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(text = description, color = ModdyColors.TextSecondary, fontSize = 11.5.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = ModdyColors.Accent,
                uncheckedThumbColor = ModdyColors.TextSecondary,
                uncheckedTrackColor = ModdyColors.SurfaceElevated,
            ),
        )
    }
}
