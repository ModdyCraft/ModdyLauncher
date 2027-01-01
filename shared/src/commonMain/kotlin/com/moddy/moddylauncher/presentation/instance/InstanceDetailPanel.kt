package com.moddy.moddylauncher.presentation.instance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.core.util.ByteFormatter
import com.moddy.moddylauncher.domain.model.CatalogFilterPreset
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstalledModFile
import com.moddy.moddylauncher.domain.model.InstanceWorldInfo
import com.moddy.moddylauncher.presentation.components.InstanceIconImage
import com.moddy.moddylauncher.presentation.components.InstanceIconPicker
import com.moddy.moddylauncher.presentation.components.ModdyBadge
import com.moddy.moddylauncher.presentation.components.ModdyButton
import com.moddy.moddylauncher.presentation.components.ModdyButtonVariant
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.window.Dialog
import com.moddy.moddylauncher.domain.model.PendingResourceUpdate
import com.moddy.moddylauncher.domain.model.ResourceType
import com.moddy.moddylauncher.presentation.components.ModdyDropdown
import com.moddy.moddylauncher.presentation.components.ModdyIcons
import com.moddy.moddylauncher.presentation.components.ModdySegmentedChoice
import com.moddy.moddylauncher.presentation.components.ModdyTextField
import com.moddy.moddylauncher.presentation.components.LocalFileBitmap
import com.moddy.moddylauncher.presentation.components.loaderAccentColor
import com.moddy.moddylauncher.presentation.console.EmbeddedInstanceConsole
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
import com.moddy.moddylauncher.presentation.theme.tr
import org.koin.compose.viewmodel.koinViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun InstanceDetailPanel(
    instanceId: Int,
    isReady: Boolean,
    isDownloading: Boolean,
    isRunning: Boolean = false,
    sandboxDefaultEnabled: Boolean = false,
    initialTab: InstanceDetailTab = InstanceDetailTab.RESOURCES,
    isConsoleFullWindow: Boolean = false,
    onConsoleActiveChanged: (Boolean) -> Unit = {},
    onToggleConsoleFullWindow: () -> Unit = {},
    onPlay: (Int) -> Unit,
    onPlaySandboxed: (Int) -> Unit = {},
    onBack: () -> Unit,
    onInstanceUpdated: () -> Unit,
    onInstanceDuplicated: (Int) -> Unit,
    onInstanceDeleted: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: InstanceDetailViewModel = koinViewModel(),
) {
    LaunchedEffect(instanceId, initialTab) {
        viewModel.load(instanceId, initialTab = initialTab)
    }

    val uiState by viewModel.uiState.collectAsState()
    val effectiveRunning = isRunning || uiState.consoleSession?.isRunning == true

    LaunchedEffect(uiState.activeTab, effectiveRunning) {
        onConsoleActiveChanged(uiState.activeTab == InstanceDetailTab.CONSOLE && effectiveRunning)
    }

    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            onConsoleActiveChanged(false)
            viewModel.clearTransientState()
        }
    }

    InstanceDetailPanelContent(
        uiState = uiState,
        isReady = isReady,
        isDownloading = isDownloading,
        isRunning = effectiveRunning,
        sandboxDefaultEnabled = sandboxDefaultEnabled,
        isConsoleFullWindow = isConsoleFullWindow,
        onToggleConsoleFullWindow = onToggleConsoleFullWindow,
        onExitConsole = {
            if (isConsoleFullWindow) onToggleConsoleFullWindow()
            viewModel.selectTab(InstanceDetailTab.CONFIG)
        },
        onPlay = { uiState.instance?.let { onPlay(it.id) } },
        onPlaySandboxed = { uiState.instance?.let { onPlaySandboxed(it.id) } },
        onBack = onBack,
        onSelectTab = viewModel::selectTab,
        onSelectResourceCategory = viewModel::selectResourceCategory,
        onNameChange = viewModel::setInstanceName,
        onIconSelect = viewModel::setIconKey,
        onClientFilterChange = viewModel::setClientFilter,
        onLoaderVersionChange = viewModel::setLoaderVersion,
        onToggleUnstableLoaders = viewModel::toggleShowUnstableLoaders,
        onToggleBaseVersionUnlock = viewModel::toggleBaseVersionUnlock,
        onVersionFilterChange = viewModel::setVersionFilter,
        onVersionChange = viewModel::setVersion,
        onSelectRamGb = viewModel::setRamGb,
        onJavaChange = viewModel::setJavaExecutable,
        onJvmArgsChange = viewModel::setJvmArgs,
        onWidthChange = viewModel::setWidth,
        onHeightChange = viewModel::setHeight,
        onToggleFullWindow = viewModel::toggleFullWindow,
        onToggleInstanceSandbox = viewModel::toggleInstanceSandbox,
        onOpenInstanceFolder = viewModel::openInstanceFolder,
        onDuplicateInstance = { viewModel.duplicateCurrentInstance(onInstanceDuplicated) },
        onExportMrpack = { viewModel.requestExportInstance(InstanceExportFormat.MODDY_ARCHIVE) },
        onSelectExportFormat = viewModel::selectExportFormat,
        onDismissExportWarning = viewModel::dismissExportWarning,
        onConfirmExportInstance = viewModel::confirmExportInstance,
        onRepairInstance = { viewModel.repairCurrentInstance(onInstanceUpdated) },
        onUpdateLoader = { viewModel.updateLoaderToLatest(onInstanceUpdated) },
        onApplyPendingResourceUpdate = viewModel::applyPendingResourceUpdate,
        onApplyAllPendingResourceUpdates = viewModel::applyAllPendingResourceUpdates,
        onDismissPostLoaderUpdate = viewModel::dismissPostLoaderUpdate,
        onStopGame = viewModel::stopRunningGame,
        onClearConsole = viewModel::clearEmbeddedConsole,
        onSaveChanges = { viewModel.saveChanges(onInstanceUpdated) },
        onRequestDeleteInstance = viewModel::requestDeleteInstance,
        onCancelDeleteInstance = viewModel::cancelDeleteInstance,
        onConfirmDeleteInstance = { viewModel.confirmDeleteInstance(onInstanceDeleted) },
        onToggleResource = viewModel::toggleResource,
        onUpdateResource = viewModel::checkAndUpdateResource,
        onUpdateAllResources = viewModel::updateAllInCurrentCategory,
        onDeleteResource = viewModel::deleteResource,
        onOpenResourceFolder = viewModel::openCurrentResourceFolder,
        onRefreshResources = viewModel::refreshResources,
        onRequestDeleteWorld = viewModel::requestDeleteWorld,
        onCancelDeleteWorld = viewModel::cancelDeleteWorld,
        onConfirmDeleteWorld = { folder -> viewModel.confirmDeleteWorld(folder, onInstanceUpdated) },
        onSelectLogFile = viewModel::selectLogFile,
        onLogFilterChange = viewModel::onLogFilterChange,
        onCopyLog = viewModel::copyCurrentLogToClipboard,
        onRefreshLogs = { viewModel.refreshLogs() },
        onOpenLogsFolder = viewModel::openLogsFolder,
        onOpenScreenshot = viewModel::openScreenshotFile,
        onDeleteScreenshot = viewModel::deleteScreenshot,
        onRefreshScreenshots = { viewModel.refreshScreenshots() },
        onOpenScreenshotsFolder = viewModel::openScreenshotsFolder,
        modifier = modifier,
    )
}

