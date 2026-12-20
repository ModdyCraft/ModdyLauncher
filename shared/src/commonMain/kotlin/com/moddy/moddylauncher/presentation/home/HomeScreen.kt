package com.moddy.moddylauncher.presentation.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ContextMenuArea
import androidx.compose.foundation.ContextMenuItem
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.util.ByteFormatter
import com.moddy.moddylauncher.domain.model.CatalogFilterPreset
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstanceCreatePreset
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.InstanceDiskSummary
import com.moddy.moddylauncher.domain.model.InstancePlayStats
import com.moddy.moddylauncher.domain.model.InstanceViewMode
import com.moddy.moddylauncher.domain.model.MicrosoftAuthStep
import com.moddy.moddylauncher.domain.model.MinecraftAccount
import com.moddy.moddylauncher.domain.model.RecentWorldInfo
import com.moddy.moddylauncher.domain.usecase.PlaytimeFormatter
import com.moddy.moddylauncher.presentation.auth.MicrosoftAuthSection
import com.moddy.moddylauncher.presentation.components.DownloadNotificationHud
import com.moddy.moddylauncher.presentation.components.L4DBackground
import com.moddy.moddylauncher.presentation.components.L4DBadge
import com.moddy.moddylauncher.presentation.components.L4DButton
import com.moddy.moddylauncher.presentation.components.L4DButtonVariant
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.components.L4DMenuItem
import com.moddy.moddylauncher.presentation.components.L4DPanel
import com.moddy.moddylauncher.presentation.components.L4DTextField
import com.moddy.moddylauncher.presentation.components.LocalFileBitmap
import com.moddy.moddylauncher.presentation.components.RemoteResourceLogo
import com.moddy.moddylauncher.presentation.components.drawableForInstanceIcon
import com.moddy.moddylauncher.presentation.components.loaderAccentColor
import com.moddy.moddylauncher.presentation.components.openUrlInSystemBrowser
import com.moddy.moddylauncher.presentation.components.epic.EpicDiscoverHub
import com.moddy.moddylauncher.presentation.components.epic.EpicLibraryScreen
import com.moddy.moddylauncher.presentation.components.epic.EpicNavSection
import com.moddy.moddylauncher.presentation.components.epic.EpicSidebar
import com.moddy.moddylauncher.presentation.components.epic.EpicTopBar
import com.moddy.moddylauncher.presentation.components.epic.LocalWindowFrameController
import com.moddy.moddylauncher.presentation.console.ConsoleDialog
import com.moddy.moddylauncher.presentation.downloads.DownloadsPanel
import com.moddy.moddylauncher.presentation.instance.InstanceDetailPanel
import com.moddy.moddylauncher.presentation.instance.InstanceEditorPanel
import com.moddy.moddylauncher.presentation.mods.ModsPanel
import com.moddy.moddylauncher.presentation.settings.SettingsPanel
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.L4DTheme
import com.moddy.moddylauncher.presentation.theme.tr
import moddylauncher.shared.generated.resources.INSTANCE_DEFAULT
import moddylauncher.shared.generated.resources.Res
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.viewmodel.koinViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    onExitApp: () -> Unit,
    viewModel: HomeViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    HomeScreenContent(
        uiState = uiState,
        onOpenPlay = { viewModel.openPanel(MenuPanel.Play) },
        onOpenResources = { viewModel.openPanel(MenuPanel.Resources(null)) },
        onOpenBrowseModpacks = { query ->
            viewModel.openResourcesWithPreset(
                CatalogFilterPreset(
                    resourceType = com.moddy.moddylauncher.domain.model.ResourceType.MODPACK,
                    initialQuery = query,
                ),
            )
        },
        onOpenDownloads = { viewModel.openPanel(MenuPanel.Downloads) },
        onOpenCreateInstance = { viewModel.openCreateInstance(null) },
        onImportMrpack = viewModel::importLocalMrpack,
        onOpenInstanceDetail = viewModel::openInstanceDetail,
        onDuplicateInstance = viewModel::duplicateInstance,
        onChangeViewMode = viewModel::setInstanceViewMode,
        onGlobalSearchChange = viewModel::onGlobalSearchChange,
        onSubmitGlobalSearch = viewModel::submitGlobalSearch,
        onSearchQueryChange = viewModel::onInstanceSearchChange,
        onLoaderFilterChange = viewModel::onInstanceLoaderFilterChange,
        onVersionFilterChange = viewModel::onInstanceVersionFilterChange,
        onStatusFilterChange = viewModel::onInstanceStatusFilterChange,
        onSortModeChange = viewModel::onInstanceSortModeChange,
        onClearInstanceFilters = viewModel::clearInstanceFilters,
        onCancelDownloadTask = viewModel::cancelDownloadTask,
        onRetryDownloadTask = viewModel::retryDownloadTask,
        onClearCompletedDownloads = viewModel::clearCompletedDownloads,
        onOpenSettings = { viewModel.openPanel(MenuPanel.Settings) },
        onOpenProfile = { viewModel.openPanel(MenuPanel.Profile) },
        onClosePanel = viewModel::closePanel,
        onLaunchInstance = viewModel::launchInstance,
        onPrepareInstance = viewModel::prepareInstanceOnly,
        onDismissNotification = viewModel::dismissDownloadNotification,
        onRequestDelete = viewModel::requestDeleteInstance,
        onCancelDelete = viewModel::cancelDeleteInstance,
        onConfirmDelete = viewModel::confirmDeleteInstance,
        onProfileInputChange = viewModel::onProfileInputChange,
        onAddOfflineAccount = viewModel::addOfflineAccount,
        onSwitchAccount = viewModel::switchAccount,
        onRemoveAccount = viewModel::removeAccount,
        onStartMicrosoftLogin = viewModel::startMicrosoftLoginInProfile,
        onCopyMsCode = viewModel::copyMsCode,
        onCancelMicrosoftLogin = viewModel::cancelMicrosoftLogin,
        onExitApp = onExitApp,
        createInstanceContent = { preset ->
            InstanceEditorPanel(
                instanceId = null,
                preset = preset,
                onCancel = viewModel::backToPlayHub,
                onSaved = viewModel::onInstanceCreated,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        instanceDetailContent = { instanceId ->
            InstanceDetailPanel(
                instanceId = instanceId,
                isReady = instanceId in uiState.readyInstanceIds,
                isDownloading = uiState.isDownloading,
                isRunning = uiState.consoleInstanceId == instanceId,
                onPlay = viewModel::launchInstance,
                onBack = viewModel::backToPlayHub,
                onOpenCatalogWithPreset = { preset -> viewModel.openResourcesWithPreset(preset) },
                onInstanceUpdated = viewModel::onInstanceDetailUpdated,
                onInstanceDuplicated = viewModel::onInstanceDuplicated,
                onInstanceDeleted = viewModel::onInstanceDetailDeleted,
                modifier = Modifier.fillMaxSize(),
            )
        },
        resourcesContent = { preset ->
            ModsPanel(
                filterPreset = preset,
                onOpenSettings = { viewModel.openPanel(MenuPanel.Settings) },
                onCreateCompatibleInstance = { createPreset -> viewModel.openCreateInstance(createPreset) },
                onModpackInstanceCreated = viewModel::onModpackInstanceCreated,
                onClose = viewModel::closePanel,
                modifier = Modifier.fillMaxSize(),
            )
        },
        settingsContent = {
            SettingsPanel(
                onClose = viewModel::closePanel,
                modifier = Modifier.fillMaxSize(),
            )
        },
    )

    uiState.consoleInstanceId?.let { runningId ->
        ConsoleDialog(
            instanceId = runningId,
            onCloseRequest = viewModel::closeConsole,
        )
    }
}

@Composable
fun HomeScreenContent(
    uiState: HomeUiState,
    onOpenPlay: () -> Unit,
    onOpenResources: () -> Unit,
    onOpenBrowseModpacks: (String) -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onOpenCreateInstance: () -> Unit,
    onImportMrpack: () -> Unit = {},
    onOpenInstanceDetail: (Int) -> Unit,
    onDuplicateInstance: (Int) -> Unit = {},
    onChangeViewMode: (InstanceViewMode) -> Unit,
    onGlobalSearchChange: (String) -> Unit = {},
    onSubmitGlobalSearch: (String) -> Unit = {},
    onSearchQueryChange: (String) -> Unit = {},
    onLoaderFilterChange: (ClientType?) -> Unit = {},
    onVersionFilterChange: (String?) -> Unit = {},
    onStatusFilterChange: (InstanceStatusFilter) -> Unit = {},
    onSortModeChange: (InstanceSortMode) -> Unit = {},
    onClearInstanceFilters: () -> Unit = {},
    onCancelDownloadTask: (String) -> Unit = {},
    onRetryDownloadTask: (String) -> Unit = {},
    onClearCompletedDownloads: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenProfile: () -> Unit,
    onClosePanel: () -> Unit,
    onLaunchInstance: (Int) -> Unit,
    onPrepareInstance: (Int) -> Unit,
    onDismissNotification: () -> Unit,
    onRequestDelete: (Int) -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: (Int) -> Unit,
    onProfileInputChange: (String) -> Unit,
    onAddOfflineAccount: () -> Unit,
    onSwitchAccount: (String) -> Unit = {},
    onRemoveAccount: (String) -> Unit = {},
    onStartMicrosoftLogin: () -> Unit = {},
    onCopyMsCode: (String) -> Unit = {},
    onCancelMicrosoftLogin: () -> Unit = {},
    onExitApp: () -> Unit,
    createInstanceContent: @Composable (preset: InstanceCreatePreset?) -> Unit = {},
    instanceDetailContent: @Composable (instanceId: Int) -> Unit = {},
    resourcesContent: @Composable (preset: CatalogFilterPreset?) -> Unit = {},
    settingsContent: @Composable () -> Unit = {},
) {
    val isModern = L4DTheme.isModern
    val selected = uiState.selectedInstance
    val showDim = uiState.activePanel != MenuPanel.Overview
    val isDownloading = uiState.isDownloading
    val selectedReady = selected != null && selected.id in uiState.readyInstanceIds
    val activeAccount = uiState.activeAccount

    // =========================================================================
    // MODERN MODE: Exact Epic Games Launcher Frame (Sidebar + Slim Top Bar + Stage)
    // =========================================================================
    if (isModern) {
        val activeSection = when (uiState.activePanel) {
            MenuPanel.Overview -> EpicNavSection.DISCOVER
            MenuPanel.Play,
            is MenuPanel.InstanceDetail,
            is MenuPanel.CreateInstance,
            -> EpicNavSection.LIBRARY
            is MenuPanel.Resources -> EpicNavSection.BROWSE
            MenuPanel.Downloads -> EpicNavSection.DOWNLOADS
            MenuPanel.Settings -> EpicNavSection.SETTINGS
            MenuPanel.Profile -> EpicNavSection.ACCOUNTS
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(L4DColors.Background),
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Fixed-width Persistent Epic Sidebar
                EpicSidebar(
                    activeSection = activeSection,
                    instanceCount = uiState.instances.size,
                    downloadState = uiState.downloadState,
                    activeDownloadCount = uiState.activeDownloadCount,
                    activeAccount = activeAccount,
                    fallbackUsername = uiState.username,
                    onSelectDiscover = onClosePanel,
                    onSelectLibrary = onOpenPlay,
                    onSelectBrowse = onOpenResources,
                    onSelectDownloads = onOpenDownloads,
                    onSelectSettings = onOpenSettings,
                    onSelectAccounts = onOpenProfile,
                )

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(L4DColors.Border),
                )

                // Right Column: Custom Slim Top Bar + Full-Bleed Screen Stage
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    EpicTopBar(
                        globalQuery = uiState.globalSearchQuery,
                        onGlobalQueryChange = onGlobalSearchChange,
                        onSubmitGlobalSearch = onSubmitGlobalSearch,
                        matchingInstances = uiState.globalSearchMatchingInstances,
                        onSelectInstance = onOpenInstanceDetail,
                        activeDownloadCount = uiState.activeDownloadCount,
                        onOpenDownloads = onOpenDownloads,
                        accounts = uiState.accounts,
                        activeAccount = activeAccount,
                        fallbackUsername = uiState.username,
                        onSwitchAccount = onSwitchAccount,
                        onOpenAccounts = onOpenProfile,
                        onOpenSettings = onOpenSettings,
                        onExitApp = onExitApp,
                    )

                    HorizontalDivider(thickness = 1.dp, color = L4DColors.Border)

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(L4DColors.Background),
                    ) {
                        AnimatedContent(
                            targetState = uiState.activePanel,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "epic_stage_transition",
                            modifier = Modifier.fillMaxSize(),
                        ) { panel ->
                            when (panel) {
                                MenuPanel.Overview -> EpicDiscoverHub(
                                    instances = uiState.instances,
                                    recentWorlds = uiState.recentWorlds,
                                    featuredModpacks = uiState.featuredModpacks,
                                    readyIds = uiState.readyInstanceIds,
                                    playStats = uiState.playStats,
                                    runningInstanceId = uiState.consoleInstanceId,
                                    isDownloading = isDownloading,
                                    onLaunchInstance = onLaunchInstance,
                                    onOpenInstanceDetail = onOpenInstanceDetail,
                                    onCreateInstance = onOpenCreateInstance,
                                    onImportMrpack = onImportMrpack,
                                    onOpenLibrary = onOpenPlay,
                                    onOpenBrowseModpacks = onOpenBrowseModpacks,
                                )

                                MenuPanel.Play -> EpicLibraryScreen(
                                    allInstancesCount = uiState.instances.size,
                                    instances = uiState.filteredInstances,
                                    availableVersions = uiState.availableInstanceVersions,
                                    searchQuery = uiState.instanceSearchQuery,
                                    loaderFilter = uiState.instanceLoaderFilter,
                                    versionFilter = uiState.instanceVersionFilter,
                                    statusFilter = uiState.instanceStatusFilter,
                                    sortMode = uiState.instanceSortMode,
                                    viewMode = uiState.instanceViewMode,
                                    readyIds = uiState.readyInstanceIds,
                                    diskSummaries = uiState.diskSummaries,
                                    playStats = uiState.playStats,
                                    runningInstanceId = uiState.consoleInstanceId,
                                    pendingDeleteId = uiState.pendingDeleteId,
                                    isDownloading = isDownloading,
                                    downloadingInstanceId = uiState.downloadState.instanceId,
                                    downloadProgress = uiState.downloadState.progress,
                                    statusMessage = uiState.hubStatusMessage,
                                    onSearchQueryChange = onSearchQueryChange,
                                    onLoaderFilterChange = onLoaderFilterChange,
                                    onVersionFilterChange = onVersionFilterChange,
                                    onStatusFilterChange = onStatusFilterChange,
                                    onSortModeChange = onSortModeChange,
                                    onClearFilters = onClearInstanceFilters,
                                    onChangeViewMode = onChangeViewMode,
                                    onOpenInstanceDetail = onOpenInstanceDetail,
                                    onLaunchInstance = onLaunchInstance,
                                    onPrepareInstance = onPrepareInstance,
                                    onDuplicateInstance = onDuplicateInstance,
                                    onRequestDelete = onRequestDelete,
                                    onCancelDelete = onCancelDelete,
                                    onConfirmDelete = onConfirmDelete,
                                    onCreateNew = onOpenCreateInstance,
                                    onImportMrpack = onImportMrpack,
                                )

                                MenuPanel.Downloads -> DownloadsPanel(
                                    tasks = uiState.downloadTasks,
                                    onCancelTask = onCancelDownloadTask,
                                    onRetryTask = onRetryDownloadTask,
                                    onClearCompleted = onClearCompletedDownloads,
                                    onClose = onClosePanel,
                                    modifier = Modifier.fillMaxSize(),
                                )

                                is MenuPanel.InstanceDetail -> Box(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 20.dp),
                                ) {
                                    instanceDetailContent(panel.instanceId)
                                }

                                is MenuPanel.CreateInstance -> Box(
                                    contentAlignment = Alignment.TopCenter,
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 20.dp),
                                ) {
                                    createInstanceContent(panel.preset)
                                }

                                is MenuPanel.Resources -> resourcesContent(panel.filterPreset)

                                MenuPanel.Settings -> settingsContent()

                                MenuPanel.Profile -> Box(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 20.dp),
                                ) {
                                    AccountsManagerPanel(
                                        accounts = uiState.accounts,
                                        activeAccount = uiState.activeAccount,
                                        msAuthStep = uiState.msAuthStep,
                                        msCodeCopied = uiState.msCodeCopied,
                                        offlineInput = uiState.profileInput,
                                        error = uiState.profileError,
                                        savedMessage = uiState.profileSavedMessage,
                                        onOfflineInputChange = onProfileInputChange,
                                        onAddOffline = onAddOfflineAccount,
                                        onSwitchAccount = onSwitchAccount,
                                        onRemoveAccount = onRemoveAccount,
                                        onStartMicrosoft = onStartMicrosoftLogin,
                                        onCopyMsCode = onCopyMsCode,
                                        onCancelMicrosoft = onCancelMicrosoftLogin,
                                        onClose = onClosePanel,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Floating In-App Download Toast (only when not already viewing Downloads)
            if (uiState.activePanel != MenuPanel.Downloads) {
                DownloadNotificationHud(
                    state = uiState.downloadState,
                    onDismiss = onDismissNotification,
                    onOpenDownloads = onOpenDownloads,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 20.dp, end = 24.dp),
                )
            }
        }
        return
    }

    // =========================================================================
    // OLD (LEGACY) MODE: Classic Left 4 Dead Atmospheric Split Menu
    // =========================================================================
    val chrome = LocalWindowFrameController.current
    L4DBackground(
        showMascotSilhouette = true,
        dimForOverlay = showDim,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Slim draggable window strip in custom-chrome mode so Old theme keeps window controls
            if (chrome.isCustomChrome) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(32.dp)
                        .background(L4DColors.PanelBg.copy(alpha = 0.92f)),
                ) {
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        chrome.draggableArea {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                            ) {
                                Text(
                                    text = "${tr("app.name").uppercase()}  v${AppConfig.APP_VERSION}",
                                    color = L4DColors.TextDim,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 1.4.sp,
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxHeight()) {
                        Icon(
                            imageVector = L4DIcons.Minimize,
                            contentDescription = "Minimize",
                            tint = L4DColors.TextSecondary,
                            modifier = Modifier
                                .size(32.dp)
                                .clickable(onClick = chrome.onMinimize)
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(9.dp),
                        )
                        Icon(
                            imageVector = L4DIcons.Maximize,
                            contentDescription = "Maximize",
                            tint = L4DColors.TextSecondary,
                            modifier = Modifier
                                .size(32.dp)
                                .clickable(onClick = chrome.onToggleMaximize)
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(9.dp),
                        )
                        Icon(
                            imageVector = L4DIcons.Close,
                            contentDescription = tr("common.close"),
                            tint = L4DColors.DangerBright,
                            modifier = Modifier
                                .size(32.dp)
                                .clickable(onClick = chrome.onClose)
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(9.dp),
                        )
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = L4DColors.Border.copy(alpha = 0.5f))
            }

            // Classic Left 4 Dead split menu over nocturnal fog
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 46.dp, vertical = 26.dp),
            ) {
                Column(
                    modifier = Modifier
                        .width(305.dp)
                        .fillMaxHeight(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(start = 15.dp)
                            .clickable(onClick = onClosePanel)
                            .pointerHoverIcon(PointerIcon.Hand),
                    ) {
                        val logoShape = RoundedCornerShape(3.dp)
                        Image(
                            painter = painterResource(Res.drawable.INSTANCE_DEFAULT),
                            contentDescription = "ModdyLauncher",
                            modifier = Modifier
                                .size(40.dp)
                                .clip(logoShape)
                                .border(1.dp, L4DColors.BorderStrong, logoShape),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = tr("app.brand"),
                                color = L4DColors.TextPrimary,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 4.5.sp,
                            )
                            Text(
                                text = tr("app.brand_sub"),
                                color = L4DColors.AccentBright,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 5.5.sp,
                            )
                        }
                    }

                    Spacer(Modifier.height(38.dp))

                    L4DMenuItem(
                        label = tr("menu.play"),
                        subtitle = when {
                            isDownloading -> "${tr("common.downloading")} ${(uiState.downloadState.progress * 100).toInt()}%"
                            uiState.instances.isEmpty() -> tr("menu.play_empty")
                            else -> tr("menu.play_count", uiState.instances.size)
                        },
                        icon = L4DIcons.Play,
                        isPrimary = true,
                        selected = uiState.activePanel == MenuPanel.Play ||
                            uiState.activePanel is MenuPanel.InstanceDetail ||
                            uiState.activePanel is MenuPanel.CreateInstance,
                        onClick = onOpenPlay,
                    )

                    Spacer(Modifier.height(10.dp))

                    L4DMenuItem(
                        label = tr("menu.additional_content"),
                        subtitle = tr("menu.additional_content_sub"),
                        icon = L4DIcons.Explore,
                        selected = uiState.activePanel is MenuPanel.Resources,
                        onClick = onOpenResources,
                    )

                    Spacer(Modifier.height(6.dp))

                    L4DMenuItem(
                        label = tr("menu.downloads"),
                        subtitle = if (uiState.activeDownloadCount > 0) {
                            tr("menu.downloads_active", uiState.activeDownloadCount)
                        } else {
                            null
                        },
                        icon = L4DIcons.Download,
                        badgeCount = uiState.activeDownloadCount,
                        selected = uiState.activePanel == MenuPanel.Downloads,
                        onClick = onOpenDownloads,
                    )

                    Spacer(Modifier.height(6.dp))

                    L4DMenuItem(
                        label = tr("menu.settings"),
                        icon = L4DIcons.Settings,
                        selected = uiState.activePanel == MenuPanel.Settings,
                        onClick = onOpenSettings,
                    )

                    Spacer(Modifier.height(6.dp))

                    L4DMenuItem(
                        label = tr("menu.accounts"),
                        subtitle = if (activeAccount?.isOfficial == true) {
                            "${uiState.username} • ${tr("common.official")}"
                        } else {
                            "${uiState.username} • ${tr("common.offline")}"
                        },
                        icon = L4DIcons.Account,
                        selected = uiState.activePanel == MenuPanel.Profile,
                        onClick = onOpenProfile,
                    )

                    Spacer(Modifier.weight(1f))

                    SidebarAccountCard(
                        account = activeAccount,
                        fallbackUsername = uiState.username,
                        onClick = onOpenProfile,
                        modifier = Modifier.padding(start = 15.dp, end = 10.dp),
                    )

                    Spacer(Modifier.height(12.dp))

                    HorizontalDivider(
                        thickness = 1.dp,
                        color = L4DColors.Border.copy(alpha = 0.6f),
                        modifier = Modifier.padding(start = 15.dp).width(200.dp),
                    )

                    Spacer(Modifier.height(8.dp))

                    L4DMenuItem(
                        label = tr("menu.exit"),
                        icon = L4DIcons.Power,
                        isDanger = true,
                        onClick = onExitApp,
                    )
                }

                Spacer(Modifier.width(34.dp))

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    AnimatedContent(
                        targetState = uiState.activePanel,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "l4d_panel_transition",
                        modifier = Modifier.fillMaxSize(),
                    ) { panel ->
                        when (panel) {
                            MenuPanel.Overview -> OverviewLobbyStage(
                                selectedInstance = selected,
                                playStats = selected?.let { uiState.playStats[it.id] },
                                isReady = selectedReady,
                                isDownloading = isDownloading,
                                onOpenPlayHub = onOpenPlay,
                                onOpenSelectedDetail = { selected?.let { onOpenInstanceDetail(it.id) } },
                                onLaunchSelected = { selected?.let { onLaunchInstance(it.id) } },
                                onCreateFirst = onOpenCreateInstance,
                            )

                            MenuPanel.Play -> PlayHubPanel(
                                recentWorlds = uiState.recentWorlds,
                                allInstancesCount = uiState.instances.size,
                                instances = uiState.filteredInstances,
                                searchQuery = uiState.instanceSearchQuery,
                                loaderFilter = uiState.instanceLoaderFilter,
                                sortMode = uiState.instanceSortMode,
                                readyIds = uiState.readyInstanceIds,
                                diskSummaries = uiState.diskSummaries,
                                playStats = uiState.playStats,
                                viewMode = uiState.instanceViewMode,
                                selectedId = selected?.id,
                                runningInstanceId = uiState.consoleInstanceId,
                                pendingDeleteId = uiState.pendingDeleteId,
                                isDownloading = isDownloading,
                                downloadingInstanceId = uiState.downloadState.instanceId,
                                downloadProgress = uiState.downloadState.progress,
                                statusMessage = uiState.hubStatusMessage,
                                onSearchQueryChange = onSearchQueryChange,
                                onLoaderFilterChange = onLoaderFilterChange,
                                onSortModeChange = onSortModeChange,
                                onClearFilters = onClearInstanceFilters,
                                onChangeViewMode = onChangeViewMode,
                                onOpenInstanceDetail = onOpenInstanceDetail,
                                onDuplicateInstance = onDuplicateInstance,
                                onPlayInstance = onLaunchInstance,
                                onPrepareInstance = onPrepareInstance,
                                onRequestDelete = onRequestDelete,
                                onCancelDelete = onCancelDelete,
                                onConfirmDelete = onConfirmDelete,
                                onCreateNew = onOpenCreateInstance,
                                onImportMrpack = onImportMrpack,
                                onClose = onClosePanel,
                            )

                            MenuPanel.Downloads -> DownloadsPanel(
                                tasks = uiState.downloadTasks,
                                onCancelTask = onCancelDownloadTask,
                                onRetryTask = onRetryDownloadTask,
                                onClearCompleted = onClearCompletedDownloads,
                                onClose = onClosePanel,
                                modifier = Modifier.fillMaxSize(),
                            )

                            is MenuPanel.InstanceDetail -> instanceDetailContent(panel.instanceId)

                            is MenuPanel.CreateInstance -> Box(
                                contentAlignment = Alignment.TopCenter,
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                createInstanceContent(panel.preset)
                            }

                            is MenuPanel.Resources -> resourcesContent(panel.filterPreset)

                            MenuPanel.Settings -> settingsContent()

                            MenuPanel.Profile -> AccountsManagerPanel(
                                accounts = uiState.accounts,
                                activeAccount = uiState.activeAccount,
                                msAuthStep = uiState.msAuthStep,
                                msCodeCopied = uiState.msCodeCopied,
                                offlineInput = uiState.profileInput,
                                error = uiState.profileError,
                                savedMessage = uiState.profileSavedMessage,
                                onOfflineInputChange = onProfileInputChange,
                                onAddOffline = onAddOfflineAccount,
                                onSwitchAccount = onSwitchAccount,
                                onRemoveAccount = onRemoveAccount,
                                onStartMicrosoft = onStartMicrosoftLogin,
                                onCopyMsCode = onCopyMsCode,
                                onCancelMicrosoft = onCancelMicrosoftLogin,
                                onClose = onClosePanel,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                thickness = 1.dp,
                color = L4DColors.Border.copy(alpha = 0.55f),
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .background(L4DColors.PanelBg.copy(alpha = 0.88f))
                    .padding(horizontal = 46.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (isDownloading) L4DColors.Accent else L4DColors.StatusReady),
                    )
                    Text(
                        text = tr("footer.player", uiState.username.uppercase()).uppercase(),
                        color = L4DColors.TextSecondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.2.sp,
                    )
                    L4DBadge(
                        text = if (activeAccount?.isOfficial == true) tr("common.official") else tr("common.offline"),
                        accentColor = if (activeAccount?.isOfficial == true) L4DColors.StatusReady else L4DColors.TextSecondary,
                    )
                    val luaBanner = L4DTheme.style.bannerText
                    if (luaBanner.isNotBlank()) {
                        L4DBadge(text = luaBanner, accentColor = L4DColors.AccentBright)
                    }
                }

                Text(
                    text = "${tr("app.name").uppercase()}  v${AppConfig.APP_VERSION}",
                    color = L4DColors.TextDim,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.2.sp,
                )
            }
        }

        DownloadNotificationHud(
            state = uiState.downloadState,
            onDismiss = onDismissNotification,
            onOpenDownloads = onOpenDownloads,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 48.dp, end = 24.dp),
        )
    }
}

