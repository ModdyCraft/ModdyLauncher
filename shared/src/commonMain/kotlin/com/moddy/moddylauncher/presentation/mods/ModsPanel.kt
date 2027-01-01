package com.moddy.moddylauncher.presentation.mods

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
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
import com.moddy.moddylauncher.domain.model.ModPlatform
import com.moddy.moddylauncher.domain.model.ModSearchItem
import com.moddy.moddylauncher.domain.model.ResourceCategoryOption
import com.moddy.moddylauncher.domain.model.ResourceSortOption
import com.moddy.moddylauncher.domain.model.ResourceType
import com.moddy.moddylauncher.presentation.components.InstanceIconPicker
import com.moddy.moddylauncher.presentation.components.ModdyBadge
import com.moddy.moddylauncher.presentation.components.ModdyButton
import com.moddy.moddylauncher.presentation.components.ModdyButtonVariant
import com.moddy.moddylauncher.presentation.components.ModdyDropdown
import com.moddy.moddylauncher.presentation.components.ModdyIcons
import com.moddy.moddylauncher.presentation.components.ModdyPanel
import com.moddy.moddylauncher.presentation.components.ModdyTextField
import com.moddy.moddylauncher.presentation.components.RemoteResourceLogo
import com.moddy.moddylauncher.presentation.components.drawableForInstanceIcon
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
import com.moddy.moddylauncher.presentation.theme.tr
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ModsPanel(
    filterPreset: CatalogFilterPreset? = null,
    onOpenSettings: () -> Unit,
    onCreateCompatibleInstance: (InstanceCreatePreset) -> Unit,
    onModpackInstanceCreated: (Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ModsViewModel = koinViewModel(),
) {
    LaunchedEffect(filterPreset) {
        viewModel.ensureLoaded(filterPreset)
    }

    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            viewModel.clearTransientState()
        }
    }

    val uiState by viewModel.uiState.collectAsState()
    var selectedResourceForDetail by remember { mutableStateOf<ModSearchItem?>(null) }

    val activeDetailItem = selectedResourceForDetail
    if (activeDetailItem != null) {
        ProjectDetailPage(
            mod = activeDetailItem,
            isAlreadyInstalled = activeDetailItem.id in uiState.installedIdsThisSession,
            allowReinstall = true,
            isInstalling = uiState.installingId == activeDetailItem.id,
            onInstall = { item ->
                selectedResourceForDetail = null
                viewModel.requestInstall(item)
            },
            onBack = { selectedResourceForDetail = null },
            modifier = modifier,
        )
        return
    }

    ModsPanelContent(
        uiState = uiState,
        onSelectResourceType = viewModel::selectResourceType,
        onSelectPlatform = viewModel::selectPlatform,
        onSelectSort = viewModel::selectSortOption,
        onSelectMcVersion = viewModel::selectMinecraftVersionFilter,
        onClearMcVersion = viewModel::clearMinecraftVersionFilter,
        onSelectLoader = viewModel::selectLoaderFilter,
        onToggleExcludeLoader = viewModel::toggleExcludeLoader,
        onClearLoaders = viewModel::clearLoaderFilters,
        onToggleEnvironment = viewModel::toggleEnvironment,
        onClearEnvironments = viewModel::clearEnvironmentFilters,
        onSelectCategory = viewModel::selectCategoryFilter,
        onToggleExcludeCategory = viewModel::toggleExcludeCategory,
        onClearCategories = viewModel::clearCategoryFilters,
        onClearFilters = viewModel::clearFilters,
        onQueryChange = viewModel::onQueryChange,
        onSearch = viewModel::search,
        onPreviousPage = viewModel::previousPage,
        onNextPage = viewModel::nextPage,
        onGoToPage = viewModel::goToPage,
        onRequestInstall = viewModel::requestInstall,
        onInspectResource = { selectedResourceForDetail = it },
        onDismissModal = viewModel::dismissInstallModal,
        onSelectInstallInstance = viewModel::installIntoInstance,
        onCreateCompatibleInstance = { compat ->
            viewModel.dismissInstallModal()
            onCreateCompatibleInstance(viewModel.buildPresetForCompatibility(compat))
        },
        onModpackNameChange = viewModel::updateModpackInstanceName,
        onModpackIconChange = viewModel::updateModpackInstanceIcon,
        onModpackMcVersionChange = viewModel::selectModpackMinecraftVersion,
        onModpackReleaseChange = viewModel::selectModpackRelease,
        onConfirmModpackCreate = { viewModel.confirmCreateModpackInstance(onModpackInstanceCreated) },
        onOpenSettings = onOpenSettings,
        onClose = onClose,
        modifier = modifier,
    )
}

