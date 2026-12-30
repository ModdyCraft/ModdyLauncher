package com.moddy.moddylauncher.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moddy.moddylauncher.domain.model.CatalogFilterPreset
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.DownloadNotificationState
import com.moddy.moddylauncher.domain.model.DownloadTask
import com.moddy.moddylauncher.domain.model.DownloadTaskKind
import com.moddy.moddylauncher.domain.model.InstanceCreatePreset
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.InstanceDiskSummary
import com.moddy.moddylauncher.domain.model.InstancePlayStats
import com.moddy.moddylauncher.domain.model.InstanceViewMode
import com.moddy.moddylauncher.domain.model.MicrosoftAuthStep
import com.moddy.moddylauncher.domain.model.MinecraftAccount
import com.moddy.moddylauncher.domain.model.ModPlatform
import com.moddy.moddylauncher.domain.model.ModSearchItem
import com.moddy.moddylauncher.domain.model.RecentWorldInfo
import com.moddy.moddylauncher.domain.model.ResourceSortOption
import com.moddy.moddylauncher.domain.model.ResourceType
import com.moddy.moddylauncher.domain.repository.AccountRepository
import com.moddy.moddylauncher.domain.repository.DownloadStateTracker
import com.moddy.moddylauncher.domain.repository.InstanceStatsRepository
import com.moddy.moddylauncher.domain.repository.MicrosoftAuthRepository
import com.moddy.moddylauncher.domain.usecase.CreateUserUseCase
import com.moddy.moddylauncher.domain.usecase.DeleteInstanceUseCase
import com.moddy.moddylauncher.domain.usecase.DuplicateInstanceUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstanceDiskSummaryUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstancesUseCase
import com.moddy.moddylauncher.domain.usecase.GetRecentWorldsUseCase
import com.moddy.moddylauncher.domain.usecase.ImportMrpackUseCase
import com.moddy.moddylauncher.domain.usecase.ObserveSettingsUseCase
import com.moddy.moddylauncher.domain.usecase.PrepareInstanceUseCase
import com.moddy.moddylauncher.domain.usecase.SearchResourcesUseCase
import com.moddy.moddylauncher.domain.usecase.UpdateSettingsUseCase
import com.moddy.moddylauncher.core.auth.OfflineBypassConfig
import com.moddy.moddylauncher.core.files.FilePickerController
import com.moddy.moddylauncher.core.files.FilePickerFilter
import com.moddy.moddylauncher.core.files.FilePickerMode
import com.moddy.moddylauncher.core.logging.LauncherActivityLogger
import com.moddy.moddylauncher.domain.usecase.ImportInstanceArchiveUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection

enum class InstanceSortMode {
    RECENT,
    NAME,
    CREATED,
    PLAYTIME,
}

enum class InstanceStatusFilter {
    ALL,
    INSTALLED,
    RUNNING,
}

sealed interface MenuPanel {
    data object Overview : MenuPanel
    data object Play : MenuPanel
    data object Skins : MenuPanel
    data object Screenshots : MenuPanel
    data object Statistics : MenuPanel
    data object Downloads : MenuPanel
    data class InstanceDetail(val instanceId: Int, val openConsole: Boolean = false) : MenuPanel
    data class CreateInstance(val preset: InstanceCreatePreset? = null) : MenuPanel
    data class Resources(val filterPreset: CatalogFilterPreset? = null) : MenuPanel
    data object Settings : MenuPanel
    data object About : MenuPanel
    data object Profile : MenuPanel
}

