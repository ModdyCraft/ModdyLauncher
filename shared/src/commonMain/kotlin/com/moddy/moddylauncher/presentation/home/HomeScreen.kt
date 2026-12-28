package com.moddy.moddylauncher.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.domain.model.CatalogFilterPreset
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstanceCreatePreset
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.InstanceViewMode
import com.moddy.moddylauncher.domain.model.MicrosoftAuthStep
import com.moddy.moddylauncher.domain.model.MinecraftAccount
import com.moddy.moddylauncher.presentation.auth.MicrosoftAuthSection
import com.moddy.moddylauncher.presentation.components.DownloadNotificationHud
import com.moddy.moddylauncher.presentation.components.L4DBadge
import com.moddy.moddylauncher.presentation.components.L4DButton
import com.moddy.moddylauncher.presentation.components.L4DButtonVariant
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.components.L4DPanel
import com.moddy.moddylauncher.presentation.components.L4DTextField
import com.moddy.moddylauncher.presentation.components.RemoteResourceLogo
import com.moddy.moddylauncher.presentation.components.openUrlInSystemBrowser
import com.moddy.moddylauncher.presentation.components.epic.EpicDiscoverHub
import com.moddy.moddylauncher.presentation.components.epic.EpicLibraryScreen
import com.moddy.moddylauncher.presentation.components.epic.EpicNavSection
import com.moddy.moddylauncher.presentation.components.epic.EpicSidebar
import com.moddy.moddylauncher.presentation.components.epic.EpicTopBar
import com.moddy.moddylauncher.presentation.components.epic.LocalPointerPositionState
import com.moddy.moddylauncher.presentation.components.epic.PointerPositionState
import com.moddy.moddylauncher.presentation.downloads.DownloadsPanel
import com.moddy.moddylauncher.presentation.instance.InstanceDetailPanel
import com.moddy.moddylauncher.presentation.instance.InstanceDetailTab
import com.moddy.moddylauncher.presentation.instance.InstanceEditorPanel
import com.moddy.moddylauncher.presentation.mods.ModsPanel
import com.moddy.moddylauncher.presentation.settings.SettingsPanel
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.L4DTheme
import com.moddy.moddylauncher.presentation.theme.tr
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun HomeScreen(
    onExitApp: () -> Unit,
    onLauncherReset: () -> Unit = {},
    viewModel: HomeViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    var isConsoleActive by remember { mutableStateOf(false) }
    var consoleFullWindow by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.activePanel) {
        if (uiState.activePanel !is MenuPanel.InstanceDetail) {
            isConsoleActive = false
            consoleFullWindow = false
        }
    }

    HomeScreenContent(
        uiState = uiState,
        isConsoleActive = isConsoleActive,
        isConsoleFullWindow = consoleFullWindow && uiState.activePanel is MenuPanel.InstanceDetail,
        onOpenPlay = { viewModel.openPanel(MenuPanel.Play) },
        onOpenResources = { viewModel.openPanel(MenuPanel.Resources(null)) },
        onOpenSkins = { viewModel.openPanel(MenuPanel.Skins) },
        onOpenScreenshots = { viewModel.openPanel(MenuPanel.Screenshots) },
        onOpenStatistics = { viewModel.openPanel(MenuPanel.Statistics) },
        onOpenAbout = { viewModel.openPanel(MenuPanel.About) },
        onNavigateBack = viewModel::navigateBack,
        onNavigateForward = viewModel::navigateForward,
        onCloseSettingsModal = viewModel::closeSettingsModal,
        onOpenRunningConsole = {
            uiState.consoleInstanceId?.let { runId ->
                viewModel.openPanel(MenuPanel.InstanceDetail(runId, openConsole = true))
            }
        },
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
        onLaunchInstance = { id -> viewModel.launchInstance(id) },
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
        instanceDetailContent = { instanceId, openConsole ->
            InstanceDetailPanel(
                instanceId = instanceId,
                isReady = instanceId in uiState.readyInstanceIds,
                isDownloading = uiState.isDownloading,
                isRunning = uiState.consoleInstanceId == instanceId,
                sandboxDefaultEnabled = uiState.sandboxDefaultEnabled,
                initialTab = if (openConsole) InstanceDetailTab.CONSOLE else InstanceDetailTab.RESOURCES,
                isConsoleFullWindow = consoleFullWindow,
                onConsoleActiveChanged = { active ->
                    isConsoleActive = active
                },
                onToggleConsoleFullWindow = { consoleFullWindow = !consoleFullWindow },
                onPlay = { id -> viewModel.launchInstance(id, sandboxOverride = null) },
                onPlaySandboxed = { id -> viewModel.launchInstance(id, sandboxOverride = true) },
                onBack = viewModel::backToPlayHub,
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
                onLauncherReset = onLauncherReset,
                modifier = Modifier.fillMaxSize(),
            )
        },
        onPersistSkinSelection = { id, model -> viewModel.persistSkinSelection(id, model.name) },
        onApplySkinToAccount = viewModel::applySelectedSkinToAccount,
    )

    uiState.pendingMrpackImport?.let { preview ->
        LocalMrpackImportDialog(
            preview = preview,
            instanceName = uiState.mrpackImportName,
            minecraftVersion = uiState.mrpackImportMcVersion,
            onNameChange = viewModel::onMrpackImportNameChange,
            onMcVersionChange = viewModel::onMrpackImportMcVersionChange,
            onDismiss = viewModel::dismissMrpackImportDialog,
            onConfirm = viewModel::confirmMrpackImport,
        )
    }

    if (uiState.showOfficialAccountRequiredDialog) {
        OfficialAccountRequiredDialog(
            onDismiss = viewModel::dismissOfficialAccountDialog,
            onOpenAccounts = viewModel::openAccountsFromOfficialDialog,
        )
    }

    uiState.importedSandboxNoticeInstanceName?.let { importedName ->
        ImportedSandboxNoticeDialog(
            instanceName = importedName,
            onDismiss = viewModel::dismissImportedSandboxNotice,
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun HomeScreenContent(
    uiState: HomeUiState,
    isConsoleActive: Boolean = false,
    isConsoleFullWindow: Boolean = false,
    onOpenPlay: () -> Unit,
    onOpenResources: () -> Unit,
    onOpenSkins: () -> Unit = {},
    onOpenScreenshots: () -> Unit = {},
    onOpenStatistics: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onNavigateBack: () -> Unit = {},
    onNavigateForward: () -> Unit = {},
    onCloseSettingsModal: () -> Unit = {},
    onOpenRunningConsole: () -> Unit = {},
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
    instanceDetailContent: @Composable (instanceId: Int, openConsole: Boolean) -> Unit = { _, _ -> },
    resourcesContent: @Composable (preset: CatalogFilterPreset?) -> Unit = {},
    settingsContent: @Composable () -> Unit = {},
    onPersistSkinSelection: (String, com.moddy.moddylauncher.core.skin.SkinModelType) -> Unit = { _, _ -> },
    onApplySkinToAccount: (com.moddy.moddylauncher.core.skin.SkinEntry, com.moddy.moddylauncher.core.skin.SkinModelType) -> Unit = { _, _ -> },
) {
    val selected = uiState.selectedInstance
    val isDownloading = uiState.isDownloading
    val activeAccount = uiState.activeAccount

    // =========================================================================
    // MODERN MODE: Exact Epic Games Launcher Frame (Sidebar + Slim Top Bar + Stage)
    // =========================================================================
    run {
        val activeSection = when (uiState.activePanel) {
            MenuPanel.Overview,
            MenuPanel.Play,
            is MenuPanel.InstanceDetail,
            is MenuPanel.CreateInstance,
            -> EpicNavSection.LIBRARY
            is MenuPanel.Resources -> EpicNavSection.BROWSE
            MenuPanel.Skins -> EpicNavSection.SKINS
            MenuPanel.Screenshots -> EpicNavSection.SCREENSHOTS
            MenuPanel.Statistics -> EpicNavSection.STATISTICS
            MenuPanel.Downloads -> EpicNavSection.DOWNLOADS
            MenuPanel.Settings -> EpicNavSection.SETTINGS
            MenuPanel.About -> EpicNavSection.ABOUT
            MenuPanel.Profile -> EpicNavSection.ACCOUNTS
        }

        val activeInstanceId = (uiState.activePanel as? MenuPanel.InstanceDetail)?.instanceId
        val runningInstanceName = uiState.consoleInstanceId?.let { runId ->
            uiState.instances.find { it.id == runId }?.instanceName
        }
        val breadcrumbs = when (val p = uiState.activePanel) {
            MenuPanel.Overview, MenuPanel.Play -> listOf(tr("epic.nav_library"))
            is MenuPanel.Resources -> listOf(tr("epic.nav_browse"))
            MenuPanel.Skins -> listOf(tr("menu.skins"))
            MenuPanel.Screenshots -> listOf(tr("screenshots.title"))
            MenuPanel.Statistics -> listOf(tr("menu.statistics"))
            MenuPanel.Downloads -> listOf(tr("menu.downloads"))
            MenuPanel.Settings -> listOf(tr("menu.settings"))
            MenuPanel.About -> listOf(tr("menu.about"))
            MenuPanel.Profile -> listOf(tr("accounts.title"))
            is MenuPanel.CreateInstance -> listOf(tr("epic.nav_library"), tr("playhub.new_instance"))
            is MenuPanel.InstanceDetail -> {
                val instName = uiState.instances.find { it.id == p.instanceId }?.instanceName ?: "#${p.instanceId}"
                listOf(tr("epic.nav_library"), instName)
            }
        }

        val pointerState = remember { PointerPositionState() }
        val modalBlurState = remember { com.moddy.moddylauncher.presentation.components.ModalBlurState() }
        val appStyle = L4DTheme.style
        val shouldBlurBackdrop = appStyle.enableModalBlur && (modalBlurState.hasActiveModal || uiState.settingsModalOpen)
        var rootTopLeft by remember { mutableStateOf(Offset.Zero) }
        CompositionLocalProvider(
            LocalPointerPositionState provides pointerState,
            com.moddy.moddylauncher.presentation.components.LocalModalBlurState provides modalBlurState,
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(L4DColors.Background)
                    .onPreviewKeyEvent { keyEvent ->
                        if (keyEvent.type == KeyEventType.KeyDown && !isConsoleActive) {
                            val modPressed = keyEvent.isCtrlPressed || keyEvent.isMetaPressed
                            when {
                                modPressed && keyEvent.key == Key.N -> {
                                    onOpenCreateInstance()
                                    true
                                }
                                keyEvent.key == Key.Escape && uiState.settingsModalOpen -> {
                                    onCloseSettingsModal()
                                    true
                                }
                                keyEvent.key == Key.Escape && uiState.activePanel is MenuPanel.CreateInstance -> {
                                    onOpenPlay()
                                    true
                                }
                                else -> false
                            }
                        } else {
                            false
                        }
                    }
                    .onGloballyPositioned { rootTopLeft = it.positionInRoot() }
                    .onPointerEvent(PointerEventType.Move) { event ->
                        val local = event.changes.firstOrNull()?.position
                        if (local != null) pointerState.positionInRoot = rootTopLeft + local
                    }
                    .onPointerEvent(PointerEventType.Exit) { pointerState.positionInRoot = null },
            ) {
                // Auto-collapse left navigation into a 68dp icon-only rail on narrower desktop windows
                val autoCollapseSidebar = maxWidth < 1100.dp

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (shouldBlurBackdrop) Modifier.blur(12.dp) else Modifier),
                ) {
                // Instant zero-animation sidebar toggle
                if (!isConsoleFullWindow) {
                    Row(modifier = Modifier.fillMaxHeight()) {
                        // Persistent Navigation Rail (auto-collapses to icon-only below 1100dp)
                        EpicSidebar(
                            activeSection = activeSection,
                            instanceCount = uiState.instances.size,
                            downloadState = uiState.downloadState,
                            activeDownloadCount = uiState.activeDownloadCount,
                            activeAccount = activeAccount,
                            fallbackUsername = uiState.username,
                            onSelectDiscover = onOpenPlay,
                            onSelectLibrary = onOpenPlay,
                            onSelectBrowse = onOpenResources,
                            onSelectSkins = onOpenSkins,
                            onSelectScreenshots = onOpenScreenshots,
                            onSelectStatistics = onOpenStatistics,
                            onSelectDownloads = onOpenDownloads,
                            onSelectSettings = onOpenSettings,
                            onSelectAbout = onOpenAbout,
                            onSelectAccounts = onOpenProfile,
                            quickInstances = uiState.instances,
                            activeInstanceId = activeInstanceId,
                            onSelectQuickInstance = onOpenInstanceDetail,
                            onCreateNewInstance = onOpenCreateInstance,
                            navigationLocked = isConsoleActive,
                            forceIconsOnly = autoCollapseSidebar,
                        )
                    }
                }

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
                        canGoBack = uiState.backStack.isNotEmpty(),
                        canGoForward = uiState.forwardStack.isNotEmpty(),
                        onNavigateBack = onNavigateBack,
                        onNavigateForward = onNavigateForward,
                        breadcrumbs = breadcrumbs,
                        runningInstanceName = runningInstanceName,
                        onOpenRunningConsole = onOpenRunningConsole,
                        navigationLocked = isConsoleActive,
                    )

                    // Instant screen navigation with zero transition animations
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(L4DColors.Background),
                    ) {
                        val panel = uiState.activePanel
                        run {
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
                                    recentWorlds = uiState.recentWorlds,
                                )

                                MenuPanel.Screenshots -> com.moddy.moddylauncher.presentation.screenshots.ScreenshotsPanel(
                                    instances = uiState.instances,
                                    onOpenInstance = onOpenInstanceDetail,
                                    modifier = Modifier.fillMaxSize(),
                                )

                                MenuPanel.Skins -> com.moddy.moddylauncher.presentation.skins.SkinEditorPanel(
                                    activeAccount = activeAccount,
                                    persistedSkinId = uiState.selectedSkinId,
                                    persistedSkinModel = uiState.selectedSkinModel,
                                    onPersistSelection = onPersistSkinSelection,
                                    onApplySkin = onApplySkinToAccount,
                                    applyingSkin = uiState.applyingSkin,
                                    applyStatusMessage = uiState.skinApplyMessage,
                                    applyStatusError = uiState.skinApplyError,
                                    modifier = Modifier.fillMaxSize(),
                                )

                                MenuPanel.Statistics -> com.moddy.moddylauncher.presentation.stats.StatisticsPanel(
                                    instances = uiState.instances,
                                    playStats = uiState.playStats,
                                    onOpenInstance = onOpenInstanceDetail,
                                    modifier = Modifier.fillMaxSize(),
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
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(
                                            horizontal = if (isConsoleFullWindow) 0.dp else 28.dp,
                                            vertical = if (isConsoleFullWindow) 0.dp else 20.dp,
                                        ),
                                ) {
                                    instanceDetailContent(panel.instanceId, panel.openConsole)
                                }

                                is MenuPanel.CreateInstance -> Box(
                                    contentAlignment = Alignment.TopCenter,
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 20.dp),
                                ) {
                                    createInstanceContent(panel.preset)
                                }

                                is MenuPanel.Resources -> resourcesContent(panel.filterPreset)

                                MenuPanel.Settings -> settingsContent()

                                MenuPanel.About -> com.moddy.moddylauncher.presentation.about.AboutPanel(
                                    modifier = Modifier.fillMaxSize(),
                                )

                                MenuPanel.Profile -> Box(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 20.dp),
                                ) {
                                    AccountsManagerPanel(
                                        accounts = uiState.accounts,
                                        activeAccount = uiState.activeAccount,
                                        offlineAccountsUnlocked = uiState.offlineAccountsUnlocked,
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

            // Modrinth-style Categorized Global Settings Modal Overlay (#FF7719 accent)
            if (uiState.settingsModalOpen) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onCloseSettingsModal,
                        )
                        .padding(24.dp),
                ) {
                    val modalShape = RoundedCornerShape(14.dp)
                    Column(
                        modifier = Modifier
                            .widthIn(max = 920.dp)
                            .heightIn(max = 680.dp)
                            .fillMaxWidth(0.90f)
                            .fillMaxHeight(0.88f)
                            .clip(modalShape)
                            .background(L4DColors.Background)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                            ),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(L4DColors.InputBg)
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                        ) {
                            Text(
                                text = tr("menu.settings"),
                                color = L4DColors.TextPrimary,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(L4DColors.PanelBg)
                                    .clickable(onClick = onCloseSettingsModal)
                                    .pointerHoverIcon(PointerIcon.Hand),
                            ) {
                                Icon(
                                    imageVector = L4DIcons.Close,
                                    contentDescription = tr("common.close"),
                                    tint = L4DColors.TextPrimary,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            settingsContent()
                        }
                    }
                }
            }
        }
        }
    }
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
    offlineAccountsUnlocked: Boolean,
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
                    val canUse = acc.isOfficial || offlineAccountsUnlocked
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
                            .clickable(enabled = !isActive && canUse) { onSwitchAccount(acc.id) }
                            .pointerHoverIcon(if (canUse) PointerIcon.Hand else PointerIcon.Default)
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
                                    if (!canUse) {
                                        L4DBadge(text = tr("auth.locked_badge"), accentColor = L4DColors.DangerBright)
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
                                    enabled = canUse,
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

            // 3. Add Offline Account (Unlocked only when an official Microsoft account is signed in)
            Text(
                text = tr("accounts.add_offline").uppercase(),
                color = L4DColors.TextSecondary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
            )

            if (!offlineAccountsUnlocked) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(L4DColors.SurfaceElevated)
                        .border(1.dp, L4DColors.BorderStrong, cardShape)
                        .padding(14.dp),
                ) {
                    Icon(
                        imageVector = L4DIcons.Shield,
                        contentDescription = null,
                        tint = L4DColors.AccentBright,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = tr("auth.offline_locked_title"),
                            color = L4DColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = tr("auth.offline_locked_desc"),
                            color = L4DColors.TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                    }
                }
            } else {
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
}

