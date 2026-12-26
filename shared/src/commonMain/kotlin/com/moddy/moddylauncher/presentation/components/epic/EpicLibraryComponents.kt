package com.moddy.moddylauncher.presentation.components.epic

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.core.util.ByteFormatter
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.InstanceDiskSummary
import com.moddy.moddylauncher.domain.model.InstancePlayStats
import com.moddy.moddylauncher.domain.model.InstanceViewMode
import com.moddy.moddylauncher.domain.usecase.PlaytimeFormatter
import com.moddy.moddylauncher.presentation.components.L4DBadge
import com.moddy.moddylauncher.presentation.components.L4DButton
import com.moddy.moddylauncher.presentation.components.L4DButtonVariant
import com.moddy.moddylauncher.presentation.components.L4DDropdown
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.components.L4DTextField
import com.moddy.moddylauncher.presentation.components.InstanceIconImage
import com.moddy.moddylauncher.presentation.components.loaderAccentColor
import com.moddy.moddylauncher.presentation.home.InstanceSortMode
import com.moddy.moddylauncher.presentation.home.InstanceStatusFilter
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.L4DTheme
import com.moddy.moddylauncher.presentation.theme.tr
import org.jetbrains.compose.resources.painterResource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Epic Games Launcher Library Screen:
 * - FilterBar (search, Grid/List toggle, Loader, MC Version, Status, Sort, + New Instance, Import .mrpack)
 * - Tall vertical poster cards in Grid view with hover quick-actions (`Launch`, `...` menu)
 * - Clean horizontal rows in List view
 */