@Composable
private fun SidebarAccountCard(
    account: MinecraftAccount?,
    fallbackUsername: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val name = account?.username ?: fallbackUsername
    val isOfficial = account?.isOfficial == true
    val cardShape = RoundedCornerShape(L4DTheme.style.inputCornerRadiusDp.dp)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(if (hovered) L4DColors.SurfaceHover.copy(alpha = 0.88f) else L4DColors.PanelBg.copy(alpha = 0.78f))
            .border(
                width = 1.dp,
                color = if (hovered) L4DColors.Accent.copy(alpha = 0.8f) else L4DColors.Border,
                shape = cardShape,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        RemoteResourceLogo(
            url = if (account != null && account.isOfficial) account.avatarUrl else null,
            fallbackLetter = name,
            modifier = Modifier.size(32.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                color = L4DColors.TextPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            L4DBadge(
                text = if (isOfficial) tr("account.microsoft_official") else tr("account.offline_mode"),
                accentColor = if (isOfficial) L4DColors.StatusReady else L4DColors.TextSecondary,
            )
        }
    }
}

@Composable
private fun OverviewLobbyStage(
    selectedInstance: InstanceData?,
    playStats: InstancePlayStats?,
    isReady: Boolean,
    isDownloading: Boolean,
    onOpenPlayHub: () -> Unit,
    onOpenSelectedDetail: () -> Unit,
    onLaunchSelected: () -> Unit,
    onCreateFirst: () -> Unit,
) {
    val heroShape = RoundedCornerShape(L4DTheme.style.panelCornerRadiusDp.dp)
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .width(410.dp)
                .clip(heroShape)
                .background(L4DColors.PanelBg.copy(alpha = 0.88f))
                .border(1.dp, L4DColors.BorderStrong.copy(alpha = 0.7f), heroShape)
                .padding(20.dp),
        ) {
            if (selectedInstance != null) {
                val clientType = ClientType.fromName(selectedInstance.clientFilter)
                val loaderTag = if (selectedInstance.loaderVersion.isNotBlank()) {
                    "${clientType.displayName} ${selectedInstance.loaderVersion}"
                } else {
                    clientType.displayName
                }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = tr("hero.active_instance").uppercase(),
                            color = L4DColors.Accent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 2.sp,
                        )
                        L4DBadge(
                            text = when {
                                isDownloading -> tr("common.downloading")
                                isReady -> tr("common.ready")
                                else -> tr("common.pending")
                            },
                            accentColor = when {
                                isDownloading -> L4DColors.AccentBright
                                isReady -> L4DColors.StatusReady
                                else -> L4DColors.TextDim
                            },
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenSelectedDetail)
                            .pointerHoverIcon(PointerIcon.Hand),
                    ) {
                        Image(
                            painter = painterResource(drawableForInstanceIcon(selectedInstance.iconKey)),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .border(1.dp, L4DColors.BorderStrong, RoundedCornerShape(3.dp)),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedInstance.instanceName,
                                color = L4DColors.TextPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                L4DBadge(text = "MC ${selectedInstance.version}", accentColor = L4DColors.Info)
                                L4DBadge(text = loaderTag, accentColor = loaderAccentColor(clientType))
                            }
                            if ((playStats?.playTimeSeconds ?: 0L) > 0L) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = tr("hero.playtime", PlaytimeFormatter.format(playStats!!.playTimeSeconds)),
                                    color = L4DColors.TextDim,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        L4DButton(
                            text = tr("hero.view_worlds_instances"),
                            icon = L4DIcons.Play,
                            variant = L4DButtonVariant.Primary,
                            onClick = onOpenPlayHub,
                            modifier = Modifier.weight(1f),
                        )
                        L4DButton(
                            text = if (isDownloading) "..." else tr("hero.launch"),
                            variant = L4DButtonVariant.Secondary,
                            enabled = !isDownloading,
                            onClick = onLaunchSelected,
                        )
                    }
                }
            } else {
                Column {
                    Text(
                        text = tr("hero.ready_to_start").uppercase(),
                        color = L4DColors.Accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 2.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = tr("hero.no_instances_title"),
                        color = L4DColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = tr("hero.no_instances_desc"),
                        color = L4DColors.TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                    Spacer(Modifier.height(14.dp))
                    L4DButton(
                        text = tr("hero.create_first"),
                        icon = L4DIcons.Add,
                        variant = L4DButtonVariant.Primary,
                        onClick = onCreateFirst,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayHubPanel(
    recentWorlds: List<RecentWorldInfo>,
    allInstancesCount: Int,
    instances: List<InstanceData>,
    searchQuery: String,
    loaderFilter: ClientType?,
    sortMode: InstanceSortMode,
    readyIds: Set<Int>,
    diskSummaries: Map<Int, InstanceDiskSummary>,
    playStats: Map<Int, InstancePlayStats>,
    viewMode: InstanceViewMode,
    selectedId: Int?,
    runningInstanceId: Int?,
    pendingDeleteId: Int?,
    isDownloading: Boolean,
    downloadingInstanceId: Int?,
    downloadProgress: Float,
    statusMessage: String?,
    onSearchQueryChange: (String) -> Unit,
    onLoaderFilterChange: (ClientType?) -> Unit,
    onSortModeChange: (InstanceSortMode) -> Unit,
    onClearFilters: () -> Unit,
    onChangeViewMode: (InstanceViewMode) -> Unit,
    onOpenInstanceDetail: (Int) -> Unit,
    onDuplicateInstance: (Int) -> Unit,
    onPlayInstance: (Int) -> Unit,
    onPrepareInstance: (Int) -> Unit,
    onRequestDelete: (Int) -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: (Int) -> Unit,
    onCreateNew: () -> Unit,
    onImportMrpack: () -> Unit,
    onClose: () -> Unit,
) {
    val isModern = L4DTheme.isModern
    val pillShape = RoundedCornerShape(L4DTheme.style.buttonCornerRadiusDp.coerceAtMost(12f).dp)
    L4DPanel(
        title = tr("playhub.title"),
        subtitle = tr("playhub.subtitle"),
        modifier = Modifier.fillMaxSize(),
        headerAction = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                L4DButton(
                    text = tr("playhub.new_instance"),
                    icon = L4DIcons.Add,
                    variant = L4DButtonVariant.Primary,
                    onClick = onCreateNew,
                )
                Icon(
                    imageVector = L4DIcons.Close,
                    contentDescription = tr("common.close"),
                    tint = L4DColors.TextSecondary,
                    modifier = Modifier
                        .size(20.dp)
                        .clickable(onClick = onClose)
                        .pointerHoverIcon(PointerIcon.Hand),
                )
            }
        },
    ) {
        if (!statusMessage.isNullOrBlank()) {
            val isError = statusMessage.contains("fail", ignoreCase = true) ||
                statusMessage.contains("error", ignoreCase = true) ||
                statusMessage.contains("incomplete", ignoreCase = true) ||
                statusMessage.contains("close", ignoreCase = true)
            val statusColor = if (isError) L4DColors.DangerBright else L4DColors.StatusReady
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(pillShape)
                    .background(statusColor.copy(alpha = 0.12f))
                    .border(1.dp, statusColor.copy(alpha = 0.45f), pillShape)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            ) {
                Icon(
                    imageVector = if (isError) L4DIcons.Warning else L4DIcons.Check,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = statusMessage,
                    color = statusColor,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(10.dp))
        }

        // Section 1: Last 2 Played Worlds
        Text(
            text = if (isModern) tr("playhub.recent_worlds") else tr("playhub.recent_worlds").uppercase(),
            color = L4DColors.TextSecondary,
            fontSize = if (isModern) 12.sp else 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = if (isModern) 0.1.sp else 1.4.sp,
        )
        Spacer(Modifier.height(7.dp))

        if (recentWorlds.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(pillShape)
                    .background(L4DColors.InputBg.copy(alpha = 0.65f))
                    .border(1.dp, L4DColors.Border.copy(alpha = 0.7f), pillShape)
                    .padding(horizontal = 14.dp, vertical = 9.dp),
            ) {
                Text(
                    text = tr("playhub.no_recent_worlds"),
                    color = L4DColors.TextDim,
                    fontSize = 11.5.sp,
                )
            }
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                recentWorlds.take(2).forEach { world ->
                    RecentWorldCard(
                        world = world,
                        enabled = !isDownloading && runningInstanceId != world.instanceId,
                        onPlay = { onPlayInstance(world.instanceId) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (recentWorlds.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Section 2 Header: Created Instances + Import .mrpack + Persisted List/Grid Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (isModern) {
                    tr("playhub.created_instances", allInstancesCount)
                } else {
                    tr("playhub.created_instances", allInstancesCount).uppercase()
                },
                color = L4DColors.TextSecondary,
                fontSize = if (isModern) 12.sp else 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = if (isModern) 0.1.sp else 1.4.sp,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .clip(pillShape)
                        .background(L4DColors.InputBg)
                        .border(1.dp, L4DColors.Border, pillShape)
                        .clickable(enabled = !isDownloading, onClick = onImportMrpack)
                        .pointerHoverIcon(if (!isDownloading) PointerIcon.Hand else PointerIcon.Default)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = L4DIcons.Upload,
                        contentDescription = tr("playhub.import_mrpack"),
                        tint = L4DColors.AccentBright,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = if (isModern) tr("playhub.import_mrpack") else tr("playhub.import_mrpack").uppercase(),
                        color = L4DColors.TextPrimary,
                        fontSize = if (isModern) 11.sp else 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = if (isModern) 0.1.sp else 0.8.sp,
                    )
                }

                InstanceViewModeToggle(
                    viewMode = viewMode,
                    onSelect = onChangeViewMode,
                )
            }
        }

        // Search + Loader Filter + Sort toolbar (shown whenever library has at least 1 instance)
        if (allInstancesCount > 0) {
            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                L4DTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    label = "",
                    placeholder = tr("playhub.search_placeholder"),
                    modifier = Modifier.weight(1f),
                )

                // Sort selector pills
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(pillShape)
                        .background(L4DColors.InputBg)
                        .border(1.dp, L4DColors.Border, pillShape)
                        .padding(2.dp),
                ) {
                    val sortOptions = listOf(
                        InstanceSortMode.RECENT to tr("playhub.sort_recent"),
                        InstanceSortMode.NAME to tr("playhub.sort_name"),
                        InstanceSortMode.PLAYTIME to tr("playhub.sort_playtime"),
                    )
                    sortOptions.forEach { (mode, label) ->
                        val active = mode == sortMode
                        Box(
                            modifier = Modifier
                                .clip(pillShape)
                                .background(if (active) L4DColors.Accent.copy(alpha = 0.22f) else Color.Transparent)
                                .clickable { onSortModeChange(mode) }
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = if (isModern) label else label.uppercase(),
                                color = if (active) L4DColors.AccentBright else L4DColors.TextSecondary,
                                fontSize = if (isModern) 11.sp else 9.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(7.dp))

            // Loader filter chips
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                val filterItems: List<Pair<ClientType?, String>> = listOf(
                    null to tr("common.all"),
                    ClientType.vanilla to ClientType.vanilla.displayName,
                    ClientType.fabric to ClientType.fabric.displayName,
                    ClientType.forge to ClientType.forge.displayName,
                    ClientType.neo_forge to ClientType.neo_forge.displayName,
                    ClientType.quilt to ClientType.quilt.displayName,
                )
                filterItems.forEach { (loader, title) ->
                    val active = loader == loaderFilter
                    val chipAccent = if (loader == null) L4DColors.AccentBright else loaderAccentColor(loader)
                    Box(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(if (active) chipAccent.copy(alpha = 0.18f) else L4DColors.InputBg)
                            .border(1.dp, if (active) chipAccent else L4DColors.Border, pillShape)
                            .clickable { onLoaderFilterChange(loader) }
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = title,
                            color = if (active) chipAccent else L4DColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (allInstancesCount == 0) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(L4DTheme.style.panelCornerRadiusDp.dp))
                    .background(L4DColors.InputBg)
                    .border(1.dp, L4DColors.Border, RoundedCornerShape(L4DTheme.style.panelCornerRadiusDp.dp))
                    .padding(24.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (isModern) tr("playhub.empty_instances") else tr("playhub.empty_instances").uppercase(),
                        color = L4DColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = if (isModern) 0.sp else 1.6.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = tr("hero.no_instances_desc"),
                        color = L4DColors.TextSecondary,
                        fontSize = 12.sp,
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        L4DButton(
                            text = tr("hero.create_first"),
                            icon = L4DIcons.Add,
                            variant = L4DButtonVariant.Primary,
                            onClick = onCreateNew,
                        )
                        L4DButton(
                            text = tr("playhub.import_mrpack"),
                            icon = L4DIcons.Upload,
                            variant = L4DButtonVariant.Secondary,
                            onClick = onImportMrpack,
                        )
                    }
                }
            }
        } else if (instances.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(L4DTheme.style.panelCornerRadiusDp.dp))
                    .background(L4DColors.InputBg)
                    .border(1.dp, L4DColors.Border, RoundedCornerShape(L4DTheme.style.panelCornerRadiusDp.dp))
                    .padding(24.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = L4DIcons.Search,
                        contentDescription = null,
                        tint = L4DColors.TextDim,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = tr("playhub.no_matches"),
                        color = L4DColors.TextSecondary,
                        fontSize = 13.sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    L4DButton(
                        text = tr("playhub.clear_search"),
                        variant = L4DButtonVariant.Secondary,
                        onClick = onClearFilters,
                    )
                }
            }
        } else {
            when (viewMode) {
                InstanceViewMode.LIST -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    items(
                        items = instances,
                        key = { it.id },
                    ) { instance ->
                        val isReady = instance.id in readyIds
                        val thisDownloading = isDownloading && downloadingInstanceId == instance.id
                        InstanceListRow(
                            instance = instance,
                            diskSummary = diskSummaries[instance.id],
                            playStats = playStats[instance.id],
                            isSelected = instance.id == selectedId,
                            isRunning = instance.id == runningInstanceId,
                            isReady = isReady,
                            isThisDownloading = thisDownloading,
                            downloadProgress = if (thisDownloading) downloadProgress else 0f,
                            isAnyDownloading = isDownloading,
                            isConfirmingDelete = instance.id == pendingDeleteId,
                            onOpenDetail = { onOpenInstanceDetail(instance.id) },
                            onDuplicate = { onDuplicateInstance(instance.id) },
                            onPlay = { onPlayInstance(instance.id) },
                            onPrepare = { onPrepareInstance(instance.id) },
                            onRequestDelete = { onRequestDelete(instance.id) },
                            onCancelDelete = onCancelDelete,
                            onConfirmDelete = { onConfirmDelete(instance.id) },
                        )
                    }
                }

                InstanceViewMode.GRID -> {
                    val rows = instances.chunked(2)
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    ) {
                        items(
                            items = rows,
                            key = { pair -> pair.joinToString("-") { it.id.toString() } },
                        ) { pair ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                pair.forEach { instance ->
                                    val isReady = instance.id in readyIds
                                    val thisDownloading = isDownloading && downloadingInstanceId == instance.id
                                    InstanceGridCard(
                                        instance = instance,
                                        playStats = playStats[instance.id],
                                        isSelected = instance.id == selectedId,
                                        isRunning = instance.id == runningInstanceId,
                                        isReady = isReady,
                                        isThisDownloading = thisDownloading,
                                        downloadProgress = if (thisDownloading) downloadProgress else 0f,
                                        isAnyDownloading = isDownloading,
                                        isConfirmingDelete = instance.id == pendingDeleteId,
                                        onOpenDetail = { onOpenInstanceDetail(instance.id) },
                                        onDuplicate = { onDuplicateInstance(instance.id) },
                                        onPlay = { onPlayInstance(instance.id) },
                                        onPrepare = { onPrepareInstance(instance.id) },
                                        onRequestDelete = { onRequestDelete(instance.id) },
                                        onCancelDelete = onCancelDelete,
                                        onConfirmDelete = { onConfirmDelete(instance.id) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InstanceViewModeToggle(
    viewMode: InstanceViewMode,
    onSelect: (InstanceViewMode) -> Unit,
) {
    val isModern = L4DTheme.isModern
    val toggleShape = RoundedCornerShape(L4DTheme.style.buttonCornerRadiusDp.coerceAtMost(12f).dp)
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(toggleShape)
            .background(L4DColors.InputBg)
            .border(1.dp, L4DColors.Border, toggleShape)
            .padding(2.dp),
    ) {
        val options = listOf(
            Triple(InstanceViewMode.LIST, L4DIcons.ViewList, tr("playhub.view_list")),
            Triple(InstanceViewMode.GRID, L4DIcons.ViewGrid, tr("playhub.view_grid")),
        )
        options.forEach { (mode, icon, label) ->
            val active = mode == viewMode
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(toggleShape)
                    .background(if (active) L4DColors.Accent.copy(alpha = 0.24f) else Color.Transparent)
                    .clickable { onSelect(mode) }
                    .pointerHoverIcon(PointerIcon.Hand)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) L4DColors.AccentBright else L4DColors.TextDim,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = if (isModern) label else label.uppercase(),
                    color = if (active) L4DColors.AccentBright else L4DColors.TextDim,
                    fontSize = if (isModern) 11.sp else 9.5.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                    letterSpacing = if (isModern) 0.1.sp else 0.9.sp,
                )
            }
        }
    }
}

@Composable
private fun RecentWorldCard(
    world: RecentWorldInfo,
    enabled: Boolean,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val cardShape = RoundedCornerShape(L4DTheme.style.inputCornerRadiusDp.dp)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(cardShape)
            .background(if (hovered && enabled) L4DColors.SurfaceHover else L4DColors.SurfaceElevated.copy(alpha = 0.72f))
            .border(
                width = 1.dp,
                color = if (hovered && enabled) L4DColors.Accent else L4DColors.Border,
                shape = cardShape,
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onPlay,
            )
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
            .padding(10.dp),
    ) {
        val iconShape = RoundedCornerShape(if (L4DTheme.isModern) 6.dp else 2.dp)
        LocalFileBitmap(
            filePath = world.worldIconPath,
            modifier = Modifier
                .size(44.dp)
                .clip(iconShape)
                .border(1.dp, L4DColors.BorderStrong, iconShape),
            fallback = {
                Image(
                    painter = painterResource(drawableForInstanceIcon(world.instanceIconKey)),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(iconShape)
                        .border(1.dp, L4DColors.BorderStrong, iconShape),
                )
            },
        )

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = world.worldDisplayName,
                color = L4DColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${world.instanceName} • ${world.minecraftVersion}",
                color = L4DColors.TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.width(8.dp))

        Icon(
            imageVector = L4DIcons.Play,
            contentDescription = tr("common.play"),
            tint = if (hovered && enabled) L4DColors.AccentBright else L4DColors.Accent,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun InstanceListRow(
    instance: InstanceData,
    diskSummary: InstanceDiskSummary?,
    playStats: InstancePlayStats?,
    isSelected: Boolean,
    isRunning: Boolean,
    isReady: Boolean,
    isThisDownloading: Boolean,
    downloadProgress: Float,
    isAnyDownloading: Boolean,
    isConfirmingDelete: Boolean,
    onOpenDetail: () -> Unit,
    onDuplicate: () -> Unit,
    onPlay: () -> Unit,
    onPrepare: () -> Unit,
    onRequestDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val clientType = ClientType.fromName(instance.clientFilter)
    val metaLine = buildString {
        if ((playStats?.playTimeSeconds ?: 0L) > 0L) {
            append(PlaytimeFormatter.format(playStats!!.playTimeSeconds))
        }
        if (diskSummary != null && diskSummary.totalSizeBytes > 0L) {
            if (isNotEmpty()) append("  •  ")
            append(ByteFormatter.format(diskSummary.totalSizeBytes))
        }
        if (diskSummary != null && diskSummary.modCount > 0) {
            if (isNotEmpty()) append("  •  ")
            append("${diskSummary.modCount} mods")
        }
        val lastTouch = playStats?.lastPlayedEpochMillis?.takeIf { it > 0L } ?: diskSummary?.lastUsedMillis
        if (lastTouch != null && lastTouch > 0L) {
            if (isNotEmpty()) append("  •  ")
            append(formatLastUsed(lastTouch))
        }
    }

    val rowShape = RoundedCornerShape(L4DTheme.style.inputCornerRadiusDp.dp)
    val iconShape = RoundedCornerShape(if (L4DTheme.isModern) 8.dp else 3.dp)
    val ctxManage = tr("playhub.ctx_manage")
    val ctxPlay = if (isReady) tr("common.play") else tr("playhub.ctx_download_play")
    val ctxDownloadOnly = tr("playhub.repair_download")
    val ctxDuplicate = tr("playhub.ctx_duplicate")
    val ctxDelete = tr("playhub.ctx_delete")

    ContextMenuArea(
        items = {
            buildList {
                add(ContextMenuItem(ctxManage) { onOpenDetail() })
                if (!isAnyDownloading && !isRunning) {
                    add(ContextMenuItem(ctxPlay) { onPlay() })
                    if (!isReady) {
                        add(ContextMenuItem(ctxDownloadOnly) { onPrepare() })
                    }
                }
                add(ContextMenuItem(ctxDuplicate) { onDuplicate() })
                if (!isRunning) {
                    add(ContextMenuItem(ctxDelete) { onRequestDelete() })
                }
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(rowShape)
                .background(
                    when {
                        isSelected -> L4DColors.SurfaceHover
                        hovered -> L4DColors.SurfaceElevated
                        else -> L4DColors.SurfaceElevated.copy(alpha = 0.65f)
                    },
                )
                .border(
                    width = 1.dp,
                    color = if (hovered || isSelected) L4DColors.Accent else L4DColors.Border,
                    shape = rowShape,
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onOpenDetail,
                )
                .pointerHoverIcon(PointerIcon.Hand),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(38.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            when {
                                isRunning -> L4DColors.StatusReady
                                isSelected -> L4DColors.Accent
                                else -> Color.Transparent
                            },
                        ),
                )
                Spacer(Modifier.width(10.dp))

                Image(
                    painter = painterResource(drawableForInstanceIcon(instance.iconKey)),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(iconShape)
                        .border(1.dp, L4DColors.BorderStrong, iconShape),
                )
                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = instance.instanceName,
                            color = L4DColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        L4DBadge(text = instance.version, accentColor = L4DColors.Info)
                        L4DBadge(text = clientType.displayName, accentColor = loaderAccentColor(clientType))
                        if (isRunning) {
                            L4DBadge(text = tr("common.running"), accentColor = L4DColors.StatusReady)
                        } else if (!isReady && !isThisDownloading) {
                            L4DBadge(text = tr("common.not_downloaded"), accentColor = L4DColors.TextDim)
                        }
                    }
                    if (metaLine.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = metaLine,
                            color = L4DColors.TextSecondary,
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else if (!isReady && !isThisDownloading) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = tr("playhub.missing_files_hint"),
                            color = L4DColors.TextDim,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(Modifier.width(10.dp))

                if (isConfirmingDelete) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        L4DButton(
                            text = tr("common.delete"),
                            variant = L4DButtonVariant.Danger,
                            onClick = onConfirmDelete,
                        )
                        L4DButton(
                            text = tr("common.no"),
                            variant = L4DButtonVariant.Secondary,
                            onClick = onCancelDelete,
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (!isReady && !isThisDownloading && !isRunning) {
                            IconAction(
                                icon = L4DIcons.Download,
                                contentDescription = tr("playhub.repair_download"),
                                tint = L4DColors.Info,
                                enabled = !isAnyDownloading,
                                onClick = onPrepare,
                            )
                        }
                        L4DButton(
                            text = when {
                                isRunning -> tr("common.running")
                                isThisDownloading -> "${(downloadProgress * 100).toInt()}%"
                                isReady -> tr("common.play")
                                else -> tr("common.install")
                            },
                            icon = if (isRunning) L4DIcons.Terminal else if (isReady) L4DIcons.Play else L4DIcons.Download,
                            variant = if (isSelected && !isRunning) L4DButtonVariant.Primary else L4DButtonVariant.Secondary,
                            enabled = !isAnyDownloading && !isRunning,
                            onClick = onPlay,
                        )
                        IconAction(
                            icon = L4DIcons.Delete,
                            contentDescription = tr("common.delete"),
                            tint = L4DColors.DangerBright,
                            enabled = !isRunning && !isThisDownloading,
                            onClick = onRequestDelete,
                        )
                    }
                }
            }

            if (isThisDownloading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(L4DColors.InputBg),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(downloadProgress.coerceIn(0.03f, 1f))
                            .background(L4DColors.AccentBright),
                    )
                }
            }
        }
    }
}