@Composable
fun InstanceDetailPanelContent(
    uiState: InstanceDetailUiState,
    isReady: Boolean,
    isDownloading: Boolean,
    isRunning: Boolean = false,
    sandboxDefaultEnabled: Boolean = false,
    onPlay: () -> Unit,
    onPlaySandboxed: () -> Unit = {},
    onBack: () -> Unit,
    onSelectTab: (InstanceDetailTab) -> Unit,
    onSelectResourceCategory: (InstanceResourceCategory) -> Unit,
    onNameChange: (String) -> Unit,
    onIconSelect: (String) -> Unit,
    onClientFilterChange: (String) -> Unit,
    onLoaderVersionChange: (String) -> Unit,
    onToggleUnstableLoaders: (Boolean) -> Unit = {},
    onToggleBaseVersionUnlock: () -> Unit = {},
    onVersionFilterChange: (String) -> Unit,
    onVersionChange: (String) -> Unit,
    onSelectRamGb: (Int) -> Unit,
    onJavaChange: (String) -> Unit,
    onJvmArgsChange: (String) -> Unit,
    onWidthChange: (String) -> Unit,
    onHeightChange: (String) -> Unit,
    onToggleFullWindow: (Boolean) -> Unit,
    onToggleInstanceSandbox: (Boolean) -> Unit = {},
    onOpenInstanceFolder: () -> Unit,
    onDuplicateInstance: () -> Unit,
    onExportMrpack: () -> Unit,
    onSelectExportFormat: (InstanceExportFormat) -> Unit = {},
    onDismissExportWarning: () -> Unit = {},
    onConfirmExportInstance: () -> Unit = {},
    onRepairInstance: () -> Unit = {},
    onUpdateLoader: () -> Unit = {},
    onApplyPendingResourceUpdate: (PendingResourceUpdate) -> Unit = {},
    onApplyAllPendingResourceUpdates: () -> Unit = {},
    onDismissPostLoaderUpdate: () -> Unit = {},
    onStopGame: () -> Unit = {},
    onClearConsole: () -> Unit = {},
    onSaveChanges: () -> Unit,
    onRequestDeleteInstance: () -> Unit,
    onCancelDeleteInstance: () -> Unit,
    onConfirmDeleteInstance: () -> Unit,
    onToggleResource: (String) -> Unit,
    onUpdateResource: (String) -> Unit,
    onUpdateAllResources: () -> Unit,
    onDeleteResource: (String) -> Unit,
    onOpenResourceFolder: () -> Unit,
    onRefreshResources: () -> Unit,
    onRequestDeleteWorld: (String) -> Unit,
    onCancelDeleteWorld: () -> Unit,
    onConfirmDeleteWorld: (String) -> Unit,
    onSelectLogFile: (String) -> Unit,
    onLogFilterChange: (String) -> Unit,
    onCopyLog: () -> Unit,
    onRefreshLogs: () -> Unit,
    onOpenLogsFolder: () -> Unit,
    onOpenScreenshot: (String) -> Unit,
    onDeleteScreenshot: (String) -> Unit,
    onRefreshScreenshots: () -> Unit,
    onOpenScreenshotsFolder: () -> Unit,
    isConsoleFullWindow: Boolean = false,
    onToggleConsoleFullWindow: () -> Unit = {},
    onExitConsole: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val style = ModdyTheme.style
    val containerShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
    val iconShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
    val instance = uiState.instance
    val loaderAccent = loaderAccentColor(uiState.clientFilter)
    val loaderLabel = if (uiState.loaderVersion.isNotBlank()) {
        "${uiState.clientFilter.displayName} ${uiState.loaderVersion}"
    } else {
        uiState.clientFilter.displayName
    }
    var scopedBrowserType by remember(instance?.id) { mutableStateOf<ResourceType?>(null) }
    var overflowMenuOpen by remember { mutableStateOf(false) }
    var instanceSettingsOpen by remember { mutableStateOf(false) }
    val isConsoleTab = uiState.activeTab == InstanceDetailTab.CONSOLE

    if (isConsoleFullWindow && isConsoleTab) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(ModdyColors.Background)
                .padding(16.dp),
        ) {
            EmbeddedInstanceConsole(
                session = uiState.consoleSession,
                onStopGame = onStopGame,
                onClearConsole = onClearConsole,
                isFullWindow = true,
                onToggleFullWindow = onToggleConsoleFullWindow,
                onExitConsole = onExitConsole,
                modifier = Modifier.fillMaxSize(),
            )
        }
        return
    }

    // Flat Modrinth-style workspace directly on #16181C canvas (no heavy outer wireframe box)
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ModdyColors.Background),
    ) {
        // 1. Minimal Modrinth Instance Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f),
            ) {
                InstanceIconImage(
                    iconKey = uiState.iconKey,
                    contentDescription = instance?.instanceName,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = uiState.instanceName.ifBlank { instance?.instanceName ?: tr("detail.title_fallback") },
                        color = ModdyColors.TextPrimary,
                        fontSize = (21f * style.fontScale).sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (instance != null) {
                        val metaLine = buildString {
                            append("$loaderLabel ${uiState.version}")
                            append("  \u2022  ${uiState.ramGb} GB")
                            if (uiState.playtimeLabel.isNotBlank()) {
                                append("  \u2022  ${tr("hero.playtime", uiState.playtimeLabel)}")
                            }
                            if (sandboxDefaultEnabled || uiState.sandboxEnabled) {
                                append("  \u2022  ${tr("sandbox.badge")}")
                            }
                        }
                        Text(
                            text = metaLine,
                            color = ModdyColors.TextSecondary,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Text(
                            text = tr("detail.loading"),
                            color = ModdyColors.TextSecondary,
                            fontSize = 12.sp,
                        )
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            // Right Actions ONLY: Primary Green Play, Settings Gear, and Overflow Menu (\u22EE)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ModdyButton(
                    text = when {
                        isRunning -> tr("console.stop_game")
                        isDownloading -> tr("common.downloading")
                        isReady -> tr("common.play")
                        else -> tr("common.install")
                    },
                    icon = if (isRunning) ModdyIcons.Stop else if (isReady) ModdyIcons.Play else ModdyIcons.Download,
                    variant = if (isRunning) ModdyButtonVariant.Danger else ModdyButtonVariant.Primary,
                    enabled = instance != null && !isDownloading && !uiState.repairing && !uiState.updatingLoader,
                    onClick = {
                        if (isRunning) {
                            onStopGame()
                        } else {
                            onPlay()
                        }
                    },
                )

                ModdyButton(
                    text = "",
                    icon = ModdyIcons.Settings,
                    variant = ModdyButtonVariant.Secondary,
                    enabled = instance != null,
                    onClick = { instanceSettingsOpen = true },
                )

                Box {
                    ModdyButton(
                        text = "",
                        icon = ModdyIcons.MoreVert,
                        variant = ModdyButtonVariant.Secondary,
                        enabled = instance != null,
                        onClick = { overflowMenuOpen = true },
                    )
                    androidx.compose.material3.DropdownMenu(
                        expanded = overflowMenuOpen,
                        onDismissRequest = { overflowMenuOpen = false },
                        modifier = Modifier.background(ModdyColors.SurfaceElevated),
                    ) {
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(tr("common.open_folder"), color = ModdyColors.TextPrimary, fontSize = 12.5.sp) },
                            onClick = {
                                overflowMenuOpen = false
                                onOpenInstanceFolder()
                            },
                        )
                        if (!isRunning && isReady) {
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(tr("sandbox.play_button"), color = ModdyColors.TextPrimary, fontSize = 12.5.sp) },
                                onClick = {
                                    overflowMenuOpen = false
                                    onPlaySandboxed()
                                },
                            )
                        }
                        androidx.compose.material3.DropdownMenuItem(
                            text = {
                                Text(
                                    if (uiState.repairing) tr("repair.in_progress") else tr("repair.button"),
                                    color = ModdyColors.TextPrimary,
                                    fontSize = 12.5.sp,
                                )
                            },
                            enabled = !isRunning && !isDownloading && !uiState.repairing,
                            onClick = {
                                overflowMenuOpen = false
                                onRepairInstance()
                            },
                        )
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(tr("detail.duplicate"), color = ModdyColors.TextPrimary, fontSize = 12.5.sp) },
                            onClick = {
                                overflowMenuOpen = false
                                onDuplicateInstance()
                            },
                        )
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(tr("detail.export_mrpack"), color = ModdyColors.TextPrimary, fontSize = 12.5.sp) },
                            onClick = {
                                overflowMenuOpen = false
                                onExportMrpack()
                            },
                        )
                        HorizontalDivider(color = ModdyColors.Border)
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(tr("common.delete"), color = ModdyColors.DangerBright, fontSize = 12.5.sp) },
                            enabled = !isRunning,
                            onClick = {
                                overflowMenuOpen = false
                                onRequestDeleteInstance()
                            },
                        )
                    }
                }
            }
        }

        // 2. Progress Indicator
        if (uiState.loading || uiState.loadingLoaderVersions || uiState.saving || uiState.busyAction || uiState.updatingAll || uiState.repairing || uiState.updatingLoader) {
            LinearProgressIndicator(
                color = ModdyColors.Accent,
                trackColor = ModdyColors.PanelBg,
                modifier = Modifier.fillMaxWidth().height(2.dp),
            )
        }

        if (instance == null) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text(
                    text = uiState.error ?: tr("common.loading"),
                    color = ModdyColors.TextSecondary,
                    fontSize = 13.sp,
                )
            }
            return
        }

        // Clean Modrinth 4-Tab Bar: Content | Files | Console (live) | Logs (saved files)
        val visibleTabs = remember {
            listOf(
                InstanceDetailTab.RESOURCES,
                InstanceDetailTab.FILES,
                InstanceDetailTab.CONSOLE,
                InstanceDetailTab.LOGS,
            )
        }
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 10.dp),
        ) {
            val tabShape = RoundedCornerShape(10.dp)
            visibleTabs.forEach { tab ->
                val active = tab == uiState.activeTab
                val tabLabel = when (tab) {
                    InstanceDetailTab.RESOURCES -> tr("detail.tab_resources")
                    InstanceDetailTab.FILES -> tr("detail.tab_files")
                    InstanceDetailTab.CONSOLE -> tr("detail.tab_console")
                    InstanceDetailTab.LOGS -> tr("detail.tab_logs")
                    InstanceDetailTab.SCREENSHOTS -> tr("detail.tab_screenshots")
                    InstanceDetailTab.CONFIG -> tr("detail.tab_config")
                }
                val tabIcon = when (tab) {
                    InstanceDetailTab.RESOURCES -> ModdyIcons.Explore
                    InstanceDetailTab.FILES -> ModdyIcons.Folder
                    InstanceDetailTab.CONSOLE -> ModdyIcons.Terminal
                    InstanceDetailTab.LOGS -> ModdyIcons.ViewList
                    InstanceDetailTab.SCREENSHOTS -> ModdyIcons.Screenshot
                    InstanceDetailTab.CONFIG -> ModdyIcons.Settings
                }
                val interaction = remember { MutableInteractionSource() }
                val hovered by interaction.collectIsHoveredAsState()

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier
                        .clip(tabShape)
                        .background(
                            when {
                                active -> ModdyColors.PanelBg
                                hovered -> ModdyColors.PanelBg.copy(alpha = 0.55f)
                                else -> Color.Transparent
                            },
                        )
                        .hoverable(interaction)
                        .clickable {
                            scopedBrowserType = null
                            onSelectTab(tab)
                        }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = tabIcon,
                        contentDescription = null,
                        tint = if (active) ModdyColors.Accent else ModdyColors.TextSecondary,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = tabLabel,
                        color = if (active) ModdyColors.TextPrimary else ModdyColors.TextSecondary,
                        fontSize = (13f * style.fontScale).sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                    )
                    if (tab == InstanceDetailTab.CONSOLE && isRunning) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(ModdyColors.Accent),
                        )
                    }
                }
            }
        }

        // Modrinth-style Categorized Instance Settings Modal Overlay (#FF7719 accent)
        if (instanceSettingsOpen) {
            InstanceSettingsModal(
                uiState = uiState,
                isRunning = isRunning,
                isDownloading = isDownloading,
                onNameChange = onNameChange,
                onIconSelect = onIconSelect,
                onClientFilterChange = onClientFilterChange,
                onLoaderVersionChange = onLoaderVersionChange,
                onSelectRamGb = onSelectRamGb,
                onJavaChange = onJavaChange,
                onJvmArgsChange = onJvmArgsChange,
                onWidthChange = onWidthChange,
                onHeightChange = onHeightChange,
                onToggleFullWindow = onToggleFullWindow,
                onToggleInstanceSandbox = onToggleInstanceSandbox,
                onDuplicateInstance = onDuplicateInstance,
                onRepairInstance = onRepairInstance,
                onUpdateLoader = onUpdateLoader,
                onSaveChanges = onSaveChanges,
                onRequestDeleteInstance = onRequestDeleteInstance,
                onCancelDeleteInstance = onCancelDeleteInstance,
                onConfirmDeleteInstance = onConfirmDeleteInstance,
                onDismiss = { instanceSettingsOpen = false },
            )
        }

        // Direct Delete Instance Confirmation Modal (when triggered from Instance overflow menu)
        if (uiState.confirmingDeleteInstance && !instanceSettingsOpen) {
            val targetName = uiState.instanceName.ifBlank { instance.instanceName }
            com.moddy.moddylauncher.presentation.components.RegisterModalBlur()
            Dialog(onDismissRequest = onCancelDeleteInstance) {
                val modalShape = RoundedCornerShape(14.dp)
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .widthIn(min = 380.dp, max = 480.dp)
                        .clip(modalShape)
                        .background(ModdyColors.PanelBg)
                        .border(1.dp, ModdyColors.Danger.copy(alpha = 0.5f), modalShape)
                        .padding(22.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = ModdyIcons.Delete,
                            contentDescription = null,
                            tint = ModdyColors.DangerBright,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = tr("common.delete"),
                            color = ModdyColors.TextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = tr("detail.delete_confirm_prompt", targetName).ifBlank {
                            "Are you sure you want to permanently delete \"$targetName\"? All worlds, mods, configs, and files in this instance will be permanently removed from disk."
                        },
                        color = ModdyColors.TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                    )
                    if (isRunning) {
                        Text(
                            text = "Stop the running game before deleting this instance.",
                            color = ModdyColors.DangerBright,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        ModdyButton(
                            text = tr("common.cancel"),
                            variant = ModdyButtonVariant.Secondary,
                            onClick = onCancelDeleteInstance,
                        )
                        Spacer(Modifier.width(10.dp))
                        ModdyButton(
                            text = tr("common.delete"),
                            icon = ModdyIcons.Delete,
                            variant = ModdyButtonVariant.Danger,
                            enabled = !isRunning && !uiState.busyAction,
                            onClick = onConfirmDeleteInstance,
                        )
                    }
                }
            }
        }

        // 3. Inline Feedback Banners (Success / Error)
        if (!uiState.statusMessage.isNullOrBlank()) {
            val bannerShape = RoundedCornerShape(style.inputCornerRadiusDp.dp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 10.dp)
                    .clip(bannerShape)
                    .background(ModdyColors.StatusReady.copy(alpha = 0.14f))
                    .border(1.dp, ModdyColors.StatusReady.copy(alpha = 0.45f), bannerShape)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = ModdyIcons.Check,
                    contentDescription = null,
                    tint = ModdyColors.StatusReady,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = uiState.statusMessage,
                    color = ModdyColors.StatusReady,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        if (!uiState.error.isNullOrBlank()) {
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 10.dp)) {
                EditorInlineErrorBanner(uiState.error)
            }
        }

        // 4. Active Tab Content
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (uiState.activeTab) {
                InstanceDetailTab.FILES -> InstanceFilesBrowser(
                    instanceId = instance.id,
                    instanceFolderPath = uiState.instanceFolderPath,
                    modifier = Modifier.fillMaxSize().padding(20.dp),
                )

                InstanceDetailTab.CONFIG -> InstanceConfigSection(
                    uiState = uiState,
                    isRunning = isRunning,
                    isDownloading = isDownloading,
                    onNameChange = onNameChange,
                    onIconSelect = onIconSelect,
                    onClientFilterChange = onClientFilterChange,
                    onLoaderVersionChange = onLoaderVersionChange,
                    onToggleUnstableLoaders = onToggleUnstableLoaders,
                    onToggleBaseVersionUnlock = onToggleBaseVersionUnlock,
                    onVersionFilterChange = onVersionFilterChange,
                    onVersionChange = onVersionChange,
                    onSelectRamGb = onSelectRamGb,
                    onJavaChange = onJavaChange,
                    onJvmArgsChange = onJvmArgsChange,
                    onWidthChange = onWidthChange,
                    onHeightChange = onHeightChange,
                    onToggleFullWindow = onToggleFullWindow,
                    onToggleInstanceSandbox = onToggleInstanceSandbox,
                    onOpenInstanceFolder = onOpenInstanceFolder,
                    onDuplicateInstance = onDuplicateInstance,
                    onExportMrpack = onExportMrpack,
                    onRepairInstance = onRepairInstance,
                    onUpdateLoader = onUpdateLoader,
                    onSaveChanges = onSaveChanges,
                    onCancel = onBack,
                    onRequestDeleteInstance = onRequestDeleteInstance,
                    onCancelDeleteInstance = onCancelDeleteInstance,
                    onConfirmDeleteInstance = onConfirmDeleteInstance,
                )

                InstanceDetailTab.RESOURCES -> Box(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 16.dp),
                ) {
                    val activeScopedType = scopedBrowserType
                    if (activeScopedType != null) {
                        InstanceScopedContentBrowser(
                            instance = instance,
                            initialResourceType = activeScopedType,
                            onResourceInstalled = onRefreshResources,
                            onClose = {
                                scopedBrowserType = null
                                onRefreshResources()
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        InstanceResourcesSection(
                            uiState = uiState,
                            onSelectCategory = onSelectResourceCategory,
                            onToggleResource = onToggleResource,
                            onUpdateResource = onUpdateResource,
                            onUpdateAllResources = onUpdateAllResources,
                            onDeleteResource = onDeleteResource,
                            onOpenFolder = onOpenResourceFolder,
                            onRefresh = onRefreshResources,
                            onOpenCatalog = {
                                scopedBrowserType = uiState.resourceCategory.resourceType ?: ResourceType.MOD
                            },
                            onRequestDeleteWorld = onRequestDeleteWorld,
                            onCancelDeleteWorld = onCancelDeleteWorld,
                            onConfirmDeleteWorld = onConfirmDeleteWorld,
                        )
                    }
                }

                InstanceDetailTab.CONSOLE -> Box(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 16.dp),
                ) {
                    EmbeddedInstanceConsole(
                        session = uiState.consoleSession,
                        onStopGame = onStopGame,
                        onClearConsole = onClearConsole,
                        isFullWindow = false,
                        onToggleFullWindow = onToggleConsoleFullWindow,
                        onExitConsole = onExitConsole,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                InstanceDetailTab.LOGS -> Box(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 16.dp),
                ) {
                    InstanceLogsSection(
                        uiState = uiState,
                        onSelectLogFile = onSelectLogFile,
                        onFilterChange = onLogFilterChange,
                        onCopyLog = onCopyLog,
                        onRefresh = onRefreshLogs,
                        onOpenFolder = onOpenLogsFolder,
                    )
                }

                InstanceDetailTab.SCREENSHOTS -> Box(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 16.dp),
                ) {
                    InstanceScreenshotsSection(
                        uiState = uiState,
                        onOpenScreenshot = onOpenScreenshot,
                        onDeleteScreenshot = onDeleteScreenshot,
                        onRefresh = onRefreshScreenshots,
                        onOpenFolder = onOpenScreenshotsFolder,
                    )
                }
            }
        }
    }

    uiState.postLoaderUpdate?.let { summary ->
        PostLoaderUpdateModal(
            summary = summary,
            onUpdateItem = onApplyPendingResourceUpdate,
            onUpdateAll = onApplyAllPendingResourceUpdates,
            onDismiss = onDismissPostLoaderUpdate,
        )
    }

    if (uiState.showExportWarningDialog) {
        ExportInstanceWarningDialog(
            instanceName = uiState.instanceName.ifBlank { instance?.instanceName.orEmpty() },
            selectedFormat = uiState.exportFormat,
            onSelectFormat = onSelectExportFormat,
            onDismiss = onDismissExportWarning,
            onConfirm = onConfirmExportInstance,
        )
    }
}