@Composable
fun EpicLibraryScreen(
    allInstancesCount: Int,
    instances: List<InstanceData>,
    availableVersions: List<String>,
    searchQuery: String,
    loaderFilter: ClientType?,
    versionFilter: String?,
    statusFilter: InstanceStatusFilter,
    sortMode: InstanceSortMode,
    viewMode: InstanceViewMode,
    readyIds: Set<Int>,
    diskSummaries: Map<Int, InstanceDiskSummary>,
    playStats: Map<Int, InstancePlayStats>,
    runningInstanceId: Int?,
    pendingDeleteId: Int?,
    isDownloading: Boolean,
    downloadingInstanceId: Int?,
    downloadProgress: Float,
    statusMessage: String?,
    onSearchQueryChange: (String) -> Unit,
    onLoaderFilterChange: (ClientType?) -> Unit,
    onVersionFilterChange: (String?) -> Unit,
    onStatusFilterChange: (InstanceStatusFilter) -> Unit,
    onSortModeChange: (InstanceSortMode) -> Unit,
    onClearFilters: () -> Unit,
    onChangeViewMode: (InstanceViewMode) -> Unit,
    onOpenInstanceDetail: (Int) -> Unit,
    onLaunchInstance: (Int) -> Unit,
    onPrepareInstance: (Int) -> Unit,
    onDuplicateInstance: (Int) -> Unit,
    onRequestDelete: (Int) -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: (Int) -> Unit,
    onCreateNew: () -> Unit,
    onImportMrpack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val windowLayout = com.moddy.moddylauncher.presentation.theme.LocalWindowLayout.current
    val isCompact = windowLayout.isCompact
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(
                horizontal = if (isCompact) 14.dp else 28.dp,
                vertical = if (isCompact) 12.dp else 20.dp,
            ),
    ) {
        // Header Row: Library title + count + primary CTAs
        if (isCompact) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = tr("epic.nav_library"),
                        color = L4DColors.TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "$allInstancesCount",
                        color = L4DColors.TextSecondary,
                        fontSize = 14.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    L4DButton(
                        text = tr("playhub.import_mrpack"),
                        icon = L4DIcons.Upload,
                        variant = L4DButtonVariant.Secondary,
                        enabled = !isDownloading,
                        onClick = onImportMrpack,
                        modifier = Modifier.weight(1f),
                    )
                    L4DButton(
                        text = tr("playhub.new_instance"),
                        icon = L4DIcons.Add,
                        variant = L4DButtonVariant.Primary,
                        onClick = onCreateNew,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = tr("epic.nav_library"),
                        color = L4DColors.TextPrimary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "$allInstancesCount",
                        color = L4DColors.TextSecondary,
                        fontSize = 15.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    L4DButton(
                        text = tr("playhub.import_mrpack"),
                        icon = L4DIcons.Upload,
                        variant = L4DButtonVariant.Secondary,
                        enabled = !isDownloading,
                        onClick = onImportMrpack,
                    )
                    L4DButton(
                        text = tr("playhub.new_instance"),
                        icon = L4DIcons.Add,
                        variant = L4DButtonVariant.Primary,
                        onClick = onCreateNew,
                    )
                }
            }
        }

        if (!statusMessage.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            val isError = statusMessage.contains("fail", ignoreCase = true) ||
                statusMessage.contains("error", ignoreCase = true) ||
                statusMessage.contains("incomplete", ignoreCase = true) ||
                statusMessage.contains("close", ignoreCase = true)
            val tint = if (isError) L4DColors.DangerBright else L4DColors.StatusReady
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(tint.copy(alpha = 0.12f))
                    .border(1.dp, tint.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = if (isError) L4DIcons.Warning else L4DIcons.Check,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = statusMessage,
                    color = tint,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // Reusable Epic FilterBar
        if (allInstancesCount > 0) {
            FilterBar(
                searchQuery = searchQuery,
                loaderFilter = loaderFilter,
                versionFilter = versionFilter,
                availableVersions = availableVersions,
                statusFilter = statusFilter,
                sortMode = sortMode,
                viewMode = viewMode,
                onSearchQueryChange = onSearchQueryChange,
                onLoaderFilterChange = onLoaderFilterChange,
                onVersionFilterChange = onVersionFilterChange,
                onStatusFilterChange = onStatusFilterChange,
                onSortModeChange = onSortModeChange,
                onChangeViewMode = onChangeViewMode,
            )
            Spacer(Modifier.height(16.dp))
        }

        // Library Content: Empty / No Matches / Poster Grid / Scannable List
        when {
            allInstancesCount == 0 -> {
                val shape = RoundedCornerShape(10.dp)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(shape)
                        .background(L4DColors.PanelBg)
                        .border(1.dp, L4DColors.Border, shape)
                        .padding(32.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = L4DIcons.Library,
                            contentDescription = null,
                            tint = L4DColors.TextDim,
                            modifier = Modifier.size(40.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = tr("playhub.empty_instances"),
                            color = L4DColors.TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = tr("hero.no_instances_desc"),
                            color = L4DColors.TextSecondary,
                            fontSize = 13.sp,
                        )
                        Spacer(Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            L4DButton(
                                text = tr("hero.create_first"),
                                icon = L4DIcons.Add,
                                variant = L4DButtonVariant.Primary,
                                onClick = onCreateNew,
                            )
                            L4DButton(
                                text = tr("playhub.import_mrpack"),
                                icon = L4DIcons.Upload,
                                variant = L4DButtonVariant.Secondary,
                                onClick = onImportMrpack,
                            )
                        }
                    }
                }
            }

            instances.isEmpty() -> {
                val shape = RoundedCornerShape(10.dp)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(shape)
                        .background(L4DColors.PanelBg)
                        .border(1.dp, L4DColors.Border, shape)
                        .padding(28.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = L4DIcons.Search,
                            contentDescription = null,
                            tint = L4DColors.TextDim,
                            modifier = Modifier.size(32.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = tr("playhub.no_matches"),
                            color = L4DColors.TextSecondary,
                            fontSize = 13.5.sp,
                        )
                        Spacer(Modifier.height(12.dp))
                        L4DButton(
                            text = tr("playhub.clear_search"),
                            variant = L4DButtonVariant.Secondary,
                            onClick = onClearFilters,
                        )
                    }
                }
            }

            viewMode == InstanceViewMode.GRID -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = if (isCompact) 152.dp else 192.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (isCompact) 10.dp else 16.dp),
                    verticalArrangement = Arrangement.spacedBy(if (isCompact) 12.dp else 18.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    items(instances, key = { it.id }) { inst ->
                        val isReady = inst.id in readyIds
                        val isRunning = inst.id == runningInstanceId
                        val thisDl = isDownloading && downloadingInstanceId == inst.id
                        InstancePosterCard(
                            instance = inst,
                            playStats = playStats[inst.id],
                            isReady = isReady,
                            isRunning = isRunning,
                            isThisDownloading = thisDl,
                            downloadProgress = if (thisDl) downloadProgress else 0f,
                            isAnyDownloading = isDownloading,
                            isConfirmingDelete = inst.id == pendingDeleteId,
                            onOpenDetail = { onOpenInstanceDetail(inst.id) },
                            onLaunch = { onLaunchInstance(inst.id) },
                            onPrepare = { onPrepareInstance(inst.id) },
                            onDuplicate = { onDuplicateInstance(inst.id) },
                            onRequestDelete = { onRequestDelete(inst.id) },
                            onCancelDelete = onCancelDelete,
                            onConfirmDelete = { onConfirmDelete(inst.id) },
                        )
                    }
                }
            }

            else -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    items(instances, key = { it.id }) { inst ->
                        val isReady = inst.id in readyIds
                        val isRunning = inst.id == runningInstanceId
                        val thisDl = isDownloading && downloadingInstanceId == inst.id
                        InstanceRowItem(
                            instance = inst,
                            diskSummary = diskSummaries[inst.id],
                            playStats = playStats[inst.id],
                            isReady = isReady,
                            isRunning = isRunning,
                            isThisDownloading = thisDl,
                            downloadProgress = if (thisDl) downloadProgress else 0f,
                            isAnyDownloading = isDownloading,
                            isConfirmingDelete = inst.id == pendingDeleteId,
                            onOpenDetail = { onOpenInstanceDetail(inst.id) },
                            onLaunch = { onLaunchInstance(inst.id) },
                            onPrepare = { onPrepareInstance(inst.id) },
                            onDuplicate = { onDuplicateInstance(inst.id) },
                            onRequestDelete = { onRequestDelete(inst.id) },
                            onCancelDelete = onCancelDelete,
                            onConfirmDelete = { onConfirmDelete(inst.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FilterBar(
    searchQuery: String,
    loaderFilter: ClientType?,
    versionFilter: String?,
    availableVersions: List<String>,
    statusFilter: InstanceStatusFilter,
    sortMode: InstanceSortMode,
    viewMode: InstanceViewMode,
    onSearchQueryChange: (String) -> Unit,
    onLoaderFilterChange: (ClientType?) -> Unit,
    onVersionFilterChange: (String?) -> Unit,
    onStatusFilterChange: (InstanceStatusFilter) -> Unit,
    onSortModeChange: (InstanceSortMode) -> Unit,
    onChangeViewMode: (InstanceViewMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val allLabel = tr("common.all")
    val chipShape = RoundedCornerShape(L4DTheme.style.buttonCornerRadiusDp.coerceIn(6f, 10f).dp)
    val windowLayout = com.moddy.moddylauncher.presentation.theme.LocalWindowLayout.current

    val sortLabels = mapOf(
        InstanceSortMode.RECENT to tr("playhub.sort_recent"),
        InstanceSortMode.NAME to tr("playhub.sort_name"),
        InstanceSortMode.CREATED to tr("epic.sort_created"),
        InstanceSortMode.PLAYTIME to tr("playhub.sort_playtime"),
    )
    val statusLabels = mapOf(
        InstanceStatusFilter.ALL to tr("common.all"),
        InstanceStatusFilter.INSTALLED to tr("epic.filter_installed"),
        InstanceStatusFilter.RUNNING to tr("common.running"),
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = modifier.fillMaxWidth()) {
        if (windowLayout.isNarrow) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                L4DTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    label = "",
                    placeholder = tr("playhub.search_placeholder"),
                    modifier = Modifier.weight(1f),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .clip(chipShape)
                        .background(L4DColors.PanelBg)
                        .border(1.dp, L4DColors.Border, chipShape)
                        .padding(3.dp),
                ) {
                    listOf(
                        InstanceViewMode.GRID to L4DIcons.ViewGrid,
                        InstanceViewMode.LIST to L4DIcons.ViewList,
                    ).forEach { (mode, icon) ->
                        val active = viewMode == mode
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(if (active) L4DColors.SurfaceHover else Color.Transparent)
                                .clickable { onChangeViewMode(mode) }
                                .pointerHoverIcon(PointerIcon.Hand),
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = mode.name,
                                tint = if (active) L4DColors.AccentBright else L4DColors.TextSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                L4DDropdown(
                    label = "",
                    options = listOf(allLabel) + availableVersions,
                    selectedOption = versionFilter ?: allLabel,
                    onSelect = { chosen -> onVersionFilterChange(if (chosen == allLabel) null else chosen) },
                    modifier = Modifier.width(126.dp),
                )
                L4DDropdown(
                    label = "",
                    options = statusLabels.values.toList(),
                    selectedOption = statusLabels[statusFilter] ?: allLabel,
                    onSelect = { chosen ->
                        statusLabels.entries.firstOrNull { it.value == chosen }?.let { onStatusFilterChange(it.key) }
                    },
                    modifier = Modifier.width(126.dp),
                )
                L4DDropdown(
                    label = "",
                    options = sortLabels.values.toList(),
                    selectedOption = sortLabels[sortMode] ?: tr("playhub.sort_recent"),
                    onSelect = { chosen ->
                        sortLabels.entries.firstOrNull { it.value == chosen }?.let { onSortModeChange(it.key) }
                    },
                    modifier = Modifier.width(136.dp),
                )
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                L4DTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    label = "",
                    placeholder = tr("playhub.search_placeholder"),
                    modifier = Modifier.weight(1.4f),
                )

                L4DDropdown(
                    label = "",
                    options = listOf(allLabel) + availableVersions,
                    selectedOption = versionFilter ?: allLabel,
                    onSelect = { chosen -> onVersionFilterChange(if (chosen == allLabel) null else chosen) },
                    modifier = Modifier.width(135.dp),
                )

                L4DDropdown(
                    label = "",
                    options = statusLabels.values.toList(),
                    selectedOption = statusLabels[statusFilter] ?: allLabel,
                    onSelect = { chosen ->
                        statusLabels.entries.firstOrNull { it.value == chosen }?.let { onStatusFilterChange(it.key) }
                    },
                    modifier = Modifier.width(135.dp),
                )

                L4DDropdown(
                    label = "",
                    options = sortLabels.values.toList(),
                    selectedOption = sortLabels[sortMode] ?: tr("playhub.sort_recent"),
                    onSelect = { chosen ->
                        sortLabels.entries.firstOrNull { it.value == chosen }?.let { onSortModeChange(it.key) }
                    },
                    modifier = Modifier.width(145.dp),
                )

                // Grid / List Toggle
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .clip(chipShape)
                        .background(L4DColors.PanelBg)
                        .border(1.dp, L4DColors.Border, chipShape)
                        .padding(3.dp),
                ) {
                    listOf(
                        InstanceViewMode.GRID to L4DIcons.ViewGrid,
                        InstanceViewMode.LIST to L4DIcons.ViewList,
                    ).forEach { (mode, icon) ->
                        val active = viewMode == mode
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(if (active) L4DColors.SurfaceHover else Color.Transparent)
                                .clickable { onChangeViewMode(mode) }
                                .pointerHoverIcon(PointerIcon.Hand),
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = mode.name,
                                tint = if (active) L4DColors.AccentBright else L4DColors.TextSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }

        // Loader Filter Pills
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (windowLayout.isNarrow) {
                        Modifier.horizontalScroll(rememberScrollState())
                    } else {
                        Modifier
                    },
                ),
        ) {
            val loaders: List<Pair<ClientType?, String>> = listOf(
                null to allLabel,
                ClientType.vanilla to ClientType.vanilla.displayName,
                ClientType.fabric to ClientType.fabric.displayName,
                ClientType.forge to ClientType.forge.displayName,
                ClientType.neo_forge to ClientType.neo_forge.displayName,
                ClientType.quilt to ClientType.quilt.displayName,
            )
            loaders.forEach { (loader, title) ->
                val active = loader == loaderFilter
                val accent = if (loader == null) L4DColors.AccentBright else loaderAccentColor(loader)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (active) accent.copy(alpha = 0.18f) else L4DColors.PanelBg)
                        .border(1.dp, if (active) accent else L4DColors.Border, RoundedCornerShape(16.dp))
                        .clickable { onLoaderFilterChange(loader) }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = title,
                        color = if (active) accent else L4DColors.TextSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}

/**
 * Epic Games vertical poster card for Minecraft instances with artwork banner,
 * loader & version pills, hover quick-launch button, and `...` contextual menu.
 */
@Composable
fun InstancePosterCard(
    instance: InstanceData,
    playStats: InstancePlayStats?,
    isReady: Boolean,
    isRunning: Boolean,
    isThisDownloading: Boolean,
    downloadProgress: Float,
    isAnyDownloading: Boolean,
    isConfirmingDelete: Boolean = false,
    onOpenDetail: () -> Unit,
    onLaunch: () -> Unit,
    onPrepare: () -> Unit,
    onDuplicate: () -> Unit,
    onRequestDelete: () -> Unit,
    onCancelDelete: () -> Unit = {},
    onConfirmDelete: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var menuOpen by remember { mutableStateOf(false) }
    val loader = ClientType.fromName(instance.clientFilter)
    val cardShape = RoundedCornerShape(L4DTheme.style.buttonCornerRadiusDp.coerceIn(6f, 10f).dp)

    Column(
        modifier = modifier
            .clip(cardShape)
            .background(if (hovered) L4DColors.SurfaceElevated else L4DColors.PanelBg)
            .border(
                width = 1.dp,
                color = if (hovered || isRunning) L4DColors.BorderStrong else L4DColors.Border,
                shape = cardShape,
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onOpenDetail)
            .pointerHoverIcon(PointerIcon.Hand),
    ) {
        // Tall Poster Artwork Top (Epic 3:4 game cover feel)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.86f)
                .background(L4DColors.SurfaceElevated),
        ) {
            InstanceIconImage(
                iconKey = instance.iconKey,
                contentDescription = instance.instanceName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                L4DColors.Background.copy(alpha = 0.20f),
                                Color.Transparent,
                                L4DColors.Background.copy(alpha = 0.85f),
                            ),
                        ),
                    ),
            )

            // Top badges: MC version + running indicator
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
            ) {
                L4DBadge(text = instance.version, accentColor = L4DColors.Info)
                if (isRunning) {
                    L4DBadge(text = tr("common.running"), accentColor = L4DColors.StatusReady)
                }
            }

            // Hover quick-launch CTA overlay (bottom of artwork)
            androidx.compose.animation.AnimatedVisibility(
                visible = hovered || isThisDownloading,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(10.dp),
            ) {
                L4DButton(
                    text = when {
                        isRunning -> tr("common.running")
                        isThisDownloading -> "${(downloadProgress * 100).toInt()}%"
                        isReady -> tr("hero.launch")
                        else -> tr("common.install")
                    },
                    icon = if (isRunning) L4DIcons.Terminal else if (isReady) L4DIcons.Play else L4DIcons.Download,
                    variant = L4DButtonVariant.Primary,
                    enabled = !isAnyDownloading && !isRunning,
                    onClick = onLaunch,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (isThisDownloading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(L4DColors.InputBg),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(downloadProgress.coerceIn(0.05f, 1f))
                        .background(L4DColors.AccentBright),
                )
            }
        }

        // Card Metadata Footer
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = instance.instanceName,
                    color = L4DColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box {
                    Icon(
                        imageVector = L4DIcons.MoreVert,
                        contentDescription = "Actions",
                        tint = L4DColors.TextSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { menuOpen = true }
                            .pointerHoverIcon(PointerIcon.Hand),
                    )
                    InstanceOverflowMenu(
                        expanded = menuOpen,
                        isReady = isReady,
                        isRunning = isRunning,
                        isAnyDownloading = isAnyDownloading,
                        onDismiss = { menuOpen = false },
                        onOpenDetail = onOpenDetail,
                        onLaunch = onLaunch,
                        onPrepare = onPrepare,
                        onDuplicate = onDuplicate,
                        onRequestDelete = onRequestDelete,
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                L4DBadge(text = loader.displayName, accentColor = loaderAccentColor(loader))
                Text(
                    text = when {
                        isRunning -> tr("common.running")
                        (playStats?.playTimeSeconds ?: 0L) > 0L -> PlaytimeFormatter.format(playStats!!.playTimeSeconds)
                        isReady -> tr("common.ready")
                        else -> tr("common.not_downloaded")
                    },
                    color = if (isRunning || isReady) L4DColors.TextSecondary else L4DColors.TextDim,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                )
            }

            if (isConfirmingDelete) {
                Spacer(Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    L4DButton(
                        text = tr("common.delete"),
                        variant = L4DButtonVariant.Danger,
                        onClick = onConfirmDelete,
                        modifier = Modifier.weight(1f),
                    )
                    L4DButton(
                        text = tr("common.no"),
                        variant = L4DButtonVariant.Secondary,
                        onClick = onCancelDelete,
                    )
                }
            }
        }
    }
}

/**
 * Epic Games compact horizontal row for Library List View.
 */
@Composable
fun InstanceRowItem(
    instance: InstanceData,
    diskSummary: InstanceDiskSummary?,
    playStats: InstancePlayStats?,
    isReady: Boolean,
    isRunning: Boolean,
    isThisDownloading: Boolean,
    downloadProgress: Float,
    isAnyDownloading: Boolean,
    isConfirmingDelete: Boolean,
    onOpenDetail: () -> Unit,
    onLaunch: () -> Unit,
    onPrepare: () -> Unit,
    onDuplicate: () -> Unit,
    onRequestDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var menuOpen by remember { mutableStateOf(false) }
    val loader = ClientType.fromName(instance.clientFilter)
    val rowShape = RoundedCornerShape(L4DTheme.style.buttonCornerRadiusDp.coerceIn(6f, 10f).dp)

    val lastTouch = playStats?.lastPlayedEpochMillis?.takeIf { it > 0L } ?: diskSummary?.lastUsedMillis ?: 0L
    val metaText = buildList {
        if ((playStats?.playTimeSeconds ?: 0L) > 0L) add(PlaytimeFormatter.format(playStats!!.playTimeSeconds))
        if (diskSummary != null && diskSummary.totalSizeBytes > 0L) add(ByteFormatter.format(diskSummary.totalSizeBytes))
        if (diskSummary != null && diskSummary.modCount > 0) add("${diskSummary.modCount} mods")
        if (lastTouch > 0L) add(SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(lastTouch)))
    }.joinToString("  •  ")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(if (hovered) L4DColors.SurfaceHover else L4DColors.PanelBg)
            .border(1.dp, if (hovered) L4DColors.BorderStrong else L4DColors.Border, rowShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onOpenDetail)
            .pointerHoverIcon(PointerIcon.Hand),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            InstanceIconImage(
                iconKey = instance.iconKey,
                contentDescription = instance.instanceName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .border(1.dp, L4DColors.Border, RoundedCornerShape(6.dp)),
            )

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Text(
                        text = instance.instanceName,
                        color = L4DColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    L4DBadge(text = "MC ${instance.version}", accentColor = L4DColors.Info)
                    L4DBadge(text = loader.displayName, accentColor = loaderAccentColor(loader))
                    if (isRunning) {
                        L4DBadge(text = tr("common.running"), accentColor = L4DColors.StatusReady)
                    } else if (!isReady && !isThisDownloading) {
                        L4DBadge(text = tr("common.not_downloaded"), accentColor = L4DColors.TextDim)
                    }
                }
                if (metaText.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = metaText,
                        color = L4DColors.TextSecondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (isConfirmingDelete) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    L4DButton(
                        text = tr("common.delete"),
                        variant = L4DButtonVariant.Danger,
                        onClick = onConfirmDelete,
                    )
                    L4DButton(
                        text = tr("common.no"),
                        variant = L4DButtonVariant.Secondary,
                        onClick = onCancelDelete,
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    L4DButton(
                        text = when {
                            isRunning -> tr("common.running")
                            isThisDownloading -> "${(downloadProgress * 100).toInt()}%"
                            isReady -> tr("hero.launch")
                            else -> tr("common.install")
                        },
                        icon = if (isRunning) L4DIcons.Terminal else if (isReady) L4DIcons.Play else L4DIcons.Download,
                        variant = if (isReady && !isRunning) L4DButtonVariant.Primary else L4DButtonVariant.Secondary,
                        enabled = !isAnyDownloading && !isRunning,
                        onClick = onLaunch,
                    )
                    Box {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(L4DColors.SurfaceElevated)
                                .border(1.dp, L4DColors.Border, RoundedCornerShape(6.dp))
                                .clickable { menuOpen = true }
                                .pointerHoverIcon(PointerIcon.Hand),
                        ) {
                            Icon(
                                imageVector = L4DIcons.MoreVert,
                                contentDescription = "More actions",
                                tint = L4DColors.TextSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        InstanceOverflowMenu(
                            expanded = menuOpen,
                            isReady = isReady,
                            isRunning = isRunning,
                            isAnyDownloading = isAnyDownloading,
                            onDismiss = { menuOpen = false },
                            onOpenDetail = onOpenDetail,
                            onLaunch = onLaunch,
                            onPrepare = onPrepare,
                            onDuplicate = onDuplicate,
                            onRequestDelete = onRequestDelete,
                        )
                    }
                }
            }
        }

        if (isThisDownloading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(L4DColors.InputBg),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(downloadProgress.coerceIn(0.05f, 1f))
                        .background(L4DColors.AccentBright),
                )
            }
        }
    }
}

