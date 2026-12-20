package com.moddy.moddylauncher.presentation.mods

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstalledModFile
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.ModPlatform
import com.moddy.moddylauncher.domain.model.ModSearchItem
import com.moddy.moddylauncher.domain.usecase.DeleteInstalledModUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstalledModsUseCase
import com.moddy.moddylauncher.domain.usecase.HasCurseForgeKeyUseCase
import com.moddy.moddylauncher.domain.usecase.InstallModUseCase
import com.moddy.moddylauncher.domain.usecase.SearchModsUseCase
import com.moddy.moddylauncher.domain.usecase.ToggleModUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ModsTab(val title: String) {
    BROWSE("Explorar"),
    INSTALLED("Instalados"),
}

data class ModsUiState(
    val instance: InstanceData? = null,
    val activeTab: ModsTab = ModsTab.BROWSE,
    val platform: ModPlatform = ModPlatform.MODRINTH,
    val query: String = "",
    val searching: Boolean = false,
    val installingModId: String? = null,
    val installedIdsThisSession: Set<String> = emptySet(),
    val results: List<ModSearchItem> = emptyList(),
    val installedMods: List<InstalledModFile> = emptyList(),
    val hasCurseForgeKey: Boolean = false,
    val error: String? = null,
    val statusMessage: String? = null,
) {
    val loader: ClientType
        get() = instance?.let { ClientType.fromName(it.clientFilter) } ?: ClientType.vanilla

    val isModdable: Boolean
        get() = instance != null && loader != ClientType.vanilla
}

class ModsViewModel(
    private val searchModsUseCase: SearchModsUseCase,
    private val installModUseCase: InstallModUseCase,
    private val getInstalledModsUseCase: GetInstalledModsUseCase,
    private val toggleModUseCase: ToggleModUseCase,
    private val deleteInstalledModUseCase: DeleteInstalledModUseCase,
    private val hasCurseForgeKeyUseCase: HasCurseForgeKeyUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ModsUiState())
    val uiState: StateFlow<ModsUiState> = _uiState.asStateFlow()

    fun bindInstance(instance: InstanceData?) {
        val currentId = _uiState.value.instance?.id
        val currentLoader = _uiState.value.instance?.clientFilter
        val currentVer = _uiState.value.instance?.version
        val changed = currentId != instance?.id || currentLoader != instance?.clientFilter || currentVer != instance?.version

        _uiState.update {
            it.copy(
                instance = instance,
                hasCurseForgeKey = hasCurseForgeKeyUseCase(),
                installedIdsThisSession = if (changed) emptySet() else it.installedIdsThisSession,
                error = null,
                statusMessage = null,
            )
        }

        if (instance != null) {
            refreshInstalledMods(instance)
            if (changed && ClientType.fromName(instance.clientFilter) != ClientType.vanilla) {
                search()
            }
        } else {
            _uiState.update { it.copy(results = emptyList(), installedMods = emptyList()) }
        }
    }

    fun selectTab(tab: ModsTab) {
        _uiState.update { it.copy(activeTab = tab, error = null) }
        if (tab == ModsTab.INSTALLED) {
            _uiState.value.instance?.let(::refreshInstalledMods)
        }
    }

    fun selectPlatform(platform: ModPlatform) {
        if (platform == _uiState.value.platform) return
        val hasKey = hasCurseForgeKeyUseCase()
        _uiState.update {
            it.copy(
                platform = platform,
                hasCurseForgeKey = hasKey,
                results = emptyList(),
                error = null,
                statusMessage = null,
            )
        }
        if (platform == ModPlatform.MODRINTH || hasKey) {
            search()
        }
    }

    fun onQueryChange(value: String) {
        _uiState.update { it.copy(query = value) }
    }

    fun search() {
        val state = _uiState.value
        val instance = state.instance ?: return
        val loader = ClientType.fromName(instance.clientFilter)
        if (loader == ClientType.vanilla) return

        val hasKey = hasCurseForgeKeyUseCase()
        if (state.platform == ModPlatform.CURSEFORGE && !hasKey) {
            _uiState.update {
                it.copy(
                    hasCurseForgeKey = false,
                    results = emptyList(),
                    error = null,
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                searching = true,
                hasCurseForgeKey = hasKey,
                error = null,
                statusMessage = null,
            )
        }

        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    searchModsUseCase(
                        platform = state.platform,
                        query = state.query,
                        minecraftVersion = instance.version,
                        loader = loader,
                    )
                }
            }

            _uiState.update { current ->
                if (result.isSuccess) {
                    current.copy(
                        searching = false,
                        results = result.getOrDefault(emptyList()),
                        error = null,
                    )
                } else {
                    current.copy(
                        searching = false,
                        results = emptyList(),
                        error = result.exceptionOrNull()?.message ?: "Error buscando mods.",
                    )
                }
            }
        }
    }

    fun installMod(mod: ModSearchItem) {
        val instance = _uiState.value.instance ?: return
        if (_uiState.value.installingModId != null) return

        _uiState.update {
            it.copy(
                installingModId = mod.id,
                error = null,
                statusMessage = null,
            )
        }

        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    installModUseCase(instance, mod)
                }
            }

            if (result.isSuccess) {
                refreshInstalledMods(instance)
                _uiState.update {
                    it.copy(
                        installingModId = null,
                        installedIdsThisSession = it.installedIdsThisSession + mod.id,
                        statusMessage = "${mod.title} instalado correctamente.",
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        installingModId = null,
                        error = result.exceptionOrNull()?.message ?: "No se pudo instalar ${mod.title}.",
                    )
                }
            }
        }
    }

    fun toggleInstalledMod(fileName: String) {
        val instance = _uiState.value.instance ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                toggleModUseCase(instance, fileName)
            }
            refreshInstalledMods(instance)
        }
    }

    fun deleteInstalledMod(fileName: String) {
        val instance = _uiState.value.instance ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                deleteInstalledModUseCase(instance, fileName)
            }
            refreshInstalledMods(instance)
        }
    }

    private fun refreshInstalledMods(instance: InstanceData) {
        viewModelScope.launch {
            val mods = withContext(Dispatchers.IO) {
                getInstalledModsUseCase(instance)
            }
            _uiState.update { it.copy(installedMods = mods) }
        }
    }
}