@Composable
fun ModsPanelContent(
    uiState: ModsUiState,
    onSelectResourceType: (ResourceType) -> Unit,
    onSelectPlatform: (ModPlatform) -> Unit,
    onSelectSort: (ResourceSortOption) -> Unit,
    onSelectMcVersion: (String) -> Unit = {},
    onClearMcVersion: () -> Unit = {},
    onSelectLoader: (String) -> Unit = {},
    onToggleExcludeLoader: (ClientType) -> Unit = {},
    onClearLoaders: () -> Unit = {},
    onToggleEnvironment: (com.moddy.moddylauncher.domain.model.ResourceEnvironment) -> Unit = {},
    onClearEnvironments: () -> Unit = {},
    onSelectCategory: (String) -> Unit = {},
    onToggleExcludeCategory: (ResourceCategoryOption) -> Unit = {},
    onClearCategories: () -> Unit = {},
    onClearFilters: () -> Unit = {},
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onGoToPage: (Int) -> Unit = {},
    onRequestInstall: (ModSearchItem) -> Unit,
    onInspectResource: (ModSearchItem) -> Unit = {},
    onDismissModal: () -> Unit = {},
    onSelectInstallInstance: (ModSearchItem, InstanceData) -> Unit = { _, _ -> },
    onCreateCompatibleInstance: (com.moddy.moddylauncher.domain.model.ResourceCompatibilityInfo) -> Unit = {},
    onModpackNameChange: (String) -> Unit = {},
    onModpackIconChange: (String) -> Unit = {},
    onModpackMcVersionChange: (String) -> Unit = {},
    onModpackReleaseChange: (String) -> Unit = {},
    onConfirmModpackCreate: () -> Unit = {},
    onOpenSettings: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onClose: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        BrowseStorefront(
            uiState = uiState,
            onSelectResourceType = onSelectResourceType,
            onSelectPlatform = onSelectPlatform,
            onSelectSort = onSelectSort,
            onSelectMcVersion = onSelectMcVersion,
            onClearMcVersion = onClearMcVersion,
            onSelectLoader = onSelectLoader,
            onToggleExcludeLoader = onToggleExcludeLoader,
            onClearLoaders = onClearLoaders,
            onToggleEnvironment = onToggleEnvironment,
            onClearEnvironments = onClearEnvironments,
            onSelectCategory = onSelectCategory,
            onToggleExcludeCategory = onToggleExcludeCategory,
            onClearCategories = onClearCategories,
            onClearFilters = onClearFilters,
            onQueryChange = onQueryChange,
            onSearch = onSearch,
            onPreviousPage = onPreviousPage,
            onNextPage = onNextPage,
            onGoToPage = onGoToPage,
            onRequestInstall = onRequestInstall,
            onInspectResource = onInspectResource,
            onOpenSettings = onOpenSettings,
        )

        // Modal Overlay: Compatibility Check / Instance Picker / Auto Modpack Instance Creation
        // Rendered inside a top-level Dialog so it stays 100% sharp above the blurred app shell.
        if (uiState.installModal != InstallModalState.Hidden) {
            com.moddy.moddylauncher.presentation.components.RegisterModalBlur()
            androidx.compose.ui.window.Dialog(
                onDismissRequest = onDismissModal,
                properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 620.dp)
                        .heightIn(max = 680.dp)
                        .fillMaxWidth(0.92f),
                ) {
                    when (val modal = uiState.installModal) {
                        InstallModalState.Hidden -> Unit

                        is InstallModalState.LoadingCompatibility -> LoadingCompatibilityCard(
                            resource = modal.resource,
                            onCancel = onDismissModal,
                        )

                        is InstallModalState.SelectInstance -> SelectCompatibleInstanceModal(
                            modal = modal,
                            onSelectInstance = { instance -> onSelectInstallInstance(modal.resource, instance) },
                            onCreateCompatible = { onCreateCompatibleInstance(modal.compatibility) },
                            onDismiss = onDismissModal,
                        )

                        is InstallModalState.CreateModpackInstance -> CreateModpackInstanceModal(
                            modal = modal,
                            onNameChange = onModpackNameChange,
                            onIconSelect = onModpackIconChange,
                            onSelectMcVersion = onModpackMcVersionChange,
                            onSelectRelease = onModpackReleaseChange,
                            onConfirm = onConfirmModpackCreate,
                            onDismiss = onDismissModal,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Epic Games Storefront layout for Browse (Modrinth & CurseForge):
 * Category tabs header + main search/results feed on the left + dedicated Filter Sidebar on the right.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BrowseStorefront(
    uiState: ModsUiState,
    onSelectResourceType: (ResourceType) -> Unit,
    onSelectPlatform: (ModPlatform) -> Unit,
    onSelectSort: (ResourceSortOption) -> Unit,
    onSelectMcVersion: (String) -> Unit,
    onClearMcVersion: () -> Unit,
    onSelectLoader: (String) -> Unit,
    onToggleExcludeLoader: (ClientType) -> Unit,
    onClearLoaders: () -> Unit,
    onToggleEnvironment: (com.moddy.moddylauncher.domain.model.ResourceEnvironment) -> Unit,
    onClearEnvironments: () -> Unit,
    onSelectCategory: (String) -> Unit,
    onToggleExcludeCategory: (ResourceCategoryOption) -> Unit,
    onClearCategories: () -> Unit,
    onClearFilters: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onGoToPage: (Int) -> Unit,
    onRequestInstall: (ModSearchItem) -> Unit,
    onInspectResource: (ModSearchItem) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val showLoaderFilter = uiState.resourceType == ResourceType.MOD || uiState.resourceType == ResourceType.MODPACK
    val pillShape = RoundedCornerShape(8.dp)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 18.dp),
    ) {
        val stackHeader = maxWidth < 860.dp
        val useInlineFiltersDrawer = maxWidth < 940.dp
        var filtersDrawerOpen by remember { mutableStateOf(false) }

        val sortLabels = ResourceSortOption.entries.map { localizedSortLabel(it) }
        val selectedSortLabel = localizedSortLabel(uiState.sortOption)
        val selectedCategoryLabel = localizedCategoryLabel(uiState.filterCategory)

        Column(modifier = Modifier.fillMaxSize()) {
            val categoryChips: @Composable () -> Unit = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ResourceType.entries.forEach { type ->
                        val active = type == uiState.resourceType
                        val label = when (type) {
                            ResourceType.MOD -> tr("catalog.type_mods")
                            ResourceType.MODPACK -> tr("catalog.type_modpacks")
                            ResourceType.SHADER -> tr("catalog.type_shaders")
                            ResourceType.RESOURCE_PACK -> tr("catalog.type_resourcepacks")
                            ResourceType.DATAPACK -> tr("catalog.type_datapacks")
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (active) ModdyColors.Accent else ModdyColors.PanelBg)
                                .border(1.dp, if (active) ModdyColors.Accent else ModdyColors.Border, RoundedCornerShape(18.dp))
                                .clickable { onSelectResourceType(type) }
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(horizontal = 13.dp, vertical = 6.5.dp),
                        ) {
                            Text(
                                text = label,
                                color = if (active) Color.White else ModdyColors.TextMenuIdle,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            // Storefront Header + Category Pills (tighter rhythm, stacks cleanly when narrow)
            if (stackHeader) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = tr("epic.nav_browse"),
                            color = ModdyColors.TextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = tr("catalog.subtitle"),
                            color = ModdyColors.TextSecondary,
                            fontSize = 12.sp,
                        )
                    }
                    categoryChips()
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.weight(1f).padding(end = 16.dp),
                    ) {
                        Text(
                            text = tr("epic.nav_browse"),
                            color = ModdyColors.TextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = tr("catalog.subtitle"),
                            color = ModdyColors.TextSecondary,
                            fontSize = 12.sp,
                        )
                    }
                    categoryChips()
                }
            }

            Spacer(Modifier.height(14.dp))

            val filterControlsBlock: @Composable (Modifier) -> Unit = { mod ->
                ResourceFilterSidebar(
                    uiState = uiState,
                    showLoaderFilter = showLoaderFilter,
                    sortLabels = sortLabels,
                    selectedSortLabel = selectedSortLabel,
                    onSelectPlatform = onSelectPlatform,
                    onSelectSort = onSelectSort,
                    onSelectMcVersion = onSelectMcVersion,
                    onClearMcVersion = onClearMcVersion,
                    onSelectLoader = onSelectLoader,
                    onToggleExcludeLoader = onToggleExcludeLoader,
                    onClearLoaders = onClearLoaders,
                    onToggleEnvironment = onToggleEnvironment,
                    onClearEnvironments = onClearEnvironments,
                    onSelectCategory = onSelectCategory,
                    onToggleExcludeCategory = onToggleExcludeCategory,
                    onClearCategories = onClearCategories,
                    onClearAll = onClearFilters,
                    modifier = mod,
                )
            }

            // Body: Full-width results + toggleable Filters drawer when narrow; top-aligned 2-column when wide
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        ModdyTextField(
                            value = uiState.query,
                            onValueChange = onQueryChange,
                            label = "",
                            placeholder = tr("catalog.search_placeholder"),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                            modifier = Modifier.weight(1f),
                        )
                        if (useInlineFiltersDrawer) {
                            ModdyButton(
                                text = if (uiState.hasActiveFilters) "${tr("epic.filters_title")} \u2022" else tr("epic.filters_title"),
                                icon = if (filtersDrawerOpen) ModdyIcons.ChevronUp else ModdyIcons.ChevronDown,
                                variant = if (filtersDrawerOpen || uiState.hasActiveFilters) {
                                    ModdyButtonVariant.Primary
                                } else {
                                    ModdyButtonVariant.Secondary
                                },
                                onClick = { filtersDrawerOpen = !filtersDrawerOpen },
                            )
                        }
                        ModdyButton(
                            text = tr("common.search"),
                            icon = ModdyIcons.Search,
                            variant = ModdyButtonVariant.Primary,
                            enabled = !uiState.searching,
                            onClick = onSearch,
                        )
                    }

                    // Collapsible inline Filters panel when narrow (frees full width for mod cards)
                    if (useInlineFiltersDrawer && filtersDrawerOpen) {
                        Spacer(Modifier.height(10.dp))
                        filterControlsBlock(Modifier.fillMaxWidth())
                    }

                    Spacer(Modifier.height(12.dp))

                    BrowseResultsFeed(
                        uiState = uiState,
                        onPreviousPage = onPreviousPage,
                        onNextPage = onNextPage,
                        onGoToPage = onGoToPage,
                        onRequestInstall = onRequestInstall,
                        onInspectResource = onInspectResource,
                        onOpenSettings = onOpenSettings,
                    )
                }

                // Wide Desktop: Right Filter Sidebar strictly aligned to TOP (never floating)
                if (!useInlineFiltersDrawer) {
                    filterControlsBlock(
                        Modifier
                            .width(276.dp)
                            .align(Alignment.Top)
                            .verticalScroll(rememberScrollState()),
                    )
                }
            }
        }
    }
}

