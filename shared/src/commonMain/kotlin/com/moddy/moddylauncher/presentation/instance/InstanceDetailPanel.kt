package com.moddy.moddylauncher.presentation.instance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import com.moddy.moddylauncher.presentation.components.L4DBadge
import com.moddy.moddylauncher.presentation.components.L4DButton
import com.moddy.moddylauncher.presentation.components.L4DButtonVariant
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.window.Dialog
import com.moddy.moddylauncher.domain.model.PendingResourceUpdate
import com.moddy.moddylauncher.domain.model.ResourceType
import com.moddy.moddylauncher.presentation.components.L4DDropdown
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.components.L4DSegmentedChoice
import com.moddy.moddylauncher.presentation.components.L4DTextField
import com.moddy.moddylauncher.presentation.components.LocalFileBitmap
import com.moddy.moddylauncher.presentation.components.loaderAccentColor
import com.moddy.moddylauncher.presentation.console.EmbeddedInstanceConsole
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.L4DTheme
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
    initialTab: InstanceDetailTab = InstanceDetailTab.CONFIG,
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
    val style = L4DTheme.style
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
    val isConsoleTab = uiState.activeTab == InstanceDetailTab.CONSOLE
    val consoleLocked = isConsoleTab && isRunning

    if (isConsoleFullWindow && isConsoleTab) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(L4DColors.Background)
                .padding(14.dp),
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

    val windowLayout = com.moddy.moddylauncher.presentation.theme.LocalWindowLayout.current
    val isCompact = windowLayout.isCompact
    val isNarrow = windowLayout.isNarrow

    Column(
        modifier = modifier
            .fillMaxSize()
            .clip(containerShape)
            .background(L4DColors.PanelBg)
            .border(1.dp, L4DColors.Border, containerShape),
    ) {
        // 1. Hero Identity Banner (stacked mobile card vs Desktop horizontal bar)
        if (isCompact) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(L4DColors.SurfaceElevated)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(L4DColors.PanelBg)
                            .border(1.dp, L4DColors.Border, RoundedCornerShape(10.dp))
                            .clickable(enabled = !consoleLocked, onClick = onBack),
                    ) {
                        Icon(
                            imageVector = L4DIcons.ArrowBack,
                            contentDescription = tr("common.back"),
                            tint = L4DColors.TextPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    InstanceIconImage(
                        iconKey = uiState.iconKey,
                        contentDescription = instance?.instanceName,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(iconShape)
                            .border(1.dp, L4DColors.BorderStrong, iconShape),
                    )

                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = uiState.instanceName.ifBlank { instance?.instanceName ?: tr("detail.title_fallback") },
                            color = L4DColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (instance != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                            ) {
                                L4DBadge(text = "MC ${uiState.version}", accentColor = L4DColors.Accent)
                                L4DBadge(text = loaderLabel, accentColor = loaderAccent)
                                L4DBadge(text = "${uiState.ramGb} GB", accentColor = L4DColors.Info)
                                if (isRunning) {
                                    L4DBadge(text = tr("common.running"), accentColor = L4DColors.StatusReady)
                                }
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    L4DButton(
                        text = when {
                            isRunning -> tr("common.console")
                            isDownloading -> tr("common.downloading")
                            isReady -> tr("common.play")
                            else -> tr("common.install")
                        },
                        icon = if (isRunning) L4DIcons.Terminal else if (isReady) L4DIcons.Play else L4DIcons.Download,
                        variant = L4DButtonVariant.Primary,
                        enabled = instance != null && !isDownloading && !uiState.repairing && !uiState.updatingLoader,
                        onClick = {
                            if (isRunning) {
                                onSelectTab(InstanceDetailTab.CONSOLE)
                            } else {
                                onPlay()
                            }
                        },
                        modifier = Modifier.weight(1.4f),
                    )
                    L4DButton(
                        text = if (uiState.repairing) tr("repair.in_progress") else tr("repair.button"),
                        icon = L4DIcons.Refresh,
                        variant = L4DButtonVariant.Secondary,
                        enabled = instance != null && !isRunning && !isDownloading && !uiState.repairing && !uiState.updatingLoader,
                        onClick = onRepairInstance,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(L4DColors.SurfaceElevated)
                    .padding(horizontal = 22.dp, vertical = if (style.compactMode) 12.dp else 16.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    InstanceIconImage(
                        iconKey = uiState.iconKey,
                        contentDescription = instance?.instanceName,
                        modifier = Modifier
                            .size(if (style.compactMode) 52.dp else 62.dp)
                            .clip(iconShape)
                            .border(1.dp, L4DColors.BorderStrong, iconShape),
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = uiState.instanceName.ifBlank { instance?.instanceName ?: tr("detail.title_fallback") },
                            color = L4DColors.TextPrimary,
                            fontSize = (20f * style.fontScale).sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (instance != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                L4DBadge(text = "MC ${uiState.version}", accentColor = L4DColors.Accent)
                                L4DBadge(text = loaderLabel, accentColor = loaderAccent)
                                L4DBadge(text = "${uiState.ramGb} GB", accentColor = L4DColors.Info)
                                val effectiveSandbox = sandboxDefaultEnabled || uiState.sandboxEnabled
                                if (effectiveSandbox) {
                                    L4DBadge(text = tr("sandbox.badge"), accentColor = L4DColors.StatusReady)
                                }
                                if (isRunning) {
                                    L4DBadge(text = tr("common.running"), accentColor = L4DColors.StatusReady)
                                }
                                Text(
                                    text = tr("hero.playtime", uiState.playtimeLabel),
                                    color = L4DColors.TextSecondary,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else {
                            Text(
                                text = tr("detail.loading"),
                                color = L4DColors.TextSecondary,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }

                Spacer(Modifier.width(12.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    L4DButton(
                        text = if (uiState.repairing) tr("repair.in_progress") else tr("repair.button"),
                        icon = L4DIcons.Refresh,
                        variant = L4DButtonVariant.Secondary,
                        enabled = instance != null && !isRunning && !isDownloading && !uiState.repairing && !uiState.updatingLoader,
                        onClick = onRepairInstance,
                    )
                    L4DButton(
                        text = tr("common.back"),
                        icon = L4DIcons.ArrowBack,
                        variant = L4DButtonVariant.Secondary,
                        enabled = !consoleLocked,
                        onClick = onBack,
                    )
                    if (!sandboxDefaultEnabled && !uiState.sandboxEnabled && !isRunning && isReady) {
                        L4DButton(
                            text = tr("sandbox.play_button"),
                            icon = L4DIcons.Shield,
                            variant = L4DButtonVariant.Secondary,
                            enabled = instance != null && !isDownloading && !uiState.repairing && !uiState.updatingLoader,
                            onClick = onPlaySandboxed,
                        )
                    }
                    L4DButton(
                        text = when {
                            isRunning -> tr("common.console")
                            isDownloading -> tr("common.downloading")
                            isReady -> tr("common.play")
                            else -> tr("common.install")
                        },
                        icon = if (isRunning) L4DIcons.Terminal else if (isReady) L4DIcons.Play else L4DIcons.Download,
                        variant = L4DButtonVariant.Primary,
                        enabled = instance != null && !isDownloading && !uiState.repairing && !uiState.updatingLoader,
                        onClick = {
                            if (isRunning) {
                                onSelectTab(InstanceDetailTab.CONSOLE)
                            } else {
                                onPlay()
                            }
                        },
                    )
                }
            }
        }

        // 2. Primary Tab Strip (horizontally scrollable on mobile/narrow screens)
        if (uiState.loading || uiState.loadingLoaderVersions || uiState.saving || uiState.busyAction || uiState.updatingAll || uiState.repairing || uiState.updatingLoader) {
            LinearProgressIndicator(
                color = L4DColors.Accent,
                trackColor = L4DColors.SurfaceElevated,
                modifier = Modifier.fillMaxWidth().height(2.dp),
            )
        } else {
            HorizontalDivider(thickness = 1.dp, color = L4DColors.Border)
        }

        if (instance == null) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text(
                    text = uiState.error ?: tr("common.loading"),
                    color = L4DColors.TextSecondary,
                    fontSize = 13.sp,
                )
            }
            return
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(L4DColors.Background.copy(alpha = 0.55f))
                .then(if (isNarrow) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
                .padding(horizontal = if (isNarrow) 12.dp else 22.dp, vertical = 10.dp),
        ) {
            val tabShape = RoundedCornerShape(style.buttonCornerRadiusDp.dp)
            InstanceDetailTab.entries.forEach { tab ->
                val active = tab == uiState.activeTab
                val tabLabel = when (tab) {
                    InstanceDetailTab.CONFIG -> tr("detail.tab_config")
                    InstanceDetailTab.RESOURCES -> tr("detail.tab_resources")
                    InstanceDetailTab.CONSOLE -> tr("detail.tab_console")
                    InstanceDetailTab.LOGS -> tr("detail.tab_logs")
                    InstanceDetailTab.SCREENSHOTS -> tr("detail.tab_screenshots")
                }
                val tabIcon = when (tab) {
                    InstanceDetailTab.CONFIG -> L4DIcons.Settings
                    InstanceDetailTab.RESOURCES -> L4DIcons.Explore
                    InstanceDetailTab.CONSOLE -> L4DIcons.Terminal
                    InstanceDetailTab.LOGS -> L4DIcons.ViewList
                    InstanceDetailTab.SCREENSHOTS -> L4DIcons.Screenshot
                }
                val interaction = remember { MutableInteractionSource() }
                val hovered by interaction.collectIsHoveredAsState()

                val tabBg by androidx.compose.animation.animateColorAsState(
                    targetValue = when {
                        active -> L4DColors.Accent.copy(alpha = 0.18f)
                        hovered && !consoleLocked -> L4DColors.SurfaceHover
                        else -> Color.Transparent
                    },
                    animationSpec = androidx.compose.animation.core.tween(style.animMs(130)),
                    label = "instance_tab_bg",
                )
                val tabBorder by androidx.compose.animation.animateColorAsState(
                    targetValue = if (active) L4DColors.Accent else if (hovered && !consoleLocked) L4DColors.Border else Color.Transparent,
                    animationSpec = androidx.compose.animation.core.tween(style.animMs(130)),
                    label = "instance_tab_border",
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier
                        .heightIn(min = if (isNarrow) 40.dp else 34.dp)
                        .clip(tabShape)
                        .background(tabBg)
                        .border(
                            width = 1.dp,
                            color = tabBorder,
                            shape = tabShape,
                        )
                        .hoverable(interaction)
                        .clickable(enabled = !consoleLocked || tab == InstanceDetailTab.CONSOLE) {
                            scopedBrowserType = null
                            onSelectTab(tab)
                        }
                        .pointerHoverIcon(if (!consoleLocked || tab == InstanceDetailTab.CONSOLE) PointerIcon.Hand else PointerIcon.Default)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = tabIcon,
                        contentDescription = null,
                        tint = if (active) L4DColors.AccentBright else L4DColors.TextSecondary,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = tabLabel,
                        color = if (active) L4DColors.TextPrimary else L4DColors.TextMenuIdle,
                        fontSize = (12.5f * style.fontScale).sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        softWrap = false,
                        maxLines = 1,
                    )
                    if (tab == InstanceDetailTab.CONSOLE && isRunning) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(L4DColors.StatusReady),
                        )
                    }
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = L4DColors.Border)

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
                    .background(L4DColors.StatusReady.copy(alpha = 0.14f))
                    .border(1.dp, L4DColors.StatusReady.copy(alpha = 0.45f), bannerShape)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = L4DIcons.Check,
                    contentDescription = null,
                    tint = L4DColors.StatusReady,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = uiState.statusMessage,
                    color = L4DColors.StatusReady,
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

    val isNarrow = com.moddy.moddylauncher.presentation.theme.LocalWindowLayout.current.isNarrow

    Column(modifier = Modifier.fillMaxSize()) {
        if (isNarrow) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(L4DColors.Background.copy(alpha = 0.4f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                val pillShape = RoundedCornerShape(10.dp)
                InstanceEditorSection.entries.forEach { section ->
                    val active = section == activeSection
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(pillShape)
                            .background(if (active) L4DColors.Accent else L4DColors.PanelBg)
                            .border(1.dp, if (active) L4DColors.Accent else L4DColors.Border, pillShape)
                            .clickable { activeSection = section }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = tr(section.titleKey),
                            color = if (active) com.moddy.moddylauncher.presentation.theme.contrastOn(L4DColors.Accent) else L4DColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            softWrap = false,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = L4DColors.Border)
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(14.dp),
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
        } else {
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // Left Settings Category Rail (Desktop unchanged)
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .width(220.dp)
                        .fillMaxHeight()
                        .background(L4DColors.Background.copy(alpha = 0.4f))
                        .padding(14.dp),
                ) {
                    Text(
                        text = tr("editor.sections_header").uppercase(),
                        color = L4DColors.TextDim,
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
                                InstanceEditorSection.IDENTITY -> L4DIcons.Edit
                                InstanceEditorSection.VERSION -> L4DIcons.Library
                                InstanceEditorSection.JAVA -> L4DIcons.Settings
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
                        .background(L4DColors.Border),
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
        }

        // Sticky Action Bar (Delete Confirmation + Cancel + Save Changes)
        HorizontalDivider(thickness = 1.dp, color = L4DColors.Border)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(L4DColors.SurfaceElevated)
                .padding(horizontal = 22.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (uiState.confirmingDeleteInstance) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    L4DButton(
                        text = tr("detail.confirm_delete"),
                        icon = L4DIcons.Delete,
                        variant = L4DButtonVariant.Danger,
                        onClick = onConfirmDeleteInstance,
                    )
                    L4DButton(
                        text = tr("common.cancel"),
                        variant = L4DButtonVariant.Secondary,
                        onClick = onCancelDeleteInstance,
                    )
                }
            } else {
                L4DButton(
                    text = tr("common.delete"),
                    icon = L4DIcons.Delete,
                    variant = L4DButtonVariant.Ghost,
                    enabled = !isRunning && !uiState.repairing && !uiState.updatingLoader,
                    onClick = onRequestDeleteInstance,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                L4DButton(
                    text = tr("common.cancel"),
                    variant = L4DButtonVariant.Secondary,
                    onClick = onCancel,
                )
                L4DButton(
                    text = if (uiState.saving) tr("common.saving") else tr("common.save_changes"),
                    icon = L4DIcons.Check,
                    variant = L4DButtonVariant.Primary,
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
                L4DTextField(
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
                    L4DButton(
                        text = tr("detail.open_folder"),
                        icon = L4DIcons.Folder,
                        variant = L4DButtonVariant.Secondary,
                        onClick = onOpenInstanceFolder,
                        modifier = Modifier.weight(1f),
                    )
                    L4DButton(
                        text = if (uiState.repairing) tr("repair.in_progress") else tr("repair.button"),
                        icon = L4DIcons.Refresh,
                        variant = L4DButtonVariant.Secondary,
                        enabled = !isRunning && !isDownloading && !uiState.repairing && !uiState.updatingLoader,
                        onClick = onRepairInstance,
                        modifier = Modifier.weight(1f),
                    )
                    L4DButton(
                        text = tr("detail.duplicate"),
                        icon = L4DIcons.Copy,
                        variant = L4DButtonVariant.Secondary,
                        enabled = !uiState.busyAction && !isRunning,
                        onClick = onDuplicateInstance,
                        modifier = Modifier.weight(1f),
                    )
                    L4DButton(
                        text = tr("detail.export_instance"),
                        icon = L4DIcons.Upload,
                        variant = L4DButtonVariant.Secondary,
                        enabled = !uiState.busyAction,
                        onClick = onExportMrpack,
                        modifier = Modifier.weight(1.2f),
                    )
                }

                // Per-Instance Sandbox Mode toggle (automatically enabled for imported instances)
                val sandboxCardShape = RoundedCornerShape(L4DTheme.style.inputCornerRadiusDp.dp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(sandboxCardShape)
                        .background(L4DColors.InputBg)
                        .border(
                            width = 1.dp,
                            color = if (uiState.sandboxEnabled) L4DColors.StatusReady.copy(alpha = 0.55f) else L4DColors.Border,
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
                            imageVector = L4DIcons.Shield,
                            contentDescription = null,
                            tint = if (uiState.sandboxEnabled) L4DColors.StatusReady else L4DColors.TextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                        Column {
                            Text(
                                text = tr("instance_io.sandbox_toggle_title"),
                                color = L4DColors.TextPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = tr("instance_io.sandbox_toggle_desc"),
                                color = L4DColors.TextSecondary,
                                fontSize = 11.sp,
                            )
                        }
                    }
                    L4DBadge(
                        text = if (uiState.sandboxEnabled) tr("common.enabled") else tr("common.disabled"),
                        accentColor = if (uiState.sandboxEnabled) L4DColors.StatusReady else L4DColors.TextSecondary,
                    )
                }

                uiState.repairReport?.let { report ->
                    val shape = RoundedCornerShape(L4DTheme.style.inputCornerRadiusDp.dp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(L4DColors.InputBg)
                            .border(1.dp, L4DColors.Border, shape)
                            .padding(10.dp),
                    ) {
                        L4DBadge(
                            text = tr("repair.checked_badge", report.checkedFiles),
                            accentColor = L4DColors.Info,
                        )
                        L4DBadge(
                            text = tr("repair.repaired_badge", report.repairedFiles),
                            accentColor = if (report.repairedFiles > 0) L4DColors.Accent else L4DColors.StatusReady,
                        )
                        if (report.loaderRepaired) {
                            L4DBadge(
                                text = tr("repair.loader_ok"),
                                accentColor = L4DColors.StatusReady,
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

                L4DSegmentedChoice(
                    label = tr("detail.version_filter"),
                    options = uiState.availableVersionTypes.map { it.name to it.displayName },
                    selectedKey = uiState.versionFilter.name,
                    onSelect = { if (!baseMcLocked) onVersionFilterChange(it) },
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    L4DDropdown(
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
                val cardShape = RoundedCornerShape(L4DTheme.style.inputCornerRadiusDp.dp)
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
                            .background(L4DColors.InputBg)
                            .border(
                                width = 1.dp,
                                color = if (hasUpdate) L4DColors.Accent else L4DColors.Border,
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
                                    color = L4DColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (hasUpdate) {
                                    L4DBadge(text = tr("loader.update_badge"), accentColor = L4DColors.Accent)
                                }
                            }
                            Text(
                                text = tr("loader.update_mod_check_hint"),
                                color = L4DColors.TextSecondary,
                                fontSize = 11.5.sp,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        L4DButton(
                            text = if (uiState.updatingLoader) {
                                tr("loader.updating_button")
                            } else {
                                tr("loader.update_button")
                            },
                            icon = L4DIcons.Download,
                            variant = if (hasUpdate) L4DButtonVariant.Primary else L4DButtonVariant.Secondary,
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

                L4DDropdown(
                    label = tr("detail.java_exec"),
                    options = uiState.jreList,
                    selectedOption = uiState.javaExecutable,
                    onSelect = onJavaChange,
                )

                L4DTextField(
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
                    L4DTextField(
                        value = uiState.width,
                        onValueChange = onWidthChange,
                        label = "${tr("detail.resolution")} (W)",
                        placeholder = "Auto",
                        enabled = !uiState.fullWindow,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    L4DTextField(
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
                        .clip(RoundedCornerShape(L4DTheme.style.inputCornerRadiusDp.dp))
                        .background(L4DColors.InputBg)
                        .border(1.dp, L4DColors.Border, RoundedCornerShape(L4DTheme.style.inputCornerRadiusDp.dp))
                        .clickable { onToggleFullWindow(!uiState.fullWindow) }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = tr("detail.fullscreen"),
                        color = L4DColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Switch(
                        checked = uiState.fullWindow,
                        onCheckedChange = onToggleFullWindow,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = L4DColors.TextPrimary,
                            checkedTrackColor = L4DColors.Accent,
                            uncheckedThumbColor = L4DColors.TextSecondary,
                            uncheckedTrackColor = L4DColors.SurfaceElevated,
                            uncheckedBorderColor = L4DColors.BorderStrong,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun PostLoaderUpdateModal(
    summary: PostLoaderUpdateSummary,
    onUpdateItem: (PendingResourceUpdate) -> Unit,
    onUpdateAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val modalShape = RoundedCornerShape(L4DTheme.style.panelCornerRadiusDp.dp)
    val rowShape = RoundedCornerShape(L4DTheme.style.inputCornerRadiusDp.dp)
    val remainingCount = summary.pendingUpdates.count { it.fileName !in summary.updatedFileNames }

    Dialog(onDismissRequest = { if (!summary.updatingAll) onDismiss() }) {
        Column(
            modifier = Modifier
                .widthIn(min = 480.dp, max = 600.dp)
                .heightIn(max = 580.dp)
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("loader.post_update_title"),
                        color = L4DColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "${summary.loaderName}: ${summary.previousVersion} → ${summary.newVersion}",
                        color = L4DColors.StatusReady,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(L4DColors.SurfaceElevated)
                        .clickable(enabled = !summary.updatingAll, onClick = onDismiss)
                        .pointerHoverIcon(if (summary.updatingAll) PointerIcon.Default else PointerIcon.Hand),
                ) {
                    Icon(
                        imageVector = L4DIcons.Close,
                        contentDescription = tr("common.close"),
                        tint = L4DColors.TextSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(thickness = 1.dp, color = L4DColors.Border)
            Spacer(Modifier.height(14.dp))

            if (summary.checkingResources || summary.updatingAll) {
                LinearProgressIndicator(
                    color = L4DColors.Accent,
                    trackColor = L4DColors.SurfaceElevated,
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                )
                Spacer(Modifier.height(10.dp))
            }

            if (!summary.error.isNullOrBlank()) {
                EditorInlineErrorBanner(summary.error)
                Spacer(Modifier.height(10.dp))
            }

            when {
                summary.checkingResources -> {
                    Text(
                        text = tr("loader.post_update_checking"),
                        color = L4DColors.TextSecondary,
                        fontSize = 12.5.sp,
                    )
                }

                summary.pendingUpdates.isEmpty() -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(rowShape)
                            .background(L4DColors.StatusReady.copy(alpha = 0.14f))
                            .border(1.dp, L4DColors.StatusReady.copy(alpha = 0.45f), rowShape)
                            .padding(14.dp),
                    ) {
                        Icon(
                            imageVector = L4DIcons.Check,
                            contentDescription = null,
                            tint = L4DColors.StatusReady,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = tr("loader.post_update_all_current"),
                            color = L4DColors.TextPrimary,
                            fontSize = 12.5.sp,
                        )
                    }
                }

                else -> {
                    Text(
                        text = tr("loader.post_update_found", summary.pendingUpdates.size),
                        color = L4DColors.TextSecondary,
                        fontSize = 12.sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth(),
                    ) {
                        items(summary.pendingUpdates, key = { "${it.resourceType.name}:${it.fileName}" }) { item ->
                            val isUpdated = item.fileName in summary.updatedFileNames
                            val isUpdating = item.fileName in summary.updatingFileNames
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(rowShape)
                                    .background(L4DColors.SurfaceElevated)
                                    .border(1.dp, L4DColors.Border, rowShape)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = item.displayName,
                                            color = L4DColors.TextPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        L4DBadge(
                                            text = if (item.resourceType == ResourceType.MOD) tr("detail.cat_mods") else tr("detail.cat_resourcepacks"),
                                            accentColor = L4DColors.Info,
                                        )
                                    }
                                    Text(
                                        text = "→ ${item.latestVersionNumber} (${item.latestFileName})",
                                        color = L4DColors.AccentBright,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                if (isUpdated) {
                                    L4DBadge(text = tr("loader.post_update_done_badge"), accentColor = L4DColors.StatusReady)
                                } else {
                                    L4DButton(
                                        text = if (isUpdating) tr("common.loading") else tr("common.update"),
                                        variant = L4DButtonVariant.Secondary,
                                        enabled = !isUpdating && !summary.updatingAll,
                                        onClick = { onUpdateItem(item) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                modifier = Modifier.fillMaxWidth(),
            ) {
                L4DButton(
                    text = if (remainingCount > 0) tr("loader.post_update_skip") else tr("common.close"),
                    variant = L4DButtonVariant.Secondary,
                    enabled = !summary.updatingAll,
                    onClick = onDismiss,
                )
                if (remainingCount > 0 && !summary.checkingResources) {
                    L4DButton(
                        text = if (summary.updatingAll) {
                            tr("common.loading")
                        } else {
                            tr("loader.post_update_all_button", remainingCount)
                        },
                        icon = L4DIcons.Download,
                        variant = L4DButtonVariant.Primary,
                        enabled = !summary.updatingAll,
                        onClick = onUpdateAll,
                    )
                }
            }
        }
    }
}

@Composable
private fun InstanceResourcesSection(
    uiState: InstanceDetailUiState,
    onSelectCategory: (InstanceResourceCategory) -> Unit,
    onToggleResource: (String) -> Unit,
    onUpdateResource: (String) -> Unit,
    onUpdateAllResources: () -> Unit,
    onDeleteResource: (String) -> Unit,
    onOpenFolder: () -> Unit,
    onRefresh: () -> Unit,
    onOpenCatalog: () -> Unit,
    onRequestDeleteWorld: (String) -> Unit,
    onCancelDeleteWorld: () -> Unit,
    onConfirmDeleteWorld: (String) -> Unit,
) {
    val catShape = RoundedCornerShape(L4DTheme.style.buttonCornerRadiusDp.coerceAtMost(12f).dp)
    val isCompact = com.moddy.moddylauncher.presentation.theme.LocalWindowLayout.current.isCompact
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isCompact) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
        ) {
            InstanceResourceCategory.entries.forEach { category ->
                val active = category == uiState.resourceCategory
                val catLabel = when (category) {
                    InstanceResourceCategory.MODS -> tr("detail.cat_mods")
                    InstanceResourceCategory.SHADERS -> tr("detail.cat_shaders")
                    InstanceResourceCategory.RESOURCE_PACKS -> tr("detail.cat_resourcepacks")
                    InstanceResourceCategory.DATAPACKS -> tr("detail.cat_datapacks")
                    InstanceResourceCategory.WORLDS -> tr("detail.cat_worlds")
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .then(if (isCompact) Modifier.heightIn(min = 38.dp) else Modifier.weight(1f))
                        .clip(catShape)
                        .background(if (active) L4DColors.Accent.copy(alpha = 0.22f) else L4DColors.InputBg)
                        .border(
                            width = 1.dp,
                            color = if (active) L4DColors.Accent else L4DColors.Border,
                            shape = catShape,
                        )
                        .clickable { onSelectCategory(category) }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .padding(horizontal = if (isCompact) 12.dp else 2.dp, vertical = if (isCompact) 8.dp else 6.dp),
                ) {
                    Text(
                        text = if (isCompact) catLabel else catLabel.uppercase(),
                        color = if (active) L4DColors.AccentBright else L4DColors.TextMenuIdle,
                        fontSize = if (isCompact) 12.sp else 9.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                        letterSpacing = if (isCompact) 0.sp else 0.3.sp,
                        softWrap = false,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        val count = if (uiState.resourceCategory == InstanceResourceCategory.WORLDS) {
            uiState.worlds.size
        } else {
            uiState.installedResources.size
        }
        val activeCatLabel = when (uiState.resourceCategory) {
            InstanceResourceCategory.MODS -> tr("detail.cat_mods")
            InstanceResourceCategory.SHADERS -> tr("detail.cat_shaders")
            InstanceResourceCategory.RESOURCE_PACKS -> tr("detail.cat_resourcepacks")
            InstanceResourceCategory.DATAPACKS -> tr("detail.cat_datapacks")
            InstanceResourceCategory.WORLDS -> tr("detail.cat_worlds")
        }

        val actionButtons: @Composable () -> Unit = {
            if (uiState.resourceCategory != InstanceResourceCategory.WORLDS && uiState.installedResources.isNotEmpty()) {
                L4DButton(
                    text = if (uiState.updatingAll) tr("common.loading") else tr("common.update_all"),
                    icon = L4DIcons.Refresh,
                    variant = L4DButtonVariant.Secondary,
                    enabled = !uiState.updatingAll && uiState.updatingFileName == null,
                    onClick = onUpdateAllResources,
                )
            } else {
                L4DButton(
                    text = tr("common.refresh"),
                    icon = L4DIcons.Refresh,
                    variant = L4DButtonVariant.Ghost,
                    onClick = onRefresh,
                )
            }
            L4DButton(
                text = tr("common.folder"),
                icon = L4DIcons.Folder,
                variant = L4DButtonVariant.Secondary,
                onClick = onOpenFolder,
            )
            if (uiState.resourceCategory != InstanceResourceCategory.WORLDS) {
                L4DButton(
                    text = tr("common.add"),
                    icon = L4DIcons.Add,
                    variant = L4DButtonVariant.Primary,
                    onClick = onOpenCatalog,
                )
            }
        }

        if (isCompact) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "${activeCatLabel.uppercase()} ($count)",
                    color = L4DColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                ) {
                    actionButtons()
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${activeCatLabel.uppercase()} ($count)",
                    color = L4DColors.TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.3.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    actionButtons()
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (uiState.resourceCategory == InstanceResourceCategory.WORLDS) {
            InstanceWorldsList(
                worlds = uiState.worlds,
                iconKey = uiState.iconKey,
                pendingDeleteWorld = uiState.pendingDeleteWorld,
                onRequestDelete = onRequestDeleteWorld,
                onCancelDelete = onCancelDeleteWorld,
                onConfirmDelete = onConfirmDeleteWorld,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        } else {
            InstanceInstalledFilesList(
                categoryTitle = uiState.resourceCategory.title,
                items = uiState.installedResources,
                updatingFileName = uiState.updatingFileName,
                updatingAll = uiState.updatingAll,
                onToggle = onToggleResource,
                onUpdate = onUpdateResource,
                onDelete = onDeleteResource,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun InstanceLogsSection(
    uiState: InstanceDetailUiState,
    onSelectLogFile: (String) -> Unit,
    onFilterChange: (String) -> Unit,
    onCopyLog: () -> Unit,
    onRefresh: () -> Unit,
    onOpenFolder: () -> Unit,
) {
    val isCompact = com.moddy.moddylauncher.presentation.theme.LocalWindowLayout.current.isCompact
    Column(modifier = Modifier.fillMaxSize()) {
        if (isCompact) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (uiState.logFiles.isNotEmpty()) {
                    val selectedLabel = uiState.logFiles.find { it.path == uiState.selectedLogPath }?.name
                        ?: uiState.logFiles.first().name
                    L4DDropdown(
                        label = tr("mobile.select_log_file"),
                        options = uiState.logFiles.map { it.name },
                        selectedOption = selectedLabel,
                        onSelect = { chosenName ->
                            uiState.logFiles.find { it.name == chosenName }?.let { onSelectLogFile(it.path) }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                L4DTextField(
                    value = uiState.logFilterQuery,
                    onValueChange = onFilterChange,
                    label = tr("common.search"),
                    placeholder = "ERROR, WARN, Exception...",
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    L4DButton(
                        text = tr("common.copy"),
                        icon = L4DIcons.Copy,
                        variant = L4DButtonVariant.Secondary,
                        enabled = uiState.logContent.isNotBlank(),
                        onClick = onCopyLog,
                        modifier = Modifier.weight(1f),
                    )
                    L4DButton(
                        text = tr("common.folder"),
                        icon = L4DIcons.Folder,
                        variant = L4DButtonVariant.Secondary,
                        onClick = onOpenFolder,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (uiState.logFiles.isNotEmpty()) {
                    val selectedLabel = uiState.logFiles.find { it.path == uiState.selectedLogPath }?.name
                        ?: uiState.logFiles.first().name
                    L4DDropdown(
                        label = tr("mobile.select_log_file"),
                        options = uiState.logFiles.map { it.name },
                        selectedOption = selectedLabel,
                        onSelect = { chosenName ->
                            uiState.logFiles.find { it.name == chosenName }?.let { onSelectLogFile(it.path) }
                        },
                        modifier = Modifier.weight(1.1f),
                    )
                }

                L4DTextField(
                    value = uiState.logFilterQuery,
                    onValueChange = onFilterChange,
                    label = tr("common.search"),
                    placeholder = "ERROR, WARN, Exception...",
                    modifier = Modifier.weight(1f),
                )

                L4DButton(
                    text = tr("common.copy"),
                    icon = L4DIcons.Copy,
                    variant = L4DButtonVariant.Secondary,
                    enabled = uiState.logContent.isNotBlank(),
                    onClick = onCopyLog,
                )
                L4DButton(
                    text = tr("common.folder"),
                    icon = L4DIcons.Folder,
                    variant = L4DButtonVariant.Ghost,
                    onClick = onOpenFolder,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        if (uiState.logFiles.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(3.dp))
                    .background(L4DColors.InputBg)
                    .border(1.dp, L4DColors.Border, RoundedCornerShape(3.dp)),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = tr("console.empty_title"),
                        color = L4DColors.TextDim,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    L4DButton(
                        text = tr("common.refresh"),
                        icon = L4DIcons.Refresh,
                        variant = L4DButtonVariant.Secondary,
                        onClick = onRefresh,
                    )
                }
            }
        } else {
            val scrollState = rememberScrollState()
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(3.dp))
                    .background(L4DColors.InputBg)
                    .border(1.dp, L4DColors.Border, RoundedCornerShape(3.dp))
                    .padding(12.dp)
                    .verticalScroll(scrollState),
            ) {
                SelectionContainer {
                    Text(
                        text = uiState.filteredLogContent,
                        color = L4DColors.TextPrimary.copy(alpha = 0.9f),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 16.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun InstanceScreenshotsSection(
    uiState: InstanceDetailUiState,
    onOpenScreenshot: (String) -> Unit,
    onDeleteScreenshot: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenFolder: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "GALERIA DE CAPTURAS (${uiState.screenshots.size})",
                color = L4DColors.TextSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.3.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                L4DButton(
                    text = "Recargar",
                    icon = L4DIcons.Refresh,
                    variant = L4DButtonVariant.Ghost,
                    onClick = onRefresh,
                )
                L4DButton(
                    text = "Abrir carpeta",
                    icon = L4DIcons.Folder,
                    variant = L4DButtonVariant.Secondary,
                    onClick = onOpenFolder,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        if (uiState.screenshots.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(3.dp))
                    .background(L4DColors.InputBg)
                    .border(1.dp, L4DColors.Border, RoundedCornerShape(3.dp)),
            ) {
                Text(
                    text = "NO HAY CAPTURAS (USA F2 DENTRO DE MINECRAFT)",
                    color = L4DColors.TextDim,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.2.sp,
                )
            }
        } else {
            val rows = uiState.screenshots.chunked(3)
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                items(rows, key = { r -> r.joinToString("|") { it.fileName } }) { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        row.forEach { shot ->
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(L4DColors.InputBg)
                                    .border(1.dp, L4DColors.Border, RoundedCornerShape(3.dp))
                                    .clickable { onOpenScreenshot(shot.absolutePath) }
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .padding(6.dp),
                            ) {
                                LocalFileBitmap(
                                    filePath = shot.absolutePath,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 10f)
                                        .clip(RoundedCornerShape(2.dp)),
                                    fallback = {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(16f / 10f)
                                                .background(L4DColors.SurfaceElevated),
                                        ) {
                                            Icon(
                                                imageVector = L4DIcons.Screenshot,
                                                contentDescription = null,
                                                tint = L4DColors.TextDim,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    },
                                )
                                Spacer(Modifier.height(5.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = shot.fileName,
                                        color = L4DColors.TextSecondary,
                                        fontSize = 9.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(
                                        imageVector = L4DIcons.Delete,
                                        contentDescription = "Eliminar captura",
                                        tint = L4DColors.DangerBright,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable { onDeleteScreenshot(shot.fileName) }
                                            .pointerHoverIcon(PointerIcon.Hand),
                                    )
                                }
                            }
                        }
                        repeat(3 - row.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InstanceInstalledFilesList(
    categoryTitle: String,
    items: List<InstalledModFile>,
    updatingFileName: String?,
    updatingAll: Boolean,
    onToggle: (String) -> Unit,
    onUpdate: (String) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) {
        Box(contentAlignment = Alignment.Center, modifier = modifier) {
            Text(
                text = "NO HAY ${categoryTitle.uppercase()} INSTALADOS EN ESTA INSTANCIA",
                color = L4DColors.TextDim,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.2.sp,
            )
        }
        return
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier,
    ) {
        items(items, key = { it.fileName }) { file ->
            val isUpdating = updatingFileName == file.fileName
            val cardShape = RoundedCornerShape(L4DTheme.style.inputCornerRadiusDp.dp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(if (file.enabled) L4DColors.PanelBg else L4DColors.InputBg)
                    .border(1.dp, L4DColors.Border, cardShape)
                    .padding(10.dp),
            ) {
                com.moddy.moddylauncher.presentation.components.RemoteResourceLogo(
                    url = file.iconUrl,
                    fallbackLetter = file.displayName,
                    modifier = Modifier.size(44.dp),
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = file.displayName,
                            color = if (file.enabled) L4DColors.TextPrimary else L4DColors.TextDim,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (file.author.isNotBlank()) {
                            Text(
                                text = "by ${file.author}",
                                color = L4DColors.TextDim,
                                fontSize = 11.sp,
                                maxLines = 1,
                            )
                        }
                        if (file.versionNumber.isNotBlank()) {
                            L4DBadge(
                                text = file.versionNumber,
                                accentColor = L4DColors.AccentBright,
                            )
                        }
                        file.platform?.let { plat ->
                            L4DBadge(
                                text = plat.displayName,
                                accentColor = L4DColors.Info,
                            )
                        }
                    }

                    if (file.description.isNotBlank()) {
                        Text(
                            text = file.description,
                            color = if (file.enabled) L4DColors.TextSecondary else L4DColors.TextDim,
                            fontSize = 11.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Text(
                        text = "${file.fileName}  •  ${ByteFormatter.format(file.sizeBytes)}  •  ${if (file.enabled) "ACTIVO" else "DESACTIVADO"}",
                        color = if (file.enabled) L4DColors.StatusReady else L4DColors.TextDim,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    L4DButton(
                        text = if (isUpdating) "..." else "Actualizar",
                        icon = L4DIcons.Refresh,
                        variant = L4DButtonVariant.Secondary,
                        enabled = !updatingAll && updatingFileName == null,
                        onClick = { onUpdate(file.fileName) },
                    )
                    Switch(
                        checked = file.enabled,
                        onCheckedChange = { onToggle(file.fileName) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = L4DColors.Background,
                            checkedTrackColor = L4DColors.Accent,
                            uncheckedThumbColor = L4DColors.TextSecondary,
                            uncheckedTrackColor = L4DColors.SurfaceElevated,
                        ),
                    )
                    Icon(
                        imageVector = L4DIcons.Delete,
                        contentDescription = "Eliminar",
                        tint = L4DColors.DangerBright,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onDelete(file.fileName) }
                            .pointerHoverIcon(PointerIcon.Hand),
                    )
                }
            }
        }
    }
}

@Composable
private fun InstanceWorldsList(
    worlds: List<InstanceWorldInfo>,
    iconKey: String,
    pendingDeleteWorld: String?,
    onRequestDelete: (String) -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (worlds.isEmpty()) {
        Box(contentAlignment = Alignment.Center, modifier = modifier) {
            Text(
                text = "NO HAY MUNDOS GUARDADOS EN ESTA INSTANCIA",
                color = L4DColors.TextDim,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.2.sp,
            )
        }
        return
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier,
    ) {
        items(worlds, key = { it.folderName }) { world ->
            val confirming = pendingDeleteWorld == world.folderName
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(3.dp))
                    .background(L4DColors.InputBg)
                    .border(1.dp, L4DColors.Border, RoundedCornerShape(3.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    LocalFileBitmap(
                        filePath = world.iconPath,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .border(1.dp, L4DColors.BorderStrong, RoundedCornerShape(2.dp)),
                        fallback = {
                            InstanceIconImage(
                                iconKey = iconKey,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(L4DTheme.style.buttonCornerRadiusDp.dp)),
                            )
                        },
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = world.displayName,
                            color = L4DColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${ByteFormatter.format(world.sizeBytes)}  •  ${formatShortDate(world.lastPlayedMillis)}",
                            color = L4DColors.TextSecondary,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }

                if (confirming) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        L4DButton(
                            text = "Eliminar",
                            variant = L4DButtonVariant.Danger,
                            onClick = { onConfirmDelete(world.folderName) },
                        )
                        L4DButton(
                            text = "No",
                            variant = L4DButtonVariant.Secondary,
                            onClick = onCancelDelete,
                        )
                    }
                } else {
                    Icon(
                        imageVector = L4DIcons.Delete,
                        contentDescription = "Eliminar mundo",
                        tint = L4DColors.DangerBright,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onRequestDelete(world.folderName) }
                            .pointerHoverIcon(PointerIcon.Hand),
                    )
                }
            }
        }
    }
}

private fun formatShortDate(millis: Long): String {
    if (millis <= 0L) return "Sin fecha"
    return SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(millis))
}

@Composable
private fun ExportInstanceWarningDialog(
    instanceName: String,
    selectedFormat: InstanceExportFormat,
    onSelectFormat: (InstanceExportFormat) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val style = L4DTheme.style
    val modalShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
    val boxShape = RoundedCornerShape(style.inputCornerRadiusDp.dp)

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .width(500.dp)
                .clip(modalShape)
                .background(L4DColors.PanelBg)
                .border(1.dp, L4DColors.BorderStrong, modalShape)
                .padding(22.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = L4DIcons.Shield,
                    contentDescription = null,
                    tint = L4DColors.AccentBright,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = tr("instance_io.export_warning_title", instanceName),
                    color = L4DColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            // Security Warning Card
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(boxShape)
                    .background(L4DColors.Danger.copy(alpha = 0.12f))
                    .border(1.dp, L4DColors.Danger.copy(alpha = 0.5f), boxShape)
                    .padding(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = L4DIcons.Warning,
                        contentDescription = null,
                        tint = L4DColors.DangerBright,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = tr("instance_io.export_security_heading"),
                        color = L4DColors.DangerBright,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = tr("instance_io.export_security_body"),
                    color = L4DColors.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
            }

            // Format Selector (Full Instance Archive vs Modrinth .mrpack)
            Text(
                text = tr("instance_io.export_format_label").uppercase(),
                color = L4DColors.TextSecondary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                listOf(
                    InstanceExportFormat.MODDY_ARCHIVE to ("instance_io.format_full_title" to "instance_io.format_full_desc"),
                    InstanceExportFormat.MRPACK to ("instance_io.format_mrpack_title" to "instance_io.format_mrpack_desc"),
                ).forEach { (fmt, keys) ->
                    val active = fmt == selectedFormat
                    Column(
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(boxShape)
                            .background(if (active) L4DColors.Accent.copy(alpha = 0.18f) else L4DColors.SurfaceElevated)
                            .border(1.dp, if (active) L4DColors.Accent else L4DColors.Border, boxShape)
                            .clickable { onSelectFormat(fmt) }
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(12.dp),
                    ) {
                        Text(
                            text = tr(keys.first),
                            color = if (active) L4DColors.AccentBright else L4DColors.TextPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = tr(keys.second),
                            color = L4DColors.TextSecondary,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth(),
            ) {
                L4DButton(
                    text = tr("common.cancel"),
                    variant = L4DButtonVariant.Secondary,
                    onClick = onDismiss,
                )
                Spacer(Modifier.width(8.dp))
                L4DButton(
                    text = tr("instance_io.export_continue"),
                    icon = L4DIcons.Upload,
                    variant = L4DButtonVariant.Primary,
                    onClick = onConfirm,
                )
            }
        }
    }
}