@Composable
private fun InstanceConfigSection(
    uiState: InstanceDetailUiState,
    isRunning: Boolean,
    isDownloading: Boolean,
    onNameChange: (String) -> Unit,
    onIconSelect: (String) -> Unit,
    onClientFilterChange: (String) -> Unit,
    onLoaderVersionChange: (String) -> Unit,
    onToggleUnstableLoaders: (Boolean) -> Unit,
    onToggleBaseVersionUnlock: () -> Unit,
    onVersionFilterChange: (String) -> Unit,
    onVersionChange: (String) -> Unit,
    onSelectRamGb: (Int) -> Unit,
    onJavaChange: (String) -> Unit,
    onJvmArgsChange: (String) -> Unit,
    onWidthChange: (String) -> Unit,
    onHeightChange: (String) -> Unit,
    onToggleFullWindow: (Boolean) -> Unit,
    onToggleInstanceSandbox: (Boolean) -> Unit,
    onOpenInstanceFolder: () -> Unit,
    onDuplicateInstance: () -> Unit,
    onExportMrpack: () -> Unit,
    onRepairInstance: () -> Unit,
    onUpdateLoader: () -> Unit,
    onSaveChanges: () -> Unit,
    onCancel: () -> Unit,
    onRequestDeleteInstance: () -> Unit,
    onCancelDeleteInstance: () -> Unit,
    onConfirmDeleteInstance: () -> Unit,
) {
    var activeSection by remember { mutableStateOf(InstanceEditorSection.IDENTITY) }
    val scrollState = rememberScrollState()
    val canSave = !uiState.loading &&
        !uiState.loadingLoaderVersions &&
        !uiState.saving &&
        !uiState.repairing &&
        !uiState.updatingLoader &&
        !isRunning &&
        uiState.version.isNotBlank() &&
        (!uiState.needsLoaderVersion || uiState.loaderVersion.isNotBlank())

    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            // Left Settings Category Rail
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .width(220.dp)
                    .fillMaxHeight()
                    .background(ModdyColors.Background.copy(alpha = 0.4f))
                    .padding(14.dp),
            ) {
                Text(
                    text = tr("editor.sections_header").uppercase(),
                    color = ModdyColors.TextDim,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
                InstanceEditorSection.entries.forEach { section ->
                    EditorNavRailItem(
                        title = tr(section.titleKey),
                        subtitle = tr(section.subtitleKey),
                        icon = when (section) {
                            InstanceEditorSection.IDENTITY -> ModdyIcons.Edit
                            InstanceEditorSection.VERSION -> ModdyIcons.Library
                            InstanceEditorSection.JAVA -> ModdyIcons.Settings
                        },
                        active = section == activeSection,
                        onClick = { activeSection = section },
                    )
                }
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(ModdyColors.Border),
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(scrollState)
                    .padding(22.dp),
            ) {
                DetailConfigSectionBody(
                    section = activeSection,
                    uiState = uiState,
                    isRunning = isRunning,
                    isDownloading = isDownloading,
                    onNameChange = onNameChange,
                    onIconSelect = onIconSelect,
                    onClientFilterChange = onClientFilterChange,
                    onLoaderVersionChange = onLoaderVersionChange,
                    onToggleUnstableLoaders = onToggleUnstableLoaders,
                    onToggleBaseVersionUnlock = onToggleBaseVersionUnlock,
                    onVersionFilterChange = onVersionFilterChange,
                    onVersionChange = onVersionChange,
                    onSelectRamGb = onSelectRamGb,
                    onJavaChange = onJavaChange,
                    onJvmArgsChange = onJvmArgsChange,
                    onWidthChange = onWidthChange,
                    onHeightChange = onHeightChange,
                    onToggleFullWindow = onToggleFullWindow,
                    onToggleInstanceSandbox = onToggleInstanceSandbox,
                    onOpenInstanceFolder = onOpenInstanceFolder,
                    onDuplicateInstance = onDuplicateInstance,
                    onExportMrpack = onExportMrpack,
                    onRepairInstance = onRepairInstance,
                    onUpdateLoader = onUpdateLoader,
                )
            }
        }

        // Sticky Action Bar (Delete Confirmation + Cancel + Save Changes)
        HorizontalDivider(thickness = 1.dp, color = ModdyColors.Border)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ModdyColors.SurfaceElevated)
                .padding(horizontal = 22.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (uiState.confirmingDeleteInstance) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModdyButton(
                        text = tr("detail.confirm_delete"),
                        icon = ModdyIcons.Delete,
                        variant = ModdyButtonVariant.Danger,
                        onClick = onConfirmDeleteInstance,
                    )
                    ModdyButton(
                        text = tr("common.cancel"),
                        variant = ModdyButtonVariant.Secondary,
                        onClick = onCancelDeleteInstance,
                    )
                }
            } else {
                ModdyButton(
                    text = tr("common.delete"),
                    icon = ModdyIcons.Delete,
                    variant = ModdyButtonVariant.Ghost,
                    enabled = !isRunning && !uiState.repairing && !uiState.updatingLoader,
                    onClick = onRequestDeleteInstance,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ModdyButton(
                    text = tr("common.cancel"),
                    variant = ModdyButtonVariant.Secondary,
                    onClick = onCancel,
                )
                ModdyButton(
                    text = if (uiState.saving) tr("common.saving") else tr("common.save_changes"),
                    icon = ModdyIcons.Check,
                    variant = ModdyButtonVariant.Primary,
                    enabled = canSave,
                    onClick = onSaveChanges,
                )
            }
        }
    }
}

