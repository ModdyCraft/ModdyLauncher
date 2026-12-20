package com.moddy.moddylauncher.presentation.mods

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstalledModFile
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.ModPlatform
import com.moddy.moddylauncher.domain.model.ModSearchItem
import com.moddy.moddylauncher.domain.model.ResourceSortOption
import com.moddy.moddylauncher.domain.model.ResourceType
import com.moddy.moddylauncher.domain.usecase.DeleteInstalledResourceUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstalledResourcesUseCase
import com.moddy.moddylauncher.domain.usecase.HasCurseForgeKeyUseCase
import com.moddy.moddylauncher.domain.usecase.InstallResourceUseCase
import com.moddy.moddylauncher.domain.usecase.SearchResourcesUseCase
import com.moddy.moddylauncher.domain.usecase.ToggleResourceUseCase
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
    val resourceType: ResourceType = ResourceType.MOD,
    val platform: ModPlatform = ModPlatform.MODRINTH,
    val sortOption: ResourceSortOption = ResourceSortOption.RELEVANCE,
    val query: String = "",
    val page: Int = 0,
    val pageSize: Int = 12,
    val totalHits: Int = 0,
    val searching: Boolean = false,
    val installingId: String? = null,
    val installedIdsThisSession: Set<String> = emptySet(),
    val results: List<ModSearchItem> = emptyList(),
    val installedItems: List<InstalledModFile> = emptyList(),
    val hasCurseForgeKey: Boolean = false,
    val error: String? = null,
    val statusMessage: String? = null,
) {
    val loader: ClientType
        get() = instance?.let { ClientType.fromName(it.clientFilter) } ?: ClientType.vanilla

    val totalPages: Int
        get() = if (totalHits <= 0) 1 else ((totalHits + pageSize - 1) / pageSize).coerceAtLeast(1)

    val hasPreviousPage: Boolean get() = page > 0
    val hasNextPage: Boolean get() = (page + 1) < totalPages

    val requiresModLoaderWarning: Boolean
        get() = instance != null && resourceType == ResourceType.MOD && loader == ClientType.vanilla

    val canInstallCurrentType: Boolean
        get() = instance != null && !requiresModLoaderWarning
}