@Composable
private fun InstanceOverflowMenu(
    expanded: Boolean,
    isReady: Boolean,
    isRunning: Boolean,
    isAnyDownloading: Boolean,
    onDismiss: () -> Unit,
    onOpenDetail: () -> Unit,
    onLaunch: () -> Unit,
    onPrepare: () -> Unit,
    onDuplicate: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier
            .background(L4DColors.SurfaceElevated)
            .border(1.dp, L4DColors.BorderStrong),
    ) {
        DropdownMenuItem(
            text = { Text(tr("playhub.ctx_manage"), color = L4DColors.TextPrimary, fontSize = 12.5.sp) },
            onClick = { onDismiss(); onOpenDetail() },
        )
        if (!isAnyDownloading && !isRunning) {
            DropdownMenuItem(
                text = {
                    Text(
                        if (isReady) tr("hero.launch") else tr("playhub.ctx_download_play"),
                        color = L4DColors.AccentBright,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                onClick = { onDismiss(); onLaunch() },
            )
            if (!isReady) {
                DropdownMenuItem(
                    text = { Text(tr("playhub.repair_download"), color = L4DColors.TextPrimary, fontSize = 12.5.sp) },
                    onClick = { onDismiss(); onPrepare() },
                )
            }
        }
        DropdownMenuItem(
            text = { Text(tr("playhub.ctx_duplicate"), color = L4DColors.TextPrimary, fontSize = 12.5.sp) },
            onClick = { onDismiss(); onDuplicate() },
        )
        if (!isRunning) {
            HorizontalDivider(color = L4DColors.Border)
            DropdownMenuItem(
                text = { Text(tr("playhub.ctx_delete"), color = L4DColors.DangerBright, fontSize = 12.5.sp) },
                onClick = { onDismiss(); onRequestDelete() },
            )
        }
    }
}
