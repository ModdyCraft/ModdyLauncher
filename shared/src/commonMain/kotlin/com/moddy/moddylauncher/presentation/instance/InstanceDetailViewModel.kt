package com.moddy.moddylauncher.presentation.instance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.files.FilePickerController
import com.moddy.moddylauncher.core.files.FilePickerFilter
import com.moddy.moddylauncher.core.files.FilePickerMode
import com.moddy.moddylauncher.core.logging.LauncherActivityLogger
import com.moddy.moddylauncher.core.process.InstanceConsoleSession
import com.moddy.moddylauncher.core.process.InstanceProcessManager
import com.moddy.moddylauncher.domain.model.*
import com.moddy.moddylauncher.domain.repository.InstanceStatsRepository
import com.moddy.moddylauncher.domain.usecase.*
import com.moddy.moddylauncher.presentation.components.LauncherToastBus
import com.moddy.moddylauncher.presentation.components.LauncherToastKind
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File

enum class InstanceExportFormat {
    MODDY_ARCHIVE,
    MRPACK,
}

enum class InstanceDetailTab(val title: String) {
    RESOURCES("Content"),
    FILES("Files"),
    CONSOLE("Console"),
    LOGS("Logs"),
    SCREENSHOTS("Screenshots"),
    CONFIG("Settings"),
}

enum class InstanceResourceCategory(val title: String, val resourceType: ResourceType?) {
    MODS("Mods", ResourceType.MOD),
    SHADERS("Shaders", ResourceType.SHADER),
    RESOURCE_PACKS("Resource Packs", ResourceType.RESOURCE_PACK),
    DATAPACKS("Datapacks", ResourceType.DATAPACK),
    WORLDS("Mundos", null),
}

data class InstanceConfigSnapshot(
    val instanceName: String,
    val iconKey: String,
    val versionFilter: VersionType,
    val clientFilter: ClientType,
    val version: String,
    val loaderVersion: String,
    val javaExecutable: String,
    val jvmArgs: String,
    val width: String,
    val height: String,
    val fullWindow: Boolean,
    val sandboxEnabled: Boolean,
)

data class PostLoaderUpdateSummary(
    val loaderName: String,
    val previousVersion: String,
    val newVersion: String,
    val checkingResources: Boolean = false,
    val pendingUpdates: List<PendingResourceUpdate> = emptyList(),
    val updatingFileNames: Set<String> = emptySet(),
    val updatedFileNames: Set<String> = emptySet(),
    val updatingAll: Boolean = false,
    val error: String? = null,
)

enum class InstanceSyncOperationMode {
    VERSION_SYNC,
    REPAIR,
}

enum class SyncStepStatus {
    PENDING,
    IN_PROGRESS,
    DONE,
    WARNING,
    FAILED,
}

data class InstanceSyncStep(
    val id: String,
    val labelKey: String,
    val status: SyncStepStatus = SyncStepStatus.PENDING,
    val detail: String = "",
)

data class InstanceSyncModalState(
    val mode: InstanceSyncOperationMode,
    val instanceName: String,
    val subtitle: String,
    val steps: List<InstanceSyncStep>,
    val recentLogs: List<String> = emptyList(),
    val inProgress: Boolean = true,
    val completed: Boolean = false,
    val checkedFiles: Int = 0,
    val repairedFiles: Int = 0,
    val loaderVerified: Boolean = false,
    val pendingUpdateCount: Int = 0,
    val deferredPostLoaderUpdate: PostLoaderUpdateSummary? = null,
    val error: String? = null,
)

data class InstanceDetailUiState(
    val instance: InstanceData? = null,
    val activeTab: InstanceDetailTab = InstanceDetailTab.RESOURCES,
    val resourceCategory: InstanceResourceCategory = InstanceResourceCategory.MODS,
    val playtimeLabel: String = "Sin jugar",
    // Embedded Console session
    val consoleSession: InstanceConsoleSession? = null,
    // Config fields (draft until Save/Apply)
    val configBaseline: InstanceConfigSnapshot? = null,
    val instanceName: String = "",
    val iconKey: String = InstanceIcon.DEFAULT.key,
    val availableVersionTypes: List<VersionType> = listOf(VersionType.Release),
    val versionFilter: VersionType = VersionType.Release,
    val clientFilter: ClientType = ClientType.Vanilla,
    val version: String = "",
    val versions: List<String> = emptyList(),
    val loaderVersion: String = "",
    val loaderVersions: List<String> = emptyList(),
    val loaderVersionEntries: List<ModLoaderVersion> = emptyList(),
    val showUnstableLoaders: Boolean = true,
    val baseVersionUnlocked: Boolean = false,
    val loadingLoaderVersions: Boolean = false,
    val ramGb: Int = 4,
    val javaExecutable: String = "Default",
    val jreList: List<String> = listOf("Default"),
    val jvmArgs: String = AppConfig.DEFAULT_JVM_ARGS,
    val width: String = "",
    val height: String = "",
    val fullWindow: Boolean = false,
    val sandboxEnabled: Boolean = false,
    val instanceFolderPath: String = "",
    // Export security warning dialog
    val showExportWarningDialog: Boolean = false,
    val exportFormat: InstanceExportFormat = InstanceExportFormat.MODDY_ARCHIVE,
    // Installed resources & worlds
    val installedResources: List<InstalledModFile> = emptyList(),
    val worlds: List<InstanceWorldInfo> = emptyList(),
    val resourceSearchQuery: String = "",
    val incompatibleFileReasons: Map<String, String> = emptyMap(),
    val updatingFileName: String? = null,
    val updatingAll: Boolean = false,
    val pendingDeleteWorld: String? = null,
    val confirmingDeleteInstance: Boolean = false,
    // Logs & Crash Reports
    val logFiles: List<InstanceLogFileInfo> = emptyList(),
    val selectedLogPath: String? = null,
    val logContent: String = "",
    val logFilterQuery: String = "",
    // Screenshots
    val screenshots: List<InstanceScreenshotInfo> = emptyList(),
    // Repair, Sync & Update Loader workflows
    val repairing: Boolean = false,
    val syncingResources: Boolean = false,
    val syncModalState: InstanceSyncModalState? = null,
    val repairReport: InstanceRepairReport? = null,
    val updatingLoader: Boolean = false,
    val postLoaderUpdate: PostLoaderUpdateSummary? = null,
    // Status
    val loading: Boolean = false,
    val saving: Boolean = false,
    val busyAction: Boolean = false,
    val error: String? = null,
) {
    val needsLoaderVersion: Boolean get() = clientFilter != ClientType.Vanilla

    val currentConfigSnapshot: InstanceConfigSnapshot
        get() = InstanceConfigSnapshot(
            instanceName = instanceName,
            iconKey = iconKey,
            versionFilter = versionFilter,
            clientFilter = clientFilter,
            version = version,
            loaderVersion = if (needsLoaderVersion) loaderVersion else "",
            javaExecutable = javaExecutable.ifBlank { "Default" },
            jvmArgs = jvmArgs,
            width = width,
            height = height,
            fullWindow = fullWindow,
            sandboxEnabled = sandboxEnabled,
        )

    val hasUnsavedConfigChanges: Boolean
        get() = configBaseline != null && currentConfigSnapshot != configBaseline

    val hasVersionOrLoaderChange: Boolean
        get() {
            val base = configBaseline ?: return false
            val current = currentConfigSnapshot
            return current.versionFilter != base.versionFilter ||
                current.version != base.version ||
                current.clientFilter != base.clientFilter ||
                current.loaderVersion != base.loaderVersion
        }

    val visibleLoaderEntries: List<ModLoaderVersion>
        get() = if (showUnstableLoaders) {
            loaderVersionEntries
        } else {
            val releases = loaderVersionEntries.filter { it.stability == LoaderVersionStability.RELEASE }
            releases.ifEmpty { loaderVersionEntries }
        }

    val hasUnstableLoaderBuilds: Boolean
        get() = loaderVersionEntries.any { it.stability != LoaderVersionStability.RELEASE }

    /**
     * Latest compatible loader version available for the saved instance's Minecraft version.
     */
    val latestAvailableLoader: ModLoaderVersion?
        get() {
            if (!needsLoaderVersion) return null
            val pool = visibleLoaderEntries
            return pool.firstOrNull()
        }

    val hasNewerLoaderAvailable: Boolean
        get() {
            val savedVersion = instance?.loaderVersion.orEmpty()
            val latest = latestAvailableLoader?.version.orEmpty()
            return needsLoaderVersion && latest.isNotBlank() && savedVersion.isNotBlank() && latest != savedVersion
        }

    val filteredInstalledResources: List<InstalledModFile>
        get() {
            val q = resourceSearchQuery.trim()
            if (q.isEmpty()) return installedResources
            return installedResources.filter { file ->
                file.displayName.contains(q, ignoreCase = true) ||
                    file.fileName.contains(q, ignoreCase = true) ||
                    file.author.contains(q, ignoreCase = true) ||
                    file.description.contains(q, ignoreCase = true) ||
                    file.slug?.contains(q, ignoreCase = true) == true
            }
        }

    val filteredWorlds: List<InstanceWorldInfo>
        get() {
            val q = resourceSearchQuery.trim()
            if (q.isEmpty()) return worlds
            return worlds.filter { world ->
                world.displayName.contains(q, ignoreCase = true) ||
                    world.folderName.contains(q, ignoreCase = true)
            }
        }

    val filteredLogContent: String
        get() {
            if (logFilterQuery.isBlank()) return logContent
            val q = logFilterQuery.trim()
            return logContent.lineSequence()
                .filter { it.contains(q, ignoreCase = true) }
                .joinToString("\n")
                .ifBlank { "No matches for \"$q\"." }
        }
}