data class HomeUiState(
    val accounts: List<MinecraftAccount> = emptyList(),
    val activeAccount: MinecraftAccount? = null,
    val offlineAccountsUnlocked: Boolean = false,
    val showOfficialAccountRequiredDialog: Boolean = false,
    val msAuthStep: MicrosoftAuthStep = MicrosoftAuthStep.Idle,
    val msCodeCopied: Boolean = false,
    val instances: List<InstanceData> = emptyList(),
    val recentWorlds: List<RecentWorldInfo> = emptyList(),
    val featuredModpacks: List<ModSearchItem> = emptyList(),
    val readyInstanceIds: Set<Int> = emptySet(),
    val diskSummaries: Map<Int, InstanceDiskSummary> = emptyMap(),
    val playStats: Map<Int, InstancePlayStats> = emptyMap(),
    val instanceViewMode: InstanceViewMode = InstanceViewMode.GRID,
    val globalSearchQuery: String = "",
    val instanceSearchQuery: String = "",
    val instanceLoaderFilter: ClientType? = null,
    val instanceVersionFilter: String? = null,
    val instanceStatusFilter: InstanceStatusFilter = InstanceStatusFilter.ALL,
    val instanceSortMode: InstanceSortMode = InstanceSortMode.RECENT,
    val selectedInstanceId: Int? = null,
    val activePanel: MenuPanel = MenuPanel.Play,
    val backStack: List<MenuPanel> = emptyList(),
    val forwardStack: List<MenuPanel> = emptyList(),
    val settingsModalOpen: Boolean = false,
    val consoleInstanceId: Int? = null,
    val pendingDeleteId: Int? = null,
    val downloadState: DownloadNotificationState = DownloadNotificationState(),
    val downloadTasks: List<DownloadTask> = emptyList(),
    val profileInput: String = "",
    val profileError: String? = null,
    val profileSavedMessage: String? = null,
    val hubStatusMessage: String? = null,
    val sandboxDefaultEnabled: Boolean = false,
    val selectedSkinId: String = "",
    val selectedSkinModel: String = "CLASSIC",
    val applyingSkin: Boolean = false,
    val skinApplyMessage: String? = null,
    val skinApplyError: Boolean = false,
    val pendingMrpackImport: com.moddy.moddylauncher.domain.usecase.MrpackPreviewInfo? = null,
    val mrpackImportName: String = "",
    val mrpackImportMcVersion: String = "",
    val pendingArchiveImport: com.moddy.moddylauncher.domain.usecase.InstanceArchivePreview? = null,
    val archiveImportName: String = "",
    val importingArchive: Boolean = false,
    val archiveImportError: String? = null,
    val importedSandboxNoticeInstanceName: String? = null,
) {
    val username: String get() = activeAccount?.username ?: "Player"
    val userUuid: String get() = activeAccount?.id.orEmpty()

    val selectedInstance: InstanceData?
        get() = instances.find { it.id == selectedInstanceId } ?: instances.firstOrNull()

    val isDownloading: Boolean
        get() = downloadState.isActive

    val activeDownloadCount: Int
        get() = downloadTasks.count { it.isActive }

    val availableInstanceVersions: List<String>
        get() = instances.map { it.version }.filter { it.isNotBlank() }.distinct().sortedDescending()

    val globalSearchMatchingInstances: List<InstanceData>
        get() {
            val q = globalSearchQuery.trim().lowercase()
            if (q.isBlank()) return emptyList()
            return instances.filter {
                it.instanceName.lowercase().contains(q) ||
                    it.version.lowercase().contains(q) ||
                    it.clientFilter.lowercase().contains(q)
            }
        }

    val filteredInstances: List<InstanceData>
        get() {
            val q = instanceSearchQuery.trim().lowercase()
            val loader = instanceLoaderFilter
            val ver = instanceVersionFilter
            val filtered = instances.filter { inst ->
                val matchesQuery = q.isBlank() ||
                    inst.instanceName.lowercase().contains(q) ||
                    inst.version.lowercase().contains(q) ||
                    inst.clientFilter.lowercase().contains(q)
                val matchesLoader = loader == null || ClientType.fromName(inst.clientFilter) == loader
                val matchesVersion = ver == null || inst.version == ver
                val matchesStatus = when (instanceStatusFilter) {
                    InstanceStatusFilter.ALL -> true
                    InstanceStatusFilter.INSTALLED -> inst.id in readyInstanceIds
                    InstanceStatusFilter.RUNNING -> inst.id == consoleInstanceId
                }
                matchesQuery && matchesLoader && matchesVersion && matchesStatus
            }
            return when (instanceSortMode) {
                InstanceSortMode.RECENT -> filtered.sortedByDescending { inst ->
                    playStats[inst.id]?.lastPlayedEpochMillis?.takeIf { it > 0L }
                        ?: diskSummaries[inst.id]?.lastUsedMillis
                        ?: inst.id.toLong()
                }
                InstanceSortMode.NAME -> filtered.sortedBy { it.instanceName.lowercase() }
                InstanceSortMode.CREATED -> filtered.sortedByDescending { it.id }
                InstanceSortMode.PLAYTIME -> filtered.sortedByDescending { inst ->
                    playStats[inst.id]?.playTimeSeconds ?: 0L
                }
            }
        }
}

