package com.moddy.moddylauncher.presentation.mods

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import com.moddy.moddylauncher.presentation.components.L4DBadge
import com.moddy.moddylauncher.presentation.components.L4DButton
import com.moddy.moddylauncher.presentation.components.L4DButtonVariant
import com.moddy.moddylauncher.presentation.components.L4DDropdown
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.components.L4DPanel
import com.moddy.moddylauncher.presentation.components.L4DTextField
import com.moddy.moddylauncher.presentation.components.RemoteResourceLogo
import com.moddy.moddylauncher.presentation.components.drawableForInstanceIcon
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.L4DTheme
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

    ModsPanelContent(
        uiState = uiState,
        onSelectResourceType = viewModel::selectResourceType,
        onSelectPlatform = viewModel::selectPlatform,
        onSelectSort = viewModel::selectSortOption,
        onSelectMcVersion = viewModel::selectMinecraftVersionFilter,
        onSelectLoader = viewModel::selectLoaderFilter,
        onSelectCategory = viewModel::selectCategoryFilter,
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

    selectedResourceForDetail?.let { item ->
        ModDetailDialog(
            mod = item,
            isInstalling = uiState.installingId == item.id,
            isInstalled = item.id in uiState.installedIdsThisSession,
            canInstall = uiState.installingId == null,
            onInstall = {
                selectedResourceForDetail = null
                viewModel.requestInstall(item)
            },
            onCloseRequest = { selectedResourceForDetail = null },
        )
    }
}