private val FilterActiveGreen = Color(0xFF1BD96A)
private val BrowserLoaders = listOf(
    ClientType.fabric,
    ClientType.forge,
    ClientType.neo_forge,
    ClientType.quilt,
)

@Composable
private fun ResourceFilterSidebar(
    uiState: ModsUiState,
    showLoaderFilter: Boolean,
    sortLabels: List<String>,
    selectedSortLabel: String,
    onSelectPlatform: (ModPlatform) -> Unit,
    onSelectSort: (ResourceSortOption) -> Unit,
    onSelectMcVersion: (String) -> Unit,
    onClearMcVersion: () -> Unit,
    onSelectLoader: (String) -> Unit,
    onToggleExcludeLoader: (ClientType) -> Unit,
    onClearLoaders: () -> Unit,
    onToggleEnvironment: (com.moddy.moddylauncher.domain.model.ResourceEnvironment) -> Unit,
    onClearEnvironments: () -> Unit,
    onSelectCategory: (String) -> Unit,
    onToggleExcludeCategory: (ResourceCategoryOption) -> Unit,
    onClearCategories: () -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(12.dp)
    val pillShape = RoundedCornerShape(8.dp)
    var versionSearch by remember { mutableStateOf("") }
    var showAllVersions by remember { mutableStateOf(false) }

    val filteredVersions = remember(uiState.availableMcVersions, versionSearch) {
        val q = versionSearch.trim()
        if (q.isEmpty()) uiState.availableMcVersions
        else uiState.availableMcVersions.filter { it.contains(q, ignoreCase = true) }
    }
    val visibleVersions = if (showAllVersions || versionSearch.isNotBlank()) {
        filteredVersions
    } else {
        filteredVersions.take(12)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier,
    ) {
        // Card 1: Platform Selector + Sort + Game Version + Loader + Environment
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(ModdyColors.PanelBg)
                .border(1.dp, ModdyColors.Border, cardShape)
                .padding(14.dp),
        ) {
            // Platform segmented control (Modrinth / CurseForge)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = tr("epic.filter_source"),
                        color = ModdyColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (uiState.hasActiveFilters) {
                        Text(
                            text = tr("catalog.clear_filters"),
                            color = FilterActiveGreen,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clickable(onClick = onClearAll)
                                .pointerHoverIcon(PointerIcon.Hand),
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    ModPlatform.entries.forEach { platform ->
                        val active = platform == uiState.platform
                        val platformAccent = if (platform == ModPlatform.MODRINTH) FilterActiveGreen else Color(0xFFF16436)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(pillShape)
                                .background(if (active) platformAccent.copy(alpha = 0.18f) else ModdyColors.InputBg)
                                .border(
                                    width = if (active) 1.5.dp else 1.dp,
                                    color = if (active) platformAccent else ModdyColors.Border,
                                    shape = pillShape,
                                )
                                .clickable { onSelectPlatform(platform) }
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                        ) {
                            Icon(
                                imageVector = if (platform == ModPlatform.MODRINTH) ModdyIcons.Explore else ModdyIcons.Sparkle,
                                contentDescription = null,
                                tint = if (active) platformAccent else ModdyColors.TextSecondary,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = platform.displayName,
                                color = if (active) platformAccent else ModdyColors.TextPrimary,
                                fontSize = 11.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            ModdyDropdown(
                label = tr("catalog.filter_sort"),
                options = sortLabels,
                selectedOption = selectedSortLabel,
                onSelect = { chosenLabel ->
                    val idx = sortLabels.indexOf(chosenLabel)
                    ResourceSortOption.entries.getOrNull(idx)?.let(onSelectSort)
                },
            )

            HorizontalDivider(color = ModdyColors.Border)

            // Game Version Section (Header + Clear, inline Search..., 4-column scrollable pill grid, Show more / Less)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterSectionHeader(
                    title = "Game version",
                    showClear = uiState.filterMinecraftVersion.isNotBlank(),
                    onClear = onClearMcVersion,
                )

                // Inline compact Search... bar with magnifying glass icon
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(pillShape)
                        .background(ModdyColors.InputBg)
                        .border(1.dp, ModdyColors.BorderStrong.copy(alpha = 0.7f), pillShape)
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = ModdyIcons.Search,
                        contentDescription = null,
                        tint = ModdyColors.TextSecondary,
                        modifier = Modifier.size(13.dp),
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (versionSearch.isEmpty()) {
                            Text(
                                text = "Search...",
                                color = ModdyColors.TextDim,
                                fontSize = 11.5.sp,
                            )
                        }
                        androidx.compose.foundation.text.BasicTextField(
                            value = versionSearch,
                            onValueChange = { versionSearch = it },
                            singleLine = true,
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(FilterActiveGreen),
                            textStyle = androidx.compose.ui.text.TextStyle(
                                color = ModdyColors.TextPrimary,
                                fontSize = 11.5.sp,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (versionSearch.isNotEmpty()) {
                        Icon(
                            imageVector = ModdyIcons.Close,
                            contentDescription = "Clear",
                            tint = ModdyColors.TextSecondary,
                            modifier = Modifier
                                .size(12.dp)
                                .clickable { versionSearch = "" }
                                .pointerHoverIcon(PointerIcon.Hand),
                        )
                    }
                }

                // 4-column scrollable version pill grid with styled scrollbar
                val versionScroll = rememberScrollState()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = if (showAllVersions) 190.dp else 112.dp),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(versionScroll)
                            .padding(end = 8.dp),
                    ) {
                        visibleVersions.chunked(4).forEach { rowVersions ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                rowVersions.forEach { ver ->
                                    val selected = uiState.filterMinecraftVersion == ver
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(
                                                if (selected) FilterActiveGreen.copy(alpha = 0.22f) else ModdyColors.InputBg,
                                            )
                                            .border(
                                                width = if (selected) 1.dp else 1.dp,
                                                color = if (selected) FilterActiveGreen else ModdyColors.Border,
                                                shape = RoundedCornerShape(6.dp),
                                            )
                                            .clickable { onSelectMcVersion(ver) }
                                            .pointerHoverIcon(PointerIcon.Hand)
                                            .padding(vertical = 5.dp, horizontal = 2.dp),
                                    ) {
                                        Text(
                                            text = ver,
                                            color = if (selected) FilterActiveGreen else ModdyColors.TextPrimary,
                                            fontSize = 10.5.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                                repeat(4 - rowVersions.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    androidx.compose.foundation.VerticalScrollbar(
                        adapter = androidx.compose.foundation.rememberScrollbarAdapter(versionScroll),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight(),
                    )
                }

                if (filteredVersions.size > 12 && versionSearch.isBlank()) {
                    Text(
                        text = if (showAllVersions) "Less" else "Show more",
                        color = ModdyColors.TextSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clickable { showAllVersions = !showAllVersions }
                            .pointerHoverIcon(PointerIcon.Hand),
                    )
                }
            }

            // Loader Section (Header + Clear, 2-column grid of split buttons with icon & right-side exclude button)
            if (showLoaderFilter) {
                HorizontalDivider(color = ModdyColors.Border)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterSectionHeader(
                        title = "Loader",
                        showClear = uiState.filterLoader != null || uiState.excludedLoaders.isNotEmpty(),
                        onClear = onClearLoaders,
                    )

                    BrowserLoaders.chunked(2).forEach { rowLoaders ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            rowLoaders.forEach { loader ->
                                val selected = uiState.filterLoader == loader
                                val excluded = loader in uiState.excludedLoaders
                                val borderColor = when {
                                    selected -> FilterActiveGreen
                                    excluded -> ModdyColors.DangerBright
                                    else -> ModdyColors.Border
                                }
                                val bgColor = when {
                                    selected -> FilterActiveGreen.copy(alpha = 0.16f)
                                    excluded -> ModdyColors.Danger.copy(alpha = 0.14f)
                                    else -> ModdyColors.InputBg
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(pillShape)
                                        .background(bgColor)
                                        .border(1.dp, borderColor, pillShape),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { onSelectLoader(loader.displayName) }
                                            .pointerHoverIcon(PointerIcon.Hand)
                                            .padding(horizontal = 7.dp, vertical = 7.dp),
                                    ) {
                                        Icon(
                                            imageVector = ModdyIcons.forLoader(loader),
                                            contentDescription = loader.displayName,
                                            tint = when {
                                                selected -> FilterActiveGreen
                                                excluded -> ModdyColors.DangerBright
                                                else -> ModdyColors.TextSecondary
                                            },
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Text(
                                            text = loader.displayName,
                                            color = when {
                                                selected -> FilterActiveGreen
                                                excluded -> ModdyColors.DangerBright
                                                else -> ModdyColors.TextPrimary
                                            },
                                            fontSize = 11.sp,
                                            fontWeight = if (selected || excluded) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }

                                    // Divided right-side exclude button (⊘)
                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .height(22.dp)
                                            .background(borderColor.copy(alpha = 0.6f)),
                                    )
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .clickable { onToggleExcludeLoader(loader) }
                                            .pointerHoverIcon(PointerIcon.Hand)
                                            .padding(horizontal = 6.dp, vertical = 7.dp),
                                    ) {
                                        Icon(
                                            imageVector = ModdyIcons.Exclude,
                                            contentDescription = "Exclude ${loader.displayName}",
                                            tint = if (excluded) ModdyColors.DangerBright else ModdyColors.TextDim,
                                            modifier = Modifier.size(12.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Environment Section (Client / Server side-by-side buttons with icons)
            if (uiState.platform == ModPlatform.MODRINTH) {
                HorizontalDivider(color = ModdyColors.Border)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterSectionHeader(
                        title = "Environment",
                        showClear = uiState.selectedEnvironments.isNotEmpty(),
                        onClear = onClearEnvironments,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        com.moddy.moddylauncher.domain.model.ResourceEnvironment.entries.forEach { env ->
                            val active = env in uiState.selectedEnvironments
                            val icon = if (env == com.moddy.moddylauncher.domain.model.ResourceEnvironment.CLIENT) {
                                ModdyIcons.ClientMonitor
                            } else {
                                ModdyIcons.ServerStack
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(pillShape)
                                    .background(if (active) FilterActiveGreen.copy(alpha = 0.16f) else ModdyColors.InputBg)
                                    .border(1.dp, if (active) FilterActiveGreen else ModdyColors.Border, pillShape)
                                    .clickable { onToggleEnvironment(env) }
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = env.displayName,
                                    tint = if (active) FilterActiveGreen else ModdyColors.TextSecondary,
                                    modifier = Modifier.size(13.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = env.displayName,
                                    color = if (active) FilterActiveGreen else ModdyColors.TextPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Card 2: Separate Category Card with per-category right-side exclude buttons (⊘)
        if (uiState.platform == ModPlatform.MODRINTH) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(ModdyColors.PanelBg)
                    .border(1.dp, ModdyColors.Border, cardShape)
                    .padding(14.dp),
            ) {
                FilterSectionHeader(
                    title = "Category",
                    showClear = uiState.filterCategory != ResourceCategoryOption.ALL || uiState.excludedCategories.isNotEmpty(),
                    onClear = onClearCategories,
                )
                Spacer(Modifier.height(2.dp))
                ResourceCategoryOption.entries
                    .filter { it != ResourceCategoryOption.ALL }
                    .forEach { category ->
                        val selected = uiState.filterCategory == category
                        val excluded = category in uiState.excludedCategories
                        val borderColor = when {
                            selected -> FilterActiveGreen
                            excluded -> ModdyColors.DangerBright
                            else -> ModdyColors.Border
                        }
                        val bgColor = when {
                            selected -> FilterActiveGreen.copy(alpha = 0.16f)
                            excluded -> ModdyColors.Danger.copy(alpha = 0.14f)
                            else -> ModdyColors.InputBg
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(pillShape)
                                .background(bgColor)
                                .border(1.dp, borderColor, pillShape),
                        ) {
                            Text(
                                text = localizedCategoryLabel(category),
                                color = when {
                                    selected -> FilterActiveGreen
                                    excluded -> ModdyColors.DangerBright
                                    else -> ModdyColors.TextPrimary
                                },
                                fontSize = 11.5.sp,
                                fontWeight = if (selected || excluded) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSelectCategory(category.name) }
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(20.dp)
                                    .background(borderColor.copy(alpha = 0.6f)),
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .clickable { onToggleExcludeCategory(category) }
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                Icon(
                                    imageVector = ModdyIcons.Exclude,
                                    contentDescription = "Exclude ${category.displayName}",
                                    tint = if (excluded) ModdyColors.DangerBright else ModdyColors.TextDim,
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                        }
                    }
            }
        }
    }
}

@Composable
private fun FilterSectionHeader(
    title: String,
    showClear: Boolean,
    onClear: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = title,
            color = ModdyColors.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
        if (showClear) {
            Text(
                text = "Clear",
                color = FilterActiveGreen,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clickable(onClick = onClear)
                    .pointerHoverIcon(PointerIcon.Hand),
            )
        }
    }
}

@Composable
private fun localizedSortLabel(option: ResourceSortOption): String = when (option) {
    ResourceSortOption.RELEVANCE -> tr("catalog.sort_relevance")
    ResourceSortOption.DOWNLOADS -> tr("catalog.sort_downloads")
    ResourceSortOption.UPDATED -> tr("catalog.sort_updated")
    ResourceSortOption.NEWEST -> tr("catalog.sort_newest")
}

@Composable
private fun localizedCategoryLabel(option: ResourceCategoryOption): String = when (option) {
    ResourceCategoryOption.ALL -> tr("catalog.cat_all")
    ResourceCategoryOption.COMBAT -> "Combat"
    ResourceCategoryOption.CHALLENGING -> "Challenging"
    ResourceCategoryOption.LIGHTWEIGHT -> "Lightweight"
    ResourceCategoryOption.OPTIMIZATION -> tr("catalog.cat_optimization")
    ResourceCategoryOption.ADVENTURE -> tr("catalog.cat_adventure")
    ResourceCategoryOption.MAGIC -> tr("catalog.cat_magic")
    ResourceCategoryOption.TECHNOLOGY -> tr("catalog.cat_technology")
    ResourceCategoryOption.DECORATION -> tr("catalog.cat_decoration")
    ResourceCategoryOption.UTILITY -> tr("catalog.cat_utility")
    ResourceCategoryOption.EQUIPMENT -> tr("catalog.cat_equipment")
    ResourceCategoryOption.MOBS -> tr("catalog.cat_mobs")
    ResourceCategoryOption.WORLDGEN -> tr("catalog.cat_worldgen")
    ResourceCategoryOption.STORAGE -> tr("catalog.cat_storage")
    ResourceCategoryOption.TRANSPORTATION -> tr("catalog.cat_transportation")
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.BrowseResultsFeed(
    uiState: ModsUiState,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onGoToPage: (Int) -> Unit,
    onRequestInstall: (ModSearchItem) -> Unit,
    onInspectResource: (ModSearchItem) -> Unit,
    onOpenSettings: () -> Unit,
) {

        if (uiState.searching) {
            LinearProgressIndicator(
                color = ModdyColors.Accent,
                trackColor = ModdyColors.SurfaceElevated,
                modifier = Modifier.fillMaxWidth().height(2.dp),
            )
            Spacer(Modifier.height(6.dp))
        }

        if (!uiState.statusMessage.isNullOrBlank()) {
            Text(
                text = uiState.statusMessage,
                color = ModdyColors.StatusReady,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(6.dp))
        }

        if (!uiState.error.isNullOrBlank()) {
            Text(
                text = uiState.error,
                color = ModdyColors.DangerBright,
                fontSize = 11.sp,
            )
            Spacer(Modifier.height(6.dp))
        }

        if (uiState.platform == ModPlatform.CURSEFORGE && !uiState.hasCurseForgeKey) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(ModdyColors.InputBg)
                        .border(1.dp, ModdyColors.Accent.copy(alpha = 0.6f), RoundedCornerShape(3.dp))
                        .padding(20.dp),
                ) {
                    Text(
                        text = "API KEY DE CURSEFORGE REQUERIDA",
                        color = ModdyColors.AccentBright,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.5.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "CurseForge requiere una API key gratuita de console.curseforge.com. Pegala en Configuracion -> General.",
                        color = ModdyColors.TextSecondary,
                        fontSize = 12.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    ModdyButton(
                        text = "Ir a Configuracion",
                        variant = ModdyButtonVariant.Primary,
                        onClick = onOpenSettings,
                    )
                }
            }
            return
        }

        if (uiState.results.isEmpty() && !uiState.searching) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f).fillMaxWidth()) {
                Text(
                    text = tr("catalog.no_results", uiState.resourceType.displayName),
                    color = ModdyColors.TextDim,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        } else {
            val listState = rememberLazyListState()
            androidx.compose.runtime.LaunchedEffect(uiState.page, uiState.resourceType, uiState.platform) {
                listState.scrollToItem(0)
            }
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds(),
            ) {
                items(
                    items = uiState.results,
                    key = { "${it.platform.name}-${it.resourceType.name}-${it.id}" },
                ) { item ->
                    val isInstalling = uiState.installingId == item.id
                    val isInstalled = item.id in uiState.installedIdsThisSession
                    ResourceResultRow(
                        item = item,
                        isInstalling = isInstalling,
                        isInstalled = isInstalled,
                        anyInstalling = uiState.installingId != null,
                        onInspect = { onInspectResource(item) },
                        onInstall = { onRequestInstall(item) },
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(thickness = 1.dp, color = ModdyColors.Border)
            Spacer(Modifier.height(8.dp))

            // Paginator Bar (responsive: prev/next + direct page numbers + jump)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ModdyButton(
                    text = tr("common.previous"),
                    variant = ModdyButtonVariant.Secondary,
                    enabled = uiState.hasPreviousPage && !uiState.searching,
                    onClick = onPreviousPage,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    val pageItems = buildPageItems(uiState.page + 1, uiState.totalPages)
                    pageItems.forEach { item ->
                        if (item == -1) {
                            Text(
                                text = "\u2026",
                                color = ModdyColors.TextDim,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        } else {
                            val pageIndex = item - 1
                            val active = pageIndex == uiState.page
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (active) ModdyColors.Accent.copy(alpha = 0.22f) else ModdyColors.PanelBg)
                                    .border(1.dp, if (active) ModdyColors.Accent else ModdyColors.Border, RoundedCornerShape(6.dp))
                                    .clickable(enabled = !active && !uiState.searching) { onGoToPage(pageIndex) }
                                    .pointerHoverIcon(if (!active && !uiState.searching) PointerIcon.Hand else PointerIcon.Default)
                                    .padding(horizontal = 9.dp),
                            ) {
                                Text(
                                    text = item.toString(),
                                    color = if (active) ModdyColors.AccentBright else ModdyColors.TextSecondary,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "${uiState.page + 1}/${uiState.totalPages} \u00B7 ${uiState.totalHits}",
                    color = ModdyColors.TextSecondary,
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                )

                ModdyButton(
                    text = tr("common.next"),
                    variant = ModdyButtonVariant.Secondary,
                    enabled = uiState.hasNextPage && !uiState.searching,
                    onClick = onNextPage,
                )
            }
        }
    }

@Composable
private fun ResourceResultRow(
    item: ModSearchItem,
    isInstalling: Boolean,
    isInstalled: Boolean,
    anyInstalling: Boolean,
    onInspect: () -> Unit,
    onInstall: () -> Unit,
) {
    val rowShape = RoundedCornerShape(12.dp)
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(if (hovered) ModdyColors.SurfaceElevated else ModdyColors.PanelBg)
            .clickable(interactionSource = interaction, indication = null, onClick = onInspect)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        RemoteResourceLogo(
            url = item.iconUrl,
            fallbackLetter = item.title,
            modifier = Modifier.size(46.dp),
        )

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.title,
                    color = ModdyColors.TextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatCompactDownloads(item.downloads),
                    color = ModdyColors.TextDim,
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 2.dp),
            ) {
                if (item.author.isNotBlank()) {
                    Text(
                        text = tr("catalog.by_author", item.author),
                        color = ModdyColors.AccentBright.copy(alpha = 0.88f),
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                item.categories.take(2).forEach { cat ->
                    ModdyBadge(text = cat, accentColor = ModdyColors.TextSecondary)
                }
            }
            if (item.description.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = item.description,
                    color = ModdyColors.TextSecondary,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Modrinth-style single crisp CTA (clicking the card opens full details)
        ModdyButton(
            text = when {
                isInstalling -> tr("common.installing")
                isInstalled -> "${tr("common.install")} +"
                else -> tr("common.install")
            },
            icon = if (isInstalled) ModdyIcons.Check else ModdyIcons.Download,
            variant = ModdyButtonVariant.Primary,
            enabled = !anyInstalling,
            onClick = onInstall,
        )
    }
}


private fun formatCompactDownloads(count: Long): String = when {
    count >= 1_000_000L -> "%.1fM".format(count / 1_000_000.0)
    count >= 1_000L -> "%.1fK".format(count / 1_000.0)
    else -> "$count"
}


/** Builds a compact page-number list with -1 sentinels for ellipses. 1-based pages. */
private fun buildPageItems(current: Int, total: Int): List<Int> {
    if (total <= 1) return listOf(1)
    val pages = linkedSetOf<Int>()
    pages += 1
    pages += total
    for (p in (current - 1)..(current + 1)) {
        if (p in 1..total) pages += p
    }
    // ensure at least first/last two when near edges for nicer feel
    if (current <= 3) {
        for (p in 1..minOf(4, total)) pages += p
    }
    if (current >= total - 2) {
        for (p in maxOf(1, total - 3)..total) pages += p
    }
    val sorted = pages.toList().sorted()
    val out = mutableListOf<Int>()
    var last = 0
    for (p in sorted) {
        if (last != 0 && p - last > 1) out += -1
        out += p
        last = p
    }
    return out
}
