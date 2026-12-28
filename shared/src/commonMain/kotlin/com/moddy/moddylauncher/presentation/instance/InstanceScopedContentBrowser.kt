package com.moddy.moddylauncher.presentation.instance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstalledModFile
import com.moddy.moddylauncher.domain.model.InstalledResourceMatcher
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.ModPlatform
import com.moddy.moddylauncher.domain.model.ModSearchItem
import com.moddy.moddylauncher.domain.model.ResourceCategoryOption
import com.moddy.moddylauncher.domain.model.ResourceSortOption
import com.moddy.moddylauncher.domain.model.ResourceType
import com.moddy.moddylauncher.domain.usecase.GetInstalledResourcesUseCase
import com.moddy.moddylauncher.domain.usecase.HasCurseForgeKeyUseCase
import com.moddy.moddylauncher.domain.usecase.InstallResourceUseCase
import com.moddy.moddylauncher.domain.usecase.SearchResourcesUseCase
import com.moddy.moddylauncher.presentation.components.ModdyBadge
import com.moddy.moddylauncher.presentation.components.ModdyButton
import com.moddy.moddylauncher.presentation.components.ModdyButtonVariant
import com.moddy.moddylauncher.presentation.components.ModdyDropdown
import com.moddy.moddylauncher.presentation.components.ModdyIcons
import com.moddy.moddylauncher.presentation.components.ModdyTextField
import com.moddy.moddylauncher.presentation.components.RemoteResourceLogo
import com.moddy.moddylauncher.presentation.components.loaderAccentColor
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
import com.moddy.moddylauncher.presentation.theme.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

/**
 * Dedicated in-instance content browser scoped strictly to [instance]:
 * - Locked to [instance.version] and [instance.clientFilter] (for Mods).
 * - Never navigates away to the global Browse tab.
 * - Installs Mods, Shaders, Resource Packs, and Datapacks directly into [instance].
 */