@Composable
private fun LocalMrpackImportDialog(
    preview: com.moddy.moddylauncher.domain.usecase.MrpackPreviewInfo,
    instanceName: String,
    minecraftVersion: String,
    onNameChange: (String) -> Unit,
    onMcVersionChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val style = L4DTheme.style
    val modalShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
    val boxShape = RoundedCornerShape(style.inputCornerRadiusDp.dp)
    val loaderSummary = if (preview.loaderVersion.isNotBlank()) {
        "${preview.loader.displayName} ${preview.loaderVersion}"
    } else {
        preview.loader.displayName
    }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .width(500.dp)
                .clip(modalShape)
                .background(L4DColors.PanelBg)
                .border(1.dp, L4DColors.Accent.copy(alpha = 0.75f), modalShape)
                .padding(20.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("modpack.mrpack_import_title"),
                        color = L4DColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = preview.file.name,
                        color = L4DColors.TextDim,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = L4DIcons.Close,
                    contentDescription = tr("common.close"),
                    tint = L4DColors.TextSecondary,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(onClick = onDismiss)
                        .pointerHoverIcon(PointerIcon.Hand),
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(boxShape)
                    .background(L4DColors.InputBg)
                    .border(1.dp, L4DColors.Border, boxShape)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                Text(
                    text = "${tr("modpack.detected_loader")}: $loaderSummary",
                    color = L4DColors.AccentBright,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                )
                L4DBadge(
                    text = "${preview.fileCount} files",
                    accentColor = L4DColors.Info,
                )
            }

            L4DTextField(
                value = instanceName,
                onValueChange = onNameChange,
                label = tr("modpack.instance_name_label"),
                placeholder = preview.name,
            )

            L4DTextField(
                value = minecraftVersion,
                onValueChange = onMcVersionChange,
                label = tr("modpack.mc_version_label"),
                placeholder = preview.minecraftVersion,
                monospace = true,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(boxShape)
                    .background(L4DColors.StatusReady.copy(alpha = 0.12f))
                    .border(1.dp, L4DColors.StatusReady.copy(alpha = 0.45f), boxShape)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = L4DIcons.Shield,
                    contentDescription = null,
                    tint = L4DColors.StatusReady,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = tr("instance_io.import_sandbox_default_hint"),
                    color = L4DColors.TextSecondary,
                    fontSize = 11.5.sp,
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                modifier = Modifier.fillMaxWidth(),
            ) {
                L4DButton(
                    text = tr("common.cancel"),
                    variant = L4DButtonVariant.Secondary,
                    onClick = onDismiss,
                )
                L4DButton(
                    text = tr("modpack.create_install"),
                    icon = L4DIcons.Download,
                    variant = L4DButtonVariant.Primary,
                    onClick = onConfirm,
                )
            }
        }
    }
}

