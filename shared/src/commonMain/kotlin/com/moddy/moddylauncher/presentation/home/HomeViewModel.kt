package com.moddy.moddylauncher.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moddy.moddylauncher.domain.model.CatalogFilterPreset
import com.moddy.moddylauncher.domain.model.DownloadNotificationState
import com.moddy.moddylauncher.domain.model.InstanceCreatePreset
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.InstanceDiskSummary
import com.moddy.moddylauncher.domain.model.InstancePlayStats
import com.moddy.moddylauncher.domain.model.InstanceViewMode
import com.moddy.moddylauncher.domain.model.MicrosoftAuthStep
import com.moddy.moddylauncher.domain.model.MinecraftAccount
import com.moddy.moddylauncher.domain.model.RecentWorldInfo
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
import com.moddy.moddylauncher.domain.usecase.UpdateSettingsUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import javax.swing.JFileChooser
import javax.swing.SwingUtilities
import javax.swing.filechooser.FileNameExtensionFilter

sealed interface MenuPanel {
    data object Overview : MenuPanel
    data object Play : MenuPanel
    data class InstanceDetail(val instanceId: Int) : MenuPanel
    data class CreateInstance(val preset: InstanceCreatePreset? = null) : MenuPanel
    data class Resources(val filterPreset: CatalogFilterPreset? = null) : MenuPanel
    data object Settings : MenuPanel
    data object Profile : MenuPanel
}

