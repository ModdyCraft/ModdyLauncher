package com.moddy.moddylauncher.presentation.shell

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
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
import com.moddy.moddylauncher.presentation.components.ModdyBadge
import com.moddy.moddylauncher.presentation.components.ModdyButton
import com.moddy.moddylauncher.presentation.components.ModdyButtonVariant
import com.moddy.moddylauncher.presentation.components.ModdyDropdown
import com.moddy.moddylauncher.presentation.components.ModdyIcons
import com.moddy.moddylauncher.presentation.components.ModdyTextField
import com.moddy.moddylauncher.presentation.components.InstanceIconImage
import com.moddy.moddylauncher.presentation.components.loaderAccentColor
import com.moddy.moddylauncher.presentation.home.InstanceSortMode
import com.moddy.moddylauncher.presentation.home.InstanceStatusFilter
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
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
fun LibraryScreen(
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
    recentWorlds: List<com.moddy.moddylauncher.domain.model.RecentWorldInfo> = emptyList(),
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 18.dp),
    ) {
        // 1. Continue Strip (Modrinth-style recently played worlds with instant Play)
        if (recentWorlds.isNotEmpty()) {
            Text(
                text = tr("home.continue_section").uppercase(),
                color = ModdyColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(recentWorlds.take(6), key = { "${it.instanceId}_${it.worldFolderName}" }) { world ->
                    val cardShape = RoundedCornerShape(10.dp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .width(290.dp)
                            .clip(cardShape)
                            .background(ModdyColors.PanelBg)
                            .border(1.dp, ModdyColors.Border, cardShape)
                            .clickable { onOpenInstanceDetail(world.instanceId) }
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(ModdyColors.InputBg),
                        ) {
                            if (!world.worldIconPath.isNullOrBlank()) {
                                com.moddy.moddylauncher.presentation.components.LocalFileBitmap(
                                    filePath = world.worldIconPath,
                                    modifier = Modifier.fillMaxSize(),
                                    fallback = {
                                        InstanceIconImage(
                                            iconKey = world.instanceIconKey,
                                            contentDescription = world.instanceName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    },
                                )
                            } else {
                                InstanceIconImage(
                                    iconKey = world.instanceIconKey,
                                    contentDescription = world.instanceName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = world.worldDisplayName,
                                color = ModdyColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${world.instanceName} \u2022 ${world.minecraftVersion}",
                                color = ModdyColors.TextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        ModdyButton(
                            text = "",
                            icon = ModdyIcons.Play,
                            variant = ModdyButtonVariant.Primary,
                            enabled = !isDownloading,
                            onClick = { onLaunchInstance(world.instanceId) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
        }

        // 2. Header Row: Library title + count + primary CTAs
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f).padding(end = 12.dp),
            ) {
                Text(
                    text = tr("epic.nav_library"),
                    color = ModdyColors.TextPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = "$allInstancesCount",
                    color = ModdyColors.TextSecondary,
                    fontSize = 15.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(bottom = 3.dp),
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ModdyButton(
                    text = tr("playhub.import_mrpack"),
                    icon = ModdyIcons.Upload,
                    variant = ModdyButtonVariant.Secondary,
                    enabled = !isDownloading,
                    onClick = onImportMrpack,
                )
                ModdyButton(
                    text = tr("playhub.new_instance"),
                    icon = ModdyIcons.Add,
                    variant = ModdyButtonVariant.Primary,
                    onClick = onCreateNew,
                )
            }
        }

        if (!statusMessage.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            val isError = statusMessage.contains("fail", ignoreCase = true) ||
                statusMessage.contains("error", ignoreCase = true) ||
                statusMessage.contains("incomplete", ignoreCase = true) ||
                statusMessage.contains("close", ignoreCase = true)
            val tint = if (isError) ModdyColors.DangerBright else ModdyColors.StatusReady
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
                    imageVector = if (isError) ModdyIcons.Warning else ModdyIcons.Check,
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
                        .background(ModdyColors.PanelBg)
                        .border(1.dp, ModdyColors.Border, shape)
                        .padding(32.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = ModdyIcons.Library,
                            contentDescription = null,
                            tint = ModdyColors.TextDim,
                            modifier = Modifier.size(40.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = tr("playhub.empty_instances"),
                            color = ModdyColors.TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = tr("hero.no_instances_desc"),
                            color = ModdyColors.TextSecondary,
                            fontSize = 13.sp,
                        )
                        Spacer(Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ModdyButton(
                                text = tr("hero.create_first"),
                                icon = ModdyIcons.Add,
                                variant = ModdyButtonVariant.Primary,
                                onClick = onCreateNew,
                            )
                            ModdyButton(
                                text = tr("playhub.import_mrpack"),
                                icon = ModdyIcons.Upload,
                                variant = ModdyButtonVariant.Secondary,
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
                        .background(ModdyColors.PanelBg)
                        .border(1.dp, ModdyColors.Border, shape)
                        .padding(28.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = ModdyIcons.Search,
                            contentDescription = null,
                            tint = ModdyColors.TextDim,
                            modifier = Modifier.size(32.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = tr("playhub.no_matches"),
                            color = ModdyColors.TextSecondary,
                            fontSize = 13.5.sp,
                        )
                        Spacer(Modifier.height(12.dp))
                        ModdyButton(
                            text = tr("playhub.clear_search"),
                            variant = ModdyButtonVariant.Secondary,
                            onClick = onClearFilters,
                        )
                    }
                }
            }

            viewMode == InstanceViewMode.GRID -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 192.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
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
    val chipShape = RoundedCornerShape(ModdyTheme.style.buttonCornerRadiusDp.coerceIn(6f, 10f).dp)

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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            ModdyTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                label = "",
                placeholder = tr("playhub.search_placeholder"),
                modifier = Modifier.weight(1.4f),
            )

            ModdyDropdown(
                label = "",
                options = listOf(allLabel) + availableVersions,
                selectedOption = versionFilter ?: allLabel,
                onSelect = { chosen -> onVersionFilterChange(if (chosen == allLabel) null else chosen) },
                modifier = Modifier.width(135.dp),
            )

            ModdyDropdown(
                label = "",
                options = statusLabels.values.toList(),
                selectedOption = statusLabels[statusFilter] ?: allLabel,
                onSelect = { chosen ->
                    statusLabels.entries.firstOrNull { it.value == chosen }?.let { onStatusFilterChange(it.key) }
                },
                modifier = Modifier.width(135.dp),
            )

            ModdyDropdown(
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
                    .background(ModdyColors.PanelBg)
                    .border(1.dp, ModdyColors.Border, chipShape)
                    .padding(3.dp),
            ) {
                listOf(
                    InstanceViewMode.GRID to ModdyIcons.ViewGrid,
                    InstanceViewMode.LIST to ModdyIcons.ViewList,
                ).forEach { (mode, icon) ->
                    val active = viewMode == mode
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (active) ModdyColors.SurfaceHover else Color.Transparent)
                            .clickable { onChangeViewMode(mode) }
                            .pointerHoverIcon(PointerIcon.Hand),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = mode.name,
                            tint = if (active) ModdyColors.AccentBright else ModdyColors.TextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        // Loader Filter Pills
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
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
                val accent = if (loader == null) ModdyColors.AccentBright else loaderAccentColor(loader)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (active) accent.copy(alpha = 0.18f) else ModdyColors.PanelBg)
                        .border(1.dp, if (active) accent else ModdyColors.Border, RoundedCornerShape(16.dp))
                        .clickable { onLoaderFilterChange(loader) }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = title,
                        color = if (active) accent else ModdyColors.TextSecondary,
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
    val cardShape = RoundedCornerShape(ModdyTheme.style.buttonCornerRadiusDp.coerceIn(6f, 10f).dp)

    Column(
        modifier = modifier
            .clip(cardShape)
            .background(if (hovered) ModdyColors.SurfaceElevated else ModdyColors.PanelBg)
            .border(
                width = 1.dp,
                color = if (hovered || isRunning) ModdyColors.BorderStrong else ModdyColors.Border,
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
                .background(ModdyColors.SurfaceElevated),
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
                                ModdyColors.Background.copy(alpha = 0.20f),
                                Color.Transparent,
                                ModdyColors.Background.copy(alpha = 0.85f),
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
                ModdyBadge(text = instance.version, accentColor = ModdyColors.Info)
                if (isRunning) {
                    ModdyBadge(text = tr("common.running"), accentColor = ModdyColors.StatusReady)
                }
            }

            // Hover quick-launch CTA overlay (bottom of artwork)
            if (hovered || isThisDownloading) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(10.dp),
                ) {
                    ModdyButton(
                        text = when {
                            isRunning -> tr("instance.tab_console")
                            isThisDownloading -> "${(downloadProgress * 100).toInt()}%"
                            isReady -> tr("hero.launch")
                            else -> tr("common.install")
                        },
                        icon = if (isRunning) ModdyIcons.Terminal else if (isReady) ModdyIcons.Play else ModdyIcons.Download,
                        variant = ModdyButtonVariant.Primary,
                        enabled = !isAnyDownloading || isRunning,
                        onClick = onLaunch,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        if (isThisDownloading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(ModdyColors.InputBg),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(downloadProgress.coerceIn(0.05f, 1f))
                        .background(ModdyColors.AccentBright),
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
                    color = ModdyColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box {
                    Icon(
                        imageVector = ModdyIcons.MoreVert,
                        contentDescription = "Actions",
                        tint = ModdyColors.TextSecondary,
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
                ModdyBadge(text = loader.displayName, accentColor = loaderAccentColor(loader))
                Text(
                    text = when {
                        isRunning -> tr("common.running")
                        (playStats?.playTimeSeconds ?: 0L) > 0L -> PlaytimeFormatter.format(playStats!!.playTimeSeconds)
                        isReady -> tr("common.ready")
                        else -> tr("common.not_downloaded")
                    },
                    color = if (isRunning || isReady) ModdyColors.TextSecondary else ModdyColors.TextDim,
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
                    ModdyButton(
                        text = tr("common.delete"),
                        variant = ModdyButtonVariant.Danger,
                        onClick = onConfirmDelete,
                        modifier = Modifier.weight(1f),
                    )
                    ModdyButton(
                        text = tr("common.no"),
                        variant = ModdyButtonVariant.Secondary,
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
    val rowShape = RoundedCornerShape(ModdyTheme.style.buttonCornerRadiusDp.coerceIn(6f, 10f).dp)

    val lastTouch = playStats?.lastPlayedEpochMillis?.takeIf { it > 0L } ?: diskSummary?.lastUsedMillis ?: 0L
    val metaText = buildList {
        if ((playStats?.playTimeSeconds ?: 0L) > 0L) add(PlaytimeFormatter.format(playStats!!.playTimeSeconds))
        if (diskSummary != null && diskSummary.totalSizeBytes > 0L) add(ByteFormatter.format(diskSummary.totalSizeBytes))
        if (diskSummary != null && diskSummary.modCount > 0) add("${diskSummary.modCount} mods")
        if (lastTouch > 0L) add(SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(lastTouch)))
    }.joinToString("  \u2022  ")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(if (hovered) ModdyColors.SurfaceHover else ModdyColors.PanelBg)
            .border(1.dp, if (hovered) ModdyColors.BorderStrong else ModdyColors.Border, rowShape)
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
                    .border(1.dp, ModdyColors.Border, RoundedCornerShape(6.dp)),
            )

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Text(
                        text = instance.instanceName,
                        color = ModdyColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    ModdyBadge(text = "MC ${instance.version}", accentColor = ModdyColors.Info)
                    ModdyBadge(text = loader.displayName, accentColor = loaderAccentColor(loader))
                    if (isRunning) {
                        ModdyBadge(text = tr("common.running"), accentColor = ModdyColors.StatusReady)
                    } else if (!isReady && !isThisDownloading) {
                        ModdyBadge(text = tr("common.not_downloaded"), accentColor = ModdyColors.TextDim)
                    }
                }
                if (metaText.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = metaText,
                        color = ModdyColors.TextSecondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (isConfirmingDelete) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ModdyButton(
                        text = tr("common.delete"),
                        variant = ModdyButtonVariant.Danger,
                        onClick = onConfirmDelete,
                    )
                    ModdyButton(
                        text = tr("common.no"),
                        variant = ModdyButtonVariant.Secondary,
                        onClick = onCancelDelete,
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ModdyButton(
                        text = when {
                            isRunning -> tr("common.running")
                            isThisDownloading -> "${(downloadProgress * 100).toInt()}%"
                            isReady -> tr("hero.launch")
                            else -> tr("common.install")
                        },
                        icon = if (isRunning) ModdyIcons.Terminal else if (isReady) ModdyIcons.Play else ModdyIcons.Download,
                        variant = if (isReady && !isRunning) ModdyButtonVariant.Primary else ModdyButtonVariant.Secondary,
                        enabled = !isAnyDownloading && !isRunning,
                        onClick = onLaunch,
                    )
                    Box {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(ModdyColors.SurfaceElevated)
                                .border(1.dp, ModdyColors.Border, RoundedCornerShape(6.dp))
                                .clickable { menuOpen = true }
                                .pointerHoverIcon(PointerIcon.Hand),
                        ) {
                            Icon(
                                imageVector = ModdyIcons.MoreVert,
                                contentDescription = "More actions",
                                tint = ModdyColors.TextSecondary,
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
                    .background(ModdyColors.InputBg),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(downloadProgress.coerceIn(0.05f, 1f))
                        .background(ModdyColors.AccentBright),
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
            .background(ModdyColors.SurfaceElevated)
            .border(1.dp, ModdyColors.BorderStrong),
    ) {
        DropdownMenuItem(
            text = { Text(tr("playhub.ctx_manage"), color = ModdyColors.TextPrimary, fontSize = 12.5.sp) },
            onClick = { onDismiss(); onOpenDetail() },
        )
        if (!isAnyDownloading && !isRunning) {
            DropdownMenuItem(
                text = {
                    Text(
                        if (isReady) tr("hero.launch") else tr("playhub.ctx_download_play"),
                        color = ModdyColors.AccentBright,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                onClick = { onDismiss(); onLaunch() },
            )
            if (!isReady) {
                DropdownMenuItem(
                    text = { Text(tr("playhub.repair_download"), color = ModdyColors.TextPrimary, fontSize = 12.5.sp) },
                    onClick = { onDismiss(); onPrepare() },
                )
            }
        }
        DropdownMenuItem(
            text = { Text(tr("playhub.ctx_duplicate"), color = ModdyColors.TextPrimary, fontSize = 12.5.sp) },
            onClick = { onDismiss(); onDuplicate() },
        )
        if (!isRunning) {
            HorizontalDivider(color = ModdyColors.Border)
            DropdownMenuItem(
                text = { Text(tr("playhub.ctx_delete"), color = ModdyColors.DangerBright, fontSize = 12.5.sp) },
                onClick = { onDismiss(); onRequestDelete() },
            )
        }
    }
}
