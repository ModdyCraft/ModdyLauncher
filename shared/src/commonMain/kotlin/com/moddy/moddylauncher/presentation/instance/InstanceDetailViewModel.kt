package com.moddy.moddylauncher.presentation.instance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstalledModFile
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.InstanceIcon
import com.moddy.moddylauncher.domain.model.InstanceWorldInfo
import com.moddy.moddylauncher.domain.model.ResourceType
import com.moddy.moddylauncher.domain.model.VersionType
import com.moddy.moddylauncher.domain.usecase.DeleteInstalledResourceUseCase
import com.moddy.moddylauncher.domain.usecase.DeleteInstanceUseCase
import com.moddy.moddylauncher.domain.usecase.DeleteInstanceWorldUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstalledResourcesUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstanceByIdUseCase
import com.moddy.moddylauncher.domain.usecase.GetInstanceWorldsUseCase
import com.moddy.moddylauncher.domain.usecase.GetJreListUseCase
import com.moddy.moddylauncher.domain.usecase.GetLoaderVersionsUseCase
import com.moddy.moddylauncher.domain.usecase.GetMinecraftVersionsUseCase
import com.moddy.moddylauncher.domain.usecase.ObserveSettingsUseCase
import com.moddy.moddylauncher.domain.usecase.ResourceCompatibilityMatcher
import com.moddy.moddylauncher.domain.usecase.SaveInstanceUseCase
import com.moddy.moddylauncher.domain.usecase.ToggleResourceUseCase
import com.moddy.moddylauncher.domain.usecase.UpdateInstalledResourceUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.io.File

enum class InstanceDetailTab(val title: String) {
    CONFIG("Configuracion"),
    RESOURCES("Recursos"),
}

enum class InstanceResourceCategory(val title: String, val resourceType: ResourceType?) {
    MODS("Mods", ResourceType.MOD),
    SHADERS("Shaders", ResourceType.SHADER),
    RESOURCE_PACKS("Resource Packs", ResourceType.RESOURCE_PACK),
    DATAPACKS("Datapacks", ResourceType.DATAPACK),
    WORLDS("Mundos", null),
}

data class InstanceDetailUiState(
    val instance: InstanceData? = null,
    val activeTab: InstanceDetailTab = InstanceDetailTab.CONFIG,
    val resourceCategory: InstanceResourceCategory = InstanceResourceCategory.MODS,
    // Config fields
    val instanceName: String = "",
    val iconKey: String = InstanceIcon.DEFAULT.key,
    val availableVersionTypes: List<VersionType> = listOf(VersionType.release),
    val versionFilter: VersionType = VersionType.release,
    val clientFilter: ClientType = ClientType.vanilla,
    val version: String = "",
    val versions: List<String> = emptyList(),
    val loaderVersion: String = "",
    val loaderVersions: List<String> = emptyList(),
    val loadingLoaderVersions: Boolean = false,
    val ramGb: Int = 4,
    val javaExecutable: String = "Default",
    val jreList: List<String> = listOf("Default"),
    val jvmArgs: String = AppConfig.DEFAULT_JVM_ARGS,
    val width: String = "",
    val height: String = "",
    val fullWindow: Boolean = false,
    val instanceFolderPath: String = "",
    // Installed resources & worlds
    val installedResources: List<InstalledModFile> = emptyList(),
    val worlds: List<InstanceWorldInfo> = emptyList(),
    val updatingFileName: String? = null,
    val pendingDeleteWorld: String? = null,
    val confirmingDeleteInstance: Boolean = false,
    // Status
    val loading: Boolean = false,
    val saving: Boolean = false,
    val statusMessage: String? = null,
    val error: String? = null,
) {
    val needsLoaderVersion: Boolean get() = clientFilter != ClientType.vanilla
}