class HomeViewModel(
    private val accountRepository: AccountRepository,
    private val microsoftAuthRepository: MicrosoftAuthRepository,
    private val getInstances: GetInstancesUseCase,
    private val getRecentWorlds: GetRecentWorldsUseCase,
    private val getInstanceDiskSummary: GetInstanceDiskSummaryUseCase,
    private val instanceStatsRepository: InstanceStatsRepository,
    private val duplicateInstanceUseCase: DuplicateInstanceUseCase,
    private val importMrpackUseCase: ImportMrpackUseCase,
    private val importInstanceArchiveUseCase: ImportInstanceArchiveUseCase,
    private val deleteInstanceUseCase: DeleteInstanceUseCase,
    private val prepareInstanceUseCase: PrepareInstanceUseCase,
    private val searchResourcesUseCase: SearchResourcesUseCase,
    private val observeSettings: ObserveSettingsUseCase,
    private val updateSettings: UpdateSettingsUseCase,
    private val downloadTracker: DownloadStateTracker,
    private val processManager: com.moddy.moddylauncher.core.process.InstanceProcessManager,
    private val startupPreloadCache: com.moddy.moddylauncher.core.cache.StartupPreloadCache,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        run {
            val preloaded = getInstances.getCachedOrLoad()
            val snapshot = startupPreloadCache.homeSnapshot
            HomeUiState(
                instances = preloaded,
                recentWorlds = snapshot?.recentWorlds.orEmpty(),
                readyInstanceIds = snapshot?.readyInstanceIds.orEmpty(),
                diskSummaries = snapshot?.diskSummaries.orEmpty(),
                selectedInstanceId = preloaded.firstOrNull()?.id,
            )
        },
    )
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var msLoginJob: Job? = null
    private var activePrepJob: Job? = null

    init {
        observeAccounts()
        observePlayStats()
        observeProcessManager()
        hydratePreloadedInstances()
        loadFeaturedModpacks()

        viewModelScope.launch {
            com.moddy.moddylauncher.core.system.PendingFileImportBus.pendingArchive.collect { incoming ->
                if (incoming != null) {
                    com.moddy.moddylauncher.core.system.PendingFileImportBus.clear()
                    inspectInstanceArchiveFile(incoming)
                }
            }
        }
        observeDownloads()
        observeViewModePreference()
    }

    private fun observeProcessManager() {
        viewModelScope.launch {
            var previous: Int? = null
            processManager.runningInstanceId.collect { runningId ->
                _uiState.update { it.copy(consoleInstanceId = runningId) }
                if (previous != null && runningId == null) {
                    refreshReadinessWorldsAndDisk()
                }
                previous = runningId
            }
        }
    }

    private fun loadFeaturedModpacks() {
        viewModelScope.launch {
            val page = runCatching {
                withContext(Dispatchers.IO) {
                    searchResourcesUseCase(
                        platform = ModPlatform.MODRINTH,
                        resourceType = ResourceType.MODPACK,
                        query = "",
                        sort = ResourceSortOption.DOWNLOADS,
                        page = 0,
                        pageSize = 8,
                    )
                }
            }.getOrNull()
            if (page != null && page.items.isNotEmpty()) {
                _uiState.update { it.copy(featuredModpacks = page.items) }
            }
        }
    }

    private fun observeAccounts() {
        viewModelScope.launch {
            accountRepository.observeAccounts().collect { list ->
                _uiState.update {
                    it.copy(
                        accounts = list,
                        offlineAccountsUnlocked = OfflineBypassConfig.isOfflineAccountUnlocked(list),
                    )
                }
            }
        }
        viewModelScope.launch {
            accountRepository.observeActiveAccount().collect { active ->
                _uiState.update { it.copy(activeAccount = active) }
            }
        }
    }

    private fun observePlayStats() {
        viewModelScope.launch {
            instanceStatsRepository.observeStats().collect { stats ->
                _uiState.update { it.copy(playStats = stats) }
            }
        }
    }

    private fun observeViewModePreference() {
        viewModelScope.launch {
            observeSettings().collect { settings ->
                _uiState.update {
                    it.copy(
                        instanceViewMode = settings.instanceViewMode,
                        sandboxDefaultEnabled = settings.sandboxDefaultEnabled,
                        selectedSkinId = settings.selectedSkinId,
                        selectedSkinModel = settings.selectedSkinModel,
                    )
                }
            }
        }
    }

    private fun observeDownloads() {
        viewModelScope.launch {
            downloadTracker.state.collect { dlState ->
                _uiState.update { it.copy(downloadState = dlState) }
                if (dlState.completed && !dlState.isActive && dlState.error.isNullOrBlank()) {
                    refreshReadinessWorldsAndDisk()
                    val completedTaskId = dlState.taskId
                    viewModelScope.launch {
                        delay(1500L)
                        val latest = downloadTracker.state.value
                        if (latest.completed && !latest.isActive && latest.taskId == completedTaskId) {
                            downloadTracker.dismiss()
                        }
                    }
                }
            }
        }
        viewModelScope.launch {
            downloadTracker.tasks.collect { list ->
                _uiState.update { it.copy(downloadTasks = list) }
            }
        }
    }

    fun onGlobalSearchChange(query: String) {
        _uiState.update { it.copy(globalSearchQuery = query) }
    }

    fun submitGlobalSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        _uiState.update {
            it.copy(
                globalSearchQuery = "",
                activePanel = MenuPanel.Resources(CatalogFilterPreset(initialQuery = trimmed)),
                pendingDeleteId = null,
            )
        }
    }

    fun onInstanceSearchChange(query: String) {
        _uiState.update { it.copy(instanceSearchQuery = query) }
    }

    fun onInstanceLoaderFilterChange(loader: ClientType?) {
        _uiState.update { it.copy(instanceLoaderFilter = loader) }
    }

    fun onInstanceVersionFilterChange(version: String?) {
        _uiState.update { it.copy(instanceVersionFilter = version) }
    }

    fun onInstanceStatusFilterChange(status: InstanceStatusFilter) {
        _uiState.update { it.copy(instanceStatusFilter = status) }
    }

    fun onInstanceSortModeChange(mode: InstanceSortMode) {
        _uiState.update { it.copy(instanceSortMode = mode) }
    }

    fun clearInstanceFilters() {
        _uiState.update {
            it.copy(
                instanceSearchQuery = "",
                instanceLoaderFilter = null,
                instanceVersionFilter = null,
                instanceStatusFilter = InstanceStatusFilter.ALL,
            )
        }
    }

    fun cancelDownloadTask(taskId: String) {
        downloadTracker.cancelTask(taskId)
    }

    fun retryDownloadTask(taskId: String) {
        downloadTracker.retryTask(taskId)
    }

    fun clearCompletedDownloads() {
        downloadTracker.clearCompleted()
    }

    private fun hydratePreloadedInstances() {
        // If SplashViewModel already preloaded instances, worlds, readiness, and disk summaries,
        // HomeUiState already has the complete snapshot on frame 1 — skip redundant disk scans.
        if (startupPreloadCache.homeSnapshot != null) return
        viewModelScope.launch {
            val list = _uiState.value.instances.ifEmpty {
                withContext(Dispatchers.IO) { getInstances.getCachedOrLoad() }
            }
            val readyIds = withContext(Dispatchers.IO) {
                list.filter { prepareInstanceUseCase.isReady(it) }.map { it.id }.toSet()
            }
            val recent = withContext(Dispatchers.IO) {
                getRecentWorlds(list, limit = null)
            }
            val summaries = withContext(Dispatchers.IO) {
                getInstanceDiskSummary(list)
            }
            startupPreloadCache.updateHomeSnapshot(
                recentWorlds = recent,
                worldsByInstanceId = emptyMap(),
                readyInstanceIds = readyIds,
                diskSummaries = summaries,
            )
            _uiState.update { state ->
                val resolvedSelection = when {
                    state.selectedInstanceId != null && list.any { it.id == state.selectedInstanceId } -> state.selectedInstanceId
                    else -> list.firstOrNull()?.id
                }
                state.copy(
                    instances = list,
                    recentWorlds = recent,
                    readyInstanceIds = readyIds,
                    diskSummaries = summaries,
                    selectedInstanceId = resolvedSelection,
                    pendingDeleteId = null,
                )
            }
        }
    }

    fun loadInstances(selectLatest: Boolean = false, selectId: Int? = null) {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { getInstances() }
            val readyIds = withContext(Dispatchers.IO) {
                list.filter { prepareInstanceUseCase.isReady(it) }.map { it.id }.toSet()
            }
            val recent = withContext(Dispatchers.IO) {
                getRecentWorlds(list, limit = null)
            }
            val summaries = withContext(Dispatchers.IO) {
                getInstanceDiskSummary(list)
            }
            _uiState.update { state ->
                val resolvedSelection = when {
                    selectId != null && list.any { it.id == selectId } -> selectId
                    selectLatest && list.isNotEmpty() -> list.last().id
                    state.selectedInstanceId != null && list.any { it.id == state.selectedInstanceId } -> state.selectedInstanceId
                    else -> list.firstOrNull()?.id
                }
                state.copy(
                    instances = list,
                    recentWorlds = recent,
                    readyInstanceIds = readyIds,
                    diskSummaries = summaries,
                    selectedInstanceId = resolvedSelection,
                    pendingDeleteId = null,
                )
            }
        }
    }

    private fun refreshReadinessWorldsAndDisk() {
        viewModelScope.launch {
            val list = _uiState.value.instances
            val readyIds = withContext(Dispatchers.IO) {
                list.filter { prepareInstanceUseCase.isReady(it) }.map { it.id }.toSet()
            }
            val recent = withContext(Dispatchers.IO) {
                getRecentWorlds(list, limit = null)
            }
            val summaries = withContext(Dispatchers.IO) {
                getInstanceDiskSummary(list)
            }
            _uiState.update {
                it.copy(
                    readyInstanceIds = readyIds,
                    recentWorlds = recent,
                    diskSummaries = summaries,
                )
            }
        }
    }

    fun setInstanceViewMode(mode: InstanceViewMode) {
        if (_uiState.value.instanceViewMode == mode) return
        _uiState.update { it.copy(instanceViewMode = mode) }
        viewModelScope.launch(Dispatchers.IO) {
            updateSettings { it.copy(instanceViewMode = mode) }
        }
    }

    fun openPanel(panel: MenuPanel) {
        if (panel == MenuPanel.Settings) {
            openSettingsModal()
            return
        }
        if (panel != MenuPanel.Profile) {
            cancelMicrosoftLogin()
        }
        navigateToPanel(panel)
        if (panel == MenuPanel.Play) {
            loadInstances()
        }
    }

    fun openSettingsModal() {
        _uiState.update { it.copy(settingsModalOpen = true) }
    }

    fun closeSettingsModal() {
        _uiState.update { it.copy(settingsModalOpen = false) }
    }

    private fun navigateToPanel(target: MenuPanel) {
        _uiState.update { state ->
            if (state.activePanel == target) {
                state.copy(pendingDeleteId = null)
            } else {
                state.copy(
                    activePanel = target,
                    backStack = (state.backStack + state.activePanel).takeLast(20),
                    forwardStack = emptyList(),
                    pendingDeleteId = null,
                    profileError = null,
                    profileSavedMessage = null,
                    hubStatusMessage = null,
                )
            }
        }
    }

    fun navigateBack() {
        _uiState.update { state ->
            val previous = state.backStack.lastOrNull() ?: return@update state
            state.copy(
                activePanel = previous,
                backStack = state.backStack.dropLast(1),
                forwardStack = (listOf(state.activePanel) + state.forwardStack).take(20),
                pendingDeleteId = null,
            )
        }
    }

    fun navigateForward() {
        _uiState.update { state ->
            val next = state.forwardStack.firstOrNull() ?: return@update state
            state.copy(
                activePanel = next,
                backStack = (state.backStack + state.activePanel).takeLast(20),
                forwardStack = state.forwardStack.drop(1),
                pendingDeleteId = null,
            )
        }
    }

    fun openResourcesWithPreset(preset: CatalogFilterPreset?) {
        navigateToPanel(MenuPanel.Resources(preset))
    }

    fun openInstanceDetail(instanceId: Int) {
        _uiState.update { it.copy(selectedInstanceId = instanceId) }
        navigateToPanel(MenuPanel.InstanceDetail(instanceId))
    }

    fun openCreateInstance(preset: InstanceCreatePreset? = null) {
        navigateToPanel(MenuPanel.CreateInstance(preset))
    }

    fun backToPlayHub() {
        navigateToPanel(MenuPanel.Play)
        loadInstances()
    }

    fun closePanel() {
        cancelMicrosoftLogin()
        if (_uiState.value.settingsModalOpen) {
            closeSettingsModal()
            return
        }
        navigateToPanel(MenuPanel.Play)
    }

    fun dismissOfficialAccountDialog() {
        _uiState.update { it.copy(showOfficialAccountRequiredDialog = false) }
    }

    fun openAccountsFromOfficialDialog() {
        _uiState.update {
            it.copy(
                showOfficialAccountRequiredDialog = false,
                activePanel = MenuPanel.Profile,
            )
        }
    }

    fun dismissImportedSandboxNotice() {
        _uiState.update { it.copy(importedSandboxNoticeInstanceName = null) }
    }

    fun launchInstance(id: Int, sandboxOverride: Boolean? = null) {
        // If already running, navigate straight to the embedded Console tab
        if (processManager.isRunning(id)) {
            _uiState.update {
                it.copy(
                    selectedInstanceId = id,
                    activePanel = MenuPanel.InstanceDetail(id, openConsole = true),
                )
            }
            return
        }
        val state = _uiState.value
        if (!OfflineBypassConfig.canLaunchMinecraft(state.accounts, state.activeAccount)) {
            LauncherActivityLogger.warn("AUTH", "Blocked game launch for instance #$id: official Microsoft/Minecraft account required")
            _uiState.update { it.copy(showOfficialAccountRequiredDialog = true) }
            return
        }
        if (state.isDownloading) return
        val instance = state.instances.find { it.id == id } ?: return

        _uiState.update { it.copy(selectedInstanceId = id, hubStatusMessage = null) }

        val taskId = downloadTracker.enqueueTask(
            title = instance.instanceName,
            kind = DownloadTaskKind.INSTANCE_PREP,
            stage = "Checking instance files...",
            instanceId = instance.id,
            onRetry = { launchInstance(id, sandboxOverride) },
        )

        val job = viewModelScope.launch {
            try {
                val ready = withContext(Dispatchers.IO) { prepareInstanceUseCase.isReady(instance) }
                if (ready) {
                    downloadTracker.completeTask(taskId, "Files verified — launching game")
                    processManager.launchInstance(id, sandboxOverride = sandboxOverride)
                    _uiState.update {
                        it.copy(
                            activePanel = MenuPanel.InstanceDetail(id, openConsole = true),
                            hubStatusMessage = null,
                        )
                    }
                    return@launch
                }

                withContext(Dispatchers.IO) {
                    prepareInstanceUseCase(instance) { line ->
                        processManager.appendLine(id, line)
                    }
                }

                val verifiedReady = withContext(Dispatchers.IO) { prepareInstanceUseCase.isReady(instance) }
                if (verifiedReady) {
                    refreshReadinessWorldsAndDisk()
                    processManager.launchInstance(id, sandboxOverride = sandboxOverride)
                    _uiState.update {
                        it.copy(
                            activePanel = MenuPanel.InstanceDetail(id, openConsole = true),
                            hubStatusMessage = null,
                        )
                    }
                } else {
                    val msg = "Files for '${instance.instanceName}' are incomplete. Retry download."
                    downloadTracker.failTask(taskId, msg)
                    _uiState.update { it.copy(hubStatusMessage = msg) }
                }
            } catch (_: CancellationException) {
                refreshReadinessWorldsAndDisk()
            } catch (e: Exception) {
                val msg = e.message ?: "Failed to prepare instance."
                downloadTracker.failTask(taskId, msg)
                processManager.appendLine(id, "[ERROR] $msg")
                _uiState.update { it.copy(hubStatusMessage = msg) }
            }
        }
        activePrepJob = job
        downloadTracker.registerTaskControls(
            taskId = taskId,
            onCancel = { job.cancel() },
            onRetry = { launchInstance(id, sandboxOverride) },
        )
    }

    fun prepareInstanceOnly(id: Int) {
        if (_uiState.value.isDownloading) return
        val instance = _uiState.value.instances.find { it.id == id } ?: return
        _uiState.update { it.copy(selectedInstanceId = id, hubStatusMessage = null) }

        val taskId = downloadTracker.enqueueTask(
            title = instance.instanceName,
            kind = DownloadTaskKind.INSTANCE_PREP,
            stage = "Downloading runtime & game files...",
            instanceId = instance.id,
            onRetry = { prepareInstanceOnly(id) },
        )

        val job = viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    prepareInstanceUseCase(instance)
                }
                refreshReadinessWorldsAndDisk()
            } catch (_: CancellationException) {
                refreshReadinessWorldsAndDisk()
            } catch (err: Exception) {
                val msg = err.message ?: "Download failed."
                downloadTracker.failTask(taskId, msg)
                refreshReadinessWorldsAndDisk()
                _uiState.update { it.copy(hubStatusMessage = msg) }
            }
        }
        activePrepJob = job
        downloadTracker.registerTaskControls(
            taskId = taskId,
            onCancel = { job.cancel() },
            onRetry = { prepareInstanceOnly(id) },
        )
    }

    fun duplicateInstance(id: Int) {
        val source = _uiState.value.instances.find { it.id == id } ?: return
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) { duplicateInstanceUseCase(source) }
            }
            result.onSuccess { created ->
                loadInstances(selectId = created.id)
                _uiState.update { it.copy(hubStatusMessage = "Duplicated instance: '${created.instanceName}'.") }
            }.onFailure { err ->
                _uiState.update { it.copy(hubStatusMessage = err.message ?: "Failed to duplicate instance.") }
            }
        }
    }

    fun importLocalMrpack() {
        if (_uiState.value.isDownloading) return
        viewModelScope.launch {
            val file = FilePickerController.pick(
                mode = FilePickerMode.OPEN_FILE,
                title = "Import Instance or Modpack (.moddyinst, .mrpack, .zip)",
                filters = listOf(
                    FilePickerFilter("Instance / Modpack (*.moddyinst, *.mrpack, *.zip)", listOf("moddyinst", "mrpack", "zip")),
                    FilePickerFilter("ModdyLauncher Instance (*.moddyinst, *.zip)", listOf("moddyinst", "zip")),
                    FilePickerFilter("Modrinth Modpack (*.mrpack)", listOf("mrpack")),
                ),
            ) ?: return@launch

            val isModdyArchive = withContext(Dispatchers.IO) {
                runCatching {
                    java.util.zip.ZipFile(file).use { zip ->
                        zip.getEntry(com.moddy.moddylauncher.domain.usecase.ExportInstanceArchiveUseCase.MANIFEST_ENTRY) != null
                    }
                }.getOrDefault(false)
            }
            if (isModdyArchive || file.extension.equals("moddyinst", ignoreCase = true)) {
                inspectInstanceArchiveFile(file)
            } else {
                inspectLocalMrpack(file)
            }
        }
    }

    fun inspectInstanceArchiveFile(file: java.io.File) {
        viewModelScope.launch {
            val previewRes = runCatching {
                withContext(Dispatchers.IO) {
                    com.moddy.moddylauncher.domain.usecase.InspectInstanceArchiveUseCase()(file)
                }
            }
            previewRes.onSuccess { preview ->
                _uiState.update {
                    it.copy(
                        pendingArchiveImport = preview,
                        archiveImportName = preview.instanceName,
                        importingArchive = false,
                        archiveImportError = null,
                    )
                }
            }.onFailure { err ->
                val msg = err.message ?: "Failed to read .moddyinst archive."
                LauncherActivityLogger.error("INSTANCE", "Inspection failed for ${file.name}", err)
                _uiState.update { it.copy(hubStatusMessage = msg) }
            }
        }
    }

    fun onArchiveImportNameChange(value: String) {
        _uiState.update { it.copy(archiveImportName = value, archiveImportError = null) }
    }

    fun dismissArchiveImportDialog() {
        if (_uiState.value.importingArchive) return
        _uiState.update {
            it.copy(
                pendingArchiveImport = null,
                archiveImportName = "",
                archiveImportError = null,
            )
        }
    }

    fun confirmArchiveImport() {
        val state = _uiState.value
        val preview = state.pendingArchiveImport ?: return
        if (state.importingArchive) return
        val chosenName = state.archiveImportName.trim().ifBlank { preview.instanceName }

        _uiState.update { it.copy(importingArchive = true, archiveImportError = null) }

        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    importInstanceArchiveUseCase(
                        archiveFile = preview.archiveFile,
                        customName = chosenName,
                    )
                }
            }
            result.onSuccess { imported ->
                loadInstances(selectId = imported.id)
                _uiState.update {
                    it.copy(
                        pendingArchiveImport = null,
                        archiveImportName = "",
                        importingArchive = false,
                        archiveImportError = null,
                        activePanel = MenuPanel.InstanceDetail(imported.id),
                        importedSandboxNoticeInstanceName = imported.instanceName,
                        hubStatusMessage = "Imported '${imported.instanceName}' with Sandbox Mode enabled by default.",
                    )
                }
            }.onFailure { err ->
                val msg = err.message ?: "Failed to import instance archive."
                LauncherActivityLogger.error("INSTANCE", "Import failed for ${preview.archiveFile.name}", err)
                _uiState.update {
                    it.copy(
                        importingArchive = false,
                        archiveImportError = msg,
                    )
                }
            }
        }
    }

    private fun inspectLocalMrpack(file: java.io.File) {
        viewModelScope.launch {
            val previewRes = runCatching {
                withContext(Dispatchers.IO) { importMrpackUseCase.inspect(file) }
            }
            previewRes.onSuccess { preview ->
                _uiState.update {
                    it.copy(
                        pendingMrpackImport = preview,
                        mrpackImportName = preview.name,
                        mrpackImportMcVersion = preview.minecraftVersion,
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(hubStatusMessage = err.message ?: "Invalid .mrpack archive.")
                }
            }
        }
    }

    fun onMrpackImportNameChange(name: String) {
        _uiState.update { it.copy(mrpackImportName = name) }
    }

    fun onMrpackImportMcVersionChange(mcVersion: String) {
        _uiState.update { it.copy(mrpackImportMcVersion = mcVersion) }
    }

    fun dismissMrpackImportDialog() {
        _uiState.update {
            it.copy(
                pendingMrpackImport = null,
                mrpackImportName = "",
                mrpackImportMcVersion = "",
            )
        }
    }

    fun confirmMrpackImport() {
        val preview = _uiState.value.pendingMrpackImport ?: return
        val customName = _uiState.value.mrpackImportName.trim().ifBlank { preview.name }
        val mcVersion = _uiState.value.mrpackImportMcVersion.trim().ifBlank { preview.minecraftVersion }
        dismissMrpackImportDialog()
        importMrpackFile(preview.file, customName = customName, mcVersionOverride = mcVersion)
    }

    private fun importMrpackFile(
        file: java.io.File,
        customName: String? = null,
        mcVersionOverride: String? = null,
    ) {
        val taskId = downloadTracker.enqueueTask(
            title = customName ?: file.nameWithoutExtension,
            kind = DownloadTaskKind.MODPACK,
            stage = "Importing .mrpack...",
            onRetry = { importMrpackFile(file, customName, mcVersionOverride) },
        )
        val job = viewModelScope.launch {
            try {
                val imported = withContext(Dispatchers.IO) {
                    importMrpackUseCase(
                        mrpackFile = file,
                        customName = customName,
                        minecraftVersionOverride = mcVersionOverride,
                    )
                }
                loadInstances(selectId = imported.id)
                _uiState.update {
                    it.copy(
                        activePanel = MenuPanel.InstanceDetail(imported.id),
                        importedSandboxNoticeInstanceName = imported.instanceName,
                        hubStatusMessage = "Imported '${imported.instanceName}' with Sandbox Mode enabled by default.",
                    )
                }
            } catch (_: CancellationException) {
                loadInstances()
            } catch (e: Exception) {
                val msg = e.message ?: "Failed to import .mrpack."
                downloadTracker.failTask(taskId, msg)
                _uiState.update { it.copy(hubStatusMessage = msg) }
            }
        }
        downloadTracker.registerTaskControls(
            taskId = taskId,
            onCancel = { job.cancel() },
            onRetry = { importMrpackFile(file, customName, mcVersionOverride) },
        )
    }

    fun dismissDownloadNotification() {
        downloadTracker.dismiss()
    }

    fun closeConsole() {
        _uiState.update { it.copy(consoleInstanceId = null) }
        refreshReadinessWorldsAndDisk()
    }

    fun requestDeleteInstance(id: Int) {
        if (_uiState.value.consoleInstanceId == id) {
            _uiState.update {
                it.copy(hubStatusMessage = "Close the running game before deleting this instance.")
            }
            return
        }
        _uiState.update { it.copy(pendingDeleteId = id) }
    }

    fun cancelDeleteInstance() {
        _uiState.update { it.copy(pendingDeleteId = null) }
    }

    fun confirmDeleteInstance(id: Int) {
        if (_uiState.value.consoleInstanceId == id) {
            _uiState.update {
                it.copy(
                    pendingDeleteId = null,
                    hubStatusMessage = "Close the running game before deleting this instance.",
                )
            }
            return
        }
        _uiState.update { it.copy(pendingDeleteId = null) }
        viewModelScope.launch {
            withContext(Dispatchers.IO) { deleteInstanceUseCase(id) }
            loadInstances()
        }
    }

    fun onInstanceCreated() {
        loadInstances(selectLatest = true)
        _uiState.update { it.copy(activePanel = MenuPanel.Play) }
    }

    fun onModpackInstanceCreated(instanceId: Int) {
        loadInstances(selectId = instanceId)
        _uiState.update { it.copy(activePanel = MenuPanel.InstanceDetail(instanceId)) }
    }

    fun onInstanceDetailUpdated() {
        loadInstances()
    }

    fun onInstanceDuplicated(newId: Int) {
        loadInstances(selectId = newId)
        _uiState.update { it.copy(activePanel = MenuPanel.InstanceDetail(newId)) }
    }

    fun onInstanceDetailDeleted() {
        loadInstances()
        _uiState.update { it.copy(activePanel = MenuPanel.Play) }
    }

    // ==============================
    // Multi-Account & Microsoft Auth in Profile Panel
    // ==============================

    fun onProfileInputChange(value: String) {
        _uiState.update {
            it.copy(
                profileInput = value,
                profileError = null,
                profileSavedMessage = null,
            )
        }
    }

    fun addOfflineAccount() {
        val state = _uiState.value
        val unlocked = OfflineBypassConfig.isOfflineAccountUnlocked(state.accounts)
        if (!unlocked) {
            _uiState.update {
                it.copy(
                    offlineAccountsUnlocked = false,
                    profileError = "Sign in with an official Microsoft/Minecraft account first to unlock offline accounts.",
                )
            }
            return
        }
        val sanitized = CreateUserUseCase.sanitizeUsername(state.profileInput)
        if (sanitized.length < 3) {
            _uiState.update {
                it.copy(profileError = "Usa al menos 3 caracteres (letras, numeros o _).")
            }
            return
        }

        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { accountRepository.addOfflineAccount(sanitized) }
            _uiState.update {
                it.copy(
                    profileInput = "",
                    profileError = null,
                    profileSavedMessage = "Cuenta sin conexion '${saved.username}' activada.",
                )
            }
        }
    }

    fun switchAccount(accountId: String) {
        val state = _uiState.value
        val target = state.accounts.find { it.id == accountId } ?: return
        if (!target.isOfficial && !OfflineBypassConfig.isOfflineAccountUnlocked(state.accounts)) {
            _uiState.update {
                it.copy(
                    offlineAccountsUnlocked = false,
                    profileError = "Sign in with an official Microsoft/Minecraft account first to use offline accounts.",
                )
            }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            accountRepository.setActiveAccount(accountId)
        }
        _uiState.update { it.copy(profileSavedMessage = "Cuenta activa cambiada.", profileError = null) }
    }

    fun removeAccount(accountId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            accountRepository.removeAccount(accountId)
        }
    }


    fun persistSkinSelection(skinId: String, modelTypeName: String) {
        updateSettings {
            it.copy(selectedSkinId = skinId, selectedSkinModel = modelTypeName)
        }
        _uiState.update { it.copy(selectedSkinId = skinId, selectedSkinModel = modelTypeName) }
    }

    fun applySelectedSkinToAccount(
        skin: com.moddy.moddylauncher.core.skin.SkinEntry,
        modelType: com.moddy.moddylauncher.core.skin.SkinModelType,
    ) {
        val active = _uiState.value.activeAccount
        if (active == null || !active.isOfficial) {
            _uiState.update {
                it.copy(hubStatusMessage = "Sign in with an official Microsoft account to apply skins in-game. Offline accounts cannot change Mojang skins.")
            }
            return
        }
        if (_uiState.value.applyingSkin) return

        viewModelScope.launch {
            _uiState.update { it.copy(applyingSkin = true, hubStatusMessage = null, skinApplyMessage = null, skinApplyError = false) }
            try {
                val bytes = withContext(Dispatchers.IO) {
                    skin.pixels64x64.let { com.moddy.moddylauncher.core.skin.SkinLibraryManager.encodeSkinPngBytes(it) }
                        .takeIf { it.isNotEmpty() }
                        ?: skin.filePath?.let { java.io.File(it) }?.takeIf { it.exists() }?.readBytes()
                        ?: error("Selected skin has no PNG data to upload.")
                }
                val variant = if (modelType == com.moddy.moddylauncher.core.skin.SkinModelType.SLIM) "slim" else "classic"
                val updated = withContext(Dispatchers.IO) {
                    val fresh = accountRepository.ensureFreshActiveAccount() ?: active
                    val applied = microsoftAuthRepository.applySkinToProfile(fresh, bytes, variant)
                    accountRepository.saveAccount(applied, makeActive = true)
                }
                persistSkinSelection(skin.id, modelType.name)
                _uiState.update {
                    it.copy(
                        applyingSkin = false,
                        skinApplyError = false,
                        skinApplyMessage = "Skin applied to ${updated.username}. It may take a moment to appear in-game.",
                        hubStatusMessage = "Skin applied to ${updated.username}.",
                    )
                }
            } catch (e: Exception) {
                val msg = e.message ?: "Failed to apply skin to Minecraft profile."
                _uiState.update {
                    it.copy(
                        applyingSkin = false,
                        skinApplyError = true,
                        skinApplyMessage = msg,
                        hubStatusMessage = msg,
                    )
                }
            }
        }
    }
    fun startMicrosoftLoginInProfile() {
        cancelMicrosoftLogin()
        _uiState.update {
            it.copy(
                msAuthStep = MicrosoftAuthStep.RequestingCode,
                msCodeCopied = false,
                profileError = null,
                profileSavedMessage = null,
            )
        }

        msLoginJob = viewModelScope.launch {
            try {
                val codeInfo = withContext(Dispatchers.IO) {
                    microsoftAuthRepository.requestDeviceCode()
                }
                _uiState.update { it.copy(msAuthStep = MicrosoftAuthStep.WaitingForUser(codeInfo)) }

                val account = withContext(Dispatchers.IO) {
                    microsoftAuthRepository.completeDeviceCodeLogin(codeInfo) { step ->
                        _uiState.update { it.copy(msAuthStep = step) }
                    }
                }
                withContext(Dispatchers.IO) {
                    accountRepository.saveAccount(account, makeActive = true)
                }
                _uiState.update {
                    it.copy(
                        msAuthStep = MicrosoftAuthStep.Idle,
                        profileSavedMessage = "Cuenta oficial '${account.username}' conectada.",
                    )
                }
            } catch (e: Exception) {
                val msg = e.message ?: "Error conectando con Microsoft."
                _uiState.update {
                    it.copy(
                        msAuthStep = MicrosoftAuthStep.Error(msg),
                        profileError = msg,
                    )
                }
            }
        }
    }

    fun copyMsCode(code: String) {
        runCatching {
            Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(code), null)
            _uiState.update { it.copy(msCodeCopied = true) }
        }
    }

    fun cancelMicrosoftLogin() {
        msLoginJob?.cancel()
        msLoginJob = null
        _uiState.update { it.copy(msAuthStep = MicrosoftAuthStep.Idle, msCodeCopied = false) }
    }

    override fun onCleared() {
        cancelMicrosoftLogin()
        super.onCleared()
    }
}
