package com.moddy.moddylauncher.presentation.components.epic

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.InstancePlayStats
import com.moddy.moddylauncher.domain.model.ModSearchItem
import com.moddy.moddylauncher.domain.model.RecentWorldInfo
import com.moddy.moddylauncher.domain.usecase.PlaytimeFormatter
import com.moddy.moddylauncher.presentation.components.L4DBadge
import com.moddy.moddylauncher.presentation.components.L4DButton
import com.moddy.moddylauncher.presentation.components.L4DButtonVariant
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.components.LocalFileBitmap
import com.moddy.moddylauncher.presentation.components.RemoteResourceLogo
import com.moddy.moddylauncher.presentation.components.InstanceIconImage
import com.moddy.moddylauncher.presentation.components.loaderAccentColor
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.L4DTheme
import com.moddy.moddylauncher.presentation.theme.tr
import org.jetbrains.compose.resources.painterResource

/**
 * Epic Games Launcher Discover / Home Hub:
 * - Widescreen Hero Carousel with right-side vertical instance/modpack switcher
 * - Horizontal scrollable shelves: Recently Played, Quick Launch, Featured Modpacks
 */
@Composable
fun EpicDiscoverHub(
    instances: List<InstanceData>,
    recentWorlds: List<RecentWorldInfo>,
    featuredModpacks: List<ModSearchItem>,
    readyIds: Set<Int>,
    playStats: Map<Int, InstancePlayStats>,
    runningInstanceId: Int?,
    isDownloading: Boolean,
    onLaunchInstance: (Int) -> Unit,
    onOpenInstanceDetail: (Int) -> Unit,
    onCreateInstance: () -> Unit,
    onImportMrpack: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenBrowseModpacks: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val verticalScroll = rememberScrollState()
    var showAllWorlds by remember { androidx.compose.runtime.mutableStateOf(false) }

    val sortedInstances = remember(instances, playStats) {
        instances.sortedByDescending { inst ->
            playStats[inst.id]?.lastPlayedEpochMillis?.takeIf { it > 0L } ?: inst.id.toLong()
        }
    }
    val heroItems = remember(sortedInstances, featuredModpacks) {
        if (sortedInstances.isNotEmpty()) {
            sortedInstances.take(5).map { HeroSlide.LocalInstance(it) }
        } else {
            featuredModpacks.take(5).map { HeroSlide.FeaturedPack(it) }
        }
    }
    val topHeroKey = remember(heroItems) {
        when (val first = heroItems.firstOrNull()) {
            is HeroSlide.LocalInstance -> "inst_${first.instance.id}"
            is HeroSlide.FeaturedPack -> "pack_${first.pack.id}"
            null -> "empty"
        }
    }
    var selectedSlideIdx by remember(topHeroKey, heroItems.size) { mutableIntStateOf(0) }
    val safeIndex = selectedSlideIdx.coerceIn(0, (heroItems.size - 1).coerceAtLeast(0))

    val windowLayout = com.moddy.moddylauncher.presentation.theme.LocalWindowLayout.current
    Column(
        verticalArrangement = Arrangement.spacedBy(if (windowLayout.isCompact) 18.dp else 26.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(verticalScroll)
            .padding(
                horizontal = if (windowLayout.isCompact) 14.dp else 28.dp,
                vertical = if (windowLayout.isCompact) 14.dp else 20.dp,
            ),
    ) {
        // 1. HERO CAROUSEL + VERTICAL MINI-LIST SWITCHER (always defaults to Last Played instance)
        HeroCarousel(
            slides = heroItems,
            selectedIndex = safeIndex,
            onSelectIndex = { selectedSlideIdx = it },
            readyIds = readyIds,
            playStats = playStats,
            runningInstanceId = runningInstanceId,
            isDownloading = isDownloading,
            onLaunchInstance = onLaunchInstance,
            onOpenInstanceDetail = onOpenInstanceDetail,
            onCreateInstance = onCreateInstance,
            onImportMrpack = onImportMrpack,
            onOpenBrowseModpack = onOpenBrowseModpacks,
        )

        // 2. RECENTLY PLAYED WORLDS SHELF (sorted by most recently played, with View All toggle)
        if (recentWorlds.isNotEmpty()) {
            val worldActionLabel = when {
                recentWorlds.size <= 3 -> tr("epic.view_library")
                showAllWorlds -> tr("worlds.show_less")
                else -> tr("worlds.view_all_count", recentWorlds.size)
            }
            DiscoverShelfSection(
                title = tr("epic.shelf_recently_played"),
                actionLabel = worldActionLabel,
                onAction = {
                    if (recentWorlds.size <= 3) {
                        onOpenLibrary()
                    } else {
                        showAllWorlds = !showAllWorlds
                    }
                },
            ) {
                if (showAllWorlds) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        recentWorlds.chunked(3).forEach { rowWorlds ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                rowWorlds.forEach { world ->
                                    RecentWorldShelfCard(
                                        world = world,
                                        enabled = !isDownloading && runningInstanceId != world.instanceId,
                                        onPlay = { onLaunchInstance(world.instanceId) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                repeat(3 - rowWorlds.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        recentWorlds.take(6).forEach { world ->
                            RecentWorldShelfCard(
                                world = world,
                                enabled = !isDownloading && runningInstanceId != world.instanceId,
                                onPlay = { onLaunchInstance(world.instanceId) },
                            )
                        }
                    }
                }
            }
        }

        // 3. QUICK LAUNCH (YOUR INSTANCES, sorted by Last Played) SHELF
        DiscoverShelfSection(
            title = tr("epic.shelf_quick_launch"),
            actionLabel = if (sortedInstances.isNotEmpty()) tr("epic.view_library") else tr("playhub.new_instance"),
            onAction = if (sortedInstances.isNotEmpty()) onOpenLibrary else onCreateInstance,
        ) {
            if (sortedInstances.isEmpty()) {
                EmptyLibraryBannerCard(
                    onCreateInstance = onCreateInstance,
                    onImportMrpack = onImportMrpack,
                )
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    sortedInstances.take(8).forEach { inst ->
                        val isReady = inst.id in readyIds
                        val isRunning = inst.id == runningInstanceId
                        InstancePosterCard(
                            instance = inst,
                            playStats = playStats[inst.id],
                            isReady = isReady,
                            isRunning = isRunning,
                            isThisDownloading = false,
                            downloadProgress = 0f,
                            isAnyDownloading = isDownloading,
                            onOpenDetail = { onOpenInstanceDetail(inst.id) },
                            onLaunch = { onLaunchInstance(inst.id) },
                            onPrepare = { onLaunchInstance(inst.id) },
                            onDuplicate = { onOpenInstanceDetail(inst.id) },
                            onRequestDelete = { onOpenInstanceDetail(inst.id) },
                            modifier = Modifier.width(194.dp),
                        )
                    }
                }
            }
        }

        // 4. FEATURED MODPACKS SHELF (Modrinth Discovery)
        if (featuredModpacks.isNotEmpty()) {
            DiscoverShelfSection(
                title = tr("epic.shelf_featured_modpacks"),
                actionLabel = tr("epic.browse_all"),
                onAction = { onOpenBrowseModpacks("") },
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    featuredModpacks.take(8).forEach { pack ->
                        FeaturedModpackCard(
                            pack = pack,
                            onClick = { onOpenBrowseModpacks(pack.title) },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

private sealed interface HeroSlide {
    data class LocalInstance(val instance: InstanceData) : HeroSlide
    data class FeaturedPack(val pack: ModSearchItem) : HeroSlide
}

@Composable
private fun HeroCarousel(
    slides: List<HeroSlide>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    readyIds: Set<Int>,
    playStats: Map<Int, InstancePlayStats>,
    runningInstanceId: Int?,
    isDownloading: Boolean,
    onLaunchInstance: (Int) -> Unit,
    onOpenInstanceDetail: (Int) -> Unit,
    onCreateInstance: () -> Unit,
    onImportMrpack: () -> Unit,
    onOpenBrowseModpack: (String) -> Unit,
) {
    val heroShape = RoundedCornerShape(L4DTheme.style.panelCornerRadiusDp.coerceIn(8f, 14f).dp)

    if (slides.isEmpty()) {
        // First-time Welcome Hero Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .clip(heroShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            L4DColors.SurfaceElevated,
                            L4DColors.AccentMuted.copy(alpha = 0.42f),
                            L4DColors.PanelBg,
                        ),
                    ),
                )
                .border(1.dp, L4DColors.Border, heroShape)
                .padding(32.dp),
        ) {
            Column(
                verticalArrangement = Arrangement.Bottom,
                modifier = Modifier.fillMaxSize(),
            ) {
                Text(
                    text = tr("epic.welcome_kicker").uppercase(),
                    color = L4DColors.AccentBright,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = tr("hero.no_instances_title"),
                    color = L4DColors.TextPrimary,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = tr("hero.no_instances_desc"),
                    color = L4DColors.TextSecondary,
                    fontSize = 13.5.sp,
                    modifier = Modifier.fillMaxWidth(0.68f),
                )
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    L4DButton(
                        text = tr("hero.create_first"),
                        icon = L4DIcons.Add,
                        variant = L4DButtonVariant.Primary,
                        onClick = onCreateInstance,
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
        return
    }

    val current = slides[selectedIndex]
    val windowLayout = com.moddy.moddylauncher.presentation.theme.LocalWindowLayout.current

    val heroBanner: @Composable (Modifier) -> Unit = { bannerMod ->
        Box(
            modifier = bannerMod
                .clip(heroShape)
                .background(L4DColors.PanelBg)
                .border(1.dp, L4DColors.Border, heroShape),
        ) {
            when (current) {
                is HeroSlide.LocalInstance -> {
                    val inst = current.instance
                    val loader = ClientType.fromName(inst.clientFilter)
                    val isReady = inst.id in readyIds
                    val isRunning = inst.id == runningInstanceId
                    val stats = playStats[inst.id]

                    // Full-bleed atmospheric backdrop art from instance artwork
                    InstanceIconImage(
                        iconKey = inst.iconKey,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    // Epic cinematic left-to-right + bottom scrim
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        L4DColors.Background.copy(alpha = 0.96f),
                                        L4DColors.Background.copy(alpha = 0.80f),
                                        L4DColors.Background.copy(alpha = 0.28f),
                                    ),
                                ),
                            ),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        L4DColors.Background.copy(alpha = 0.88f),
                                    ),
                                ),
                            ),
                    )

                    Column(
                        verticalArrangement = Arrangement.Bottom,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(28.dp),
                    ) {
                        Text(
                            text = tr("hero.active_instance").uppercase(),
                            color = L4DColors.AccentBright,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = inst.instanceName,
                            color = L4DColors.TextPrimary,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            L4DBadge(text = "MC ${inst.version}", accentColor = L4DColors.Info)
                            L4DBadge(text = loader.displayName, accentColor = loaderAccentColor(loader))
                            L4DBadge(
                                text = when {
                                    isRunning -> tr("common.running")
                                    isReady -> tr("common.ready")
                                    else -> tr("common.not_downloaded")
                                },
                                accentColor = if (isRunning || isReady) L4DColors.StatusReady else L4DColors.TextSecondary,
                            )
                            if ((stats?.playTimeSeconds ?: 0L) > 0L) {
                                Text(
                                    text = tr("hero.playtime", PlaytimeFormatter.format(stats!!.playTimeSeconds)),
                                    color = L4DColors.TextSecondary,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            L4DButton(
                                text = when {
                                    isRunning -> tr("common.running")
                                    isReady -> tr("hero.launch")
                                    else -> tr("playhub.ctx_download_play")
                                },
                                icon = if (isRunning) L4DIcons.Terminal else if (isReady) L4DIcons.Play else L4DIcons.Download,
                                variant = L4DButtonVariant.Primary,
                                enabled = !isDownloading && !isRunning,
                                onClick = { onLaunchInstance(inst.id) },
                            )
                            L4DButton(
                                text = tr("playhub.ctx_manage"),
                                variant = L4DButtonVariant.Secondary,
                                onClick = { onOpenInstanceDetail(inst.id) },
                            )
                        }
                    }
                }

                is HeroSlide.FeaturedPack -> {
                    val pack = current.pack
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        L4DColors.SurfaceElevated,
                                        L4DColors.AccentMuted.copy(alpha = 0.45f),
                                        L4DColors.Background,
                                    ),
                                ),
                            ),
                    )
                    Column(
                        verticalArrangement = Arrangement.Bottom,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(28.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            RemoteResourceLogo(
                                url = pack.iconUrl,
                                fallbackLetter = pack.title,
                                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)),
                            )
                            Column {
                                Text(
                                    text = tr("epic.featured_modpack_kicker").uppercase(),
                                    color = L4DColors.AccentBright,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.6.sp,
                                )
                                Text(
                                    text = pack.title,
                                    color = L4DColors.TextPrimary,
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = pack.description,
                            color = L4DColors.TextSecondary,
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(0.75f),
                        )
                        Spacer(Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            L4DButton(
                                text = tr("epic.view_in_browse"),
                                icon = L4DIcons.Explore,
                                variant = L4DButtonVariant.Primary,
                                onClick = { onOpenBrowseModpack(pack.title) },
                            )
                            L4DButton(
                                text = tr("hero.create_first"),
                                icon = L4DIcons.Add,
                                variant = L4DButtonVariant.Secondary,
                                onClick = onCreateInstance,
                            )
                        }
                    }
                }
            }
        }
    }

    if (windowLayout.isNarrow) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            heroBanner(Modifier.fillMaxWidth().height(256.dp))
            if (slides.size > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    slides.forEachIndexed { idx, slide ->
                        val active = idx == selectedIndex
                        val pillShape = RoundedCornerShape(10.dp)
                        val title = when (slide) {
                            is HeroSlide.LocalInstance -> slide.instance.instanceName
                            is HeroSlide.FeaturedPack -> slide.pack.title
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .clip(pillShape)
                                .background(if (active) L4DColors.SurfaceElevated else L4DColors.PanelBg)
                                .border(1.dp, if (active) L4DColors.Accent else L4DColors.Border, pillShape)
                                .clickable { onSelectIndex(idx) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            when (slide) {
                                is HeroSlide.LocalInstance -> InstanceIconImage(
                                    iconKey = slide.instance.iconKey,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(24.dp).clip(RoundedCornerShape(4.dp)),
                                )
                                is HeroSlide.FeaturedPack -> RemoteResourceLogo(
                                    url = slide.pack.iconUrl,
                                    fallbackLetter = slide.pack.title,
                                    modifier = Modifier.size(24.dp).clip(RoundedCornerShape(4.dp)),
                                )
                            }
                            Text(
                                text = title,
                                color = if (active) L4DColors.TextPrimary else L4DColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    } else {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(344.dp),
        ) {
            heroBanner(Modifier.weight(1f).fillMaxHeight())

            // Right: Epic Games Vertical Carousel Mini-Switcher
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .width(236.dp)
                    .fillMaxHeight(),
            ) {
                slides.forEachIndexed { idx, slide ->
                    val active = idx == selectedIndex
                    val rowShape = RoundedCornerShape(8.dp)
                    val interaction = remember { MutableInteractionSource() }
                    val hovered by interaction.collectIsHoveredAsState()

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(rowShape)
                            .background(
                                when {
                                    active -> L4DColors.SurfaceElevated
                                    hovered -> L4DColors.SurfaceHover.copy(alpha = 0.65f)
                                    else -> Color.Transparent
                                },
                            )
                            .border(
                                width = 1.dp,
                                color = if (active) L4DColors.BorderStrong else Color.Transparent,
                                shape = rowShape,
                            )
                            .clickable(interactionSource = interaction, indication = null) { onSelectIndex(idx) }
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .fillMaxHeight(0.62f)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (active) L4DColors.Accent else Color.Transparent),
                        )
                        when (slide) {
                            is HeroSlide.LocalInstance -> {
                                InstanceIconImage(
                                    iconKey = slide.instance.iconKey,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(38.dp).clip(RoundedCornerShape(6.dp)),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = slide.instance.instanceName,
                                        color = if (active) L4DColors.TextPrimary else L4DColors.TextMenuIdle,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${slide.instance.version} • ${ClientType.fromName(slide.instance.clientFilter).displayName}",
                                        color = L4DColors.TextSecondary,
                                        fontSize = 10.5.sp,
                                        maxLines = 1,
                                    )
                                }
                            }

                            is HeroSlide.FeaturedPack -> {
                                RemoteResourceLogo(
                                    url = slide.pack.iconUrl,
                                    fallbackLetter = slide.pack.title,
                                    modifier = Modifier.size(38.dp).clip(RoundedCornerShape(6.dp)),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = slide.pack.title,
                                        color = if (active) L4DColors.TextPrimary else L4DColors.TextMenuIdle,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = tr("catalog.by_author", slide.pack.author),
                                        color = L4DColors.TextSecondary,
                                        fontSize = 10.5.sp,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverShelfSection(
    title: String,
    actionLabel: String,
    onAction: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = title,
                color = L4DColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = actionLabel,
                color = L4DColors.AccentBright,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onAction)
                    .pointerHoverIcon(PointerIcon.Hand)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        content()
    }
}

@Composable
private fun RecentWorldShelfCard(
    world: RecentWorldInfo,
    enabled: Boolean,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier.width(300.dp),
) {
    val cardShape = RoundedCornerShape(8.dp)
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .clip(cardShape)
            .background(if (hovered && enabled) L4DColors.SurfaceHover else L4DColors.PanelBg)
            .border(1.dp, if (hovered && enabled) L4DColors.Accent else L4DColors.Border, cardShape)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null, onClick = onPlay)
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
            .padding(12.dp),
    ) {
        LocalFileBitmap(
            filePath = world.worldIconPath,
            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(6.dp)),
            fallback = {
                InstanceIconImage(
                    iconKey = world.instanceIconKey,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(52.dp).clip(RoundedCornerShape(6.dp)),
                )
            },
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = world.worldDisplayName,
                color = L4DColors.TextPrimary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${world.instanceName} • MC ${world.minecraftVersion}",
                color = L4DColors.TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = L4DIcons.Play,
            contentDescription = tr("common.play"),
            tint = if (hovered && enabled) L4DColors.AccentBright else L4DColors.Accent,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun FeaturedModpackCard(
    pack: ModSearchItem,
    onClick: () -> Unit,
) {
    val cardShape = RoundedCornerShape(8.dp)
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    Column(
        modifier = Modifier
            .width(210.dp)
            .clip(cardShape)
            .background(if (hovered) L4DColors.SurfaceHover else L4DColors.PanelBg)
            .border(1.dp, if (hovered) L4DColors.Accent else L4DColors.Border, cardShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            RemoteResourceLogo(
                url = pack.iconUrl,
                fallbackLetter = pack.title,
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pack.title,
                    color = L4DColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = tr("catalog.by_author", pack.author),
                    color = L4DColors.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = pack.description,
            color = L4DColors.TextSecondary,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        L4DBadge(text = tr("catalog.type_modpacks"), accentColor = L4DColors.AccentBright)
    }
}

@Composable
private fun EmptyLibraryBannerCard(
    onCreateInstance: () -> Unit,
    onImportMrpack: () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(L4DColors.PanelBg)
            .border(1.dp, L4DColors.Border, shape)
            .padding(20.dp),
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
            Text(
                text = tr("playhub.empty_instances"),
                color = L4DColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = tr("hero.no_instances_desc"),
                color = L4DColors.TextSecondary,
                fontSize = 12.sp,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            L4DButton(
                text = tr("playhub.new_instance"),
                icon = L4DIcons.Add,
                variant = L4DButtonVariant.Primary,
                onClick = onCreateInstance,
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