class InstanceDetailViewModel(
    private val getInstanceById: GetInstanceByIdUseCase,
    private val getVersions: GetMinecraftVersionsUseCase,
    private val getLoaderVersions: GetLoaderVersionsUseCase,
    private val getJreList: GetJreListUseCase,
    private val saveInstance: SaveInstanceUseCase,
    private val deleteInstance: DeleteInstanceUseCase,
    private val observeSettings: ObserveSettingsUseCase,
    private val getInstalledResources: GetInstalledResourcesUseCase,
    private val toggleResource: ToggleResourceUseCase,
    private val deleteInstalledResource: DeleteInstalledResourceUseCase,
    private val updateInstalledResource: UpdateInstalledResourceUseCase,
    private val getInstanceWorlds: GetInstanceWorldsUseCase,
    private val deleteInstanceWorld: DeleteInstanceWorldUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(InstanceDetailUiState())
    val uiState: StateFlow<InstanceDetailUiState> = _uiState.asStateFlow()

    private var loaderFetchJob: Job? = null

    fun load(instanceId: Int) {
        viewModelScope.launch {
            val globalSettings = observeSettings().value
            val allowedTypes = VersionType.availableFor(
                enableSnapshots = globalSettings.enableSnapshots,
                enableOldVersions = globalSettings.enableOldVersions,
            )

            _uiState.update {
                it.copy(
                    loading = true,
                    error = null,
                    statusMessage = null,
                    confirmingDeleteInstance = false,
                    pendingDeleteWorld = null,
                )
            }

            val instance = withContext(Dispatchers.IO) { getInstanceById(instanceId) }
            if (instance == null) {
                _uiState.update {
                    it.copy(
                        instance = null,
                        loading = false,
                        error = "No se encontro la instancia seleccionada.",
                    )
                }
                return@launch
            }

            val profileDir = withContext(Dispatchers.IO) {
                LauncherPaths.newProfile(instance.id.toString()).root
            }
            val targetFilter = VersionType.fromName(instance.versionFilter)
            val effectiveTypes = if (targetFilter !in allowedTypes) allowedTypes + targetFilter else allowedTypes
            val targetClient = ClientType.fromName(instance.clientFilter)

            val jres = runCatching {
                withContext(Dispatchers.IO) { getJreList() }
            }.getOrDefault(emptyList())
            val jreOptions = buildList {
                add("Default")
                addAll(jres.map { it.toString() })
            }.distinct()

            val versionsList = runCatching {
                withContext(Dispatchers.IO) { getVersions(targetFilter).map { it.id } }
            }.getOrDefault(emptyList())
            val finalVersions = buildList {
                if (instance.version.isNotBlank() && instance.version !in versionsList) {
                    add(instance.version)
                }
                addAll(versionsList)
            }

            val effectiveJvmArgs = instance.jvmArgs.ifBlank { globalSettings.defaultJvmArgs }
            val parsedRam = ResourceCompatibilityMatcher.parseRamGb(effectiveJvmArgs, globalSettings.defaultRamGb)

            _uiState.update { current ->
                current.copy(
                    instance = instance,
                    instanceName = instance.instanceName,
                    iconKey = instance.iconKey,
                    availableVersionTypes = effectiveTypes,
                    versionFilter = targetFilter,
                    clientFilter = targetClient,
                    version = instance.version,
                    versions = finalVersions,
                    loaderVersion = instance.loaderVersion,
                    ramGb = parsedRam,
                    javaExecutable = instance.javaExec.ifBlank { globalSettings.defaultJavaExec },
                    jreList = jreOptions,
                    jvmArgs = effectiveJvmArgs,
                    width = instance.width.takeIf { w -> w > 0 }?.toString().orEmpty(),
                    height = instance.height.takeIf { h -> h > 0 }?.toString().orEmpty(),
                    fullWindow = instance.fullWindow,
                    instanceFolderPath = profileDir.absolutePath,
                    loading = false,
                )
            }

            refreshCurrentResources(instance, _uiState.value.resourceCategory)
            if (targetClient != ClientType.vanilla && instance.version.isNotBlank()) {
                refreshLoaderVersions(targetClient, instance.version, preferred = instance.loaderVersion)
            }
        }
    }

    fun selectTab(tab: InstanceDetailTab) {
        _uiState.update { it.copy(activeTab = tab, error = null, statusMessage = null) }
        if (tab == InstanceDetailTab.RESOURCES) {
            _uiState.value.instance?.let { refreshCurrentResources(it, _uiState.value.resourceCategory) }
        }
    }

    fun selectResourceCategory(category: InstanceResourceCategory) {
        _uiState.update {
            it.copy(
                resourceCategory = category,
                pendingDeleteWorld = null,
                error = null,
                statusMessage = null,
            )
        }
        _uiState.value.instance?.let { refreshCurrentResources(it, category) }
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
    // Configuration Editing
    // ==============================

    fun setInstanceName(value: String) {
        _uiState.update { it.copy(instanceName = value, statusMessage = null) }
    }

    fun setIconKey(key: String) {
        _uiState.update { it.copy(iconKey = key, statusMessage = null) }
    }

    fun setClientFilter(clientName: String) {
        val loader = ClientType.fromName(clientName)
        if (loader == _uiState.value.clientFilter) return
        _uiState.update { it.copy(clientFilter = loader, error = null, statusMessage = null) }
        refreshLoaderVersions(loader, _uiState.value.version)
    }

    fun setLoaderVersion(loaderVer: String) {
        _uiState.update { it.copy(loaderVersion = loaderVer, statusMessage = null) }
    }

    fun setVersionFilter(filterName: String) {
        val filter = VersionType.fromName(filterName)
        if (filter == _uiState.value.versionFilter) return
        _uiState.update { it.copy(versionFilter = filter, loading = true, error = null, statusMessage = null) }
        viewModelScope.launch {
            val ids = runCatching {
                withContext(Dispatchers.IO) { getVersions(filter).map { it.id } }
            }.getOrDefault(emptyList())
            var chosen = ""
            _uiState.update { state ->
                chosen = state.version.takeIf(ids::contains) ?: ids.firstOrNull().orEmpty()
                state.copy(versions = ids, version = chosen, loading = false)
            }
            if (_uiState.value.clientFilter != ClientType.vanilla) {
                refreshLoaderVersions(_uiState.value.clientFilter, chosen)
            }
        }
    }

    fun setVersion(version: String) {
        _uiState.update { it.copy(version = version, statusMessage = null) }
        if (_uiState.value.clientFilter != ClientType.vanilla) {
            refreshLoaderVersions(_uiState.value.clientFilter, version)
        }
    }

    fun setRamGb(ramGb: Int) {
        _uiState.update { state ->
            state.copy(
                ramGb = ramGb,
                jvmArgs = ResourceCompatibilityMatcher.applyRamGb(state.jvmArgs, ramGb),
                statusMessage = null,
            )
        }
    }

    fun setJavaExecutable(javaExec: String) {
        _uiState.update { it.copy(javaExecutable = javaExec, statusMessage = null) }
    }

    fun setJvmArgs(args: String) {
        _uiState.update {
            it.copy(
                jvmArgs = args,
                ramGb = ResourceCompatibilityMatcher.parseRamGb(args, it.ramGb),
                statusMessage = null,
            )
        }
    }

    fun setWidth(width: String) {
        _uiState.update { it.copy(width = width.filter(Char::isDigit), statusMessage = null) }
    }

    fun setHeight(height: String) {
        _uiState.update { it.copy(height = height.filter(Char::isDigit), statusMessage = null) }
    }

    fun toggleFullWindow(enabled: Boolean) {
        _uiState.update { it.copy(fullWindow = enabled, statusMessage = null) }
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

        _uiState.update { it.copy(saving = true, error = null, statusMessage = null) }
        viewModelScope.launch {
            val updated = existing.copy(
                instanceName = state.instanceName.trim().ifEmpty { existing.instanceName },
                versionFilter = state.versionFilter.name,
                clientFilter = state.clientFilter.name,
                version = state.version,
                loaderVersion = if (state.needsLoaderVersion) state.loaderVersion else "",
                javaExec = state.javaExecutable.ifBlank { "Default" },
                jvmArgs = state.jvmArgs,
                width = state.width.toLongOrNull() ?: 0L,
                height = state.height.toLongOrNull() ?: 0L,
                fullWindow = state.fullWindow,
                iconKey = state.iconKey,
            )
            withContext(Dispatchers.IO) { saveInstance(updated) }
            _uiState.update {
                it.copy(
                    instance = updated,
                    instanceName = updated.instanceName,
                    saving = false,
                    statusMessage = "Configuracion guardada.",
                )
            }
            onSaved()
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
        val profile = LauncherPaths.newProfile(instance.id.toString())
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
    // Installed Resources & Worlds Management
    // ==============================

    fun toggleResource(fileName: String) {
        val state = _uiState.value
        val instance = state.instance ?: return
        val type = state.resourceCategory.resourceType ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { toggleResource(instance, type, fileName) }
            refreshCurrentResources(instance, state.resourceCategory)
        }
    }

    fun deleteResource(fileName: String) {
        val state = _uiState.value
        val instance = state.instance ?: return
        val type = state.resourceCategory.resourceType ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { deleteInstalledResource(instance, type, fileName) }
            refreshCurrentResources(instance, state.resourceCategory)
            _uiState.update { it.copy(statusMessage = "Archivo eliminado.") }
        }
    }

    fun checkAndUpdateResource(fileName: String) {
        val state = _uiState.value
        val instance = state.instance ?: return
        val type = state.resourceCategory.resourceType ?: return
        if (state.updatingFileName != null) return

        _uiState.update { it.copy(updatingFileName = fileName, error = null, statusMessage = null) }
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    updateInstalledResource(instance, type, fileName)
                }
            }
            refreshCurrentResources(instance, state.resourceCategory)
            _uiState.update { current ->
                if (result.isSuccess) {
                    val outcome = result.getOrThrow()
                    current.copy(
                        updatingFileName = null,
                        statusMessage = outcome.message,
                    )
                } else {
                    current.copy(
                        updatingFileName = null,
                        error = result.exceptionOrNull()?.message ?: "Error buscando actualizacion.",
                    )
                }
            }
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
                    statusMessage = if (deleted) "Mundo eliminado." else null,
                    error = if (!deleted) "No se pudo eliminar el mundo." else null,
                )
            }
            if (deleted) onWorldsChanged()
        }
    }

    private fun refreshLoaderVersions(
        loader: ClientType,
        mcVersion: String,
        preferred: String = "",
    ) {
        loaderFetchJob?.cancel()
        if (loader == ClientType.vanilla || mcVersion.isBlank()) {
            _uiState.update {
                it.copy(loaderVersions = emptyList(), loaderVersion = "", loadingLoaderVersions = false)
            }
            return
        }

        _uiState.update { it.copy(loadingLoaderVersions = true, error = null) }
        loaderFetchJob = viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    getLoaderVersions(loader, mcVersion).map { it.version }
                }
            }
            val list = result.getOrDefault(emptyList())
            val selected = preferred.takeIf { it.isNotBlank() && it in list }
                ?: list.firstOrNull()
                ?: preferred

            _uiState.update {
                it.copy(
                    loaderVersions = list,
                    loaderVersion = selected,
                    loadingLoaderVersions = false,
                    error = when {
                        result.isFailure -> "No se pudieron cargar versiones de ${loader.displayName}."
                        list.isEmpty() -> "${loader.displayName} no tiene builds publicados para Minecraft $mcVersion."
                        else -> null
                    },
                )
            }
        }
    }

    private fun openDirectoryInOs(dir: File) {
        runCatching {
            if (!dir.exists()) dir.mkdirs()
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(dir)
            }
        }.onFailure {
            _uiState.update { state ->
                state.copy(error = "No se pudo abrir la carpeta: ${dir.absolutePath}")
            }
        }
    }
}
