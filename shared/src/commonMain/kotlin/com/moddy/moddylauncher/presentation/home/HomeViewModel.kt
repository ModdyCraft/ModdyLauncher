package com.moddy.moddylauncher.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moddy.moddylauncher.domain.model.DownloadNotificationState
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.repository.DownloadStateTracker
import com.moddy.moddylauncher.domain.usecase.CreateUserUseCase
import com.moddy.moddylauncher.domain.usecase.DeleteInstanceUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstancesUseCase
import com.moddy.moddylauncher.domain.usecase.GetUserUseCase
import com.moddy.moddylauncher.domain.usecase.PrepareInstanceUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface MenuPanel {
    data object Overview : MenuPanel
    data object Instances : MenuPanel
    data object Mods : MenuPanel
    data class Editor(val instanceId: Int? = null) : MenuPanel
    data object Settings : MenuPanel
    data object Profile : MenuPanel
}

data class HomeUiState(
    val username: String = "Jugador",
    val userUuid: String = "",
    val instances: List<InstanceData> = emptyList(),
    val readyInstanceIds: Set<Int> = emptySet(),
    val selectedInstanceId: Int? = null,
    val activePanel: MenuPanel = MenuPanel.Overview,
    val consoleInstanceId: Int? = null,
    val pendingDeleteId: Int? = null,
    val downloadState: DownloadNotificationState = DownloadNotificationState(),
    val profileInput: String = "",
    val profileError: String? = null,
    val profileSavedMessage: String? = null,
) {
    val selectedInstance: InstanceData?
        get() = instances.find { it.id == selectedInstanceId } ?: instances.firstOrNull()

    val isDownloading: Boolean
        get() = downloadState.isActive
}

class HomeViewModel(
    private val getUser: GetUserUseCase,
    private val createUser: CreateUserUseCase,
    private val getInstances: GetInstancesUseCase,
    private val deleteInstanceUseCase: DeleteInstanceUseCase,
    private val prepareInstanceUseCase: PrepareInstanceUseCase,
    private val downloadTracker: DownloadStateTracker,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        loadUser()
        loadInstances()
        observeDownloads()
    }

    private fun observeDownloads() {
        viewModelScope.launch {
            downloadTracker.state.collect { dlState ->
                _uiState.update { it.copy(downloadState = dlState) }
                if (dlState.completed) {
                    refreshReadiness()
                }
            }
        }
    }

    private fun loadUser() {
        viewModelScope.launch {
            val user = withContext(Dispatchers.IO) { getUser() }
            if (user != null) {
                _uiState.update {
                    it.copy(
                        username = user.username,
                        userUuid = user.uuid,
                        profileInput = user.username,
                    )
                }
            }
        }
    }

    fun loadInstances(selectLatest: Boolean = false) {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { getInstances() }
            val readyIds = withContext(Dispatchers.IO) {
                list.filter { prepareInstanceUseCase.isReady(it) }.map { it.id }.toSet()
            }
            _uiState.update { state ->
                val resolvedSelection = when {
                    selectLatest && list.isNotEmpty() -> list.last().id
                    state.selectedInstanceId != null && list.any { it.id == state.selectedInstanceId } -> state.selectedInstanceId
                    else -> list.firstOrNull()?.id
                }
                state.copy(
                    instances = list,
                    readyInstanceIds = readyIds,
                    selectedInstanceId = resolvedSelection,
                    pendingDeleteId = null,
                )
            }
        }
    }

    private fun refreshReadiness() {
        viewModelScope.launch {
            val list = _uiState.value.instances
            val readyIds = withContext(Dispatchers.IO) {
                list.filter { prepareInstanceUseCase.isReady(it) }.map { it.id }.toSet()
            }
            _uiState.update { it.copy(readyInstanceIds = readyIds) }
        }
    }

    fun openPanel(panel: MenuPanel) {
        _uiState.update {
            it.copy(
                activePanel = if (it.activePanel == panel && panel != MenuPanel.Overview) MenuPanel.Overview else panel,
                pendingDeleteId = null,
                profileError = null,
                profileSavedMessage = null,
                profileInput = it.username,
            )
        }
    }

    fun closePanel() {
        _uiState.update {
            it.copy(
                activePanel = MenuPanel.Overview,
                pendingDeleteId = null,
            )
        }
    }

    fun selectInstance(id: Int) {
        _uiState.update { it.copy(selectedInstanceId = id, pendingDeleteId = null) }
    }

    fun playSelectedOrCreate() {
        if (_uiState.value.isDownloading) return
        val selected = _uiState.value.selectedInstance
        if (selected != null) {
            launchInstance(selected.id)
        } else {
            openPanel(MenuPanel.Editor(null))
        }
    }

    /**
     * Ensures all required instance files are downloaded before allowing Minecraft to execute.
     * While files are downloading, Play actions are blocked and progress is shown in the in-app HUD.
     */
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

            // Download required files first; game execution remains blocked until 100% complete
            val prepResult = runCatching {
                withContext(Dispatchers.IO) {
                    prepareInstanceUseCase(instance)
                }
            }

            if (prepResult.isSuccess) {
                val verifiedReady = withContext(Dispatchers.IO) { prepareInstanceUseCase.isReady(instance) }
                if (verifiedReady) {
                    refreshReadiness()
                    _uiState.update { it.copy(consoleInstanceId = id) }
                }
            }
        }
    }

    fun prepareInstanceOnly(id: Int) {
        if (_uiState.value.isDownloading) return
        val instance = _uiState.value.instances.find { it.id == id } ?: return
        _uiState.update { it.copy(selectedInstanceId = id) }

        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    prepareInstanceUseCase(instance)
                }
            }
            refreshReadiness()
        }
    }

    fun dismissDownloadNotification() {
        downloadTracker.dismiss()
    }

    fun closeConsole() {
        _uiState.update { it.copy(consoleInstanceId = null) }
        refreshReadiness()
    }

    fun requestDeleteInstance(id: Int) {
        _uiState.update { it.copy(pendingDeleteId = id) }
    }

    fun cancelDeleteInstance() {
        _uiState.update { it.copy(pendingDeleteId = null) }
    }

    fun confirmDeleteInstance(id: Int) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { deleteInstanceUseCase(id) }
            loadInstances()
        }
    }

    fun onInstanceSaved(wasNew: Boolean) {
        loadInstances(selectLatest = wasNew)
        _uiState.update { it.copy(activePanel = MenuPanel.Instances) }
    }

    fun onProfileInputChange(value: String) {
        _uiState.update {
            it.copy(
                profileInput = value,
                profileError = null,
                profileSavedMessage = null,
            )
        }
    }

    fun saveProfile() {
        val sanitized = CreateUserUseCase.sanitizeUsername(_uiState.value.profileInput)
        if (sanitized.length < 3) {
            _uiState.update {
                it.copy(profileError = "Usa al menos 3 caracteres (letras, numeros o _).")
            }
            return
        }

        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { createUser(sanitized) }
            _uiState.update {
                it.copy(
                    username = saved.username,
                    userUuid = saved.uuid,
                    profileInput = saved.username,
                    profileError = null,
                    profileSavedMessage = "Perfil actualizado.",
                )
            }
        }
    }
}
