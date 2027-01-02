package com.moddy.moddylauncher.presentation.instance

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.core.util.ByteFormatter
import com.moddy.moddylauncher.domain.model.InstalledModFile
import com.moddy.moddylauncher.domain.model.InstalledResourceCompatibility
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.InstanceWorldInfo
import com.moddy.moddylauncher.presentation.components.*
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
import com.moddy.moddylauncher.presentation.theme.tr
import java.text.SimpleDateFormat
import java.util.*

@Composable
internal fun InstanceResourcesSection(
    uiState: InstanceDetailUiState,
    onSelectCategory: (InstanceResourceCategory) -> Unit,
    onResourceSearchChange: (String) -> Unit,
    onToggleResource: (String) -> Unit,
    onUpdateResource: (String) -> Unit,
    onUpdateAllResources: () -> Unit,
    onDeleteResource: (String) -> Unit,
    onFindAlternative: (InstalledModFile) -> Unit,
    onOpenFolder: () -> Unit,
    onRefresh: () -> Unit,
    onOpenCatalog: () -> Unit,
    onRequestDeleteWorld: (String) -> Unit,
    onCancelDeleteWorld: () -> Unit,
    onConfirmDeleteWorld: (String) -> Unit,
) {
    val catShape = RoundedCornerShape(ModdyTheme.style.buttonCornerRadiusDp.coerceAtMost(12f).dp)
    val isSearching = uiState.resourceSearchQuery.isNotBlank()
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
                        .background(if (active) ModdyColors.Accent.copy(alpha = 0.22f) else ModdyColors.InputBg)
                        .border(
                            width = 1.dp,
                            color = if (active) ModdyColors.Accent else ModdyColors.Border,
                            shape = catShape,
                        )
                        .clickable { onSelectCategory(category) }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .padding(horizontal = 2.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = catLabel.uppercase(),
                        color = if (active) ModdyColors.AccentBright else ModdyColors.TextMenuIdle,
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
            val totalCount = if (uiState.resourceCategory == InstanceResourceCategory.WORLDS) {
                uiState.worlds.size
            } else {
                uiState.installedResources.size
            }
            val visibleCount = if (uiState.resourceCategory == InstanceResourceCategory.WORLDS) {
                uiState.filteredWorlds.size
            } else {
                uiState.filteredInstalledResources.size
            }
            val activeCatLabel = when (uiState.resourceCategory) {
                InstanceResourceCategory.MODS -> tr("detail.cat_mods")
                InstanceResourceCategory.SHADERS -> tr("detail.cat_shaders")
                InstanceResourceCategory.RESOURCE_PACKS -> tr("detail.cat_resourcepacks")
                InstanceResourceCategory.DATAPACKS -> tr("detail.cat_datapacks")
                InstanceResourceCategory.WORLDS -> tr("detail.cat_worlds")
            }
            val countText = if (isSearching) "$visibleCount / $totalCount" else "$totalCount"
            Text(
                text = "${activeCatLabel.uppercase()} ($countText)",
                color = ModdyColors.TextSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.3.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (uiState.resourceCategory != InstanceResourceCategory.WORLDS && uiState.installedResources.isNotEmpty()) {
                    ModdyButton(
                        text = if (uiState.updatingAll) tr("common.loading") else tr("common.update_all"),
                        icon = ModdyIcons.Refresh,
                        variant = ModdyButtonVariant.Secondary,
                        enabled = !uiState.updatingAll && uiState.updatingFileName == null,
                        onClick = onUpdateAllResources,
                    )
                } else {
                    ModdyButton(
                        text = tr("common.refresh"),
                        icon = ModdyIcons.Refresh,
                        variant = ModdyButtonVariant.Ghost,
                        onClick = onRefresh,
                    )
                }
                ModdyButton(
                    text = tr("common.folder"),
                    icon = ModdyIcons.Folder,
                    variant = ModdyButtonVariant.Secondary,
                    onClick = onOpenFolder,
                )
                if (uiState.resourceCategory != InstanceResourceCategory.WORLDS) {
                    ModdyButton(
                        text = tr("common.add"),
                        icon = ModdyIcons.Add,
                        variant = ModdyButtonVariant.Primary,
                        onClick = onOpenCatalog,
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            ModdyTextField(
                value = uiState.resourceSearchQuery,
                onValueChange = onResourceSearchChange,
                label = "",
                placeholder = tr("detail.search_installed_placeholder"),
                modifier = Modifier.weight(1f),
            )
            if (isSearching) {
                ModdyButton(
                    text = tr("common.clear"),
                    icon = ModdyIcons.Close,
                    variant = ModdyButtonVariant.Ghost,
                    onClick = { onResourceSearchChange("") },
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        if (uiState.resourceCategory == InstanceResourceCategory.WORLDS) {
            InstanceWorldsList(
                worlds = uiState.filteredWorlds,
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
                items = uiState.filteredInstalledResources,
                searchQuery = uiState.resourceSearchQuery,
                instance = uiState.instance,
                incompatibleFileReasons = uiState.incompatibleFileReasons,
                updatingFileName = uiState.updatingFileName,
                updatingAll = uiState.updatingAll,
                onToggle = onToggleResource,
                onUpdate = onUpdateResource,
                onDelete = onDeleteResource,
                onFindAlternative = onFindAlternative,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }
}

@Composable
internal fun InstanceLogsSection(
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
                ModdyDropdown(
                    label = "Log file",
                    options = uiState.logFiles.map { it.name },
                    selectedOption = selectedLabel,
                    onSelect = { chosenName ->
                        uiState.logFiles.find { it.name == chosenName }?.let { onSelectLogFile(it.path) }
                    },
                    modifier = Modifier.weight(1.1f),
                )
            }

            ModdyTextField(
                value = uiState.logFilterQuery,
                onValueChange = onFilterChange,
                label = tr("detail.logs_filter"),
                placeholder = "ERROR, WARN, Exception...",
                modifier = Modifier.weight(1f),
            )

            ModdyButton(
                text = tr("common.copy"),
                icon = ModdyIcons.Copy,
                variant = ModdyButtonVariant.Secondary,
                enabled = uiState.logContent.isNotBlank(),
                onClick = onCopyLog,
            )
            ModdyButton(
                text = tr("common.folder"),
                icon = ModdyIcons.Folder,
                variant = ModdyButtonVariant.Ghost,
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
                    .background(ModdyColors.InputBg)
                    .border(1.dp, ModdyColors.Border, RoundedCornerShape(3.dp)),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = tr("detail.logs_empty").uppercase(),
                        color = ModdyColors.TextDim,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.2.sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    ModdyButton(
                        text = tr("common.refresh"),
                        icon = ModdyIcons.Refresh,
                        variant = ModdyButtonVariant.Secondary,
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
                    .background(ModdyColors.InputBg)
                    .border(1.dp, ModdyColors.Border, RoundedCornerShape(3.dp))
                    .padding(12.dp)
                    .verticalScroll(scrollState),
            ) {
                SelectionContainer {
                    Text(
                        text = uiState.filteredLogContent,
                        color = ModdyColors.TextPrimary.copy(alpha = 0.9f),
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
internal fun InstanceScreenshotsSection(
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
                text = "${tr("detail.tab_screenshots").uppercase()} (${uiState.screenshots.size})",
                color = ModdyColors.TextSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.3.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ModdyButton(
                    text = tr("common.refresh"),
                    icon = ModdyIcons.Refresh,
                    variant = ModdyButtonVariant.Ghost,
                    onClick = onRefresh,
                )
                ModdyButton(
                    text = tr("common.open_folder"),
                    icon = ModdyIcons.Folder,
                    variant = ModdyButtonVariant.Secondary,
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
                    .background(ModdyColors.InputBg)
                    .border(1.dp, ModdyColors.Border, RoundedCornerShape(3.dp)),
            ) {
                Text(
                    text = "NO HAY CAPTURAS (USA F2 DENTRO DE MINECRAFT)",
                    color = ModdyColors.TextDim,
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
                                    .background(ModdyColors.InputBg)
                                    .border(1.dp, ModdyColors.Border, RoundedCornerShape(3.dp))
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
                                                .background(ModdyColors.SurfaceElevated),
                                        ) {
                                            Icon(
                                                imageVector = ModdyIcons.Screenshot,
                                                contentDescription = null,
                                                tint = ModdyColors.TextDim,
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
                                        color = ModdyColors.TextSecondary,
                                        fontSize = 9.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(
                                        imageVector = ModdyIcons.Delete,
                                        contentDescription = tr("common.delete"),
                                        tint = ModdyColors.DangerBright,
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
internal fun InstanceInstalledFilesList(
    categoryTitle: String,
    items: List<InstalledModFile>,
    searchQuery: String,
    instance: InstanceData?,
    incompatibleFileReasons: Map<String, String>,
    updatingFileName: String?,
    updatingAll: Boolean,
    onToggle: (String) -> Unit,
    onUpdate: (String) -> Unit,
    onDelete: (String) -> Unit,
    onFindAlternative: (InstalledModFile) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) {
        Box(contentAlignment = Alignment.Center, modifier = modifier) {
            Text(
                text = if (searchQuery.isNotBlank()) {
                    tr("detail.search_installed_empty", searchQuery.trim()).uppercase()
                } else {
                    "NO ${categoryTitle.uppercase()} INSTALLED IN THIS INSTANCE"
                },
                color = ModdyColors.TextDim,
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
            val compat = if (instance != null) {
                InstalledResourceCompatibility.evaluate(
                    file = file,
                    instance = instance,
                    dynamicIncompatibleReason = incompatibleFileReasons[file.fileName],
                )
            } else {
                com.moddy.moddylauncher.domain.model.ResourceCompatibilityCheck(compatible = true)
            }
            val cardShape = RoundedCornerShape(ModdyTheme.style.inputCornerRadiusDp.dp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(if (file.enabled) ModdyColors.PanelBg else ModdyColors.InputBg)
                    .border(
                        width = 1.dp,
                        color = if (!compat.compatible) ModdyColors.DangerBright.copy(alpha = 0.55f) else ModdyColors.Border,
                        shape = cardShape,
                    )
                    .padding(10.dp),
            ) {
                RemoteResourceLogo(
                    url = file.iconUrl,
                    fallbackLetter = file.displayName,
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
                            text = file.displayName,
                            color = if (file.enabled) ModdyColors.TextPrimary else ModdyColors.TextDim,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (file.author.isNotBlank()) {
                            Text(
                                text = "by ${file.author}",
                                color = ModdyColors.TextDim,
                                fontSize = 11.sp,
                                maxLines = 1,
                            )
                        }
                        if (file.versionNumber.isNotBlank()) {
                            ModdyBadge(
                                text = file.versionNumber,
                                accentColor = ModdyColors.AccentBright,
                            )
                        }
                        file.platform?.let { plat ->
                            ModdyBadge(
                                text = plat.displayName,
                                accentColor = ModdyColors.Info,
                            )
                        }
                        if (!compat.compatible) {
                            val badgeLabel = compat.reason?.takeIf { it.isNotBlank() }?.let {
                                "${tr("detail.incompatible_badge")} • $it"
                            } ?: tr("detail.incompatible_badge")
                            ModdyBadge(
                                text = badgeLabel,
                                accentColor = ModdyColors.DangerBright,
                            )
                        }
                    }

                    if (file.description.isNotBlank()) {
                        Text(
                            text = file.description,
                            color = if (file.enabled) ModdyColors.TextSecondary else ModdyColors.TextDim,
                            fontSize = 11.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Text(
                        text = "${file.fileName}  \u2022  ${ByteFormatter.format(file.sizeBytes)}  \u2022  ${if (file.enabled) tr("common.enabled").uppercase() else tr("common.disabled").uppercase()}",
                        color = if (file.enabled) ModdyColors.StatusReady else ModdyColors.TextDim,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!compat.compatible) {
                        ModdyButton(
                            text = tr("detail.find_alternative"),
                            icon = ModdyIcons.Search,
                            variant = ModdyButtonVariant.Secondary,
                            onClick = { onFindAlternative(file) },
                        )
                    }
                    ModdyButton(
                        text = if (isUpdating) "..." else tr("common.update"),
                        icon = ModdyIcons.Refresh,
                        variant = ModdyButtonVariant.Secondary,
                        enabled = !updatingAll && updatingFileName == null,
                        onClick = { onUpdate(file.fileName) },
                    )
                    Switch(
                        checked = file.enabled,
                        onCheckedChange = { onToggle(file.fileName) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ModdyColors.Background,
                            checkedTrackColor = ModdyColors.Accent,
                            uncheckedThumbColor = ModdyColors.TextSecondary,
                            uncheckedTrackColor = ModdyColors.SurfaceElevated,
                        ),
                    )
                    Icon(
                        imageVector = ModdyIcons.Delete,
                        contentDescription = tr("common.delete"),
                        tint = ModdyColors.DangerBright,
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
internal fun InstanceWorldsList(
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
                text = "NO SAVED WORLDS IN THIS INSTANCE",
                color = ModdyColors.TextDim,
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
                    .background(ModdyColors.InputBg)
                    .border(1.dp, ModdyColors.Border, RoundedCornerShape(3.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    LocalFileBitmap(
                        filePath = world.iconPath,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .border(1.dp, ModdyColors.BorderStrong, RoundedCornerShape(2.dp)),
                        fallback = {
                            InstanceIconImage(
                                iconKey = iconKey,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(ModdyTheme.style.buttonCornerRadiusDp.dp)),
                            )
                        },
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = world.displayName,
                            color = ModdyColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${ByteFormatter.format(world.sizeBytes)}  \u2022  ${formatShortDate(world.lastPlayedMillis)}",
                            color = ModdyColors.TextSecondary,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }

                if (confirming) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ModdyButton(
                            text = tr("common.delete"),
                            variant = ModdyButtonVariant.Danger,
                            onClick = { onConfirmDelete(world.folderName) },
                        )
                        ModdyButton(
                            text = tr("common.no"),
                            variant = ModdyButtonVariant.Secondary,
                            onClick = onCancelDelete,
                        )
                    }
                } else {
                    Icon(
                        imageVector = ModdyIcons.Delete,
                        contentDescription = tr("common.delete"),
                        tint = ModdyColors.DangerBright,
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

internal fun formatShortDate(millis: Long): String {
    if (millis <= 0L) return "Sin fecha"
    return SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(millis))
}