@Composable
private fun InstanceGridCard(
    instance: InstanceData,
    playStats: InstancePlayStats?,
    isSelected: Boolean,
    isRunning: Boolean,
    isReady: Boolean,
    isThisDownloading: Boolean,
    downloadProgress: Float,
    isAnyDownloading: Boolean,
    isConfirmingDelete: Boolean,
    onOpenDetail: () -> Unit,
    onDuplicate: () -> Unit,
    onPlay: () -> Unit,
    onPrepare: () -> Unit,
    onRequestDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val clientType = ClientType.fromName(instance.clientFilter)
    val cardShape = RoundedCornerShape(L4DTheme.style.panelCornerRadiusDp.coerceAtMost(14f).dp)
    val iconShape = RoundedCornerShape(if (L4DTheme.isModern) 8.dp else 3.dp)
    val ctxManage = tr("playhub.ctx_manage")
    val ctxPlay = if (isReady) tr("common.play") else tr("playhub.ctx_download_play")
    val ctxDownloadOnly = tr("playhub.repair_download")
    val ctxDuplicate = tr("playhub.ctx_duplicate")
    val ctxDelete = tr("playhub.ctx_delete")

    Box(modifier = modifier) {
        ContextMenuArea(
            items = {
                buildList {
                    add(ContextMenuItem(ctxManage) { onOpenDetail() })
                    if (!isAnyDownloading && !isRunning) {
                        add(ContextMenuItem(ctxPlay) { onPlay() })
                        if (!isReady) {
                            add(ContextMenuItem(ctxDownloadOnly) { onPrepare() })
                        }
                    }
                    add(ContextMenuItem(ctxDuplicate) { onDuplicate() })
                    if (!isRunning) {
                        add(ContextMenuItem(ctxDelete) { onRequestDelete() })
                    }
                }
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(
                        when {
                            isSelected -> L4DColors.SurfaceHover
                            hovered -> L4DColors.SurfaceElevated
                            else -> L4DColors.SurfaceElevated.copy(alpha = 0.65f)
                        },
                    )
                    .border(
                        width = 1.dp,
                        color = if (hovered || isSelected) L4DColors.Accent else L4DColors.Border,
                        shape = cardShape,
                    )
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onOpenDetail,
                    )
                    .pointerHoverIcon(PointerIcon.Hand),
            ) {
                Column(modifier = Modifier.padding(13.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Image(
                            painter = painterResource(drawableForInstanceIcon(instance.iconKey)),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(iconShape)
                                .border(1.dp, L4DColors.BorderStrong, iconShape),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = instance.instanceName,
                                color = L4DColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                L4DBadge(text = instance.version, accentColor = L4DColors.Info)
                                L4DBadge(text = clientType.displayName, accentColor = loaderAccentColor(clientType))
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = when {
                                    isRunning -> tr("common.running")
                                    isThisDownloading -> "${tr("common.downloading")} ${(downloadProgress * 100).toInt()}%"
                                    (playStats?.playTimeSeconds ?: 0L) > 0L -> tr("playhub.played_time", PlaytimeFormatter.format(playStats!!.playTimeSeconds))
                                    isReady -> tr("common.ready")
                                    else -> tr("common.not_downloaded")
                                },
                                color = when {
                                    isRunning || isReady -> L4DColors.StatusReady
                                    isThisDownloading -> L4DColors.AccentBright
                                    else -> L4DColors.TextDim
                                },
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(Modifier.height(11.dp))

                    if (isConfirmingDelete) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            L4DButton(
                                text = tr("common.delete"),
                                variant = L4DButtonVariant.Danger,
                                onClick = onConfirmDelete,
                                modifier = Modifier.weight(1f),
                            )
                            L4DButton(
                                text = tr("common.no"),
                                variant = L4DButtonVariant.Secondary,
                                onClick = onCancelDelete,
                            )
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            L4DButton(
                                text = when {
                                    isRunning -> tr("common.running")
                                    isThisDownloading -> "${(downloadProgress * 100).toInt()}%"
                                    isReady -> tr("common.play")
                                    else -> tr("common.install")
                                },
                                icon = if (isRunning) L4DIcons.Terminal else if (isReady) L4DIcons.Play else L4DIcons.Download,
                                variant = if (isSelected && !isRunning) L4DButtonVariant.Primary else L4DButtonVariant.Secondary,
                                enabled = !isAnyDownloading && !isRunning,
                                onClick = onPlay,
                                modifier = Modifier.weight(1f),
                            )
                            if (!isReady && !isThisDownloading && !isRunning) {
                                IconAction(
                                    icon = L4DIcons.Download,
                                    contentDescription = tr("playhub.repair_download"),
                                    tint = L4DColors.Info,
                                    enabled = !isAnyDownloading,
                                    onClick = onPrepare,
                                )
                            }
                            IconAction(
                                icon = L4DIcons.Delete,
                                contentDescription = tr("common.delete"),
                                tint = L4DColors.DangerBright,
                                enabled = !isRunning && !isThisDownloading,
                                onClick = onRequestDelete,
                            )
                        }
                    }
                }

                if (isThisDownloading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(L4DColors.InputBg),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(downloadProgress.coerceIn(0.03f, 1f))
                                .background(L4DColors.AccentBright),
                        )
                    }
                }
            }
        }
    }
}