@Composable
private fun OfficialAccountRequiredDialog(
    onDismiss: () -> Unit,
    onOpenAccounts: () -> Unit,
) {
    val style = L4DTheme.style
    val modalShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .width(460.dp)
                .clip(modalShape)
                .background(L4DColors.PanelBg)
                .border(1.dp, L4DColors.Accent.copy(alpha = 0.7f), modalShape)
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
                    text = tr("auth.launch_official_required_title"),
                    color = L4DColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = tr("auth.launch_official_required_body"),
                color = L4DColors.TextSecondary,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                modifier = Modifier.fillMaxWidth(),
            ) {
                L4DButton(
                    text = tr("common.cancel"),
                    variant = L4DButtonVariant.Secondary,
                    onClick = onDismiss,
                )
                L4DButton(
                    text = tr("auth.go_to_official"),
                    icon = L4DIcons.Account,
                    variant = L4DButtonVariant.Primary,
                    onClick = onOpenAccounts,
                )
            }
        }
    }
}

@Composable
private fun ImportedSandboxNoticeDialog(
    instanceName: String,
    onDismiss: () -> Unit,
) {
    val style = L4DTheme.style
    val modalShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .width(460.dp)
                .clip(modalShape)
                .background(L4DColors.PanelBg)
                .border(1.dp, L4DColors.StatusReady.copy(alpha = 0.7f), modalShape)
                .padding(22.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = L4DIcons.Shield,
                    contentDescription = null,
                    tint = L4DColors.StatusReady,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = tr("instance_io.import_sandbox_notice_title"),
                    color = L4DColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = tr("instance_io.import_sandbox_notice_body", instanceName),
                color = L4DColors.TextSecondary,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
            )
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth(),
            ) {
                L4DButton(
                    text = tr("common.confirm"),
                    icon = L4DIcons.Check,
                    variant = L4DButtonVariant.Primary,
                    onClick = onDismiss,
                )
            }
        }
    }
}