class InstanceDetailViewModel(
    private val getInstanceById: GetInstanceByIdUseCase,
    private val getVersions: GetMinecraftVersionsUseCase,
    private val getLoaderVersions: GetLoaderVersionsUseCase,
    private val getJreList: GetJreListUseCase,
    private val saveInstance: SaveInstanceUseCase,
    private val deleteInstance: DeleteInstanceUseCase,
    private val duplicateInstance: DuplicateInstanceUseCase,
    private val exportMrpack: ExportMrpackUseCase,
    private val exportInstanceArchive: ExportInstanceArchiveUseCase,
    private val repairInstanceUseCase: RepairInstanceUseCase,
    private val installLoaderVersionUseCase: InstallLoaderVersionUseCase,
    private val checkInstalledResourceUpdatesUseCase: CheckInstalledResourceUpdatesUseCase,
    private val processManager: InstanceProcessManager,
    private val observeSettings: ObserveSettingsUseCase,
    private val instanceStatsRepository: InstanceStatsRepository,
    private val getInstalledResources: GetInstalledResourcesUseCase,
    private val toggleResource: ToggleResourceUseCase,
    private val deleteInstalledResource: DeleteInstalledResourceUseCase,
    private val updateInstalledResource: UpdateInstalledResourceUseCase,
    private val getInstanceWorlds: GetInstanceWorldsUseCase,
    private val deleteInstanceWorld: DeleteInstanceWorldUseCase,
    private val getInstanceLogs: GetInstanceLogsUseCase,
    private val getInstanceScreenshots: GetInstanceScreenshotsUseCase,
    private val deleteInstanceScreenshot: DeleteInstanceScreenshotUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(InstanceDetailUiState())
    val uiState: StateFlow<InstanceDetailUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var loaderFetchJob: Job? = null
    private var consoleObserveJob: Job? = null

    fun load(instanceId: Int, initialTab: InstanceDetailTab? = null) {
        loadJob?.cancel()
        loaderFetchJob?.cancel()
        observeConsoleSession(instanceId)
        loadJob = viewModelScope.launch {
            val globalSettings = observeSettings().value
            val allowedTypes = VersionType.availableFor(
                enableSnapshots = globalSettings.enableSnapshots,
                enableOldVersions = globalSettings.enableOldVersions,
            )

            _uiState.update {
                val switchingInstance = it.instance?.id != instanceId
                it.copy(
                    activeTab = initialTab ?: it.activeTab,
                    loading = true,
                    error = null,
                    confirmingDeleteInstance = false,
                    pendingDeleteWorld = null,
                    showExportWarningDialog = false,
                    baseVersionUnlocked = false,
                    repairReport = null,
                    postLoaderUpdate = if (switchingInstance) null else it.postLoaderUpdate,
                    syncModalState = if (switchingInstance && it.syncModalState?.inProgress != true) null else it.syncModalState,
                    resourceSearchQuery = if (switchingInstance) "" else it.resourceSearchQuery,
                    incompatibleFileReasons = if (switchingInstance) emptyMap() else it.incompatibleFileReasons,
                    installedResources = if (switchingInstance) emptyList() else it.installedResources,
                    worlds = if (switchingInstance) emptyList() else it.worlds,
                    logFiles = if (switchingInstance) emptyList() else it.logFiles,
                    selectedLogPath = if (switchingInstance) null else it.selectedLogPath,
                    logContent = if (switchingInstance) "" else it.logContent,
                    logFilterQuery = if (switchingInstance) "" else it.logFilterQuery,
                    screenshots = if (switchingInstance) emptyList() else it.screenshots,
                )
            }

            val instance = withContext(Dispatchers.IO) { getInstanceById(instanceId) }
            if (instance == null) {
                _uiState.update {
                    it.copy(
                        instance = null,
                        loading = false,
                        error = "Selected instance not found.",
                    )
                }
                return@launch
            }

            val profileDir = withContext(Dispatchers.IO) {
                com.moddy.moddylauncher.core.config.InstancePaths.profileDirectory(instance).root
            }
            val stats = instanceStatsRepository.getStats(instance.id)
            val targetFilter = VersionType.fromName(instance.versionFilter)
            val effectiveTypes = if (targetFilter !in allowedTypes) allowedTypes + targetFilter else allowedTypes
            val targetClient = ClientType.fromName(instance.clientFilter)

            val jres = runCatching {
                withContext(Dispatchers.IO) { getJreList() }
            }.onFailure {
                if (it is CancellationException) {
                    ensureActive()
                }
            }.getOrDefault(emptyList())
            val jreOptions = buildList {
                add("Default")
                addAll(jres.map { it.toString() })
            }.distinct()

            val versionsList = runCatching {
                withContext(Dispatchers.IO) { getVersions(targetFilter).map { it.id } }
            }.onFailure {
                if (it is CancellationException) {
                    ensureActive()
                }
            }.getOrDefault(emptyList())
            val finalVersions = buildList {
                if (instance.version.isNotBlank() && instance.version !in versionsList) {
                    add(instance.version)
                }
                addAll(versionsList)
            }

            val effectiveJvmArgs = instance.jvmArgs.ifBlank { globalSettings.defaultJvmArgs }
            val parsedRam = com.moddy.moddylauncher.core.system.SystemHardware.clampRamGb(
                ResourceCompatibilityMatcher.parseRamGb(effectiveJvmArgs, globalSettings.defaultRamGb),
            )

            val effectiveJavaExec = instance.javaExec.ifBlank { globalSettings.defaultJavaExec }
            val effectiveWidth = instance.width.takeIf { w -> w > 0 }?.toString().orEmpty()
            val effectiveHeight = instance.height.takeIf { h -> h > 0 }?.toString().orEmpty()
            val baseline = InstanceConfigSnapshot(
                instanceName = instance.instanceName,
                iconKey = instance.iconKey,
                versionFilter = targetFilter,
                clientFilter = targetClient,
                version = instance.version,
                loaderVersion = if (targetClient != ClientType.Vanilla) instance.loaderVersion else "",
                javaExecutable = effectiveJavaExec.ifBlank { "Default" },
                jvmArgs = effectiveJvmArgs,
                width = effectiveWidth,
                height = effectiveHeight,
                fullWindow = instance.fullWindow,
                sandboxEnabled = instance.sandboxEnabled,
            )

            _uiState.update { current ->
                current.copy(
                    instance = instance,
                    configBaseline = baseline,
                    playtimeLabel = PlaytimeFormatter.format(stats.playTimeSeconds),
                    instanceName = instance.instanceName,
                    iconKey = instance.iconKey,
                    availableVersionTypes = effectiveTypes,
                    versionFilter = targetFilter,
                    clientFilter = targetClient,
                    version = instance.version,
                    versions = finalVersions,
                    loaderVersion = instance.loaderVersion,
                    ramGb = parsedRam,
                    javaExecutable = effectiveJavaExec,
                    jreList = jreOptions,
                    jvmArgs = effectiveJvmArgs,
                    width = effectiveWidth,
                    height = effectiveHeight,
                    fullWindow = instance.fullWindow,
                    sandboxEnabled = instance.sandboxEnabled,
                    instanceFolderPath = profileDir.absolutePath,
                    loading = false,
                )
            }

            refreshCurrentResources(instance, _uiState.value.resourceCategory)
            if (targetClient != ClientType.Vanilla && instance.version.isNotBlank()) {
                refreshLoaderVersions(targetClient, instance.version, preferred = instance.loaderVersion)
            }
        }
    }

    private fun observeConsoleSession(instanceId: Int) {
        consoleObserveJob?.cancel()
        consoleObserveJob = viewModelScope.launch {
            processManager.sessions.collect { sessionsMap ->
                _uiState.update { it.copy(consoleSession = sessionsMap[instanceId]) }
            }
        }
    }

    fun stopRunningGame() {
        val id = _uiState.value.instance?.id ?: return
        processManager.stopInstance(id)
    }

    fun clearEmbeddedConsole() {
        val id = _uiState.value.instance?.id ?: return
        processManager.clearConsole(id)
    }

    /** Releases large transient lists/logs/screenshots when navigating away from the instance detail panel. */
    fun clearTransientState() {
        loadJob?.cancel()
        loadJob = null
        loaderFetchJob?.cancel()
        loaderFetchJob = null
        consoleObserveJob?.cancel()
        consoleObserveJob = null
        _uiState.update {
            it.copy(
                consoleSession = null,
                installedResources = emptyList(),
                worlds = emptyList(),
                resourceSearchQuery = "",
                incompatibleFileReasons = emptyMap(),
                logFiles = emptyList(),
                selectedLogPath = null,
                logContent = "",
                logFilterQuery = "",
                screenshots = emptyList(),
                loaderVersionEntries = emptyList(),
                loaderVersions = emptyList(),
                postLoaderUpdate = null,
                syncModalState = if (it.syncModalState?.inProgress == true) it.syncModalState else null,
                showExportWarningDialog = false,
                confirmingDeleteInstance = false,
                pendingDeleteWorld = null,
                repairReport = null,
                error = null,
            )
        }
    }

    fun toggleShowUnstableLoaders(show: Boolean) {
        _uiState.update { state ->
            val next = state.copy(showUnstableLoaders = show)
            val visible = next.visibleLoaderEntries
            val currentStillVisible = visible.any { it.version == next.loaderVersion }
            val adjusted =
                if (currentStillVisible) next.loaderVersion else visible.firstOrNull()?.version ?: next.loaderVersion
            next.copy(loaderVersion = adjusted)
        }
    }

    fun toggleBaseVersionUnlock() {
        _uiState.update { it.copy(baseVersionUnlocked = !it.baseVersionUnlocked) }
    }

    fun selectTab(tab: InstanceDetailTab) {
        _uiState.update { it.copy(activeTab = tab, error = null) }
        val instance = _uiState.value.instance ?: return
        when (tab) {
            InstanceDetailTab.RESOURCES -> refreshCurrentResources(instance, _uiState.value.resourceCategory)
            InstanceDetailTab.LOGS -> refreshLogs(instance)
            InstanceDetailTab.SCREENSHOTS -> refreshScreenshots(instance)
            InstanceDetailTab.FILES, InstanceDetailTab.CONSOLE, InstanceDetailTab.CONFIG -> Unit
        }
    }

    fun selectResourceCategory(category: InstanceResourceCategory) {
        _uiState.update {
            it.copy(
                resourceCategory = category,
                resourceSearchQuery = "",
                pendingDeleteWorld = null,
                error = null,
            )
        }
        _uiState.value.instance?.let { refreshCurrentResources(it, category) }
    }

    fun setResourceSearchQuery(query: String) {
        _uiState.update { it.copy(resourceSearchQuery = query) }
    }

    fun refreshResources() {
        val state = _uiState.value
        val instance = state.instance ?: return
        refreshCurrentResources(instance, state.resourceCategory)
    }

    private fun refreshCurrentResources(instance: InstanceData, category: InstanceResourceCategory) {
        viewModelScope.launch {
            if (category == InstanceResourceCategory.WORLDS) {
                val worldList = withContext(Dispatchers.IO) { getInstanceWorlds(instance) }
                _uiState.update { it.copy(worlds = worldList) }
            } else {
                val type = category.resourceType ?: return@launch
                val files = withContext(Dispatchers.IO) { getInstalledResources(instance, type) }
                _uiState.update { it.copy(installedResources = files) }
            }
        }
    }

    // ==============================
    // Logs & Screenshots (Modrinth App Tabs)
    // ==============================

    fun refreshLogs(instance: InstanceData? = _uiState.value.instance) {
        val target = instance ?: return
        viewModelScope.launch {
            val files = withContext(Dispatchers.IO) { getInstanceLogs(target) }
            val chosenPath = _uiState.value.selectedLogPath
                ?.takeIf { p -> files.any { it.path == p } }
                ?: files.firstOrNull()?.path
            val content = chosenPath?.let { path ->
                withContext(Dispatchers.IO) { getInstanceLogs.readTail(path) }
            }.orEmpty()
            _uiState.update {
                it.copy(
                    logFiles = files,
                    selectedLogPath = chosenPath,
                    logContent = content,
                )
            }
        }
    }

    fun selectLogFile(path: String) {
        viewModelScope.launch {
            val content = withContext(Dispatchers.IO) { getInstanceLogs.readTail(path) }
            _uiState.update { it.copy(selectedLogPath = path, logContent = content) }
        }
    }

    fun onLogFilterChange(query: String) {
        _uiState.update { it.copy(logFilterQuery = query) }
    }

    fun copyCurrentLogToClipboard() {
        val text = _uiState.value.filteredLogContent
        if (text.isBlank()) return
        runCatching {
            Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
            LauncherToastBus.show(
                title = "Logs",
                message = "Copied log to clipboard.",
                kind = LauncherToastKind.SUCCESS,
            )
        }
    }

    fun openLogsFolder() {
        val instance = _uiState.value.instance ?: return
        val profile = com.moddy.moddylauncher.core.config.InstancePaths.profileDirectory(instance)
        val selected = _uiState.value.logFiles.find { it.path == _uiState.value.selectedLogPath }
        openDirectoryInOs(if (selected?.isCrashReport == true) profile.crashReports else profile.logs)
    }

    fun refreshScreenshots(instance: InstanceData? = _uiState.value.instance) {
        val target = instance ?: return
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { getInstanceScreenshots(target) }
            _uiState.update { it.copy(screenshots = list) }
        }
    }

    fun openScreenshotFile(path: String) {
        openDirectoryInOs(File(path))
    }

    fun deleteScreenshot(fileName: String) {
        val instance = _uiState.value.instance ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { deleteInstanceScreenshot(instance, fileName) }
            refreshScreenshots(instance)
            LauncherToastBus.show(
                title = fileName,
                message = "Screenshot deleted.",
                kind = LauncherToastKind.INFO,
            )
        }
    }

    fun openScreenshotsFolder() {
        val instance = _uiState.value.instance ?: return
        openDirectoryInOs(com.moddy.moddylauncher.core.config.InstancePaths.profileDirectory(instance).screenshots)
    }

    // ==============================
    // Configuration, Duplicate & .mrpack Export
    // ==============================

    fun setInstanceName(value: String) {
        _uiState.update { it.copy(instanceName = value) }
    }

    fun setIconKey(key: String) {
        _uiState.update { it.copy(iconKey = key) }
    }

    fun setClientFilter(clientName: String) {
        val loader = ClientType.fromName(clientName)
        if (loader == _uiState.value.clientFilter) return
        _uiState.update { it.copy(clientFilter = loader, error = null) }
        refreshLoaderVersions(loader, _uiState.value.version)
    }

    fun setLoaderVersion(loaderVer: String) {
        _uiState.update { it.copy(loaderVersion = loaderVer) }
    }

    fun setVersionFilter(filterName: String) {
        val filter = VersionType.fromName(filterName)
        if (filter == _uiState.value.versionFilter) return
        _uiState.update { it.copy(versionFilter = filter, loading = true, error = null) }
        viewModelScope.launch {
            val ids = runCatching {
                withContext(Dispatchers.IO) { getVersions(filter).map { it.id } }
            }.onFailure {
                if (it is CancellationException) {
                    ensureActive()
                }
            }.getOrDefault(emptyList())
            var chosen = ""
            _uiState.update { state ->
                chosen = state.version.takeIf(ids::contains) ?: ids.firstOrNull().orEmpty()
                state.copy(versions = ids, version = chosen, loading = false)
            }
            if (_uiState.value.clientFilter != ClientType.Vanilla) {
                refreshLoaderVersions(_uiState.value.clientFilter, chosen)
            }
        }
    }

    fun setVersion(version: String) {
        _uiState.update { it.copy(version = version) }
        if (_uiState.value.clientFilter != ClientType.Vanilla) {
            refreshLoaderVersions(_uiState.value.clientFilter, version)
        }
    }

    fun setRamGb(ramGb: Int) {
        _uiState.update { state ->
            state.copy(
                ramGb = ramGb,
                jvmArgs = ResourceCompatibilityMatcher.applyRamGb(state.jvmArgs, ramGb),
            )
        }
    }

    fun setJavaExecutable(javaExec: String) {
        _uiState.update { it.copy(javaExecutable = javaExec) }
    }

    fun setJvmArgs(args: String) {
        _uiState.update {
            it.copy(
                jvmArgs = args,
                ramGb = ResourceCompatibilityMatcher.parseRamGb(args, it.ramGb),
            )
        }
    }

    fun setWidth(width: String) {
        _uiState.update { it.copy(width = width.filter(Char::isDigit)) }
    }

    fun setHeight(height: String) {
        _uiState.update { it.copy(height = height.filter(Char::isDigit)) }
    }

    fun toggleFullWindow(enabled: Boolean) {
        _uiState.update { it.copy(fullWindow = enabled) }
    }

    fun toggleInstanceSandbox(enabled: Boolean) {
        _uiState.update { it.copy(sandboxEnabled = enabled) }
    }

    fun discardConfigChanges() {
        val state = _uiState.value
        val baseline = state.configBaseline ?: return
        val versionFilterChanged = state.versionFilter != baseline.versionFilter
        val loaderContextChanged = state.clientFilter != baseline.clientFilter || state.version != baseline.version
        val restoredRam = com.moddy.moddylauncher.core.system.SystemHardware.clampRamGb(
            ResourceCompatibilityMatcher.parseRamGb(baseline.jvmArgs, state.ramGb),
        )
        _uiState.update {
            it.copy(
                instanceName = baseline.instanceName,
                iconKey = baseline.iconKey,
                versionFilter = baseline.versionFilter,
                clientFilter = baseline.clientFilter,
                version = baseline.version,
                loaderVersion = baseline.loaderVersion,
                ramGb = restoredRam,
                javaExecutable = baseline.javaExecutable,
                jvmArgs = baseline.jvmArgs,
                width = baseline.width,
                height = baseline.height,
                fullWindow = baseline.fullWindow,
                sandboxEnabled = baseline.sandboxEnabled,
                error = null,
            )
        }
        if (versionFilterChanged) {
            viewModelScope.launch {
                val ids = runCatching {
                    withContext(Dispatchers.IO) { getVersions(baseline.versionFilter).map { it.id } }
                }.onFailure {
                    if (it is CancellationException) {
                        ensureActive()
                    }
                }.getOrDefault(emptyList())
                val finalVersions = buildList {
                    if (baseline.version.isNotBlank() && baseline.version !in ids) add(baseline.version)
                    addAll(ids)
                }
                _uiState.update { it.copy(versions = finalVersions) }
            }
        }
        if (loaderContextChanged && baseline.clientFilter != ClientType.Vanilla && baseline.version.isNotBlank()) {
            refreshLoaderVersions(baseline.clientFilter, baseline.version, preferred = baseline.loaderVersion)
        }
    }

    fun saveChanges(onSaved: () -> Unit) {
        val state = _uiState.value
        val existing = state.instance ?: return
        if (state.version.isBlank()) {
            _uiState.update { it.copy(error = "Selecciona una version de Minecraft.") }
            return
        }
        if (state.needsLoaderVersion && state.loaderVersion.isBlank()) {
            _uiState.update { it.copy(error = "Selecciona una version compatible de ${state.clientFilter.displayName}.") }
            return
        }

        _uiState.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            val updated = existing.copy(
                instanceName = state.instanceName.trim().ifEmpty { existing.instanceName },
                versionFilter = state.versionFilter.id,
                clientFilter = state.clientFilter.id,
                version = state.version,
                loaderVersion = if (state.needsLoaderVersion) state.loaderVersion else "",
                javaExec = state.javaExecutable.ifBlank { "Default" },
                jvmArgs = state.jvmArgs,
                width = state.width.toLongOrNull() ?: 0L,
                height = state.height.toLongOrNull() ?: 0L,
                fullWindow = state.fullWindow,
                iconKey = state.iconKey,
                sandboxEnabled = state.sandboxEnabled,
            )
            val versionOrLoaderChanged = updated.version != existing.version ||
                updated.clientFilter != existing.clientFilter ||
                updated.loaderVersion != existing.loaderVersion
            val previousSummary = buildString {
                append(existing.version)
                val prevLoader = ClientType.fromName(existing.clientFilter)
                if (prevLoader != ClientType.Vanilla && existing.loaderVersion.isNotBlank()) {
                    append(" • ${prevLoader.displayName} ${existing.loaderVersion}")
                }
            }
            val newBaseline = InstanceConfigSnapshot(
                instanceName = updated.instanceName,
                iconKey = updated.iconKey,
                versionFilter = VersionType.fromName(updated.versionFilter),
                clientFilter = ClientType.fromName(updated.clientFilter),
                version = updated.version,
                loaderVersion = updated.loaderVersion,
                javaExecutable = updated.javaExec.ifBlank { "Default" },
                jvmArgs = updated.jvmArgs,
                width = updated.width.takeIf { w -> w > 0 }?.toString().orEmpty(),
                height = updated.height.takeIf { h -> h > 0 }?.toString().orEmpty(),
                fullWindow = updated.fullWindow,
                sandboxEnabled = updated.sandboxEnabled,
            )
            withContext(Dispatchers.IO) { saveInstance(updated) }
            LauncherActivityLogger.info(
                "INSTANCE",
                "Saved config for '${updated.instanceName}' (mc=${updated.version}, loader=${updated.clientFilter}:${updated.loaderVersion}, sandboxEnabled=${updated.sandboxEnabled})"
            )
            _uiState.update {
                it.copy(
                    instance = updated,
                    configBaseline = newBaseline,
                    instanceName = updated.instanceName,
                    saving = false,
                    incompatibleFileReasons = if (versionOrLoaderChanged) emptyMap() else it.incompatibleFileReasons,
                )
            }
            onSaved()

            if (versionOrLoaderChanged) {
                syncInstanceResourcesAfterVersionChange(
                    updated = updated,
                    previousSummary = previousSummary,
                    onSynced = onSaved,
                )
            } else {
                LauncherToastBus.show(
                    title = updated.instanceName,
                    message = "Settings applied.",
                    kind = LauncherToastKind.SUCCESS,
                )
            }
        }
    }

    fun dismissSyncModal() {
        val modal = _uiState.value.syncModalState ?: return
        if (modal.inProgress) return
        _uiState.update { it.copy(syncModalState = null) }
    }

    fun openDeferredPostLoaderUpdates() {
        val modal = _uiState.value.syncModalState ?: return
        if (modal.inProgress) return
        _uiState.update {
            it.copy(
                syncModalState = null,
                postLoaderUpdate = modal.deferredPostLoaderUpdate ?: it.postLoaderUpdate,
            )
        }
    }

    private fun updateSyncModalStep(
        stepId: String,
        status: SyncStepStatus,
        detail: String? = null,
    ) {
        _uiState.update { current ->
            val modal = current.syncModalState ?: return@update current
            current.copy(
                syncModalState = modal.copy(
                    steps = modal.steps.map { step ->
                        if (step.id == stepId) {
                            step.copy(
                                status = status,
                                detail = detail ?: step.detail,
                            )
                        } else {
                            step
                        }
                    },
                ),
            )
        }
    }

    private fun appendSyncModalLog(line: String) {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return
        _uiState.update { current ->
            val modal = current.syncModalState ?: return@update current
            current.copy(
                syncModalState = modal.copy(
                    recentLogs = (modal.recentLogs + trimmed).takeLast(12),
                ),
            )
        }
    }

    private fun syncInstanceResourcesAfterVersionChange(
        updated: InstanceData,
        previousSummary: String,
        onSynced: () -> Unit,
    ) {
        val loader = ClientType.fromName(updated.clientFilter)
        val targetSummary = buildString {
            append("MC ${updated.version}")
            if (loader != ClientType.Vanilla) {
                append(" • ${loader.displayName}")
                if (updated.loaderVersion.isNotBlank()) append(" ${updated.loaderVersion}")
            }
        }

        val initialSteps = listOf(
            InstanceSyncStep(
                id = "files",
                labelKey = "sync_modal.step_files",
                status = SyncStepStatus.IN_PROGRESS,
            ),
            InstanceSyncStep(
                id = "resources",
                labelKey = "sync_modal.step_resources",
                status = SyncStepStatus.PENDING,
            ),
            InstanceSyncStep(
                id = "updates",
                labelKey = "sync_modal.step_updates",
                status = SyncStepStatus.PENDING,
            ),
        )

        _uiState.update {
            it.copy(
                syncingResources = true,
                error = null,
                syncModalState = InstanceSyncModalState(
                    mode = InstanceSyncOperationMode.VERSION_SYNC,
                    instanceName = updated.instanceName,
                    subtitle = "$previousSummary → $targetSummary",
                    steps = initialSteps,
                    inProgress = true,
                ),
            )
        }

        viewModelScope.launch {
            val repairResult = runCatching {
                withContext(Dispatchers.IO) {
                    repairInstanceUseCase(updated) { line ->
                        processManager.appendLine(updated.id, line)
                        appendSyncModalLog(line)
                    }
                }
            }

            val report = repairResult.getOrNull()
            when {
                repairResult.isFailure -> {
                    val errMsg = repairResult.exceptionOrNull()?.message ?: "Resource sync failed."
                    updateSyncModalStep("files", SyncStepStatus.FAILED, errMsg)
                }
                report != null && report.errors.isNotEmpty() -> {
                    updateSyncModalStep(
                        "files",
                        SyncStepStatus.WARNING,
                        "${report.checkedFiles} checked, ${report.repairedFiles} repaired (${report.errors.size} warnings)",
                    )
                }
                report != null -> {
                    updateSyncModalStep(
                        "files",
                        SyncStepStatus.DONE,
                        "${report.checkedFiles} checked, ${report.repairedFiles} updated",
                    )
                }
            }

            updateSyncModalStep("resources", SyncStepStatus.IN_PROGRESS)
            refreshCurrentResources(updated, _uiState.value.resourceCategory)
            updateSyncModalStep("resources", SyncStepStatus.DONE)

            updateSyncModalStep("updates", SyncStepStatus.IN_PROGRESS)
            val pendingUpdates = runCatching {
                withContext(Dispatchers.IO) {
                    checkInstalledResourceUpdatesUseCase(
                        instance = updated,
                        resourceTypes = listOf(
                            ResourceType.MOD,
                            ResourceType.SHADER,
                            ResourceType.RESOURCE_PACK,
                            ResourceType.DATAPACK,
                        ),
                    )
                }
            }.onFailure {
                if (it is CancellationException) {
                    ensureActive()
                }
            }.getOrDefault(emptyList())

            updateSyncModalStep(
                "updates",
                SyncStepStatus.DONE,
                if (pendingUpdates.isNotEmpty()) "${pendingUpdates.size} updates found" else "Up to date",
            )

            val deferredSummary = if (pendingUpdates.isNotEmpty()) {
                PostLoaderUpdateSummary(
                    loaderName = if (loader == ClientType.Vanilla) "Minecraft" else loader.displayName,
                    previousVersion = previousSummary,
                    newVersion = targetSummary,
                    checkingResources = false,
                    pendingUpdates = pendingUpdates,
                )
            } else {
                null
            }

            val errorText = when {
                repairResult.isFailure -> repairResult.exceptionOrNull()?.message
                    ?: "Resource sync failed for $targetSummary."
                report != null && report.errors.isNotEmpty() -> report.errors.first()
                else -> null
            }

            _uiState.update { current ->
                current.copy(
                    syncingResources = false,
                    repairReport = report ?: current.repairReport,
                    syncModalState = current.syncModalState?.copy(
                        inProgress = false,
                        completed = true,
                        checkedFiles = report?.checkedFiles ?: 0,
                        repairedFiles = report?.repairedFiles ?: 0,
                        loaderVerified = report?.loaderRepaired == true,
                        pendingUpdateCount = pendingUpdates.size,
                        deferredPostLoaderUpdate = deferredSummary,
                        error = errorText,
                    ),
                )
            }

            when {
                repairResult.isFailure -> {
                    LauncherToastBus.show(
                        title = updated.instanceName,
                        message = errorText ?: "Resource sync failed.",
                        kind = LauncherToastKind.ERROR,
                    )
                }
                report != null && report.errors.isNotEmpty() -> {
                    LauncherToastBus.show(
                        title = updated.instanceName,
                        message = "Synced with warnings: ${report.errors.first()}",
                        kind = LauncherToastKind.WARNING,
                    )
                }
                pendingUpdates.isNotEmpty() -> {
                    LauncherToastBus.show(
                        title = updated.instanceName,
                        message = "Synced $targetSummary (${pendingUpdates.size} compatible resource updates found).",
                        kind = LauncherToastKind.SUCCESS,
                    )
                }
                else -> {
                    LauncherToastBus.show(
                        title = updated.instanceName,
                        message = "Synced $targetSummary successfully.",
                        kind = LauncherToastKind.SUCCESS,
                    )
                }
            }
            onSynced()
        }
    }

    fun duplicateCurrentInstance(onDuplicated: (Int) -> Unit) {
        val instance = _uiState.value.instance ?: return
        if (_uiState.value.busyAction) return

        _uiState.update { it.copy(busyAction = true, error = null) }
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) { duplicateInstance(instance) }
            }
            if (result.isSuccess) {
                val clone = result.getOrThrow()
                LauncherActivityLogger.info(
                    "INSTANCE",
                    "Duplicated '${instance.instanceName}' as '${clone.instanceName}'"
                )
                _uiState.update {
                    it.copy(
                        busyAction = false,
                    )
                }
                LauncherToastBus.show(
                    title = clone.instanceName,
                    message = "Instance duplicated.",
                    kind = LauncherToastKind.SUCCESS,
                )
                onDuplicated(clone.id)
            } else {
                _uiState.update {
                    it.copy(
                        busyAction = false,
                        error = result.exceptionOrNull()?.message ?: "Could not duplicate the instance.",
                    )
                }
            }
        }
    }

    fun requestExportInstance(format: InstanceExportFormat = InstanceExportFormat.MODDY_ARCHIVE) {
        if (_uiState.value.instance == null || _uiState.value.busyAction) return
        _uiState.update {
            it.copy(
                showExportWarningDialog = true,
                exportFormat = format,
                error = null,
            )
        }
    }

    fun selectExportFormat(format: InstanceExportFormat) {
        _uiState.update { it.copy(exportFormat = format) }
    }

    fun dismissExportWarning() {
        _uiState.update { it.copy(showExportWarningDialog = false) }
    }

    fun confirmExportInstance() {
        val state = _uiState.value
        val instance = state.instance ?: return
        if (state.busyAction) return
        val format = state.exportFormat
        _uiState.update { it.copy(showExportWarningDialog = false) }

        val safeName = instance.instanceName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        viewModelScope.launch {
            val (title, defaultName, filters) = when (format) {
                InstanceExportFormat.MODDY_ARCHIVE -> Triple(
                    "Export Instance (.moddyinst)",
                    "$safeName.moddyinst",
                    listOf(
                        FilePickerFilter("ModdyLauncher Instance (*.moddyinst, *.zip)", listOf("moddyinst", "zip")),
                    ),
                )

                InstanceExportFormat.MRPACK -> Triple(
                    "Export Modpack (.mrpack)",
                    "$safeName.mrpack",
                    listOf(
                        FilePickerFilter("Modrinth Modpack (*.mrpack)", listOf("mrpack")),
                    ),
                )
            }

            val destination = FilePickerController.pick(
                mode = FilePickerMode.SAVE_FILE,
                title = title,
                defaultFileName = defaultName,
                filters = filters,
            ) ?: return@launch

            _uiState.update { it.copy(busyAction = true, error = null) }
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    when (format) {
                        InstanceExportFormat.MODDY_ARCHIVE -> exportInstanceArchive(instance, destination)
                        InstanceExportFormat.MRPACK -> exportMrpack(instance, destination)
                    }
                }
            }
            _uiState.update {
                if (result.isSuccess) {
                    val out = result.getOrThrow()
                    LauncherActivityLogger.info(
                        "INSTANCE",
                        "Exported '${instance.instanceName}' (${format.name}) -> ${out.absolutePath}"
                    )
                    LauncherToastBus.show(
                        title = instance.instanceName,
                        message = "Exported: ${out.name}",
                        kind = LauncherToastKind.SUCCESS,
                    )
                    it.copy(
                        busyAction = false,
                    )
                } else {
                    val err = result.exceptionOrNull()?.message ?: "Export failed."
                    LauncherActivityLogger.error(
                        "INSTANCE",
                        "Export failed for '${instance.instanceName}'",
                        result.exceptionOrNull()
                    )
                    it.copy(
                        busyAction = false,
                        error = err,
                    )
                }
            }
        }
    }

    fun requestDeleteInstance() {
        _uiState.update { it.copy(confirmingDeleteInstance = true) }
    }

    fun cancelDeleteInstance() {
        _uiState.update { it.copy(confirmingDeleteInstance = false) }
    }

    fun confirmDeleteInstance(onDeleted: () -> Unit) {
        val instance = _uiState.value.instance ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { deleteInstance(instance.id) }
            onDeleted()
        }
    }

    fun openInstanceFolder() {
        val path = _uiState.value.instanceFolderPath
        if (path.isBlank()) return
        openDirectoryInOs(File(path))
    }

    fun openCurrentResourceFolder() {
        val instance = _uiState.value.instance ?: return
        val profile = com.moddy.moddylauncher.core.config.InstancePaths.profileDirectory(instance)
        val folder = when (_uiState.value.resourceCategory) {
            InstanceResourceCategory.MODS -> profile.mods
            InstanceResourceCategory.SHADERS -> profile.shaderpacks
            InstanceResourceCategory.RESOURCE_PACKS -> profile.resourcepacks
            InstanceResourceCategory.DATAPACKS -> profile.dataPacks
            InstanceResourceCategory.WORLDS -> profile.saves
        }
        openDirectoryInOs(folder)
    }

    // ==============================
    // Installed Resources & Bulk Update
    // ==============================

    fun toggleResource(fileName: String) {
        val state = _uiState.value
        val instance = state.instance ?: return
        val type = state.resourceCategory.resourceType ?: return
        val target = state.installedResources.find { it.fileName == fileName }
        val willEnable = target?.enabled == false
        val label = target?.displayName?.ifBlank { fileName } ?: fileName
        viewModelScope.launch {
            withContext(Dispatchers.IO) { toggleResource(instance, type, fileName) }
            refreshCurrentResources(instance, state.resourceCategory)
            LauncherToastBus.show(
                title = label,
                message = if (willEnable) "Enabled in ${instance.instanceName}" else "Disabled in ${instance.instanceName}",
                kind = if (willEnable) LauncherToastKind.SUCCESS else LauncherToastKind.INFO,
            )
        }
    }

    fun deleteResource(fileName: String) {
        val state = _uiState.value
        val instance = state.instance ?: return
        val type = state.resourceCategory.resourceType ?: return
        val label = state.installedResources.find { it.fileName == fileName }?.displayName?.ifBlank { fileName } ?: fileName
        viewModelScope.launch {
            withContext(Dispatchers.IO) { deleteInstalledResource(instance, type, fileName) }
            refreshCurrentResources(instance, state.resourceCategory)
            _uiState.update {
                it.copy(
                    incompatibleFileReasons = it.incompatibleFileReasons - fileName,
                )
            }
            LauncherToastBus.show(
                title = label,
                message = "Removed from ${instance.instanceName}.",
                kind = LauncherToastKind.INFO,
            )
        }
    }

    fun checkAndUpdateResource(fileName: String) {
        val state = _uiState.value
        val instance = state.instance ?: return
        val type = state.resourceCategory.resourceType ?: return
        if (state.updatingFileName != null || state.updatingAll) return
        val target = state.installedResources.find { it.fileName == fileName }
        val label = target?.displayName?.ifBlank { fileName } ?: fileName

        _uiState.update { it.copy(updatingFileName = fileName, error = null) }
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    updateInstalledResource(instance, type, fileName)
                }
            }
            refreshCurrentResources(instance, state.resourceCategory)
            if (result.isSuccess) {
                val outcome = result.getOrThrow()
                val noCompatibleRelease = !outcome.updated &&
                    outcome.message.contains("Not found on Modrinth", ignoreCase = true) &&
                    target?.platform == ModPlatform.MODRINTH
                _uiState.update { current ->
                    val nextIncompatible = when {
                        outcome.updated -> current.incompatibleFileReasons - fileName
                        noCompatibleRelease -> current.incompatibleFileReasons +
                            (fileName to "No build for MC ${instance.version}")
                        else -> current.incompatibleFileReasons
                    }
                    current.copy(
                        updatingFileName = null,
                        incompatibleFileReasons = nextIncompatible,
                    )
                }
                LauncherToastBus.show(
                    title = label,
                    message = if (noCompatibleRelease) {
                        "No compatible update found for MC ${instance.version}."
                    } else {
                        outcome.message
                    },
                    kind = when {
                        outcome.updated -> LauncherToastKind.SUCCESS
                        noCompatibleRelease -> LauncherToastKind.WARNING
                        else -> LauncherToastKind.INFO
                    },
                )
            } else {
                val errMsg = result.exceptionOrNull()?.message ?: "Error checking for updates."
                _uiState.update { current ->
                    current.copy(
                        updatingFileName = null,
                        error = null,
                    )
                }
                LauncherToastBus.show(
                    title = label,
                    message = errMsg,
                    kind = LauncherToastKind.ERROR,
                )
            }
        }
    }

    fun updateAllInCurrentCategory() {
        val state = _uiState.value
        val instance = state.instance ?: return
        val type = state.resourceCategory.resourceType ?: return
        val files = state.installedResources
        if (files.isEmpty() || state.updatingAll || state.updatingFileName != null) return

        _uiState.update {
            it.copy(
                updatingAll = true,
                error = null,
            )
        }
        LauncherToastBus.show(
            title = instance.instanceName,
            message = "Checking updates for ${files.size} files...",
            kind = LauncherToastKind.INFO,
        )

        viewModelScope.launch {
            var updated = 0
            var upToDate = 0
            var skipped = 0
            val newlyIncompatible = mutableMapOf<String, String>()
            val resolvedFiles = mutableSetOf<String>()

            for (file in files) {
                _uiState.update { it.copy(updatingFileName = file.fileName) }
                val res = runCatching {
                    withContext(Dispatchers.IO) { updateInstalledResource(instance, type, file.fileName) }
                }
                if (res.isSuccess) {
                    val outcome = res.getOrThrow()
                    if (outcome.updated) {
                        updated++
                        resolvedFiles += file.fileName
                    } else if (outcome.message.contains("Not found on Modrinth", ignoreCase = true) &&
                        file.platform == ModPlatform.MODRINTH
                    ) {
                        skipped++
                        newlyIncompatible[file.fileName] = "No build for MC ${instance.version}"
                    } else {
                        upToDate++
                    }
                } else {
                    skipped++
                }
            }

            refreshCurrentResources(instance, state.resourceCategory)
            val summary = "Check complete: $updated updated, $upToDate up to date" +
                if (skipped > 0) ", $skipped skipped." else "."
            _uiState.update {
                it.copy(
                    updatingAll = false,
                    updatingFileName = null,
                    incompatibleFileReasons = (it.incompatibleFileReasons - resolvedFiles) + newlyIncompatible,
                )
            }
            LauncherToastBus.show(
                title = instance.instanceName,
                message = summary,
                kind = if (updated > 0) LauncherToastKind.SUCCESS else LauncherToastKind.INFO,
            )
        }
    }

    fun requestDeleteWorld(folderName: String) {
        _uiState.update { it.copy(pendingDeleteWorld = folderName) }
    }

    fun cancelDeleteWorld() {
        _uiState.update { it.copy(pendingDeleteWorld = null) }
    }

    fun confirmDeleteWorld(folderName: String, onWorldsChanged: () -> Unit) {
        val instance = _uiState.value.instance ?: return
        viewModelScope.launch {
            val deleted = withContext(Dispatchers.IO) {
                deleteInstanceWorld(instance, folderName)
            }
            refreshCurrentResources(instance, InstanceResourceCategory.WORLDS)
            _uiState.update {
                it.copy(
                    pendingDeleteWorld = null,
                    error = if (!deleted) "Could not delete the world." else null,
                )
            }
            if (deleted) {
                LauncherToastBus.show(
                    title = folderName,
                    message = "World deleted.",
                    kind = LauncherToastKind.INFO,
                )
                onWorldsChanged()
            }
        }
    }

    // ==============================
    // Repair Instance & Update Loader + Post-Update Mod/Resource Check
    // ==============================

    fun repairCurrentInstance(onRepaired: () -> Unit) {
        val state = _uiState.value
        val instance = state.instance ?: return
        if (state.repairing || state.syncingResources || state.updatingLoader || state.consoleSession?.isRunning == true) return

        val loader = ClientType.fromName(instance.clientFilter)
        val subtitle = buildString {
            append("MC ${instance.version}")
            if (loader != ClientType.Vanilla) {
                append(" • ${loader.displayName}")
                if (instance.loaderVersion.isNotBlank()) append(" ${instance.loaderVersion}")
            }
        }
        val initialSteps = listOf(
            InstanceSyncStep(
                id = "files",
                labelKey = "sync_modal.step_repair_files",
                status = SyncStepStatus.IN_PROGRESS,
            ),
            InstanceSyncStep(
                id = "resources",
                labelKey = "sync_modal.step_resources",
                status = SyncStepStatus.PENDING,
            ),
        )

        _uiState.update {
            it.copy(
                repairing = true,
                repairReport = null,
                error = null,
                syncModalState = InstanceSyncModalState(
                    mode = InstanceSyncOperationMode.REPAIR,
                    instanceName = instance.instanceName,
                    subtitle = subtitle,
                    steps = initialSteps,
                    inProgress = true,
                ),
            )
        }
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    repairInstanceUseCase(instance) { line ->
                        processManager.appendLine(instance.id, line)
                        appendSyncModalLog(line)
                    }
                }
            }
            result.onSuccess { report ->
                if (report.errors.isNotEmpty()) {
                    updateSyncModalStep(
                        "files",
                        SyncStepStatus.WARNING,
                        "${report.checkedFiles} checked, ${report.repairedFiles} repaired (${report.errors.size} warnings)",
                    )
                } else {
                    updateSyncModalStep(
                        "files",
                        SyncStepStatus.DONE,
                        "${report.checkedFiles} checked, ${report.repairedFiles} repaired",
                    )
                }
                updateSyncModalStep("resources", SyncStepStatus.IN_PROGRESS)
                refreshCurrentResources(instance, _uiState.value.resourceCategory)
                updateSyncModalStep("resources", SyncStepStatus.DONE)

                val summary = buildString {
                    append("Repair complete: ${report.checkedFiles} checked, ${report.repairedFiles} repaired")
                    if (report.loaderRepaired) append(", loader verified")
                    if (report.errors.isNotEmpty()) append(" (${report.errors.size} errors)")
                }
                _uiState.update {
                    it.copy(
                        repairing = false,
                        repairReport = report,
                        error = if (report.errors.isNotEmpty()) "$summary — ${report.errors.first()}" else null,
                        syncModalState = it.syncModalState?.copy(
                            inProgress = false,
                            completed = true,
                            checkedFiles = report.checkedFiles,
                            repairedFiles = report.repairedFiles,
                            loaderVerified = report.loaderRepaired,
                            error = report.errors.firstOrNull(),
                        ),
                    )
                }
                if (report.errors.isEmpty()) {
                    LauncherToastBus.show(
                        title = instance.instanceName,
                        message = summary,
                        kind = LauncherToastKind.SUCCESS,
                    )
                }
                onRepaired()
            }.onFailure { err ->
                val errMsg = err.message ?: "Failed to repair instance."
                updateSyncModalStep("files", SyncStepStatus.FAILED, errMsg)
                _uiState.update {
                    it.copy(
                        repairing = false,
                        error = errMsg,
                        syncModalState = it.syncModalState?.copy(
                            inProgress = false,
                            completed = true,
                            error = errMsg,
                        ),
                    )
                }
            }
        }
    }

    fun updateLoaderToLatest(onUpdated: () -> Unit) {
        val state = _uiState.value
        val instance = state.instance ?: return
        val target = state.latestAvailableLoader?.version?.takeIf { it.isNotBlank() } ?: return
        if (state.updatingLoader || state.repairing || state.consoleSession?.isRunning == true) return

        val loader = ClientType.fromName(instance.clientFilter)
        val previousVersion = instance.loaderVersion

        _uiState.update {
            it.copy(
                updatingLoader = true,
                error = null,
            )
        }

        viewModelScope.launch {
            val installRes = runCatching {
                withContext(Dispatchers.IO) {
                    installLoaderVersionUseCase(instance, target) { line ->
                        processManager.appendLine(instance.id, line)
                    }
                }
            }

            installRes.onFailure { err ->
                _uiState.update {
                    it.copy(
                        updatingLoader = false,
                        error = err.message ?: "Failed to update ${loader.displayName} to $target.",
                    )
                }
                return@launch
            }

            val updatedInstance = installRes.getOrThrow()
            _uiState.update {
                it.copy(
                    instance = updatedInstance,
                    configBaseline = it.configBaseline?.copy(loaderVersion = updatedInstance.loaderVersion),
                    loaderVersion = updatedInstance.loaderVersion,
                    updatingLoader = false,
                    postLoaderUpdate = PostLoaderUpdateSummary(
                        loaderName = loader.displayName,
                        previousVersion = previousVersion,
                        newVersion = updatedInstance.loaderVersion,
                        checkingResources = true,
                    ),
                )
            }
            LauncherToastBus.show(
                title = updatedInstance.instanceName,
                message = "${loader.displayName} updated to ${updatedInstance.loaderVersion}.",
                kind = LauncherToastKind.SUCCESS,
            )
            onUpdated()

            // Automatically scan installed mods & resource packs for updates compatible with the new loader
            val pending = runCatching {
                withContext(Dispatchers.IO) {
                    checkInstalledResourceUpdatesUseCase(
                        instance = updatedInstance,
                        resourceTypes = listOf(ResourceType.MOD, ResourceType.RESOURCE_PACK),
                    )
                }
            }.onFailure {
                if (it is CancellationException) {
                    ensureActive()
                }
            }.getOrDefault(emptyList())

            _uiState.update { current ->
                current.copy(
                    postLoaderUpdate = current.postLoaderUpdate?.copy(
                        checkingResources = false,
                        pendingUpdates = pending,
                    ),
                )
            }
        }
    }

    fun applyPendingResourceUpdate(item: PendingResourceUpdate) {
        val instance = _uiState.value.instance ?: return
        val summary = _uiState.value.postLoaderUpdate ?: return
        if (item.fileName in summary.updatingFileNames || item.fileName in summary.updatedFileNames) return

        _uiState.update { state ->
            state.copy(
                postLoaderUpdate = state.postLoaderUpdate?.copy(
                    updatingFileNames = state.postLoaderUpdate.updatingFileNames + item.fileName,
                    error = null,
                ),
            )
        }
        viewModelScope.launch {
            val res = runCatching {
                withContext(Dispatchers.IO) {
                    updateInstalledResource(instance, item.resourceType, item.fileName)
                }
            }
            _uiState.update { state ->
                val cur = state.postLoaderUpdate ?: return@update state
                val remainingUpdating = cur.updatingFileNames - item.fileName
                if (res.isSuccess && res.getOrNull()?.updated == true) {
                    state.copy(
                        postLoaderUpdate = cur.copy(
                            updatingFileNames = remainingUpdating,
                            updatedFileNames = cur.updatedFileNames + item.fileName,
                        ),
                    )
                } else {
                    state.copy(
                        postLoaderUpdate = cur.copy(
                            updatingFileNames = remainingUpdating,
                            error = res.exceptionOrNull()?.message ?: res.getOrNull()?.message,
                        ),
                    )
                }
            }
            refreshCurrentResources(instance, _uiState.value.resourceCategory)
        }
    }

    fun applyAllPendingResourceUpdates() {
        val instance = _uiState.value.instance ?: return
        val summary = _uiState.value.postLoaderUpdate ?: return
        if (summary.updatingAll) return

        val remaining = summary.pendingUpdates.filter { it.fileName !in summary.updatedFileNames }
        if (remaining.isEmpty()) return

        _uiState.update { state ->
            state.copy(
                postLoaderUpdate = state.postLoaderUpdate?.copy(updatingAll = true, error = null),
            )
        }
        viewModelScope.launch {
            val succeeded = mutableSetOf<String>()
            var lastError: String? = null
            for ((fileName, _, resourceType) in remaining) {
                val res = runCatching {
                    withContext(Dispatchers.IO) {
                        updateInstalledResource(instance, resourceType, fileName)
                    }
                }
                if (res.isSuccess && res.getOrNull()?.updated == true) {
                    succeeded += fileName
                } else if (res.isFailure) {
                    lastError = res.exceptionOrNull()?.message
                }
            }
            _uiState.update { state ->
                val cur = state.postLoaderUpdate ?: return@update state
                state.copy(
                    postLoaderUpdate = cur.copy(
                        updatingAll = false,
                        updatedFileNames = cur.updatedFileNames + succeeded,
                        error = lastError,
                    ),
                )
            }
            refreshCurrentResources(instance, _uiState.value.resourceCategory)
        }
    }

    fun dismissPostLoaderUpdate() {
        _uiState.update { it.copy(postLoaderUpdate = null) }
    }

    private fun refreshLoaderVersions(
        loader: ClientType,
        mcVersion: String,
        preferred: String = "",
    ) {
        loaderFetchJob?.cancel()
        if (loader == ClientType.Vanilla || mcVersion.isBlank()) {
            _uiState.update {
                it.copy(
                    loaderVersions = emptyList(),
                    loaderVersionEntries = emptyList(),
                    loaderVersion = "",
                    loadingLoaderVersions = false,
                )
            }
            return
        }

        _uiState.update { it.copy(loadingLoaderVersions = true, error = null) }
        loaderFetchJob = viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    getLoaderVersions(loader, mcVersion)
                }
            }
            val entries = result.getOrDefault(emptyList())
            val list = entries.map { it.version }
            val hasOnlyUnstable =
                entries.isNotEmpty() && entries.none { it.stability == LoaderVersionStability.RELEASE }
            val selected = preferred.takeIf { it.isNotBlank() && it in list }
                ?: list.firstOrNull()
                ?: preferred

            _uiState.update {
                it.copy(
                    loaderVersions = list,
                    loaderVersionEntries = entries,
                    loaderVersion = selected,
                    showUnstableLoaders = hasOnlyUnstable || it.showUnstableLoaders,
                    loadingLoaderVersions = false,
                    error = when {
                        result.isFailure -> "Could not load ${loader.displayName} builds."
                        list.isEmpty() -> "${loader.displayName} has no published builds for Minecraft $mcVersion."
                        else -> null
                    },
                )
            }
        }
    }

    private fun openDirectoryInOs(dir: File) {
        runCatching {
            if (!dir.exists() && !dir.name.contains(".")) dir.mkdirs()
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(dir)
            }
        }.onFailure {
            _uiState.update { state ->
                state.copy(error = "Could not open: ${dir.absolutePath}")
            }
        }
    }
}
