package com.moddy.moddylauncher.presentation.instance

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.core.util.ByteFormatter
import com.moddy.moddylauncher.domain.model.CatalogFilterPreset
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstalledModFile
import com.moddy.moddylauncher.domain.model.InstanceWorldInfo
import com.moddy.moddylauncher.presentation.components.InstanceIconPicker
import com.moddy.moddylauncher.presentation.components.L4DBadge
import com.moddy.moddylauncher.presentation.components.L4DButton
import com.moddy.moddylauncher.presentation.components.L4DButtonVariant
import com.moddy.moddylauncher.presentation.components.L4DDropdown
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.components.L4DPanel
import com.moddy.moddylauncher.presentation.components.L4DSegmentedChoice
import com.moddy.moddylauncher.presentation.components.L4DTextField
import com.moddy.moddylauncher.presentation.components.LocalFileBitmap
import com.moddy.moddylauncher.presentation.components.drawableForInstanceIcon
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.L4DTheme
import com.moddy.moddylauncher.presentation.theme.tr
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.viewmodel.koinViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val DetailModLoaders = listOf(
    ClientType.vanilla,
    ClientType.fabric,
    ClientType.forge,
    ClientType.neo_forge,
    ClientType.quilt,
)

private val RamPresetsGb = listOf(2, 4, 6, 8, 12, 16)

@Composable
fun InstanceDetailPanel(
    instanceId: Int,
    isReady: Boolean,
    isDownloading: Boolean,
    isRunning: Boolean = false,
    onPlay: (Int) -> Unit,
    onBack: () -> Unit,
    onOpenCatalogWithPreset: (CatalogFilterPreset) -> Unit,
    onInstanceUpdated: () -> Unit,
    onInstanceDuplicated: (Int) -> Unit,
    onInstanceDeleted: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: InstanceDetailViewModel = koinViewModel(),
) {
    LaunchedEffect(instanceId) {
        viewModel.load(instanceId)
    }

    val uiState by viewModel.uiState.collectAsState()

    InstanceDetailPanelContent(
        uiState = uiState,
        isReady = isReady,
        isDownloading = isDownloading,
        isRunning = isRunning,
        onPlay = { uiState.instance?.let { onPlay(it.id) } },
        onBack = onBack,
        onOpenCatalog = {
            val inst = uiState.instance
            onOpenCatalogWithPreset(
                CatalogFilterPreset(
                    minecraftVersion = inst?.version.orEmpty(),
                    loader = inst?.let { ClientType.fromName(it.clientFilter) },
                    resourceType = uiState.resourceCategory.resourceType,
                ),
            )
        },
        onSelectTab = viewModel::selectTab,
        onSelectResourceCategory = viewModel::selectResourceCategory,
        onNameChange = viewModel::setInstanceName,
        onIconSelect = viewModel::setIconKey,
        onClientFilterChange = viewModel::setClientFilter,
        onLoaderVersionChange = viewModel::setLoaderVersion,
        onVersionFilterChange = viewModel::setVersionFilter,
        onVersionChange = viewModel::setVersion,
        onSelectRamGb = viewModel::setRamGb,
        onJavaChange = viewModel::setJavaExecutable,
        onJvmArgsChange = viewModel::setJvmArgs,
        onWidthChange = viewModel::setWidth,
        onHeightChange = viewModel::setHeight,
        onToggleFullWindow = viewModel::toggleFullWindow,
        onOpenInstanceFolder = viewModel::openInstanceFolder,
        onDuplicateInstance = { viewModel.duplicateCurrentInstance(onInstanceDuplicated) },
        onExportMrpack = viewModel::exportCurrentInstanceToMrpack,
        onSaveChanges = { viewModel.saveChanges(onInstanceUpdated) },
        onRequestDeleteInstance = viewModel::requestDeleteInstance,
        onCancelDeleteInstance = viewModel::cancelDeleteInstance,
        onConfirmDeleteInstance = { viewModel.confirmDeleteInstance(onInstanceDeleted) },
        onToggleResource = viewModel::toggleResource,
        onUpdateResource = viewModel::checkAndUpdateResource,
        onUpdateAllResources = viewModel::updateAllInCurrentCategory,
        onDeleteResource = viewModel::deleteResource,
        onOpenResourceFolder = viewModel::openCurrentResourceFolder,
        onRefreshResources = viewModel::refreshResources,
        onRequestDeleteWorld = viewModel::requestDeleteWorld,
        onCancelDeleteWorld = viewModel::cancelDeleteWorld,
        onConfirmDeleteWorld = { folder -> viewModel.confirmDeleteWorld(folder, onInstanceUpdated) },
        onSelectLogFile = viewModel::selectLogFile,
        onLogFilterChange = viewModel::onLogFilterChange,
        onCopyLog = viewModel::copyCurrentLogToClipboard,
        onRefreshLogs = { viewModel.refreshLogs() },
        onOpenLogsFolder = viewModel::openLogsFolder,
        onOpenScreenshot = viewModel::openScreenshotFile,
        onDeleteScreenshot = viewModel::deleteScreenshot,
        onRefreshScreenshots = { viewModel.refreshScreenshots() },
        onOpenScreenshotsFolder = viewModel::openScreenshotsFolder,
        modifier = modifier,
    )
}