class ModsViewModel(
    private val searchResourcesUseCase: SearchResourcesUseCase,
    private val installResourceUseCase: InstallResourceUseCase,
    private val getInstalledResourcesUseCase: GetInstalledResourcesUseCase,
    private val toggleResourceUseCase: ToggleResourceUseCase,
    private val deleteInstalledResourceUseCase: DeleteInstalledResourceUseCase,
    private val hasCurseForgeKeyUseCase: HasCurseForgeKeyUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ModsUiState())
    val uiState: StateFlow<ModsUiState> = _uiState.asStateFlow()

    fun bindInstance(instance: InstanceData?) {
        val prev = _uiState.value.instance
        val changed = prev?.id != instance?.id || prev?.clientFilter != instance?.clientFilter || prev?.version != instance?.version

        // If user opens Contenido Adicional on a Vanilla instance, default smoothly to Shaders or keep Mods with hint
        _uiState.update {
            it.copy(
                instance = instance,
                hasCurseForgeKey = hasCurseForgeKeyUseCase(),
                installedIdsThisSession = if (changed) emptySet() else it.installedIdsThisSession,
                page = if (changed) 0 else it.page,
                error = null,
                statusMessage = null,
            )
        }

        if (instance != null) {
            refreshInstalled(instance, _uiState.value.resourceType)
            if (changed || _uiState.value.results.isEmpty()) {
                searchPage(0)
            }
        } else {
            _uiState.update { it.copy(results = emptyList(), installedItems = emptyList(), totalHits = 0) }
        }
    }

    fun selectTab(tab: ModsTab) {
        _uiState.update { it.copy(activeTab = tab, error = null) }
        if (tab == ModsTab.INSTALLED) {
            _uiState.value.instance?.let { refreshInstalled(it, _uiState.value.resourceType) }
        }
    }

    fun selectResourceType(type: ResourceType) {
        if (type == _uiState.value.resourceType) return
        _uiState.update {
            it.copy(
                resourceType = type,
                page = 0,
                results = emptyList(),
                totalHits = 0,
                error = null,
                statusMessage = null,
            )
        }
        _uiState.value.instance?.let { refreshInstalled(it, type) }
        if (_uiState.value.activeTab == ModsTab.BROWSE) {
            searchPage(0)
        }
    }

    fun selectPlatform(platform: ModPlatform) {
        if (platform == _uiState.value.platform) return
        val hasKey = hasCurseForgeKeyUseCase()
        _uiState.update {
            it.copy(
                platform = platform,
                hasCurseForgeKey = hasKey,
                page = 0,
                results = emptyList(),
                totalHits = 0,
                error = null,
                statusMessage = null,
            )
        }
        if (platform == ModPlatform.MODRINTH || hasKey) {
            searchPage(0)
        }
    }

    fun selectSortOption(sort: ResourceSortOption) {
        if (sort == _uiState.value.sortOption) return
        _uiState.update { it.copy(sortOption = sort, page = 0) }
        searchPage(0)
    }

    fun onQueryChange(value: String) {
        _uiState.update { it.copy(query = value) }
    }

    fun search() = searchPage(0)

    fun nextPage() {
        val state = _uiState.value
        if (state.hasNextPage && !state.searching) {
            searchPage(state.page + 1)
        }
    }

    fun previousPage() {
        val state = _uiState.value
        if (state.hasPreviousPage && !state.searching) {
            searchPage(state.page - 1)
        }
    }

    private fun searchPage(targetPage: Int) {
        val state = _uiState.value
        val instance = state.instance ?: return
        val loader = ClientType.fromName(instance.clientFilter)

        val hasKey = hasCurseForgeKeyUseCase()
        if (state.platform == ModPlatform.CURSEFORGE && !hasKey) {
            _uiState.update {
                it.copy(
                    hasCurseForgeKey = false,
                    results = emptyList(),
                    totalHits = 0,
                    error = null,
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                searching = true,
                page = targetPage.coerceAtLeast(0),
                hasCurseForgeKey = hasKey,
                error = null,
                statusMessage = null,
            )
        }

        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    searchResourcesUseCase(
                        platform = state.platform,
                        resourceType = state.resourceType,
                        query = state.query,
                        minecraftVersion = instance.version,
                        loader = loader,
                        sort = state.sortOption,
                        page = targetPage.coerceAtLeast(0),
                        pageSize = state.pageSize,
                    )
                }
            }

            _uiState.update { current ->
                if (result.isSuccess) {
                    val pageData = result.getOrThrow()
                    current.copy(
                        searching = false,
                        results = pageData.items,
                        page = pageData.page,
                        totalHits = pageData.totalHits,
                        error = null,
                    )
                } else {
                    current.copy(
                        searching = false,
                        results = emptyList(),
                        totalHits = 0,
                        error = result.exceptionOrNull()?.message ?: "Error buscando contenido.",
                    )
                }
            }
        }
    }

    fun installResource(resource: ModSearchItem) {
        val instance = _uiState.value.instance ?: return
        if (_uiState.value.installingId != null) return

        _uiState.update {
            it.copy(
                installingId = resource.id,
                error = null,
                statusMessage = null,
            )
        }

        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    installResourceUseCase(instance, resource)
                }
            }

            if (result.isSuccess) {
                refreshInstalled(instance, resource.resourceType)
                _uiState.update {
                    it.copy(
                        installingId = null,
                        installedIdsThisSession = it.installedIdsThisSession + resource.id,
                        statusMessage = "${resource.title} instalado en ${instance.instanceName}.",
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        installingId = null,
                        error = result.exceptionOrNull()?.message ?: "No se pudo instalar ${resource.title}.",
                    )
                }
            }
        }
    }

    fun toggleInstalled(fileName: String) {
        val state = _uiState.value
        val instance = state.instance ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                toggleResourceUseCase(instance, state.resourceType, fileName)
            }
            refreshInstalled(instance, state.resourceType)
        }
    }

    fun deleteInstalled(fileName: String) {
        val state = _uiState.value
        val instance = state.instance ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                deleteInstalledResourceUseCase(instance, state.resourceType, fileName)
            }
            refreshInstalled(instance, state.resourceType)
        }
    }

    private fun refreshInstalled(instance: InstanceData, type: ResourceType) {
        viewModelScope.launch {
            val items = withContext(Dispatchers.IO) {
                getInstalledResourcesUseCase(instance, type)
            }
            _uiState.update { it.copy(installedItems = items) }
        }
    }
}
