package com.moddy.moddylauncher.presentation.mods

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moddy.moddylauncher.domain.model.CatalogFilterPreset
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstanceCreatePreset
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.InstanceIcon
import com.moddy.moddylauncher.domain.model.ModPlatform
import com.moddy.moddylauncher.domain.model.ModSearchItem
import com.moddy.moddylauncher.domain.model.ResourceCategoryOption
import com.moddy.moddylauncher.domain.model.ResourceCompatibilityInfo
import com.moddy.moddylauncher.domain.model.ResourceEnvironment
import com.moddy.moddylauncher.domain.model.ResourceSortOption
import com.moddy.moddylauncher.domain.model.ResourceType
import com.moddy.moddylauncher.domain.model.VersionType
import com.moddy.moddylauncher.domain.usecase.GetInstancesUseCase
import com.moddy.moddylauncher.domain.usecase.GetLoaderVersionsUseCase
import com.moddy.moddylauncher.domain.usecase.GetMinecraftVersionsUseCase
import com.moddy.moddylauncher.domain.usecase.GetResourceCompatibilityUseCase
import com.moddy.moddylauncher.domain.usecase.HasCurseForgeKeyUseCase
import com.moddy.moddylauncher.domain.usecase.InstallResourceUseCase
import com.moddy.moddylauncher.domain.usecase.ObserveSettingsUseCase
import com.moddy.moddylauncher.domain.usecase.ResourceCompatibilityMatcher
import com.moddy.moddylauncher.domain.usecase.SaveInstanceUseCase
import com.moddy.moddylauncher.domain.usecase.SearchResourcesUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface InstallModalState {
    data object Hidden : InstallModalState

    data class LoadingCompatibility(
        val resource: ModSearchItem,
    ) : InstallModalState

    data class SelectInstance(
        val resource: ModSearchItem,
        val compatibility: ResourceCompatibilityInfo,
        val compatibleInstances: List<InstanceData>,
        val totalInstanceCount: Int,
        val error: String? = null,
    ) : InstallModalState

    data class CreateModpackInstance(
        val modpack: ModSearchItem,
        val compatibility: ResourceCompatibilityInfo,
        val instanceName: String,
        val iconKey: String,
        val minecraftVersion: String,
        val availableMcVersions: List<String> = emptyList(),
        val availableReleasesForMc: List<com.moddy.moddylauncher.domain.model.ModpackReleaseOption> = emptyList(),
        val selectedRelease: com.moddy.moddylauncher.domain.model.ModpackReleaseOption? = null,
        val loader: ClientType,
        val loaderVersion: String,
        val loadingLoaderVersion: Boolean = false,
        val creating: Boolean = false,
        val error: String? = null,
    ) : InstallModalState
}

data class ModsUiState(
    val resourceType: ResourceType = ResourceType.MOD,
    val platform: ModPlatform = ModPlatform.MODRINTH,
    val sortOption: ResourceSortOption = ResourceSortOption.RELEVANCE,
    val filterMinecraftVersion: String = "",
    val filterLoader: ClientType? = null,
    val excludedLoaders: Set<ClientType> = emptySet(),
    val selectedEnvironments: Set<ResourceEnvironment> = emptySet(),
    val filterCategory: ResourceCategoryOption = ResourceCategoryOption.ALL,
    val excludedCategories: Set<ResourceCategoryOption> = emptySet(),
    val availableMcVersions: List<String> = DEFAULT_MC_VERSIONS,
    val query: String = "",
    val page: Int = 0,
    val pageSize: Int = 12,
    val totalHits: Int = 0,
    val searching: Boolean = false,
    val installingId: String? = null,
    val installedIdsThisSession: Set<String> = emptySet(),
    val results: List<ModSearchItem> = emptyList(),
    val hasCurseForgeKey: Boolean = false,
    val error: String? = null,
    val statusMessage: String? = null,
    val installModal: InstallModalState = InstallModalState.Hidden,
) {
    val totalPages: Int
        get() = if (totalHits <= 0) 1 else ((totalHits + pageSize - 1) / pageSize).coerceAtLeast(1)

    val hasPreviousPage: Boolean get() = page > 0
    val hasNextPage: Boolean get() = (page + 1) < totalPages

    val hasActiveFilters: Boolean
        get() = filterMinecraftVersion.isNotBlank() ||
            filterLoader != null ||
            excludedLoaders.isNotEmpty() ||
            selectedEnvironments.isNotEmpty() ||
            filterCategory != ResourceCategoryOption.ALL ||
            excludedCategories.isNotEmpty()

    companion object {
        val DEFAULT_MC_VERSIONS = listOf(
            "1.21.4", "1.21.3", "1.21.2", "1.21.1",
            "1.21", "1.20.6", "1.20.4", "1.20.2",
            "1.20.1", "1.19.4", "1.19.2", "1.18.2",
            "1.17.1", "1.16.5", "1.12.2", "1.8.9",
        )
    }
}