@Composable
fun InstanceDetailPanelContent(
    uiState: InstanceDetailUiState,
    isReady: Boolean,
    isDownloading: Boolean,
    isRunning: Boolean = false,
    onPlay: () -> Unit,
    onBack: () -> Unit,
    onOpenCatalog: () -> Unit,
    onSelectTab: (InstanceDetailTab) -> Unit,
    onSelectResourceCategory: (InstanceResourceCategory) -> Unit,
    onNameChange: (String) -> Unit,
    onIconSelect: (String) -> Unit,
    onClientFilterChange: (String) -> Unit,
    onLoaderVersionChange: (String) -> Unit,
    onVersionFilterChange: (String) -> Unit,
    onVersionChange: (String) -> Unit,
    onSelectRamGb: (Int) -> Unit,
    onJavaChange: (String) -> Unit,
    onJvmArgsChange: (String) -> Unit,
    onWidthChange: (String) -> Unit,
    onHeightChange: (String) -> Unit,
    onToggleFullWindow: (Boolean) -> Unit,
    onOpenInstanceFolder: () -> Unit,
    onDuplicateInstance: () -> Unit,
    onExportMrpack: () -> Unit,
    onSaveChanges: () -> Unit,
    onRequestDeleteInstance: () -> Unit,
    onCancelDeleteInstance: () -> Unit,
    onConfirmDeleteInstance: () -> Unit,
    onToggleResource: (String) -> Unit,
    onUpdateResource: (String) -> Unit,
    onUpdateAllResources: () -> Unit,
    onDeleteResource: (String) -> Unit,
    onOpenResourceFolder: () -> Unit,
    onRefreshResources: () -> Unit,
    onRequestDeleteWorld: (String) -> Unit,
    onCancelDeleteWorld: () -> Unit,
    onConfirmDeleteWorld: (String) -> Unit,
    onSelectLogFile: (String) -> Unit,
    onLogFilterChange: (String) -> Unit,
    onCopyLog: () -> Unit,
    onRefreshLogs: () -> Unit,
    onOpenLogsFolder: () -> Unit,
    onOpenScreenshot: (String) -> Unit,
    onDeleteScreenshot: (String) -> Unit,
    onRefreshScreenshots: () -> Unit,
    onOpenScreenshotsFolder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val instance = uiState.instance
    val loaderLabel = if (uiState.loaderVersion.isNotBlank()) {
        "${uiState.clientFilter.displayName} ${uiState.loaderVersion}"
    } else {
        uiState.clientFilter.displayName
    }

    val tabShape = RoundedCornerShape(L4DTheme.style.buttonCornerRadiusDp.coerceAtMost(12f).dp)
    L4DPanel(
        title = instance?.instanceName ?: tr("detail.title_fallback"),
        subtitle = if (instance != null) {
            "MC ${uiState.version}  •  $loaderLabel  •  ${tr("hero.playtime", uiState.playtimeLabel)}"
        } else {
            tr("detail.loading")
        },
        modifier = modifier.fillMaxSize(),
        headerAction = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isRunning) {
                    L4DBadge(text = tr("common.running"), accentColor = L4DColors.StatusReady)
                }
                L4DButton(
                    text = tr("common.back"),
                    icon = L4DIcons.ArrowBack,
                    variant = L4DButtonVariant.Secondary,
                    onClick = onBack,
                )
                L4DButton(
                    text = when {
                        isRunning -> tr("common.console")
                        isDownloading -> tr("common.downloading")
                        isReady -> tr("common.play")
                        else -> tr("common.install")
                    },
                    icon = if (isRunning) L4DIcons.Terminal else if (isReady) L4DIcons.Play else L4DIcons.Download,
                    variant = L4DButtonVariant.Primary,
                    enabled = instance != null && !isDownloading,
                    onClick = onPlay,
                )
            }
        },
    ) {
        if (uiState.loading || uiState.loadingLoaderVersions || uiState.saving || uiState.busyAction || uiState.updatingAll) {
            LinearProgressIndicator(
                color = L4DColors.Accent,
                trackColor = L4DColors.SurfaceElevated,
                modifier = Modifier.fillMaxWidth().height(2.dp),
            )
            Spacer(Modifier.height(8.dp))
        }

        if (instance == null) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text(
                    text = uiState.error ?: tr("common.loading"),
                    color = L4DColors.TextSecondary,
                    fontSize = 12.sp,
                )
            }
            return@L4DPanel
        }

        // Main 4-Tab Bar (Modrinth App Style): Settings | Resources | Logs | Screenshots
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            InstanceDetailTab.entries.forEach { tab ->
                val active = tab == uiState.activeTab
                val tabLabel = when (tab) {
                    InstanceDetailTab.CONFIG -> tr("detail.tab_config")
                    InstanceDetailTab.RESOURCES -> tr("detail.tab_resources")
                    InstanceDetailTab.LOGS -> tr("detail.tab_logs")
                    InstanceDetailTab.SCREENSHOTS -> tr("detail.tab_screenshots")
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(tabShape)
                        .background(if (active) L4DColors.Accent.copy(alpha = 0.22f) else L4DColors.InputBg)
                        .border(
                            width = 1.dp,
                            color = if (active) L4DColors.Accent else L4DColors.Border,
                            shape = tabShape,
                        )
                        .clickable { onSelectTab(tab) }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .padding(vertical = 8.dp),
                ) {
                    Text(
                        text = tabLabel.uppercase(),
                        color = if (active) L4DColors.AccentBright else L4DColors.TextMenuIdle,
                        fontSize = 10.5.sp,
                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                        letterSpacing = 1.1.sp,
                        maxLines = 1,
                    )
                }
            }
        }

        if (!uiState.statusMessage.isNullOrBlank()) {
            Spacer(Modifier.height(7.dp))
            Text(
                text = uiState.statusMessage,
                color = L4DColors.StatusReady,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }

        if (!uiState.error.isNullOrBlank()) {
            Spacer(Modifier.height(7.dp))
            Text(
                text = uiState.error,
                color = L4DColors.DangerBright,
                fontSize = 11.sp,
            )
        }

        Spacer(Modifier.height(10.dp))

        when (uiState.activeTab) {
            InstanceDetailTab.CONFIG -> InstanceConfigSection(
                uiState = uiState,
                onNameChange = onNameChange,
                onIconSelect = onIconSelect,
                onClientFilterChange = onClientFilterChange,
                onLoaderVersionChange = onLoaderVersionChange,
                onVersionFilterChange = onVersionFilterChange,
                onVersionChange = onVersionChange,
                onSelectRamGb = onSelectRamGb,
                onJavaChange = onJavaChange,
                onJvmArgsChange = onJvmArgsChange,
                onWidthChange = onWidthChange,
                onHeightChange = onHeightChange,
                onToggleFullWindow = onToggleFullWindow,
                onOpenInstanceFolder = onOpenInstanceFolder,
                onDuplicateInstance = onDuplicateInstance,
                onExportMrpack = onExportMrpack,
                onSaveChanges = onSaveChanges,
                onRequestDeleteInstance = onRequestDeleteInstance,
                onCancelDeleteInstance = onCancelDeleteInstance,
                onConfirmDeleteInstance = onConfirmDeleteInstance,
            )

            InstanceDetailTab.RESOURCES -> InstanceResourcesSection(
                uiState = uiState,
                onSelectCategory = onSelectResourceCategory,
                onToggleResource = onToggleResource,
                onUpdateResource = onUpdateResource,
                onUpdateAllResources = onUpdateAllResources,
                onDeleteResource = onDeleteResource,
                onOpenFolder = onOpenResourceFolder,
                onRefresh = onRefreshResources,
                onOpenCatalog = onOpenCatalog,
                onRequestDeleteWorld = onRequestDeleteWorld,
                onCancelDeleteWorld = onCancelDeleteWorld,
                onConfirmDeleteWorld = onConfirmDeleteWorld,
            )

            InstanceDetailTab.LOGS -> InstanceLogsSection(
                uiState = uiState,
                onSelectLogFile = onSelectLogFile,
                onFilterChange = onLogFilterChange,
                onCopyLog = onCopyLog,
                onRefresh = onRefreshLogs,
                onOpenFolder = onOpenLogsFolder,
            )

            InstanceDetailTab.SCREENSHOTS -> InstanceScreenshotsSection(
                uiState = uiState,
                onOpenScreenshot = onOpenScreenshot,
                onDeleteScreenshot = onDeleteScreenshot,
                onRefresh = onRefreshScreenshots,
                onOpenFolder = onOpenScreenshotsFolder,
            )
        }
    }
}