@Composable
private fun DetailConfigSectionBody(
    section: InstanceEditorSection,
    uiState: InstanceDetailUiState,
    isRunning: Boolean,
    isDownloading: Boolean,
    onNameChange: (String) -> Unit,
    onIconSelect: (String) -> Unit,
    onClientFilterChange: (String) -> Unit,
    onLoaderVersionChange: (String) -> Unit,
    onToggleUnstableLoaders: (Boolean) -> Unit,
    onToggleBaseVersionUnlock: () -> Unit,
    onVersionFilterChange: (String) -> Unit,
    onVersionChange: (String) -> Unit,
    onSelectRamGb: (Int) -> Unit,
    onJavaChange: (String) -> Unit,
    onJvmArgsChange: (String) -> Unit,
    onWidthChange: (String) -> Unit,
    onHeightChange: (String) -> Unit,
    onToggleFullWindow: (Boolean) -> Unit,
    onToggleInstanceSandbox: (Boolean) -> Unit,
    onOpenInstanceFolder: () -> Unit,
    onDuplicateInstance: () -> Unit,
    onExportMrpack: () -> Unit,
    onRepairInstance: () -> Unit,
    onUpdateLoader: () -> Unit,
) {
    when (section) {
        InstanceEditorSection.IDENTITY -> {
            InstanceSectionCard(
                title = tr("editor.section_identity"),
                description = tr("editor.section_identity_desc"),
            ) {
                InstanceIconPicker(
                    selectedKey = uiState.iconKey,
                    onSelect = onIconSelect,
                    previewSize = 68.dp,
                )
                ModdyTextField(
                    value = uiState.instanceName,
                    onValueChange = onNameChange,
                    label = tr("detail.instance_name"),
                    placeholder = tr("editor.new_title"),
                )
            }

            InstanceSectionCard(
                title = tr("detail.utilities_title"),
                description = uiState.instanceFolderPath,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ModdyButton(
                        text = tr("detail.open_folder"),
                        icon = ModdyIcons.Folder,
                        variant = ModdyButtonVariant.Secondary,
                        onClick = onOpenInstanceFolder,
                        modifier = Modifier.weight(1f),
                    )
                    ModdyButton(
                        text = if (uiState.repairing) tr("repair.in_progress") else tr("repair.button"),
                        icon = ModdyIcons.Refresh,
                        variant = ModdyButtonVariant.Secondary,
                        enabled = !isRunning && !isDownloading && !uiState.repairing && !uiState.updatingLoader,
                        onClick = onRepairInstance,
                        modifier = Modifier.weight(1f),
                    )
                    ModdyButton(
                        text = tr("detail.duplicate"),
                        icon = ModdyIcons.Copy,
                        variant = ModdyButtonVariant.Secondary,
                        enabled = !uiState.busyAction && !isRunning,
                        onClick = onDuplicateInstance,
                        modifier = Modifier.weight(1f),
                    )
                    ModdyButton(
                        text = tr("detail.export_instance"),
                        icon = ModdyIcons.Upload,
                        variant = ModdyButtonVariant.Secondary,
                        enabled = !uiState.busyAction,
                        onClick = onExportMrpack,
                        modifier = Modifier.weight(1.2f),
                    )
                }

                // Per-Instance Sandbox Mode toggle (automatically enabled for imported instances)
                val sandboxCardShape = RoundedCornerShape(ModdyTheme.style.inputCornerRadiusDp.dp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(sandboxCardShape)
                        .background(ModdyColors.InputBg)
                        .border(
                            width = 1.dp,
                            color = if (uiState.sandboxEnabled) ModdyColors.StatusReady.copy(alpha = 0.55f) else ModdyColors.Border,
                            shape = sandboxCardShape,
                        )
                        .clickable(enabled = !isRunning) { onToggleInstanceSandbox(!uiState.sandboxEnabled) }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = ModdyIcons.Shield,
                            contentDescription = null,
                            tint = if (uiState.sandboxEnabled) ModdyColors.StatusReady else ModdyColors.TextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                        Column {
                            Text(
                                text = tr("instance_io.sandbox_toggle_title"),
                                color = ModdyColors.TextPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = tr("instance_io.sandbox_toggle_desc"),
                                color = ModdyColors.TextSecondary,
                                fontSize = 11.sp,
                            )
                        }
                    }
                    ModdyBadge(
                        text = if (uiState.sandboxEnabled) tr("common.enabled") else tr("common.disabled"),
                        accentColor = if (uiState.sandboxEnabled) ModdyColors.StatusReady else ModdyColors.TextSecondary,
                    )
                }

                uiState.repairReport?.let { report ->
                    val shape = RoundedCornerShape(ModdyTheme.style.inputCornerRadiusDp.dp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(ModdyColors.InputBg)
                            .border(1.dp, ModdyColors.Border, shape)
                            .padding(10.dp),
                    ) {
                        ModdyBadge(
                            text = tr("repair.checked_badge", report.checkedFiles),
                            accentColor = ModdyColors.Info,
                        )
                        ModdyBadge(
                            text = tr("repair.repaired_badge", report.repairedFiles),
                            accentColor = if (report.repairedFiles > 0) ModdyColors.Accent else ModdyColors.StatusReady,
                        )
                        if (report.loaderRepaired) {
                            ModdyBadge(
                                text = tr("repair.loader_ok"),
                                accentColor = ModdyColors.StatusReady,
                            )
                        }
                    }
                }
            }
        }

        InstanceEditorSection.VERSION -> {
            val hardLockedReason = when {
                isRunning -> tr("loader.locked_running")
                uiState.repairing -> tr("loader.locked_repairing")
                uiState.updatingLoader -> tr("loader.locked_updating")
                isDownloading -> tr("loader.locked_downloading")
                else -> null
            }
            val hardLocked = hardLockedReason != null
            val baseMcLocked = hardLocked || !uiState.baseVersionUnlocked

            InstanceSectionCard(
                title = tr("editor.section_version"),
                description = tr("editor.section_version_desc"),
            ) {
                if (hardLockedReason != null) {
                    VersionLockedBanner(reason = hardLockedReason)
                } else if (!uiState.baseVersionUnlocked) {
                    VersionLockedBanner(
                        reason = tr("loader.locked_existing_mc"),
                        actionLabel = tr("loader.unlock_button"),
                        onAction = onToggleBaseVersionUnlock,
                    )
                } else {
                    VersionLockedBanner(
                        reason = tr("loader.unlocked_mc_warning"),
                        actionLabel = tr("loader.lock_button"),
                        onAction = onToggleBaseVersionUnlock,
                    )
                }

                ModLoaderCardSelector(
                    selectedLoader = uiState.clientFilter,
                    enabled = !baseMcLocked,
                    onSelect = onClientFilterChange,
                )

                ModdySegmentedChoice(
                    label = tr("detail.version_filter"),
                    options = uiState.availableVersionTypes.map { it.name to it.displayName },
                    selectedKey = uiState.versionFilter.name,
                    onSelect = { if (!baseMcLocked) onVersionFilterChange(it) },
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ModdyDropdown(
                        label = tr("editor.mc_version"),
                        options = uiState.versions,
                        selectedOption = uiState.version,
                        onSelect = onVersionChange,
                        enabled = !baseMcLocked && !uiState.loading && uiState.versions.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                    )
                    if (uiState.needsLoaderVersion) {
                        LoaderVersionSelectorBlock(
                            loader = uiState.clientFilter,
                            entries = uiState.visibleLoaderEntries,
                            selectedVersion = uiState.loaderVersion,
                            showUnstable = uiState.showUnstableLoaders,
                            hasUnstableBuilds = uiState.hasUnstableLoaderBuilds,
                            loading = uiState.loadingLoaderVersions,
                            enabled = !hardLocked,
                            onSelectVersion = onLoaderVersionChange,
                            onToggleUnstable = onToggleUnstableLoaders,
                            modifier = Modifier.weight(1.15f),
                        )
                    }
                }
            }

            // Update Loader Card (Forge / NeoForge / Fabric / Quilt)
            if (uiState.needsLoaderVersion) {
                val latest = uiState.latestAvailableLoader
                val hasUpdate = uiState.hasNewerLoaderAvailable
                val cardShape = RoundedCornerShape(ModdyTheme.style.inputCornerRadiusDp.dp)
                InstanceSectionCard(
                    title = tr("loader.update_section_title", uiState.clientFilter.displayName),
                    description = tr("loader.update_section_desc"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(ModdyColors.InputBg)
                            .border(
                                width = 1.dp,
                                color = if (hasUpdate) ModdyColors.Accent else ModdyColors.Border,
                                shape = cardShape,
                            )
                            .padding(14.dp),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = if (hasUpdate && latest != null) {
                                        tr("loader.update_available_label", uiState.instance?.loaderVersion.orEmpty(), latest.version)
                                    } else {
                                        tr("loader.up_to_date_label", uiState.instance?.loaderVersion.orEmpty())
                                    },
                                    color = ModdyColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (hasUpdate) {
                                    ModdyBadge(text = tr("loader.update_badge"), accentColor = ModdyColors.Accent)
                                }
                            }
                            Text(
                                text = tr("loader.update_mod_check_hint"),
                                color = ModdyColors.TextSecondary,
                                fontSize = 11.5.sp,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        ModdyButton(
                            text = if (uiState.updatingLoader) {
                                tr("loader.updating_button")
                            } else {
                                tr("loader.update_button")
                            },
                            icon = ModdyIcons.Download,
                            variant = if (hasUpdate) ModdyButtonVariant.Primary else ModdyButtonVariant.Secondary,
                            enabled = !hardLocked && latest != null && hasUpdate,
                            onClick = onUpdateLoader,
                        )
                    }
                }
            }
        }

        InstanceEditorSection.JAVA -> {
            InstanceSectionCard(
                title = tr("editor.section_java"),
                description = tr("editor.section_java_desc"),
            ) {
                InstanceRamControl(
                    ramGb = uiState.ramGb,
                    onSelectRamGb = onSelectRamGb,
                )

                ModdyDropdown(
                    label = tr("detail.java_exec"),
                    options = uiState.jreList,
                    selectedOption = uiState.javaExecutable,
                    onSelect = onJavaChange,
                )

                ModdyTextField(
                    value = uiState.jvmArgs,
                    onValueChange = onJvmArgsChange,
                    label = tr("detail.jvm_args"),
                    monospace = true,
                )
            }

            InstanceSectionCard(
                title = tr("editor.section_window"),
                description = tr("editor.section_window_desc"),
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ModdyTextField(
                        value = uiState.width,
                        onValueChange = onWidthChange,
                        label = "${tr("detail.resolution")} (W)",
                        placeholder = "Auto",
                        enabled = !uiState.fullWindow,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    ModdyTextField(
                        value = uiState.height,
                        onValueChange = onHeightChange,
                        label = "${tr("detail.resolution")} (H)",
                        placeholder = "Auto",
                        enabled = !uiState.fullWindow,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(ModdyTheme.style.inputCornerRadiusDp.dp))
                        .background(ModdyColors.InputBg)
                        .border(1.dp, ModdyColors.Border, RoundedCornerShape(ModdyTheme.style.inputCornerRadiusDp.dp))
                        .clickable { onToggleFullWindow(!uiState.fullWindow) }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = tr("detail.fullscreen"),
                        color = ModdyColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Switch(
                        checked = uiState.fullWindow,
                        onCheckedChange = onToggleFullWindow,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ModdyColors.TextPrimary,
                            checkedTrackColor = ModdyColors.Accent,
                            uncheckedThumbColor = ModdyColors.TextSecondary,
                            uncheckedTrackColor = ModdyColors.SurfaceElevated,
                            uncheckedBorderColor = ModdyColors.BorderStrong,
                        ),
                    )
                }
            }
        }
    }
}