@Composable
fun InstanceScopedContentBrowser(
    instance: InstanceData,
    initialResourceType: ResourceType,
    onResourceInstalled: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val searchResources: SearchResourcesUseCase = koinInject()
    val installResource: InstallResourceUseCase = koinInject()
    val getInstalledResources: GetInstalledResourcesUseCase = koinInject()
    val hasCurseForgeKeyUseCase: HasCurseForgeKeyUseCase = koinInject()

    val style = ModdyTheme.style
    val scope = rememberCoroutineScope()
    val instanceLoader = remember(instance.clientFilter) { ClientType.fromName(instance.clientFilter) }
    val addableTypes = remember {
        listOf(ResourceType.MOD, ResourceType.SHADER, ResourceType.RESOURCE_PACK, ResourceType.DATAPACK)
    }

    var resourceType by remember(initialResourceType) {
        mutableStateOf(if (initialResourceType in addableTypes) initialResourceType else ResourceType.MOD)
    }
    var platform by remember { mutableStateOf(ModPlatform.MODRINTH) }
    var sortOption by remember { mutableStateOf(ResourceSortOption.RELEVANCE) }
    var category by remember { mutableStateOf(ResourceCategoryOption.ALL) }
    var query by remember { mutableStateOf("") }
    var page by remember { mutableStateOf(0) }
    val pageSize = 12
    var totalHits by remember { mutableStateOf(0) }
    var searching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<ModSearchItem>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var installingId by remember { mutableStateOf<String?>(null) }
    var installedResources by remember { mutableStateOf<List<InstalledModFile>>(emptyList()) }
    var hideInstalled by remember { mutableStateOf(false) }
    var inspectItem by remember { mutableStateOf<ModSearchItem?>(null) }

    val displayedResults = remember(results, installedResources, hideInstalled) {
        if (hideInstalled) {
            results.filterNot { InstalledResourceMatcher.isInstalled(it, installedResources) }
        } else {
            results
        }
    }

    LaunchedEffect(instance.id, resourceType) {
        installedResources = withContext(Dispatchers.IO) {
            getInstalledResources(instance, resourceType)
        }
    }

    val hasCfKey = remember(platform) { hasCurseForgeKeyUseCase() }
    val strings = com.moddy.moddylauncher.presentation.theme.LocalStrings.current
    val vanillaModBlocked = resourceType == ResourceType.MOD && instanceLoader == ClientType.vanilla
    val totalPages = if (totalHits <= 0) 1 else ((totalHits + pageSize - 1) / pageSize).coerceAtLeast(1)

    fun runSearch(targetPage: Int) {
        if (vanillaModBlocked) {
            results = emptyList()
            totalHits = 0
            searching = false
            error = null
            return
        }
        if (platform == ModPlatform.CURSEFORGE && !hasCurseForgeKeyUseCase()) {
            results = emptyList()
            totalHits = 0
            searching = false
            error = null
            return
        }
        searching = true
        page = targetPage.coerceAtLeast(0)
        error = null
        scope.launch {
            val res = runCatching {
                withContext(Dispatchers.IO) {
                    searchResources(
                        platform = platform,
                        resourceType = resourceType,
                        query = query,
                        minecraftVersion = instance.version,
                        loader = if (resourceType == ResourceType.MOD) instanceLoader else null,
                        category = category.slug,
                        sort = sortOption,
                        page = targetPage.coerceAtLeast(0),
                        pageSize = pageSize,
                    )
                }
            }
            searching = false
            if (res.isSuccess) {
                val data = res.getOrThrow()
                results = data.items
                page = data.page
                totalHits = data.totalHits
            } else {
                results = emptyList()
                totalHits = 0
                error = res.exceptionOrNull()?.message ?: strings.get("scoped.search_error")
            }
        }
    }

    fun installDirect(item: ModSearchItem) {
        if (installingId != null || vanillaModBlocked) return
        if (InstalledResourceMatcher.isInstalled(item, installedResources)) {
            error = "'${item.title}' is already installed in ${instance.instanceName}."
            return
        }
        installingId = item.id
        error = null
        statusMessage = null
        scope.launch {
            val res = runCatching {
                withContext(Dispatchers.IO) {
                    installResource(instance, item)
                }
            }
            installingId = null
            if (res.isSuccess) {
                installedResources = withContext(Dispatchers.IO) {
                    getInstalledResources(instance, resourceType)
                }
                statusMessage = strings.get("scoped.installed_toast", item.title, instance.instanceName)
                onResourceInstalled()
            } else {
                error = res.exceptionOrNull()?.message ?: strings.get("scoped.install_error", item.title)
            }
        }
    }

    LaunchedEffect(instance.id, resourceType, platform, sortOption, category) {
        runSearch(0)
    }

    val activeInspect = inspectItem
    if (activeInspect != null) {
        val alreadyInstalled = InstalledResourceMatcher.isInstalled(activeInspect, installedResources)
        com.moddy.moddylauncher.presentation.mods.ProjectDetailPage(
            mod = activeInspect,
            isAlreadyInstalled = alreadyInstalled,
            isInstalling = installingId == activeInspect.id,
            onInstall = {
                inspectItem = null
                installDirect(it)
            },
            onBack = { inspectItem = null },
            modifier = modifier,
        )
        return
    }

    val containerShape = RoundedCornerShape(12.dp)
    val pillShape = RoundedCornerShape(10.dp)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ModdyColors.Background),
    ) {
        // Clean Modrinth-style content tabs + subtle inline compatibility + Done
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                addableTypes.forEach { type ->
                    val active = type == resourceType
                    val label = when (type) {
                        ResourceType.MOD -> tr("catalog.type_mods")
                        ResourceType.SHADER -> tr("catalog.type_shaders")
                        ResourceType.RESOURCE_PACK -> tr("catalog.type_resourcepacks")
                        ResourceType.DATAPACK -> tr("catalog.type_datapacks")
                        ResourceType.MODPACK -> tr("catalog.type_modpacks")
                    }
                    Box(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(if (active) ModdyColors.PanelBg else Color.Transparent)
                            .clickable { resourceType = type }
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = label,
                            color = if (active) ModdyColors.Accent else ModdyColors.TextSecondary,
                            fontSize = 12.5.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "${instanceLoader.displayName} ${instance.version}",
                    color = ModdyColors.TextDim,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    softWrap = false,
                )
                ModPlatform.entries.forEach { p ->
                    val active = p == platform
                    Box(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(if (active) ModdyColors.SurfaceElevated else ModdyColors.PanelBg)
                            .clickable { platform = p }
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = p.displayName,
                            color = if (active) ModdyColors.Accent else ModdyColors.TextSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                ModdyButton(
                    text = tr("common.back"),
                    icon = ModdyIcons.ArrowBack,
                    variant = ModdyButtonVariant.Ghost,
                    onClick = onClose,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Search input + Sort + Category
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.fillMaxWidth(),
        ) {
            ModdyTextField(
                value = query,
                onValueChange = { query = it },
                label = "",
                placeholder = tr("scoped.search_placeholder"),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { runSearch(0) }),
                modifier = Modifier.weight(1.6f),
            )
            ModdyDropdown(
                label = "",
                options = ResourceSortOption.entries.map { it.displayName },
                selectedOption = sortOption.displayName,
                onSelect = { chosen ->
                    ResourceSortOption.entries.find { it.displayName == chosen }?.let { sortOption = it }
                },
                modifier = Modifier.weight(0.75f),
            )
            ModdyDropdown(
                label = "",
                options = ResourceCategoryOption.entries.map { it.displayName },
                selectedOption = category.displayName,
                onSelect = { chosen ->
                    ResourceCategoryOption.entries.find { it.displayName == chosen }?.let { category = it }
                },
                modifier = Modifier.weight(0.85f),
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(40.dp)
                    .clip(pillShape)
                    .background(if (hideInstalled) ModdyColors.Accent.copy(alpha = 0.20f) else ModdyColors.PanelBg)
                    .border(1.dp, if (hideInstalled) ModdyColors.Accent else ModdyColors.Border, pillShape)
                    .clickable { hideInstalled = !hideInstalled }
                    .pointerHoverIcon(PointerIcon.Hand)
                    .padding(horizontal = 10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (hideInstalled) {
                        Icon(
                            imageVector = ModdyIcons.Check,
                            contentDescription = null,
                            tint = ModdyColors.AccentBright,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    Text(
                        text = "Hide installed",
                        color = if (hideInstalled) ModdyColors.AccentBright else ModdyColors.TextSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = if (hideInstalled) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
            ModdyButton(
                text = tr("common.search"),
                icon = ModdyIcons.Search,
                variant = ModdyButtonVariant.Primary,
                enabled = !searching && !vanillaModBlocked,
                onClick = { runSearch(0) },
            )
        }

        Spacer(Modifier.height(10.dp))

        if (searching || installingId != null) {
            LinearProgressIndicator(
                color = ModdyColors.Accent,
                trackColor = ModdyColors.SurfaceElevated,
                modifier = Modifier.fillMaxWidth().height(2.dp),
            )
            Spacer(Modifier.height(8.dp))
        } else {
            HorizontalDivider(thickness = 1.dp, color = ModdyColors.Border)
            Spacer(Modifier.height(8.dp))
        }

        if (!error.isNullOrBlank()) {
            Text(
                text = error.orEmpty(),
                color = ModdyColors.DangerBright,
                fontSize = 11.5.sp,
            )
            Spacer(Modifier.height(6.dp))
        } else if (!statusMessage.isNullOrBlank()) {
            Text(
                text = statusMessage.orEmpty(),
                color = ModdyColors.StatusReady,
                fontSize = 11.5.sp,
            )
            Spacer(Modifier.height(6.dp))
        }

        when {
            vanillaModBlocked -> {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = ModdyIcons.Warning,
                            contentDescription = null,
                            tint = ModdyColors.AccentBright,
                            modifier = Modifier.size(28.dp),
                        )
                        Text(
                            text = tr("scoped.vanilla_mods_blocked"),
                            color = ModdyColors.TextSecondary,
                            fontSize = 13.sp,
                        )
                    }
                }
            }

            platform == ModPlatform.CURSEFORGE && !hasCfKey -> {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Text(
                        text = tr("scoped.curseforge_key_missing"),
                        color = ModdyColors.TextSecondary,
                        fontSize = 13.sp,
                    )
                }
            }

            !searching && displayedResults.isEmpty() -> {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Text(
                        text = if (hideInstalled && results.isNotEmpty()) {
                            "All results on this page are already installed."
                        } else {
                            tr("scoped.no_results", instance.version)
                        },
                        color = ModdyColors.TextSecondary,
                        fontSize = 13.sp,
                    )
                }
            }

            else -> {
                val listState = rememberLazyListState()
                LaunchedEffect(page, resourceType, platform, category, sortOption) {
                    listState.scrollToItem(0)
                }
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    items(displayedResults, key = { "${it.platform.name}_${it.id}" }) { item ->
                        val isInstalling = installingId == item.id
                        val isInstalled = InstalledResourceMatcher.isInstalled(item, installedResources)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(containerShape)
                                .background(ModdyColors.PanelBg)
                                .border(1.dp, ModdyColors.Border, containerShape)
                                .clickable { inspectItem = item }
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(10.dp),
                        ) {
                            RemoteResourceLogo(
                                url = item.iconUrl,
                                fallbackLetter = item.title,
                                modifier = Modifier.size(44.dp),
                            )
                            Column(
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = item.title,
                                        color = ModdyColors.TextPrimary,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (item.author.isNotBlank()) {
                                        Text(
                                            text = "by ${item.author}",
                                            color = ModdyColors.TextDim,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                        )
                                    }
                                }
                                Text(
                                    text = item.description,
                                    color = ModdyColors.TextSecondary,
                                    fontSize = 11.5.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            ModdyButton(
                                text = when {
                                    isInstalling -> tr("common.downloading")
                                    isInstalled -> tr("common.installed")
                                    else -> tr("common.install")
                                },
                                icon = if (isInstalled) ModdyIcons.Check else ModdyIcons.Download,
                                variant = if (isInstalled) ModdyButtonVariant.Secondary else ModdyButtonVariant.Primary,
                                enabled = installingId == null && !isInstalled,
                                onClick = { installDirect(item) },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Pagination Footer (direct pages + prev/next)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ModdyButton(
                        text = tr("common.previous"),
                        variant = ModdyButtonVariant.Secondary,
                        enabled = page > 0 && !searching,
                        onClick = { runSearch(page - 1) },
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        val pageItems = buildScopedPageItems(page + 1, totalPages)
                        pageItems.forEach { item ->
                            if (item == -1) {
                                Text("\u2026", color = ModdyColors.TextDim, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 4.dp))
                            } else {
                                val target = item - 1
                                val active = target == page
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .height(28.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (active) ModdyColors.Accent.copy(alpha = 0.22f) else ModdyColors.PanelBg)
                                        .border(1.dp, if (active) ModdyColors.Accent else ModdyColors.Border, RoundedCornerShape(6.dp))
                                        .clickable(enabled = !active && !searching) { runSearch(target) }
                                        .pointerHoverIcon(if (!active && !searching) PointerIcon.Hand else PointerIcon.Default)
                                        .padding(horizontal = 8.dp),
                                ) {
                                    Text(
                                        text = item.toString(),
                                        color = if (active) ModdyColors.AccentBright else ModdyColors.TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = "${page + 1}/$totalPages \u00B7 $totalHits",
                        color = ModdyColors.TextDim,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                    )
                    ModdyButton(
                        text = tr("common.next"),
                        variant = ModdyButtonVariant.Secondary,
                        enabled = (page + 1) < totalPages && !searching,
                        onClick = { runSearch(page + 1) },
                    )
                }
            }
        }
    }
}


private fun buildScopedPageItems(current: Int, total: Int): List<Int> {
    if (total <= 1) return listOf(1)
    val pages = linkedSetOf<Int>()
    pages += 1
    pages += total
    for (p in (current - 1)..(current + 1)) if (p in 1..total) pages += p
    if (current <= 3) for (p in 1..minOf(4, total)) pages += p
    if (current >= total - 2) for (p in maxOf(1, total - 3)..total) pages += p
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