@Composable
private fun InstanceConfigSection(
    uiState: InstanceDetailUiState,
    onNameChange: (String) -> Unit,
    onIconSelect: (String) -> Unit,
    onClientFilterChange: (String) -> Unit,
    onLoaderVersionChange: (String) -> Unit,
    onVersionFilterChange: (String) -> Unit,
    onVersionChange: (String) -> Unit,
    onSelectRamGb: (Int) -> Unit,
    onJavaChange: (String) -> Unit,
    onJvmArgsChange: (String) -> Unit,
    onWidthChange: (String) -> Unit,
    onHeightChange: (String) -> Unit,
    onToggleFullWindow: (Boolean) -> Unit,
    onOpenInstanceFolder: () -> Unit,
    onDuplicateInstance: () -> Unit,
    onExportMrpack: () -> Unit,
    onSaveChanges: () -> Unit,
    onRequestDeleteInstance: () -> Unit,
    onCancelDeleteInstance: () -> Unit,
    onConfirmDeleteInstance: () -> Unit,
) {
    val scrollState = rememberScrollState()
    val canSave = !uiState.loading &&
        !uiState.loadingLoaderVersions &&
        !uiState.saving &&
        uiState.version.isNotBlank() &&
        (!uiState.needsLoaderVersion || uiState.loaderVersion.isNotBlank())

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState),
        ) {
            // Modrinth App Quick Utilities Bar: Folder, Duplicate, Export .mrpack
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                L4DButton(
                    text = "Carpeta",
                    icon = L4DIcons.Folder,
                    variant = L4DButtonVariant.Secondary,
                    onClick = onOpenInstanceFolder,
                    modifier = Modifier.weight(1f),
                )
                L4DButton(
                    text = "Duplicar",
                    icon = L4DIcons.Copy,
                    variant = L4DButtonVariant.Secondary,
                    enabled = !uiState.busyAction,
                    onClick = onDuplicateInstance,
                    modifier = Modifier.weight(1f),
                )
                L4DButton(
                    text = "Exportar .mrpack",
                    icon = L4DIcons.Upload,
                    variant = L4DButtonVariant.Secondary,
                    enabled = !uiState.busyAction,
                    onClick = onExportMrpack,
                    modifier = Modifier.weight(1.3f),
                )
            }

            InstanceIconPicker(
                selectedKey = uiState.iconKey,
                onSelect = onIconSelect,
            )

            L4DTextField(
                value = uiState.instanceName,
                onValueChange = onNameChange,
                label = "Nombre de la instancia",
                placeholder = "Mi instancia",
            )

            L4DSegmentedChoice(
                label = "Modloader",
                options = DetailModLoaders.map { it.name to it.displayName },
                selectedKey = uiState.clientFilter.name,
                onSelect = onClientFilterChange,
            )

            L4DSegmentedChoice(
                label = "Tipo de version",
                options = uiState.availableVersionTypes.map { it.name to it.displayName },
                selectedKey = uiState.versionFilter.name,
                onSelect = onVersionFilterChange,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                L4DDropdown(
                    label = "Version de Minecraft",
                    options = uiState.versions,
                    selectedOption = uiState.version,
                    onSelect = onVersionChange,
                    enabled = !uiState.loading && uiState.versions.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                )
                if (uiState.needsLoaderVersion) {
                    L4DDropdown(
                        label = "Version ${uiState.clientFilter.displayName}",
                        options = uiState.loaderVersions.ifEmpty {
                            listOf(if (uiState.loadingLoaderVersions) "Cargando..." else "Sin builds")
                        },
                        selectedOption = uiState.loaderVersion.ifBlank {
                            if (uiState.loadingLoaderVersions) "Cargando..." else "Sin builds"
                        },
                        onSelect = onLoaderVersionChange,
                        enabled = !uiState.loadingLoaderVersions && uiState.loaderVersions.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // RAM Allocation Presets
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "MEMORIA RAM ASIGNADA (${uiState.ramGb} GB)",
                    color = L4DColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    RamPresetsGb.forEach { gb ->
                        val active = uiState.ramGb == gb
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (active) L4DColors.Accent.copy(alpha = 0.24f) else L4DColors.InputBg)
                                .border(
                                    width = 1.dp,
                                    color = if (active) L4DColors.Accent else L4DColors.Border,
                                    shape = RoundedCornerShape(3.dp),
                                )
                                .clickable { onSelectRamGb(gb) }
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(vertical = 7.dp),
                        ) {
                            Text(
                                text = "${gb}G",
                                color = if (active) L4DColors.AccentBright else L4DColors.TextMenuIdle,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            L4DDropdown(
                label = "Java Runtime (JRE)",
                options = uiState.jreList,
                selectedOption = uiState.javaExecutable,
                onSelect = onJavaChange,
            )

            L4DTextField(
                value = uiState.jvmArgs,
                onValueChange = onJvmArgsChange,
                label = "Argumentos JVM",
                monospace = true,
            )

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                L4DTextField(
                    value = uiState.width,
                    onValueChange = onWidthChange,
                    label = "Ancho",
                    placeholder = "Auto",
                    enabled = !uiState.fullWindow,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                L4DTextField(
                    value = uiState.height,
                    onValueChange = onHeightChange,
                    label = "Alto",
                    placeholder = "Auto",
                    enabled = !uiState.fullWindow,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clickable { onToggleFullWindow(!uiState.fullWindow) }
                    .pointerHoverIcon(PointerIcon.Hand),
            ) {
                Checkbox(
                    checked = uiState.fullWindow,
                    onCheckedChange = onToggleFullWindow,
                    colors = CheckboxDefaults.colors(
                        checkedColor = L4DColors.Accent,
                        uncheckedColor = L4DColors.BorderStrong,
                        checkmarkColor = L4DColors.Background,
                    ),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Iniciar en pantalla completa",
                    color = L4DColors.TextPrimary,
                    fontSize = 12.sp,
                )
            }

            Text(
                text = "Ruta: ${uiState.instanceFolderPath}",
                color = L4DColors.TextDim,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(thickness = 1.dp, color = L4DColors.Border)
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (uiState.confirmingDeleteInstance) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    L4DButton(
                        text = tr("detail.confirm_delete"),
                        variant = L4DButtonVariant.Danger,
                        onClick = onConfirmDeleteInstance,
                    )
                    L4DButton(
                        text = tr("common.cancel"),
                        variant = L4DButtonVariant.Secondary,
                        onClick = onCancelDeleteInstance,
                    )
                }
            } else {
                L4DButton(
                    text = tr("common.delete"),
                    icon = L4DIcons.Delete,
                    variant = L4DButtonVariant.Ghost,
                    onClick = onRequestDeleteInstance,
                )
            }

            L4DButton(
                text = if (uiState.saving) tr("common.saving") else tr("common.save_changes"),
                icon = L4DIcons.Check,
                variant = L4DButtonVariant.Primary,
                enabled = canSave,
                onClick = onSaveChanges,
            )
        }
    }
}

@Composable
private fun InstanceResourcesSection(
    uiState: InstanceDetailUiState,
    onSelectCategory: (InstanceResourceCategory) -> Unit,
    onToggleResource: (String) -> Unit,
    onUpdateResource: (String) -> Unit,
    onUpdateAllResources: () -> Unit,
    onDeleteResource: (String) -> Unit,
    onOpenFolder: () -> Unit,
    onRefresh: () -> Unit,
    onOpenCatalog: () -> Unit,
    onRequestDeleteWorld: (String) -> Unit,
    onCancelDeleteWorld: () -> Unit,
    onConfirmDeleteWorld: (String) -> Unit,
) {
    val catShape = RoundedCornerShape(L4DTheme.style.buttonCornerRadiusDp.coerceAtMost(12f).dp)
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            InstanceResourceCategory.entries.forEach { category ->
                val active = category == uiState.resourceCategory
                val catLabel = when (category) {
                    InstanceResourceCategory.MODS -> tr("detail.cat_mods")
                    InstanceResourceCategory.SHADERS -> tr("detail.cat_shaders")
                    InstanceResourceCategory.RESOURCE_PACKS -> tr("detail.cat_resourcepacks")
                    InstanceResourceCategory.DATAPACKS -> tr("detail.cat_datapacks")
                    InstanceResourceCategory.WORLDS -> tr("detail.cat_worlds")
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(catShape)
                        .background(if (active) L4DColors.Accent.copy(alpha = 0.22f) else L4DColors.InputBg)
                        .border(
                            width = 1.dp,
                            color = if (active) L4DColors.Accent else L4DColors.Border,
                            shape = catShape,
                        )
                        .clickable { onSelectCategory(category) }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .padding(horizontal = 2.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = catLabel.uppercase(),
                        color = if (active) L4DColors.AccentBright else L4DColors.TextMenuIdle,
                        fontSize = 9.sp,
                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                        letterSpacing = 0.3.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val count = if (uiState.resourceCategory == InstanceResourceCategory.WORLDS) {
                uiState.worlds.size
            } else {
                uiState.installedResources.size
            }
            val activeCatLabel = when (uiState.resourceCategory) {
                InstanceResourceCategory.MODS -> tr("detail.cat_mods")
                InstanceResourceCategory.SHADERS -> tr("detail.cat_shaders")
                InstanceResourceCategory.RESOURCE_PACKS -> tr("detail.cat_resourcepacks")
                InstanceResourceCategory.DATAPACKS -> tr("detail.cat_datapacks")
                InstanceResourceCategory.WORLDS -> tr("detail.cat_worlds")
            }
            Text(
                text = "${activeCatLabel.uppercase()} ($count)",
                color = L4DColors.TextSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.3.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (uiState.resourceCategory != InstanceResourceCategory.WORLDS && uiState.installedResources.isNotEmpty()) {
                    L4DButton(
                        text = if (uiState.updatingAll) tr("common.loading") else tr("common.update_all"),
                        icon = L4DIcons.Refresh,
                        variant = L4DButtonVariant.Secondary,
                        enabled = !uiState.updatingAll && uiState.updatingFileName == null,
                        onClick = onUpdateAllResources,
                    )
                } else {
                    L4DButton(
                        text = tr("common.refresh"),
                        icon = L4DIcons.Refresh,
                        variant = L4DButtonVariant.Ghost,
                        onClick = onRefresh,
                    )
                }
                L4DButton(
                    text = tr("common.folder"),
                    icon = L4DIcons.Folder,
                    variant = L4DButtonVariant.Secondary,
                    onClick = onOpenFolder,
                )
                if (uiState.resourceCategory != InstanceResourceCategory.WORLDS) {
                    L4DButton(
                        text = tr("common.add"),
                        icon = L4DIcons.Add,
                        variant = L4DButtonVariant.Primary,
                        onClick = onOpenCatalog,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (uiState.resourceCategory == InstanceResourceCategory.WORLDS) {
            InstanceWorldsList(
                worlds = uiState.worlds,
                iconKey = uiState.iconKey,
                pendingDeleteWorld = uiState.pendingDeleteWorld,
                onRequestDelete = onRequestDeleteWorld,
                onCancelDelete = onCancelDeleteWorld,
                onConfirmDelete = onConfirmDeleteWorld,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        } else {
            InstanceInstalledFilesList(
                categoryTitle = uiState.resourceCategory.title,
                items = uiState.installedResources,
                updatingFileName = uiState.updatingFileName,
                updatingAll = uiState.updatingAll,
                onToggle = onToggleResource,
                onUpdate = onUpdateResource,
                onDelete = onDeleteResource,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun InstanceLogsSection(
    uiState: InstanceDetailUiState,
    onSelectLogFile: (String) -> Unit,
    onFilterChange: (String) -> Unit,
    onCopyLog: () -> Unit,
    onRefresh: () -> Unit,
    onOpenFolder: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (uiState.logFiles.isNotEmpty()) {
                val selectedLabel = uiState.logFiles.find { it.path == uiState.selectedLogPath }?.name
                    ?: uiState.logFiles.first().name
                L4DDropdown(
                    label = "Archivo de registro",
                    options = uiState.logFiles.map { it.name },
                    selectedOption = selectedLabel,
                    onSelect = { chosenName ->
                        uiState.logFiles.find { it.name == chosenName }?.let { onSelectLogFile(it.path) }
                    },
                    modifier = Modifier.weight(1.1f),
                )
            }

            L4DTextField(
                value = uiState.logFilterQuery,
                onValueChange = onFilterChange,
                label = "Filtrar lineas",
                placeholder = "ERROR, WARN, Exception...",
                modifier = Modifier.weight(1f),
            )

            L4DButton(
                text = "Copiar",
                icon = L4DIcons.Copy,
                variant = L4DButtonVariant.Secondary,
                enabled = uiState.logContent.isNotBlank(),
                onClick = onCopyLog,
            )
            L4DButton(
                text = "Carpeta",
                icon = L4DIcons.Folder,
                variant = L4DButtonVariant.Ghost,
                onClick = onOpenFolder,
            )
        }

        Spacer(Modifier.height(10.dp))

        if (uiState.logFiles.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(3.dp))
                    .background(L4DColors.InputBg)
                    .border(1.dp, L4DColors.Border, RoundedCornerShape(3.dp)),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "AUN NO HAY REGISTROS NI CRASH REPORTS",
                        color = L4DColors.TextDim,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.2.sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    L4DButton(
                        text = "Recargar",
                        icon = L4DIcons.Refresh,
                        variant = L4DButtonVariant.Secondary,
                        onClick = onRefresh,
                    )
                }
            }
        } else {
            val scrollState = rememberScrollState()
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(3.dp))
                    .background(L4DColors.InputBg)
                    .border(1.dp, L4DColors.Border, RoundedCornerShape(3.dp))
                    .padding(12.dp)
                    .verticalScroll(scrollState),
            ) {
                SelectionContainer {
                    Text(
                        text = uiState.filteredLogContent,
                        color = L4DColors.TextPrimary.copy(alpha = 0.9f),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 16.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun InstanceScreenshotsSection(
    uiState: InstanceDetailUiState,
    onOpenScreenshot: (String) -> Unit,
    onDeleteScreenshot: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenFolder: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "GALERIA DE CAPTURAS (${uiState.screenshots.size})",
                color = L4DColors.TextSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.3.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                L4DButton(
                    text = "Recargar",
                    icon = L4DIcons.Refresh,
                    variant = L4DButtonVariant.Ghost,
                    onClick = onRefresh,
                )
                L4DButton(
                    text = "Abrir carpeta",
                    icon = L4DIcons.Folder,
                    variant = L4DButtonVariant.Secondary,
                    onClick = onOpenFolder,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        if (uiState.screenshots.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(3.dp))
                    .background(L4DColors.InputBg)
                    .border(1.dp, L4DColors.Border, RoundedCornerShape(3.dp)),
            ) {
                Text(
                    text = "NO HAY CAPTURAS (USA F2 DENTRO DE MINECRAFT)",
                    color = L4DColors.TextDim,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.2.sp,
                )
            }
        } else {
            val rows = uiState.screenshots.chunked(3)
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                items(rows, key = { r -> r.joinToString("|") { it.fileName } }) { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        row.forEach { shot ->
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(L4DColors.InputBg)
                                    .border(1.dp, L4DColors.Border, RoundedCornerShape(3.dp))
                                    .clickable { onOpenScreenshot(shot.absolutePath) }
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .padding(6.dp),
                            ) {
                                LocalFileBitmap(
                                    filePath = shot.absolutePath,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 10f)
                                        .clip(RoundedCornerShape(2.dp)),
                                    fallback = {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(16f / 10f)
                                                .background(L4DColors.SurfaceElevated),
                                        ) {
                                            Icon(
                                                imageVector = L4DIcons.Screenshot,
                                                contentDescription = null,
                                                tint = L4DColors.TextDim,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    },
                                )
                                Spacer(Modifier.height(5.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = shot.fileName,
                                        color = L4DColors.TextSecondary,
                                        fontSize = 9.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(
                                        imageVector = L4DIcons.Delete,
                                        contentDescription = "Eliminar captura",
                                        tint = L4DColors.DangerBright,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable { onDeleteScreenshot(shot.fileName) }
                                            .pointerHoverIcon(PointerIcon.Hand),
                                    )
                                }
                            }
                        }
                        repeat(3 - row.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InstanceInstalledFilesList(
    categoryTitle: String,
    items: List<InstalledModFile>,
    updatingFileName: String?,
    updatingAll: Boolean,
    onToggle: (String) -> Unit,
    onUpdate: (String) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) {
        Box(contentAlignment = Alignment.Center, modifier = modifier) {
            Text(
                text = "NO HAY ${categoryTitle.uppercase()} INSTALADOS EN ESTA INSTANCIA",
                color = L4DColors.TextDim,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.2.sp,
            )
        }
        return
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier,
    ) {
        items(items, key = { it.fileName }) { file ->
            val isUpdating = updatingFileName == file.fileName
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(3.dp))
                    .background(L4DColors.InputBg)
                    .border(1.dp, L4DColors.Border, RoundedCornerShape(3.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = file.displayName,
                        color = if (file.enabled) L4DColors.TextPrimary else L4DColors.TextDim,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${ByteFormatter.format(file.sizeBytes)}  •  ${if (file.enabled) "ACTIVO" else "DESACTIVADO"}",
                        color = if (file.enabled) L4DColors.StatusReady else L4DColors.TextDim,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    L4DButton(
                        text = if (isUpdating) "..." else "Actualizar",
                        icon = L4DIcons.Refresh,
                        variant = L4DButtonVariant.Secondary,
                        enabled = !updatingAll && updatingFileName == null,
                        onClick = { onUpdate(file.fileName) },
                    )
                    Switch(
                        checked = file.enabled,
                        onCheckedChange = { onToggle(file.fileName) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = L4DColors.Background,
                            checkedTrackColor = L4DColors.Accent,
                            uncheckedThumbColor = L4DColors.TextSecondary,
                            uncheckedTrackColor = L4DColors.SurfaceElevated,
                        ),
                    )
                    Icon(
                        imageVector = L4DIcons.Delete,
                        contentDescription = "Eliminar",
                        tint = L4DColors.DangerBright,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onDelete(file.fileName) }
                            .pointerHoverIcon(PointerIcon.Hand),
                    )
                }
            }
        }
    }
}

@Composable
private fun InstanceWorldsList(
    worlds: List<InstanceWorldInfo>,
    iconKey: String,
    pendingDeleteWorld: String?,
    onRequestDelete: (String) -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (worlds.isEmpty()) {
        Box(contentAlignment = Alignment.Center, modifier = modifier) {
            Text(
                text = "NO HAY MUNDOS GUARDADOS EN ESTA INSTANCIA",
                color = L4DColors.TextDim,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.2.sp,
            )
        }
        return
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier,
    ) {
        items(worlds, key = { it.folderName }) { world ->
            val confirming = pendingDeleteWorld == world.folderName
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(3.dp))
                    .background(L4DColors.InputBg)
                    .border(1.dp, L4DColors.Border, RoundedCornerShape(3.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    LocalFileBitmap(
                        filePath = world.iconPath,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .border(1.dp, L4DColors.BorderStrong, RoundedCornerShape(2.dp)),
                        fallback = {
                            Image(
                                painter = painterResource(drawableForInstanceIcon(iconKey)),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                            )
                        },
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = world.displayName,
                            color = L4DColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${ByteFormatter.format(world.sizeBytes)}  •  ${formatShortDate(world.lastPlayedMillis)}",
                            color = L4DColors.TextSecondary,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }

                if (confirming) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        L4DButton(
                            text = "Eliminar",
                            variant = L4DButtonVariant.Danger,
                            onClick = { onConfirmDelete(world.folderName) },
                        )
                        L4DButton(
                            text = "No",
                            variant = L4DButtonVariant.Secondary,
                            onClick = onCancelDelete,
                        )
                    }
                } else {
                    Icon(
                        imageVector = L4DIcons.Delete,
                        contentDescription = "Eliminar mundo",
                        tint = L4DColors.DangerBright,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onRequestDelete(world.folderName) }
                            .pointerHoverIcon(PointerIcon.Hand),
                    )
                }
            }
        }
    }
}

private fun formatShortDate(millis: Long): String {
    if (millis <= 0L) return "Sin fecha"
    return SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(millis))
}