@Composable
fun ModsPanelContent(
    uiState: ModsUiState,
    onSelectResourceType: (ResourceType) -> Unit,
    onSelectPlatform: (ModPlatform) -> Unit,
    onSelectSort: (ResourceSortOption) -> Unit,
    onSelectMcVersion: (String) -> Unit = {},
    onSelectLoader: (String) -> Unit = {},
    onSelectCategory: (String) -> Unit = {},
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
        EpicBrowseStorefront(
            uiState = uiState,
            onSelectResourceType = onSelectResourceType,
            onSelectPlatform = onSelectPlatform,
            onSelectSort = onSelectSort,
            onSelectMcVersion = onSelectMcVersion,
            onSelectLoader = onSelectLoader,
            onSelectCategory = onSelectCategory,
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
        if (uiState.installModal != InstallModalState.Hidden) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.74f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismissModal,
                    )
                    .padding(20.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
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
@Composable
private fun EpicBrowseStorefront(
    uiState: ModsUiState,
    onSelectResourceType: (ResourceType) -> Unit,
    onSelectPlatform: (ModPlatform) -> Unit,
    onSelectSort: (ResourceSortOption) -> Unit,
    onSelectMcVersion: (String) -> Unit,
    onSelectLoader: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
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
    val allLabel = tr("common.all")
    val showLoaderFilter = uiState.resourceType == ResourceType.MOD || uiState.resourceType == ResourceType.MODPACK
    val loaderOptions = listOf(allLabel, "Fabric", "Forge", "NeoForge", "Quilt")
    val mcVersionOptions = listOf(allLabel) + uiState.availableMcVersions
    val pillShape = RoundedCornerShape(8.dp)
    val windowLayout = com.moddy.moddylauncher.presentation.theme.LocalWindowLayout.current
    var showMobileFilters by remember { mutableStateOf(false) }

    val filterSidebarContent: @Composable () -> Unit = {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .then(if (windowLayout.isNarrow) Modifier.fillMaxWidth() else Modifier.width(236.dp))
                .clip(RoundedCornerShape(10.dp))
                .background(L4DColors.PanelBg)
                .border(1.dp, L4DColors.Border, RoundedCornerShape(10.dp))
                .padding(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = tr("epic.filters_title"),
                    color = L4DColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (uiState.hasActiveFilters) {
                    Text(
                        text = tr("catalog.clear_filters"),
                        color = L4DColors.AccentBright,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clickable(onClick = onClearFilters)
                            .pointerHoverIcon(PointerIcon.Hand),
                    )
                }
            }

            HorizontalDivider(color = L4DColors.Border)

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = tr("epic.filter_source").uppercase(),
                    color = L4DColors.TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    ModPlatform.entries.forEach { platform ->
                        val active = platform == uiState.platform
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(pillShape)
                                .background(if (active) L4DColors.Accent.copy(alpha = 0.2f) else L4DColors.InputBg)
                                .border(1.dp, if (active) L4DColors.Accent else L4DColors.Border, pillShape)
                                .clickable { onSelectPlatform(platform) }
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(vertical = 8.dp),
                        ) {
                            Text(
                                text = if (platform == ModPlatform.MODRINTH) "Modrinth" else "CurseForge",
                                color = if (active) L4DColors.AccentBright else L4DColors.TextMenuIdle,
                                fontSize = 11.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            L4DDropdown(
                label = tr("catalog.filter_sort"),
                options = ResourceSortOption.entries.map { it.displayName },
                selectedOption = uiState.sortOption.displayName,
                onSelect = { selectedLabel ->
                    ResourceSortOption.entries.find { it.displayName == selectedLabel }?.let(onSelectSort)
                },
            )

            L4DDropdown(
                label = tr("catalog.filter_mc_version"),
                options = mcVersionOptions,
                selectedOption = uiState.filterMinecraftVersion.ifBlank { allLabel },
                onSelect = onSelectMcVersion,
            )

            if (showLoaderFilter) {
                L4DDropdown(
                    label = tr("catalog.filter_loader"),
                    options = loaderOptions,
                    selectedOption = uiState.filterLoader?.displayName ?: allLabel,
                    onSelect = onSelectLoader,
                )
            }

            if (uiState.platform == ModPlatform.MODRINTH) {
                L4DDropdown(
                    label = tr("catalog.filter_category"),
                    options = ResourceCategoryOption.entries.map { it.displayName },
                    selectedOption = uiState.filterCategory.displayName,
                    onSelect = onSelectCategory,
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                horizontal = if (windowLayout.isCompact) 14.dp else 28.dp,
                vertical = if (windowLayout.isCompact) 12.dp else 20.dp,
            ),
    ) {
        // Storefront Header + Category Pills
        val categoryPills: @Composable (Modifier) -> Unit = { rowMod ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = rowMod) {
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
                            .background(if (active) L4DColors.Accent else L4DColors.PanelBg)
                            .border(1.dp, if (active) L4DColors.Accent else L4DColors.Border, RoundedCornerShape(18.dp))
                            .clickable { onSelectResourceType(type) }
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(horizontal = 13.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = label,
                            color = if (active) Color.White else L4DColors.TextMenuIdle,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        if (windowLayout.isNarrow) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = tr("epic.nav_browse"),
                        color = L4DColors.TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    L4DButton(
                        text = if (showMobileFilters) tr("common.close") else tr("epic.filters_title"),
                        variant = if (showMobileFilters || uiState.hasActiveFilters) L4DButtonVariant.Primary else L4DButtonVariant.Secondary,
                        onClick = { showMobileFilters = !showMobileFilters },
                    )
                }
                categoryPills(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                )
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Text(
                        text = tr("epic.nav_browse"),
                        color = L4DColors.TextPrimary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = tr("catalog.subtitle"),
                        color = L4DColors.TextSecondary,
                        fontSize = 12.5.sp,
                    )
                }
                categoryPills(Modifier)
            }
        }

        Spacer(Modifier.height(if (windowLayout.isCompact) 10.dp else 16.dp))

        if (windowLayout.isNarrow && showMobileFilters) {
            filterSidebarContent()
            Spacer(Modifier.height(10.dp))
        }

        // Two-Column Epic Storefront Body (or Single Column on Compact/Medium)
        Row(
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    L4DTextField(
                        value = uiState.query,
                        onValueChange = onQueryChange,
                        label = "",
                        placeholder = tr("catalog.search_placeholder"),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                        modifier = Modifier.weight(1f),
                    )
                    L4DButton(
                        text = tr("common.search"),
                        icon = L4DIcons.Search,
                        variant = L4DButtonVariant.Primary,
                        enabled = !uiState.searching,
                        onClick = onSearch,
                    )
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

            if (!windowLayout.isNarrow) {
                filterSidebarContent()
            }
        }
    }
}

@Composable
private fun BrowseResourcesContent(
    uiState: ModsUiState,
    onSelectPlatform: (ModPlatform) -> Unit,
    onSelectSort: (ResourceSortOption) -> Unit,
    onSelectMcVersion: (String) -> Unit,
    onSelectLoader: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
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
    val allLabel = tr("common.all")
    val loaderOptions = listOf(allLabel, "Fabric", "Forge", "NeoForge", "Quilt")
    val mcVersionOptions = listOf(allLabel) + uiState.availableMcVersions
    val platShape = RoundedCornerShape(L4DTheme.style.buttonCornerRadiusDp.coerceAtMost(12f).dp)

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ModPlatform.entries.forEach { platform ->
                    val active = platform == uiState.platform
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(platShape)
                            .background(if (active) L4DColors.Accent.copy(alpha = 0.22f) else L4DColors.InputBg)
                            .border(
                                width = 1.dp,
                                color = if (active) L4DColors.Accent else L4DColors.Border,
                                shape = platShape,
                            )
                            .clickable { onSelectPlatform(platform) }
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(horizontal = 9.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = if (platform == ModPlatform.MODRINTH) "MR" else "CF",
                            color = if (active) L4DColors.AccentBright else L4DColors.TextMenuIdle,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp,
                        )
                    }
                }
            }

            L4DTextField(
                value = uiState.query,
                onValueChange = onQueryChange,
                label = tr("catalog.search_label", uiState.resourceType.displayName.lowercase()),
                placeholder = tr("catalog.search_placeholder"),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier.weight(1f),
            )

            L4DButton(
                text = tr("common.search"),
                variant = L4DButtonVariant.Primary,
                enabled = !uiState.searching,
                onClick = onSearch,
            )
        }

        Spacer(Modifier.height(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            L4DDropdown(
                label = tr("catalog.filter_mc_version"),
                options = mcVersionOptions,
                selectedOption = uiState.filterMinecraftVersion.ifBlank { allLabel },
                onSelect = onSelectMcVersion,
                modifier = Modifier.weight(1f),
            )

            if (showLoaderFilter) {
                L4DDropdown(
                    label = tr("catalog.filter_loader"),
                    options = loaderOptions,
                    selectedOption = uiState.filterLoader?.displayName ?: allLabel,
                    onSelect = onSelectLoader,
                    modifier = Modifier.weight(1f),
                )
            }

            if (uiState.platform == ModPlatform.MODRINTH) {
                L4DDropdown(
                    label = tr("catalog.filter_category"),
                    options = ResourceCategoryOption.entries.map { it.displayName },
                    selectedOption = uiState.filterCategory.displayName,
                    onSelect = onSelectCategory,
                    modifier = Modifier.weight(1.1f),
                )
            }

            L4DDropdown(
                label = tr("catalog.filter_sort"),
                options = ResourceSortOption.entries.map { it.displayName },
                selectedOption = uiState.sortOption.displayName,
                onSelect = { selectedLabel ->
                    ResourceSortOption.entries.find { it.displayName == selectedLabel }?.let(onSelectSort)
                },
                modifier = Modifier.weight(1.1f),
            )
        }

        Spacer(Modifier.height(8.dp))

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
                color = L4DColors.Accent,
                trackColor = L4DColors.SurfaceElevated,
                modifier = Modifier.fillMaxWidth().height(2.dp),
            )
            Spacer(Modifier.height(6.dp))
        }

        if (!uiState.statusMessage.isNullOrBlank()) {
            Text(
                text = uiState.statusMessage,
                color = L4DColors.StatusReady,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(6.dp))
        }

        if (!uiState.error.isNullOrBlank()) {
            Text(
                text = uiState.error,
                color = L4DColors.DangerBright,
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
                        .background(L4DColors.InputBg)
                        .border(1.dp, L4DColors.Accent.copy(alpha = 0.6f), RoundedCornerShape(3.dp))
                        .padding(20.dp),
                ) {
                    Text(
                        text = "API KEY DE CURSEFORGE REQUERIDA",
                        color = L4DColors.AccentBright,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.5.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "CurseForge requiere una API key gratuita de console.curseforge.com. Pegala en Configuracion -> General.",
                        color = L4DColors.TextSecondary,
                        fontSize = 12.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    L4DButton(
                        text = "Ir a Configuracion",
                        variant = L4DButtonVariant.Primary,
                        onClick = onOpenSettings,
                    )
                }
            }
            return
        }

        if (uiState.results.isEmpty() && !uiState.searching) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f).fillMaxWidth()) {
                Text(
                    text = tr("catalog.empty"),
                    color = L4DColors.TextDim,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.8.sp,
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
                modifier = Modifier.weight(1f).fillMaxWidth(),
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
            HorizontalDivider(thickness = 1.dp, color = L4DColors.Border)
            Spacer(Modifier.height(8.dp))

            // Paginator Bar (clean compact mobile bar vs full numbered bar on Desktop)
            val isCompactPaginator = com.moddy.moddylauncher.presentation.theme.LocalWindowLayout.current.isCompact
            if (isCompactPaginator) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    L4DButton(
                        text = tr("common.previous"),
                        variant = L4DButtonVariant.Secondary,
                        enabled = uiState.hasPreviousPage && !uiState.searching,
                        onClick = onPreviousPage,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${uiState.page + 1} / ${uiState.totalPages}",
                        color = L4DColors.TextSecondary,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    L4DButton(
                        text = tr("common.next"),
                        variant = L4DButtonVariant.Secondary,
                        enabled = uiState.hasNextPage && !uiState.searching,
                        onClick = onNextPage,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    L4DButton(
                        text = tr("common.previous"),
                        variant = L4DButtonVariant.Secondary,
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
                                    text = "…",
                                    color = L4DColors.TextDim,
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
                                        .background(if (active) L4DColors.Accent.copy(alpha = 0.22f) else L4DColors.PanelBg)
                                        .border(1.dp, if (active) L4DColors.Accent else L4DColors.Border, RoundedCornerShape(6.dp))
                                        .clickable(enabled = !active && !uiState.searching) { onGoToPage(pageIndex) }
                                        .pointerHoverIcon(if (!active && !uiState.searching) PointerIcon.Hand else PointerIcon.Default)
                                        .padding(horizontal = 9.dp),
                                ) {
                                    Text(
                                        text = item.toString(),
                                        color = if (active) L4DColors.AccentBright else L4DColors.TextSecondary,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "${uiState.page + 1}/${uiState.totalPages} · ${uiState.totalHits}",
                        color = L4DColors.TextSecondary,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                    )

                    L4DButton(
                        text = tr("common.next"),
                        variant = L4DButtonVariant.Secondary,
                        enabled = uiState.hasNextPage && !uiState.searching,
                        onClick = onNextPage,
                    )
                }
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
    val rowShape = RoundedCornerShape(L4DTheme.style.inputCornerRadiusDp.dp)
    val isCompact = com.moddy.moddylauncher.presentation.theme.LocalWindowLayout.current.isCompact

    if (isCompact) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(rowShape)
                .background(L4DColors.InputBg.copy(alpha = 0.88f))
                .border(1.dp, L4DColors.Border, rowShape)
                .clickable(onClick = onInspect)
                .padding(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                RemoteResourceLogo(
                    url = item.iconUrl,
                    fallbackLetter = item.title,
                    modifier = Modifier.size(48.dp),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = item.title,
                        color = L4DColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (item.author.isNotBlank()) {
                            Text(
                                text = tr("catalog.by_author", item.author),
                                color = L4DColors.AccentBright.copy(alpha = 0.85f),
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                        }
                        Text(
                            text = formatCompactDownloads(item.downloads),
                            color = L4DColors.TextDim,
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }

            if (item.description.isNotBlank()) {
                Text(
                    text = item.description,
                    color = L4DColors.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                L4DButton(
                    text = tr("common.info"),
                    variant = L4DButtonVariant.Secondary,
                    onClick = onInspect,
                    modifier = Modifier.weight(1f),
                )
                L4DButton(
                    text = when {
                        isInstalling -> tr("common.installing")
                        isInstalled -> "${tr("common.install")} +"
                        else -> tr("common.install")
                    },
                    icon = if (isInstalled) L4DIcons.Check else L4DIcons.Download,
                    variant = L4DButtonVariant.Primary,
                    enabled = !anyInstalling,
                    onClick = onInstall,
                    modifier = Modifier.weight(1.4f),
                )
            }
        }
        return
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(L4DColors.InputBg.copy(alpha = 0.88f))
            .border(1.dp, L4DColors.Border, rowShape)
            .clickable(onClick = onInspect)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 10.dp, vertical = 9.dp),
    ) {
        RemoteResourceLogo(
            url = item.iconUrl,
            fallbackLetter = item.title,
            modifier = Modifier.size(46.dp),
        )

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.title,
                    color = L4DColors.TextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatCompactDownloads(item.downloads),
                    color = L4DColors.TextDim,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(top = 2.dp),
            ) {
                if (item.author.isNotBlank()) {
                    Text(
                        text = tr("catalog.by_author", item.author),
                        color = L4DColors.AccentBright.copy(alpha = 0.85f),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                item.categories.take(2).forEach { cat ->
                    L4DBadge(text = cat, accentColor = L4DColors.TextSecondary)
                }
            }
            if (item.description.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = item.description,
                    color = L4DColors.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            L4DButton(
                text = tr("common.info"),
                variant = L4DButtonVariant.Secondary,
                onClick = onInspect,
            )
            L4DButton(
                text = when {
                    isInstalling -> tr("common.installing")
                    isInstalled -> "${tr("common.install")} +"
                    else -> tr("common.install")
                },
                icon = if (isInstalled) L4DIcons.Check else L4DIcons.Download,
                variant = L4DButtonVariant.Primary,
                enabled = !anyInstalling,
                onClick = onInstall,
            )
        }
    }
}

@Composable
private fun LoadingCompatibilityCard(
    resource: ModSearchItem,
    onCancel: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(L4DColors.PanelBg)
            .border(1.dp, L4DColors.Accent.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RemoteResourceLogo(
                url = resource.iconUrl,
                fallbackLetter = resource.title,
                modifier = Modifier.size(40.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = resource.title,
                    color = L4DColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (resource.resourceType == ResourceType.MODPACK) {
                        "Leyendo metadatos del modpack (version y loader)..."
                    } else {
                        "Verificando versiones y modloaders compatibles..."
                    },
                    color = L4DColors.TextSecondary,
                    fontSize = 11.sp,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        LinearProgressIndicator(
            color = L4DColors.Accent,
            trackColor = L4DColors.SurfaceElevated,
            modifier = Modifier.fillMaxWidth().height(3.dp),
        )
        Spacer(Modifier.height(14.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            L4DButton(text = "Cancelar", variant = L4DButtonVariant.Ghost, onClick = onCancel)
        }
    }
}

@Composable
private fun SelectCompatibleInstanceModal(
    modal: InstallModalState.SelectInstance,
    onSelectInstance: (InstanceData) -> Unit,
    onCreateCompatible: () -> Unit,
    onDismiss: () -> Unit,
) {
    val compat = modal.compatibility
    val versionSummary = compat.supportedGameVersions
        .toList()
        .takeLast(4)
        .reversed()
        .joinToString(", ")
        .ifBlank { "Cualquier version" }
    val loaderSummary = if (modal.resource.resourceType.requiresModLoader) {
        compat.supportedLoaders.joinToString(", ") { it.displayName }.ifBlank { "Fabric / Forge / NeoForge" }
    } else {
        "Vanilla o Modded"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(L4DColors.PanelBg)
            .border(1.dp, L4DColors.Accent.copy(alpha = 0.75f), RoundedCornerShape(3.dp))
            .padding(18.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                RemoteResourceLogo(
                    url = modal.resource.iconUrl,
                    fallbackLetter = modal.resource.title,
                    modifier = Modifier.size(42.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "INSTALAR ${modal.resource.resourceType.displayName.uppercase()}",
                        color = L4DColors.AccentBright,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.6.sp,
                    )
                    Text(
                        text = modal.resource.title,
                        color = L4DColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(
                imageVector = L4DIcons.Close,
                contentDescription = "Cerrar",
                tint = L4DColors.TextSecondary,
                modifier = Modifier
                    .size(20.dp)
                    .clickable(onClick = onDismiss)
                    .pointerHoverIcon(PointerIcon.Hand),
            )
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = "Compatible con: $loaderSummary  •  MC $versionSummary",
            color = L4DColors.TextSecondary,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(thickness = 1.dp, color = L4DColors.Border)
        Spacer(Modifier.height(12.dp))

        if (modal.compatibleInstances.isEmpty()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(2.dp))
                    .background(L4DColors.InputBg)
                    .border(1.dp, L4DColors.Border, RoundedCornerShape(2.dp))
                    .padding(16.dp),
            ) {
                Text(
                    text = if (modal.totalInstanceCount == 0) {
                        "NO TIENES INSTANCIAS CREADAS"
                    } else {
                        "NINGUNA INSTANCIA ES COMPATIBLE"
                    },
                    color = L4DColors.AccentBright,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.2.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Este recurso requiere $loaderSummary para Minecraft $versionSummary. Crea una instancia con estos requisitos para instalarlo.",
                    color = L4DColors.TextSecondary,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    L4DButton(
                        text = "Cancelar",
                        variant = L4DButtonVariant.Secondary,
                        onClick = onDismiss,
                    )
                    L4DButton(
                        text = "Crear instancia compatible",
                        icon = L4DIcons.Add,
                        variant = L4DButtonVariant.Primary,
                        onClick = onCreateCompatible,
                    )
                }
            }
        } else {
            Text(
                text = "ELIGE UNA INSTANCIA COMPATIBLE (${modal.compatibleInstances.size})",
                color = L4DColors.TextSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.3.sp,
            )
            Spacer(Modifier.height(8.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
            ) {
                items(modal.compatibleInstances, key = { it.id }) { instance ->
                    val loaderLabel = ClientType.fromName(instance.clientFilter).displayName
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(2.dp))
                            .background(L4DColors.InputBg)
                            .border(1.dp, L4DColors.Border, RoundedCornerShape(2.dp))
                            .clickable { onSelectInstance(instance) }
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Image(
                                painter = painterResource(drawableForInstanceIcon(instance.iconKey)),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(2.dp)),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = instance.instanceName,
                                    color = L4DColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "MC ${instance.version}  •  $loaderLabel",
                                    color = L4DColors.TextSecondary,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                        }
                        L4DButton(
                            text = "Instalar",
                            icon = L4DIcons.Download,
                            variant = L4DButtonVariant.Primary,
                            onClick = { onSelectInstance(instance) },
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                L4DButton(
                    text = "Crear otra instancia",
                    icon = L4DIcons.Add,
                    variant = L4DButtonVariant.Ghost,
                    onClick = onCreateCompatible,
                )
                L4DButton(
                    text = "Cancelar",
                    variant = L4DButtonVariant.Secondary,
                    onClick = onDismiss,
                )
            }
        }
    }
}

@Composable
private fun CreateModpackInstanceModal(
    modal: InstallModalState.CreateModpackInstance,
    onNameChange: (String) -> Unit,
    onIconSelect: (String) -> Unit,
    onSelectMcVersion: (String) -> Unit,
    onSelectRelease: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val style = L4DTheme.style
    val modalShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
    val boxShape = RoundedCornerShape(style.inputCornerRadiusDp.dp)
    val loaderSummary = when {
        modal.loadingLoaderVersion -> "${modal.loader.displayName} (${tr("common.loading")})"
        modal.loaderVersion.isNotBlank() -> "${modal.loader.displayName} ${modal.loaderVersion}"
        else -> modal.loader.displayName
    }

    val mcOptions = modal.availableMcVersions.ifEmpty {
        listOf(modal.minecraftVersion.ifBlank { "1.21.4" })
    }
    val releaseLabels = modal.availableReleasesForMc.map { rel ->
        val sizePart = if (rel.sizeBytes > 0L) {
            " • ${com.moddy.moddylauncher.core.util.ByteFormatter.format(rel.sizeBytes)}"
        } else {
            ""
        }
        "${rel.versionName} (${rel.loader.displayName}$sizePart)"
    }
    val selectedReleaseIndex = modal.availableReleasesForMc
        .indexOfFirst { it.versionId == modal.selectedRelease?.versionId }
        .coerceAtLeast(0)
    val selectedReleaseLabel = releaseLabels.getOrNull(selectedReleaseIndex).orEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(modalShape)
            .background(L4DColors.PanelBg)
            .border(1.dp, L4DColors.Accent.copy(alpha = 0.8f), modalShape)
            .padding(20.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                RemoteResourceLogo(
                    url = modal.modpack.iconUrl,
                    fallbackLetter = modal.modpack.title,
                    modifier = Modifier.size(44.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("modpack.modal_badge").uppercase(),
                        color = L4DColors.AccentBright,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.4.sp,
                    )
                    Text(
                        text = modal.modpack.title,
                        color = L4DColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(
                imageVector = L4DIcons.Close,
                contentDescription = tr("common.close"),
                tint = L4DColors.TextSecondary,
                modifier = Modifier
                    .size(20.dp)
                    .clickable(enabled = !modal.creating, onClick = onDismiss)
                    .pointerHoverIcon(if (modal.creating) PointerIcon.Default else PointerIcon.Hand),
            )
        }

        Spacer(Modifier.height(14.dp))

        // Minecraft Version & Modpack Release Selectors
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            L4DDropdown(
                label = tr("modpack.mc_version_label"),
                options = mcOptions,
                selectedOption = modal.minecraftVersion.ifBlank { mcOptions.first() },
                onSelect = onSelectMcVersion,
                enabled = !modal.creating && mcOptions.size > 1,
                modifier = Modifier.weight(0.9f),
            )
            if (releaseLabels.isNotEmpty()) {
                L4DDropdown(
                    label = tr("modpack.release_label"),
                    options = releaseLabels,
                    selectedOption = selectedReleaseLabel,
                    onSelect = { chosenLabel ->
                        val idx = releaseLabels.indexOf(chosenLabel)
                        modal.availableReleasesForMc.getOrNull(idx)?.let { rel ->
                            onSelectRelease(rel.versionId)
                        }
                    },
                    enabled = !modal.creating && releaseLabels.size > 1,
                    modifier = Modifier.weight(1.4f),
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Resolved loader summary bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .clip(boxShape)
                .background(L4DColors.InputBg)
                .border(1.dp, L4DColors.Border, boxShape)
                .padding(horizontal = 12.dp, vertical = 9.dp),
        ) {
            Text(
                text = tr("modpack.detected_loader"),
                color = L4DColors.TextSecondary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = loaderSummary,
                color = L4DColors.AccentBright,
                fontSize = 12.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.height(12.dp))

        L4DTextField(
            value = modal.instanceName,
            onValueChange = onNameChange,
            label = tr("modpack.instance_name_label"),
            placeholder = modal.modpack.title,
            enabled = !modal.creating,
        )

        Spacer(Modifier.height(10.dp))

        InstanceIconPicker(
            selectedKey = modal.iconKey,
            onSelect = { if (!modal.creating) onIconSelect(it) },
            previewSize = 52.dp,
            enabled = !modal.creating,
        )

        if (!modal.error.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = modal.error,
                color = L4DColors.DangerBright,
                fontSize = 11.sp,
            )
        }

        if (modal.creating) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                color = L4DColors.Accent,
                trackColor = L4DColors.SurfaceElevated,
                modifier = Modifier.fillMaxWidth().height(3.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = tr("modpack.creating_progress"),
                color = L4DColors.TextSecondary,
                fontSize = 11.sp,
            )
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
            L4DButton(
                text = tr("common.cancel"),
                variant = L4DButtonVariant.Secondary,
                enabled = !modal.creating,
                onClick = onDismiss,
            )
            L4DButton(
                text = if (modal.creating) tr("modpack.installing") else tr("modpack.create_install"),
                icon = L4DIcons.Download,
                variant = L4DButtonVariant.Primary,
                enabled = !modal.creating && !modal.loadingLoaderVersion,
                onClick = onConfirm,
            )
        }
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