private fun formatLastUsed(millis: Long): String {
    if (millis <= 0L) return ""
    return SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(millis))
}

@Composable
private fun IconAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(L4DTheme.style.buttonCornerRadiusDp.coerceAtMost(12f).dp))
            .background(if (hovered && enabled) Color.White.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = when {
                !enabled -> L4DColors.TextDim
                hovered -> Color.White
                else -> tint
            },
            modifier = Modifier.size(16.dp),
        )
    }
}

/**
 * Multi-Account Manager Panel (Official Microsoft + Offline accounts with Minecraft avatars).
 */
@Composable
private fun AccountsManagerPanel(
    accounts: List<MinecraftAccount>,
    activeAccount: MinecraftAccount?,
    msAuthStep: MicrosoftAuthStep,
    msCodeCopied: Boolean,
    offlineInput: String,
    error: String?,
    savedMessage: String?,
    onOfflineInputChange: (String) -> Unit,
    onAddOffline: () -> Unit,
    onSwitchAccount: (String) -> Unit,
    onRemoveAccount: (String) -> Unit,
    onStartMicrosoft: () -> Unit,
    onCopyMsCode: (String) -> Unit,
    onCancelMicrosoft: () -> Unit,
    onClose: () -> Unit,
) {
    val scrollState = rememberScrollState()
    val cardShape = RoundedCornerShape(L4DTheme.style.inputCornerRadiusDp.dp)

    L4DPanel(
        title = tr("accounts.title"),
        subtitle = tr("accounts.subtitle"),
        modifier = Modifier.fillMaxSize(),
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
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState),
        ) {
            if (!savedMessage.isNullOrBlank()) {
                Text(
                    text = savedMessage,
                    color = L4DColors.StatusReady,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (!error.isNullOrBlank()) {
                Text(
                    text = error,
                    color = L4DColors.DangerBright,
                    fontSize = 12.sp,
                )
            }

            // 1. Saved Accounts Switcher
            Text(
                text = "${tr("accounts.title").uppercase()} (${accounts.size})",
                color = L4DColors.TextSecondary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                accounts.forEach { acc ->
                    val isActive = acc.id == activeAccount?.id
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(if (isActive) L4DColors.SurfaceHover else L4DColors.InputBg)
                            .border(
                                width = 1.dp,
                                color = if (isActive) L4DColors.Accent else L4DColors.Border,
                                shape = cardShape,
                            )
                            .clickable { if (!isActive) onSwitchAccount(acc.id) }
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            RemoteResourceLogo(
                                url = if (acc.isOfficial) acc.avatarUrl else null,
                                fallbackLetter = acc.username,
                                modifier = Modifier.size(38.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = acc.username,
                                        color = L4DColors.TextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    L4DBadge(
                                        text = if (acc.isOfficial) tr("common.official") else tr("common.offline"),
                                        accentColor = if (acc.isOfficial) L4DColors.StatusReady else L4DColors.TextSecondary,
                                    )
                                    if (isActive) {
                                        L4DBadge(text = tr("common.active"), accentColor = L4DColors.AccentBright)
                                    }
                                }
                                Text(
                                    text = acc.id,
                                    color = L4DColors.TextDim,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (!isActive) {
                                L4DButton(
                                    text = tr("accounts.use"),
                                    variant = L4DButtonVariant.Secondary,
                                    onClick = { onSwitchAccount(acc.id) },
                                )
                            }
                            if (accounts.size > 1) {
                                IconAction(
                                    icon = L4DIcons.Delete,
                                    contentDescription = tr("common.delete"),
                                    tint = L4DColors.DangerBright,
                                    onClick = { onRemoveAccount(acc.id) },
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = L4DColors.Border)

            // 2. Add Official Microsoft Account
            Text(
                text = tr("accounts.add_official").uppercase(),
                color = L4DColors.TextSecondary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
            )

            MicrosoftAuthSection(
                step = msAuthStep,
                codeCopied = msCodeCopied,
                onStart = onStartMicrosoft,
                onCopyCode = onCopyMsCode,
                onOpenLink = { url -> openUrlInSystemBrowser(url) },
                onCancel = onCancelMicrosoft,
            )

            HorizontalDivider(thickness = 1.dp, color = L4DColors.Border)

            // 3. Add Offline Account
            Text(
                text = tr("accounts.add_offline").uppercase(),
                color = L4DColors.TextSecondary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
            )

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                L4DTextField(
                    value = offlineInput,
                    onValueChange = onOfflineInputChange,
                    label = tr("auth.offline_label"),
                    placeholder = tr("auth.offline_placeholder"),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onAddOffline() }),
                    modifier = Modifier.weight(1f),
                )
                L4DButton(
                    text = tr("common.add"),
                    icon = L4DIcons.Add,
                    variant = L4DButtonVariant.Secondary,
                    onClick = onAddOffline,
                )
            }
        }
    }
}