class ModsViewModel(
    private val searchResourcesUseCase: SearchResourcesUseCase,
    private val getResourceCompatibilityUseCase: GetResourceCompatibilityUseCase,
    private val installResourceUseCase: InstallResourceUseCase,
    private val getInstancesUseCase: GetInstancesUseCase,
    private val getMinecraftVersionsUseCase: GetMinecraftVersionsUseCase,
    private val getLoaderVersionsUseCase: GetLoaderVersionsUseCase,
    private val saveInstanceUseCase: SaveInstanceUseCase,
    private val observeSettingsUseCase: ObserveSettingsUseCase,
    private val hasCurseForgeKeyUseCase: HasCurseForgeKeyUseCase,
    private val startupPreloadCache: com.moddy.moddylauncher.core.cache.StartupPreloadCache,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ModsUiState())
    val uiState: StateFlow<ModsUiState> = _uiState.asStateFlow()
    private var searchJob: kotlinx.coroutines.Job? = null

    private var initialized = false

    fun ensureLoaded(preset: CatalogFilterPreset? = null) {
        val hasKey = hasCurseForgeKeyUseCase()
        _uiState.update { it.copy(hasCurseForgeKey = hasKey) }

        if (preset != null && (preset.minecraftVersion.isNotBlank() || preset.loader != null || preset.resourceType != null || preset.initialQuery.isNotBlank())) {
            _uiState.update {
                it.copy(
                    resourceType = preset.resourceType ?: it.resourceType,
                    filterMinecraftVersion = preset.minecraftVersion,
                    filterLoader = preset.loader?.takeIf { l -> l != ClientType.vanilla },
                    query = preset.initialQuery.ifBlank { it.query },
                    page = 0,
                )
            }
            initialized = true
            loadMcVersionsCatalog()
            searchPage(0)
            return
        }

        if (!initialized) {
            initialized = true
            loadMcVersionsCatalog()
            val current = _uiState.value
            val cachedPage1 = if (isDefaultPage1Query(current)) {
                startupPreloadCache.getBrowsePage1(current.platform, current.resourceType)
            } else {
                null
            }
            if (cachedPage1 != null) {
                _uiState.update {
                    it.copy(
                        results = cachedPage1.items,
                        page = 0,
                        totalHits = cachedPage1.totalHits,
                        searching = false,
                        error = null,
                    )
                }
                // Immediately refresh page 1 in the background without flickering
                searchPage(0, silentRefresh = true)
            } else {
                searchPage(0)
            }
            return
        }

        // Re-entering Browse: show cached page 1 immediately if on default page 1, then refresh in background
        val current = _uiState.value
        if (current.page == 0 && isDefaultPage1Query(current)) {
            val cachedPage1 = startupPreloadCache.getBrowsePage1(current.platform, current.resourceType)
            if (cachedPage1 != null) {
                _uiState.update {
                    it.copy(
                        results = cachedPage1.items,
                        page = 0,
                        totalHits = cachedPage1.totalHits,
                        error = null,
                    )
                }
                searchPage(0, silentRefresh = true)
            } else if (current.results.isEmpty() && !current.searching) {
                searchPage(0)
            }
        }
    }

    private fun isDefaultPage1Query(state: ModsUiState): Boolean =
        state.query.isBlank() &&
            !state.hasActiveFilters &&
            state.sortOption == ResourceSortOption.RELEVANCE

    private fun loadMcVersionsCatalog() {
        viewModelScope.launch {
            val versions = runCatching {
                withContext(Dispatchers.IO) {
                    getMinecraftVersionsUseCase(VersionType.release).map { it.id }.take(48)
                }
            }.getOrDefault(emptyList())
            if (versions.isNotEmpty()) {
                _uiState.update { it.copy(availableMcVersions = versions) }
            }
        }
    }

    fun selectResourceType(type: ResourceType) {
        if (type == _uiState.value.resourceType) return
        _uiState.update {
            it.copy(
                resourceType = type,
                filterLoader = if (type == ResourceType.MOD || type == ResourceType.MODPACK) it.filterLoader else null,
                page = 0,
                results = emptyList(),
                totalHits = 0,
                error = null,
                statusMessage = null,
            )
        }
        searchPage(0)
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

    fun selectMinecraftVersionFilter(version: String) {
        val clean = if (version.isBlank() || version.equals("All", ignoreCase = true) || version.equals("Todas", ignoreCase = true) || version.equals("Todos", ignoreCase = true)) {
            ""
        } else {
            version
        }
        val next = if (clean.isNotBlank() && clean == _uiState.value.filterMinecraftVersion) "" else clean
        if (next == _uiState.value.filterMinecraftVersion) return
        _uiState.update { it.copy(filterMinecraftVersion = next, page = 0) }
        searchPage(0)
    }

    fun clearMinecraftVersionFilter() {
        if (_uiState.value.filterMinecraftVersion.isBlank()) return
        _uiState.update { it.copy(filterMinecraftVersion = "", page = 0) }
        searchPage(0)
    }

    fun selectLoaderFilter(loaderLabel: String) {
        val isAll = loaderLabel.isBlank() || loaderLabel.equals("All", ignoreCase = true) || loaderLabel.equals("Todos", ignoreCase = true) || loaderLabel.equals("Todas", ignoreCase = true)
        val chosen = if (isAll) null else ClientType.entries.find { it.displayName == loaderLabel || it.name.equals(loaderLabel, ignoreCase = true) }
        val next = if (chosen != null && chosen == _uiState.value.filterLoader) null else chosen
        _uiState.update { state ->
            state.copy(
                filterLoader = next,
                excludedLoaders = if (next != null) state.excludedLoaders - next else state.excludedLoaders,
                page = 0,
            )
        }
        searchPage(0)
    }

    fun toggleExcludeLoader(loader: ClientType) {
        _uiState.update { state ->
            val wasExcluded = loader in state.excludedLoaders
            val nextExcluded = if (wasExcluded) state.excludedLoaders - loader else state.excludedLoaders + loader
            state.copy(
                filterLoader = if (!wasExcluded && state.filterLoader == loader) null else state.filterLoader,
                excludedLoaders = nextExcluded,
                page = 0,
            )
        }
        searchPage(0)
    }

    fun clearLoaderFilters() {
        if (_uiState.value.filterLoader == null && _uiState.value.excludedLoaders.isEmpty()) return
        _uiState.update { it.copy(filterLoader = null, excludedLoaders = emptySet(), page = 0) }
        searchPage(0)
    }

    fun toggleEnvironment(env: ResourceEnvironment) {
        _uiState.update { state ->
            val next = if (env in state.selectedEnvironments) state.selectedEnvironments - env else state.selectedEnvironments + env
            state.copy(selectedEnvironments = next, page = 0)
        }
        searchPage(0)
    }

    fun clearEnvironmentFilters() {
        if (_uiState.value.selectedEnvironments.isEmpty()) return
        _uiState.update { it.copy(selectedEnvironments = emptySet(), page = 0) }
        searchPage(0)
    }

    fun selectCategoryFilter(categoryLabel: String) {
        val chosen = ResourceCategoryOption.entries.find {
            it.displayName.equals(categoryLabel, ignoreCase = true) ||
                it.name.equals(categoryLabel, ignoreCase = true) ||
                it.slug.equals(categoryLabel, ignoreCase = true)
        } ?: ResourceCategoryOption.ALL
        val next = if (chosen != ResourceCategoryOption.ALL && chosen == _uiState.value.filterCategory) {
            ResourceCategoryOption.ALL
        } else {
            chosen
        }
        _uiState.update { state ->
            state.copy(
                filterCategory = next,
                excludedCategories = if (next != ResourceCategoryOption.ALL) state.excludedCategories - next else state.excludedCategories,
                page = 0,
            )
        }
        searchPage(0)
    }

    fun toggleExcludeCategory(category: ResourceCategoryOption) {
        if (category == ResourceCategoryOption.ALL) return
        _uiState.update { state ->
            val wasExcluded = category in state.excludedCategories
            val nextExcluded = if (wasExcluded) state.excludedCategories - category else state.excludedCategories + category
            state.copy(
                filterCategory = if (!wasExcluded && state.filterCategory == category) ResourceCategoryOption.ALL else state.filterCategory,
                excludedCategories = nextExcluded,
                page = 0,
            )
        }
        searchPage(0)
    }

    fun clearCategoryFilters() {
        if (_uiState.value.filterCategory == ResourceCategoryOption.ALL && _uiState.value.excludedCategories.isEmpty()) return
        _uiState.update { it.copy(filterCategory = ResourceCategoryOption.ALL, excludedCategories = emptySet(), page = 0) }
        searchPage(0)
    }

    fun clearFilters() {
        _uiState.update {
            it.copy(
                filterMinecraftVersion = "",
                filterLoader = null,
                excludedLoaders = emptySet(),
                selectedEnvironments = emptySet(),
                filterCategory = ResourceCategoryOption.ALL,
                excludedCategories = emptySet(),
                page = 0,
            )
        }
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

    fun goToPage(targetPage: Int) {
        val state = _uiState.value
        val clamped = targetPage.coerceIn(0, (state.totalPages - 1).coerceAtLeast(0))
        if (clamped != state.page && !state.searching) {
            searchPage(clamped)
        }
    }

    private fun searchPage(targetPage: Int, silentRefresh: Boolean = false) {
        val state = _uiState.value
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
                searching = !silentRefresh || it.results.isEmpty(),
                page = targetPage.coerceAtLeast(0),
                hasCurseForgeKey = hasKey,
                error = null,
                statusMessage = null,
            )
        }

        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    searchResourcesUseCase(
                        platform = state.platform,
                        resourceType = state.resourceType,
                        query = state.query,
                        minecraftVersion = state.filterMinecraftVersion,
                        loader = state.filterLoader,
                        category = state.filterCategory.slug,
                        sort = state.sortOption,
                        page = targetPage.coerceAtLeast(0),
                        pageSize = state.pageSize,
                        excludedLoaders = state.excludedLoaders,
                        excludedCategories = state.excludedCategories.map { it.slug }.toSet(),
                        environments = state.selectedEnvironments,
                    )
                }
            }

            _uiState.update { current ->
                if (result.isSuccess) {
                    val pageData = result.getOrThrow()
                    if (pageData.page == 0 && isDefaultPage1Query(state)) {
                        startupPreloadCache.updateBrowsePage1(state.platform, state.resourceType, pageData)
                    }
                    current.copy(
                        searching = false,
                        results = pageData.items,
                        page = pageData.page,
                        totalHits = pageData.totalHits,
                        error = null,
                    )
                } else if (silentRefresh && current.results.isNotEmpty()) {
                    // Keep cached results visible if background refresh fails (e.g. offline)
                    current.copy(searching = false)
                } else {
                    current.copy(
                        searching = false,
                        results = emptyList(),
                        totalHits = 0,
                        error = result.exceptionOrNull()?.message ?: "Could not search resources.",
                    )
                }
            }
        }
    }

    /**
     * Entry point when clicking "Instalar" on any resource in the global catalog.
     * - For Modpacks: opens automatic instance creation dialog preconfigured from modpack metadata.
     * - For Mods/Shaders/Resource Packs/Datapacks: resolves compatibility and opens compatible-instance picker modal.
     */
    fun requestInstall(resource: ModSearchItem) {
        if (_uiState.value.installingId != null) return

        _uiState.update {
            it.copy(
                error = null,
                statusMessage = null,
                installModal = InstallModalState.LoadingCompatibility(resource),
            )
        }

        viewModelScope.launch {
            val compatResult = runCatching {
                withContext(Dispatchers.IO) { getResourceCompatibilityUseCase(resource) }
            }

            if (compatResult.isFailure) {
                _uiState.update {
                    it.copy(
                        installModal = InstallModalState.Hidden,
                        error = compatResult.exceptionOrNull()?.message
                            ?: "Could not verify compatibility for ${resource.title}.",
                    )
                }
                return@launch
            }

            val compatibility = compatResult.getOrThrow()

            if (resource.resourceType == ResourceType.MODPACK) {
                val allReleases = compatibility.availableReleases
                val availableMcVersions = allReleases
                    .map { it.minecraftVersion }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .ifEmpty {
                        compatibility.supportedGameVersions
                            .filter { it.isNotBlank() }
                            .toList()
                            .reversed()
                    }
                    .ifEmpty { listOf(compatibility.recommendedMinecraftVersion.ifBlank { "1.21.4" }) }

                val mcVersion = compatibility.recommendedMinecraftVersion
                    .takeIf { it.isNotBlank() && it in availableMcVersions }
                    ?: availableMcVersions.first()
                val releasesForMc = allReleases.filter { it.minecraftVersion == mcVersion }
                val chosenRelease = releasesForMc.firstOrNull()
                val loader = chosenRelease?.loader ?: compatibility.recommendedLoader
                val loaderVersion = if (loader != ClientType.vanilla && mcVersion.isNotBlank()) {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            getLoaderVersionsUseCase(loader, mcVersion).firstOrNull()?.version.orEmpty()
                        }
                    }.getOrDefault("")
                } else {
                    ""
                }

                val modpackIconUrl = compatibility.resource.iconUrl?.takeIf { it.isNotBlank() }
                    ?: resource.iconUrl?.takeIf { it.isNotBlank() }
                val resolvedIconKey = if (modpackIconUrl != null) {
                    withContext(Dispatchers.IO) {
                        com.moddy.moddylauncher.core.icon.InstanceIconManager
                            .importCustomIconFromUrl(modpackIconUrl)
                            .getOrNull()
                    } ?: InstanceIcon.MODDED.key
                } else {
                    InstanceIcon.MODDED.key
                }

                _uiState.update {
                    it.copy(
                        installModal = InstallModalState.CreateModpackInstance(
                            modpack = compatibility.resource,
                            compatibility = compatibility,
                            instanceName = resource.title.take(40),
                            iconKey = resolvedIconKey,
                            minecraftVersion = mcVersion,
                            availableMcVersions = availableMcVersions,
                            availableReleasesForMc = releasesForMc,
                            selectedRelease = chosenRelease,
                            loader = loader,
                            loaderVersion = loaderVersion,
                        ),
                    )
                }
            } else {
                val allInstances = withContext(Dispatchers.IO) { getInstancesUseCase() }
                val compatible = ResourceCompatibilityMatcher.filterCompatibleInstances(
                    instances = allInstances,
                    compatibility = compatibility,
                )
                _uiState.update {
                    it.copy(
                        installModal = InstallModalState.SelectInstance(
                            resource = compatibility.resource,
                            compatibility = compatibility,
                            compatibleInstances = compatible,
                            totalInstanceCount = allInstances.size,
                        ),
                    )
                }
            }
        }
    }

    fun dismissInstallModal() {
        val modal = _uiState.value.installModal
        if (modal is InstallModalState.CreateModpackInstance && modal.creating) return
        _uiState.update { it.copy(installModal = InstallModalState.Hidden) }
    }

    /** Releases large search result lists and modal compatibility metadata when leaving the browser. */
    fun clearTransientState() {
        val modal = _uiState.value.installModal
        if (modal is InstallModalState.CreateModpackInstance && modal.creating) return
        if (_uiState.value.installingId != null) return
        initialized = false
        _uiState.update {
            it.copy(
                results = emptyList(),
                installModal = InstallModalState.Hidden,
            )
        }
    }

    fun installIntoInstance(resource: ModSearchItem, instance: InstanceData) {
        if (_uiState.value.installingId != null) return

        _uiState.update {
            it.copy(
                installingId = resource.id,
                installModal = InstallModalState.Hidden,
                error = null,
                statusMessage = null,
            )
        }

        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    installResourceUseCase(instance, resource)
                }
            }

            if (result.isSuccess) {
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
                        error = result.exceptionOrNull()?.message ?: "Could not install ${resource.title}.",
                    )
                }
            }
        }
    }

    fun updateModpackInstanceName(name: String) {
        _uiState.update { state ->
            val modal = state.installModal as? InstallModalState.CreateModpackInstance ?: return@update state
            state.copy(installModal = modal.copy(instanceName = name, error = null))
        }
    }

    fun updateModpackInstanceIcon(iconKey: String) {
        _uiState.update { state ->
            val modal = state.installModal as? InstallModalState.CreateModpackInstance ?: return@update state
            state.copy(installModal = modal.copy(iconKey = iconKey))
        }
    }

    fun selectModpackMinecraftVersion(mcVersion: String) {
        val current = _uiState.value.installModal as? InstallModalState.CreateModpackInstance ?: return
        if (current.creating || mcVersion == current.minecraftVersion) return
        val releasesForMc = current.compatibility.availableReleases.filter { it.minecraftVersion == mcVersion }
        val chosenRelease = releasesForMc.firstOrNull()
        val loader = chosenRelease?.loader ?: current.compatibility.recommendedLoader

        _uiState.update { state ->
            val modal = state.installModal as? InstallModalState.CreateModpackInstance ?: return@update state
            state.copy(
                installModal = modal.copy(
                    minecraftVersion = mcVersion,
                    availableReleasesForMc = releasesForMc,
                    selectedRelease = chosenRelease,
                    loader = loader,
                    loaderVersion = "",
                    loadingLoaderVersion = loader != ClientType.vanilla,
                    error = null,
                ),
            )
        }
        resolveModpackLoaderVersion(loader, mcVersion)
    }

    fun selectModpackRelease(versionId: String) {
        val current = _uiState.value.installModal as? InstallModalState.CreateModpackInstance ?: return
        if (current.creating) return
        val chosen = current.availableReleasesForMc.find { it.versionId == versionId } ?: return
        val loaderChanged = chosen.loader != current.loader

        _uiState.update { state ->
            val modal = state.installModal as? InstallModalState.CreateModpackInstance ?: return@update state
            state.copy(
                installModal = modal.copy(
                    selectedRelease = chosen,
                    loader = chosen.loader,
                    loaderVersion = if (loaderChanged) "" else modal.loaderVersion,
                    loadingLoaderVersion = loaderChanged && chosen.loader != ClientType.vanilla,
                    error = null,
                ),
            )
        }
        if (loaderChanged) {
            resolveModpackLoaderVersion(chosen.loader, chosen.minecraftVersion)
        }
    }

    private fun resolveModpackLoaderVersion(loader: ClientType, mcVersion: String) {
        if (loader == ClientType.vanilla || mcVersion.isBlank()) return
        viewModelScope.launch {
            val resolved = runCatching {
                withContext(Dispatchers.IO) {
                    getLoaderVersionsUseCase(loader, mcVersion).firstOrNull()?.version.orEmpty()
                }
            }.getOrDefault("")
            _uiState.update { state ->
                val modal = state.installModal as? InstallModalState.CreateModpackInstance ?: return@update state
                if (modal.minecraftVersion != mcVersion || modal.loader != loader) return@update state
                state.copy(
                    installModal = modal.copy(
                        loaderVersion = resolved,
                        loadingLoaderVersion = false,
                    ),
                )
            }
        }
    }

    fun confirmCreateModpackInstance(onInstanceCreated: (Int) -> Unit) {
        val modal = _uiState.value.installModal as? InstallModalState.CreateModpackInstance ?: return
        if (modal.creating) return

        val finalName = modal.instanceName.trim().ifBlank { modal.modpack.title.ifBlank { "Modpack" } }
        val mcVersion = modal.minecraftVersion.ifBlank { "1.21.4" }

        _uiState.update {
            it.copy(
                installingId = modal.modpack.id,
                installModal = modal.copy(creating = true, error = null),
                error = null,
                statusMessage = null,
            )
        }

        viewModelScope.launch {
            val settings = observeSettingsUseCase().value
            val createdResult = runCatching {
                withContext(Dispatchers.IO) {
                    val resolvedLoaderVersion = if (modal.loader != ClientType.vanilla) {
                        modal.loaderVersion.ifBlank {
                            runCatching {
                                getLoaderVersionsUseCase(modal.loader, mcVersion).firstOrNull()?.version.orEmpty()
                            }.getOrDefault("")
                        }
                    } else {
                        ""
                    }

                    val newInstance = saveInstanceUseCase(
                        InstanceData(
                            instanceName = finalName,
                            versionFilter = VersionType.release.name,
                            clientFilter = modal.loader.name,
                            version = mcVersion,
                            loaderVersion = resolvedLoaderVersion,
                            javaExec = settings.defaultJavaExec,
                            jvmArgs = settings.defaultJvmArgs,
                            width = settings.defaultWidth,
                            height = settings.defaultHeight,
                            fullWindow = settings.defaultFullWindow,
                            iconKey = modal.iconKey,
                        ),
                    )
                    installResourceUseCase(
                        instance = newInstance,
                        resource = modal.modpack,
                        selectedRelease = modal.selectedRelease,
                    )
                    newInstance
                }
            }

            if (createdResult.isSuccess) {
                val created = createdResult.getOrThrow()
                _uiState.update {
                    it.copy(
                        installingId = null,
                        installModal = InstallModalState.Hidden,
                        installedIdsThisSession = it.installedIdsThisSession + modal.modpack.id,
                        statusMessage = "Instance '${created.instanceName}' created with ${modal.modpack.title}.",
                    )
                }
                onInstanceCreated(created.id)
            } else {
                val errMsg = createdResult.exceptionOrNull()?.message
                    ?: "Could not create and install the modpack."
                _uiState.update { state ->
                    val currentModal = state.installModal as? InstallModalState.CreateModpackInstance
                    state.copy(
                        installingId = null,
                        installModal = currentModal?.copy(creating = false, error = errMsg)
                            ?: InstallModalState.Hidden,
                        error = errMsg,
                    )
                }
            }
        }
    }

    fun buildPresetForCompatibility(compat: ResourceCompatibilityInfo): InstanceCreatePreset {
        val loader = if (compat.resource.resourceType.requiresModLoader) {
            compat.recommendedLoader.takeIf { it != ClientType.vanilla }
                ?: compat.supportedLoaders.firstOrNull()
                ?: ClientType.fabric
        } else {
            ClientType.vanilla
        }
        return InstanceCreatePreset(
            suggestedName = "${compat.resource.title.take(24)} (${compat.recommendedMinecraftVersion.ifBlank { "MC" }})",
            minecraftVersion = compat.recommendedMinecraftVersion,
            loader = loader,
            iconKey = if (loader == ClientType.vanilla) InstanceIcon.SURVIVAL.key else InstanceIcon.MODDED.key,
        )
    }
}
