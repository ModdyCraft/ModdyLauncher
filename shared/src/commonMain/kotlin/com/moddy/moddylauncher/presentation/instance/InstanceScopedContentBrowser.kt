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
import com.moddy.moddylauncher.presentation.components.L4DBadge
import com.moddy.moddylauncher.presentation.components.L4DButton
import com.moddy.moddylauncher.presentation.components.L4DButtonVariant
import com.moddy.moddylauncher.presentation.components.L4DDropdown
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.components.L4DTextField
import com.moddy.moddylauncher.presentation.components.RemoteResourceLogo
import com.moddy.moddylauncher.presentation.components.loaderAccentColor
import com.moddy.moddylauncher.presentation.mods.ModDetailDialog
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.L4DTheme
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

    val style = L4DTheme.style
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

    val containerShape = RoundedCornerShape(style.inputCornerRadiusDp.dp)
    val pillShape = RoundedCornerShape(style.buttonCornerRadiusDp.dp)

    Column(
        modifier = modifier
            .fillMaxSize()
            .clip(containerShape)
            .background(L4DColors.Background)
            .border(1.dp, L4DColors.Border, containerShape)
            .padding(16.dp),
    ) {
        // Header with locked compatibility badges + Back to installed resources
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = tr("scoped.title", instance.instanceName),
                        color = L4DColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    L4DBadge(text = "MC ${instance.version}", accentColor = L4DColors.AccentBright)
                    if (resourceType == ResourceType.MOD) {
                        L4DBadge(
                            text = instanceLoader.displayName,
                            accentColor = loaderAccentColor(instanceLoader),
                        )
                    }
                    L4DBadge(text = tr("scoped.locked_badge"), accentColor = L4DColors.Info)
                }
                Text(
                    text = tr("scoped.subtitle"),
                    color = L4DColors.TextSecondary,
                    fontSize = 11.5.sp,
                )
            }
            L4DButton(
                text = tr("common.back"),
                icon = L4DIcons.ArrowBack,
                variant = L4DButtonVariant.Secondary,
                onClick = onClose,
            )
        }

        Spacer(Modifier.height(12.dp))

        // Addable content type pills (Mods / Shaders / Resource Packs / Datapacks) + Platform switch
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                            .background(if (active) L4DColors.Accent.copy(alpha = 0.20f) else L4DColors.PanelBg)
                            .border(1.dp, if (active) L4DColors.Accent else L4DColors.Border, pillShape)
                            .clickable { resourceType = type }
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = label,
                            color = if (active) L4DColors.AccentBright else L4DColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ModPlatform.entries.forEach { p ->
                    val active = p == platform
                    Box(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(if (active) L4DColors.SurfaceElevated else L4DColors.PanelBg)
                            .border(1.dp, if (active) L4DColors.Accent else L4DColors.Border, pillShape)
                            .clickable { platform = p }
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = p.displayName,
                            color = if (active) L4DColors.TextPrimary else L4DColors.TextSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Search input + Sort + Category
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.fillMaxWidth(),
        ) {
            L4DTextField(
                value = query,
                onValueChange = { query = it },
                label = "",
                placeholder = tr("scoped.search_placeholder"),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { runSearch(0) }),
                modifier = Modifier.weight(1.6f),
            )
            L4DDropdown(
                label = "",
                options = ResourceSortOption.entries.map { it.displayName },
                selectedOption = sortOption.displayName,
                onSelect = { chosen ->
                    ResourceSortOption.entries.find { it.displayName == chosen }?.let { sortOption = it }
                },
                modifier = Modifier.weight(0.75f),
            )
            L4DDropdown(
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
                    .background(if (hideInstalled) L4DColors.Accent.copy(alpha = 0.20f) else L4DColors.PanelBg)
                    .border(1.dp, if (hideInstalled) L4DColors.Accent else L4DColors.Border, pillShape)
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
                            imageVector = L4DIcons.Check,
                            contentDescription = null,
                            tint = L4DColors.AccentBright,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    Text(
                        text = "Hide installed",
                        color = if (hideInstalled) L4DColors.AccentBright else L4DColors.TextSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = if (hideInstalled) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
            L4DButton(
                text = tr("common.search"),
                icon = L4DIcons.Search,
                variant = L4DButtonVariant.Primary,
                enabled = !searching && !vanillaModBlocked,
                onClick = { runSearch(0) },
            )
        }

        Spacer(Modifier.height(10.dp))

        if (searching || installingId != null) {
            LinearProgressIndicator(
                color = L4DColors.Accent,
                trackColor = L4DColors.SurfaceElevated,
                modifier = Modifier.fillMaxWidth().height(2.dp),
            )
            Spacer(Modifier.height(8.dp))
        } else {
            HorizontalDivider(thickness = 1.dp, color = L4DColors.Border)
            Spacer(Modifier.height(8.dp))
        }

        if (!error.isNullOrBlank()) {
            Text(
                text = error.orEmpty(),
                color = L4DColors.DangerBright,
                fontSize = 11.5.sp,
            )
            Spacer(Modifier.height(6.dp))
        } else if (!statusMessage.isNullOrBlank()) {
            Text(
                text = statusMessage.orEmpty(),
                color = L4DColors.StatusReady,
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
                            imageVector = L4DIcons.Warning,
                            contentDescription = null,
                            tint = L4DColors.AccentBright,
                            modifier = Modifier.size(28.dp),
                        )
                        Text(
                            text = tr("scoped.vanilla_mods_blocked"),
                            color = L4DColors.TextSecondary,
                            fontSize = 13.sp,
                        )
                    }
                }
            }

            platform == ModPlatform.CURSEFORGE && !hasCfKey -> {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Text(
                        text = tr("scoped.curseforge_key_missing"),
                        color = L4DColors.TextSecondary,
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
                        color = L4DColors.TextSecondary,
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
                                .background(L4DColors.PanelBg)
                                .border(1.dp, L4DColors.Border, containerShape)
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
                                        color = L4DColors.TextPrimary,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (item.author.isNotBlank()) {
                                        Text(
                                            text = "by ${item.author}",
                                            color = L4DColors.TextDim,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                        )
                                    }
                                }
                                Text(
                                    text = item.description,
                                    color = L4DColors.TextSecondary,
                                    fontSize = 11.5.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            L4DButton(
                                text = when {
                                    isInstalling -> tr("common.downloading")
                                    isInstalled -> tr("common.installed")
                                    else -> tr("common.install")
                                },
                                icon = if (isInstalled) L4DIcons.Check else L4DIcons.Download,
                                variant = if (isInstalled) L4DButtonVariant.Secondary else L4DButtonVariant.Primary,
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
                    L4DButton(
                        text = tr("common.previous"),
                        variant = L4DButtonVariant.Secondary,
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
                                Text("?", color = L4DColors.TextDim, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 4.dp))
                            } else {
                                val target = item - 1
                                val active = target == page
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .height(28.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (active) L4DColors.Accent.copy(alpha = 0.22f) else L4DColors.PanelBg)
                                        .border(1.dp, if (active) L4DColors.Accent else L4DColors.Border, RoundedCornerShape(6.dp))
                                        .clickable(enabled = !active && !searching) { runSearch(target) }
                                        .pointerHoverIcon(if (!active && !searching) PointerIcon.Hand else PointerIcon.Default)
                                        .padding(horizontal = 8.dp),
                                ) {
                                    Text(
                                        text = item.toString(),
                                        color = if (active) L4DColors.AccentBright else L4DColors.TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = "${page + 1}/$totalPages ? $totalHits",
                        color = L4DColors.TextDim,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                    )
                    L4DButton(
                        text = tr("common.next"),
                        variant = L4DButtonVariant.Secondary,
                        enabled = (page + 1) < totalPages && !searching,
                        onClick = { runSearch(page + 1) },
                    )
                }
            }
        }
    }

    inspectItem?.let { item ->
        val alreadyInstalled = InstalledResourceMatcher.isInstalled(item, installedResources)
        ModDetailDialog(
            mod = item,
            isInstalling = installingId == item.id,
            isInstalled = alreadyInstalled,
            canInstall = installingId == null && !vanillaModBlocked && !alreadyInstalled,
            onInstall = {
                inspectItem = null
                installDirect(item)
            },
            onCloseRequest = { inspectItem = null },
        )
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