data class HomeUiState(
    val accounts: List<MinecraftAccount> = emptyList(),
    val activeAccount: MinecraftAccount? = null,
    val msAuthStep: MicrosoftAuthStep = MicrosoftAuthStep.Idle,
    val msCodeCopied: Boolean = false,
    val instances: List<InstanceData> = emptyList(),
    val recentWorlds: List<RecentWorldInfo> = emptyList(),
    val readyInstanceIds: Set<Int> = emptySet(),
    val diskSummaries: Map<Int, InstanceDiskSummary> = emptyMap(),
    val playStats: Map<Int, InstancePlayStats> = emptyMap(),
    val instanceViewMode: InstanceViewMode = InstanceViewMode.LIST,
    val selectedInstanceId: Int? = null,
    val activePanel: MenuPanel = MenuPanel.Overview,
    val consoleInstanceId: Int? = null,
    val pendingDeleteId: Int? = null,
    val downloadState: DownloadNotificationState = DownloadNotificationState(),
    val profileInput: String = "",
    val profileError: String? = null,
    val profileSavedMessage: String? = null,
    val hubStatusMessage: String? = null,
) {
    val username: String get() = activeAccount?.username ?: "Jugador"
    val userUuid: String get() = activeAccount?.id.orEmpty()

    val selectedInstance: InstanceData?
        get() = instances.find { it.id == selectedInstanceId } ?: instances.firstOrNull()

    val isDownloading: Boolean
        get() = downloadState.isActive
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
    private val deleteInstanceUseCase: DeleteInstanceUseCase,
    private val prepareInstanceUseCase: PrepareInstanceUseCase,
    private val observeSettings: ObserveSettingsUseCase,
    private val updateSettings: UpdateSettingsUseCase,
    private val downloadTracker: DownloadStateTracker,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var msLoginJob: Job? = null

    init {
        observeAccounts()
        observePlayStats()
        loadInstances()
        observeDownloads()
        observeViewModePreference()
    }

    private fun observeAccounts() {
        viewModelScope.launch {
            accountRepository.observeAccounts().collect { list ->
                _uiState.update { it.copy(accounts = list) }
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
                _uiState.update { it.copy(instanceViewMode = settings.instanceViewMode) }
            }
        }
    }

    private fun observeDownloads() {
        viewModelScope.launch {
            downloadTracker.state.collect { dlState ->
                _uiState.update { it.copy(downloadState = dlState) }
                if (dlState.completed) {
                    refreshReadinessWorldsAndDisk()
                }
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
                getRecentWorlds(list, limit = 2)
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
                getRecentWorlds(list, limit = 2)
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
        if (panel != MenuPanel.Profile) {
            cancelMicrosoftLogin()
        }
        _uiState.update {
            val samePanel = it.activePanel::class == panel::class &&
                panel !is MenuPanel.InstanceDetail &&
                panel !is MenuPanel.CreateInstance &&
                (panel !is MenuPanel.Resources || panel.filterPreset == null)
            it.copy(
                activePanel = if (samePanel && panel != MenuPanel.Overview) MenuPanel.Overview else panel,
                pendingDeleteId = null,
                profileError = null,
                profileSavedMessage = null,
                hubStatusMessage = null,
            )
        }
        if (panel == MenuPanel.Play) {
            loadInstances()
        }
    }

    fun openResourcesWithPreset(preset: CatalogFilterPreset?) {
        _uiState.update {
            it.copy(
                activePanel = MenuPanel.Resources(preset),
                pendingDeleteId = null,
            )
        }
    }

    fun openInstanceDetail(instanceId: Int) {
        _uiState.update {
            it.copy(
                selectedInstanceId = instanceId,
                activePanel = MenuPanel.InstanceDetail(instanceId),
                pendingDeleteId = null,
                hubStatusMessage = null,
            )
        }
    }

    fun openCreateInstance(preset: InstanceCreatePreset? = null) {
        _uiState.update {
            it.copy(
                activePanel = MenuPanel.CreateInstance(preset),
                pendingDeleteId = null,
            )
        }
    }

    fun backToPlayHub() {
        _uiState.update {
            it.copy(
                activePanel = MenuPanel.Play,
                pendingDeleteId = null,
            )
        }
        loadInstances()
    }

    fun closePanel() {
        cancelMicrosoftLogin()
        _uiState.update {
            it.copy(
                activePanel = MenuPanel.Overview,
                pendingDeleteId = null,
            )
        }
    }

    fun launchInstance(id: Int) {
        if (_uiState.value.isDownloading) return
        val instance = _uiState.value.instances.find { it.id == id } ?: return

        _uiState.update { it.copy(selectedInstanceId = id) }

        viewModelScope.launch {
            val ready = withContext(Dispatchers.IO) { prepareInstanceUseCase.isReady(instance) }
            if (ready) {
                _uiState.update { it.copy(consoleInstanceId = id) }
                return@launch
            }

            val prepResult = runCatching {
                withContext(Dispatchers.IO) {
                    prepareInstanceUseCase(instance)
                }
            }

            if (prepResult.isSuccess) {
                val verifiedReady = withContext(Dispatchers.IO) { prepareInstanceUseCase.isReady(instance) }
                if (verifiedReady) {
                    refreshReadinessWorldsAndDisk()
                    _uiState.update { it.copy(consoleInstanceId = id, hubStatusMessage = null) }
                } else {
                    _uiState.update {
                        it.copy(hubStatusMessage = "Files for '${instance.instanceName}' are incomplete. Retry download.")
                    }
                }
            } else {
                val msg = prepResult.exceptionOrNull()?.message ?: "Failed to prepare instance."
                _uiState.update { it.copy(hubStatusMessage = msg) }
            }
        }
    }

    fun prepareInstanceOnly(id: Int) {
        if (_uiState.value.isDownloading) return
        val instance = _uiState.value.instances.find { it.id == id } ?: return
        _uiState.update { it.copy(selectedInstanceId = id, hubStatusMessage = null) }

        viewModelScope.launch {
            val res = runCatching {
                withContext(Dispatchers.IO) {
                    prepareInstanceUseCase(instance)
                }
            }
            refreshReadinessWorldsAndDisk()
            res.onFailure { err ->
                _uiState.update { it.copy(hubStatusMessage = err.message ?: "Download failed.") }
            }
        }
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
        SwingUtilities.invokeLater {
            val chooser = JFileChooser().apply {
                dialogTitle = "Import Modpack (.mrpack)"
                fileFilter = FileNameExtensionFilter("Modrinth Modpack (*.mrpack)", "mrpack")
            }
            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                val file = chooser.selectedFile ?: return@invokeLater
                viewModelScope.launch {
                    val result = runCatching {
                        withContext(Dispatchers.IO) { importMrpackUseCase(file) }
                    }
                    if (result.isSuccess) {
                        val imported = result.getOrThrow()
                        loadInstances(selectId = imported.id)
                        _uiState.update {
                            it.copy(
                                activePanel = MenuPanel.InstanceDetail(imported.id),
                                hubStatusMessage = "Imported modpack '${imported.instanceName}'.",
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(hubStatusMessage = result.exceptionOrNull()?.message ?: "Failed to import .mrpack.")
                        }
                    }
                }
            }
        }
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
        val sanitized = CreateUserUseCase.sanitizeUsername(_uiState.value.profileInput)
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
