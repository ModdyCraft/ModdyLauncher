package com.moddy.moddylauncher.presentation.skins

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.core.files.FilePickerController
import com.moddy.moddylauncher.core.files.FilePickerFilter
import com.moddy.moddylauncher.core.files.FilePickerMode
import com.moddy.moddylauncher.core.skin.SkinEntry
import com.moddy.moddylauncher.core.skin.SkinLibraryManager
import com.moddy.moddylauncher.core.skin.SkinModelType
import com.moddy.moddylauncher.domain.model.MinecraftAccount
import com.moddy.moddylauncher.presentation.components.L4DBadge
import com.moddy.moddylauncher.presentation.components.L4DButton
import com.moddy.moddylauncher.presentation.components.L4DButtonVariant
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.L4DTheme
import com.moddy.moddylauncher.presentation.theme.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Modrinth-inspired Skins library & 3D preview screen.
 * Displays the signed-in account skin, user-imported PNG skins, and bundled default skins
 * from `resources/skins/` with an interactive 3D preview (no editor or export).
 */
@Composable
fun SkinEditorPanel(
    activeAccount: MinecraftAccount?,
    persistedSkinId: String = "",
    persistedSkinModel: String = "CLASSIC",
    onPersistSelection: (skinId: String, modelType: SkinModelType) -> Unit = { _, _ -> },
    onApplySkin: ((skin: SkinEntry, modelType: SkinModelType) -> Unit)? = null,
    applyingSkin: Boolean = false,
    applyStatusMessage: String? = null,
    applyStatusError: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val style = L4DTheme.style
    val panelShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
    val itemShape = RoundedCornerShape(style.inputCornerRadiusDp.dp)
    val scope = rememberCoroutineScope()

    val bundledSkins = remember { SkinLibraryManager.loadBundledSkins() }
    var localSkins by remember { mutableStateOf(SkinLibraryManager.loadLocalSkins()) }
    var accountSkin by remember { mutableStateOf<SkinEntry?>(null) }

    val fallbackSkin = remember(bundledSkins) {
        bundledSkins.firstOrNull() ?: SkinEntry(
            id = "empty",
            name = "Default",
            modelType = SkinModelType.CLASSIC,
            builtIn = true,
            pixels64x64 = IntArray(SkinLibraryManager.SKIN_SIZE * SkinLibraryManager.SKIN_SIZE),
        )
    }

    var selectedSkin by remember { mutableStateOf(fallbackSkin) }
    var modelType by remember {
        mutableStateOf(
            runCatching { SkinModelType.valueOf(persistedSkinModel) }.getOrDefault(fallbackSkin.modelType)
        )
    }
    var restoredPersistedSelection by remember { mutableStateOf(false) }
    var showOuterLayer by remember { mutableStateOf(true) }
    var animateWalk by remember { mutableStateOf(true) }
    var cameraYaw by remember { mutableFloatStateOf(-18f) }
    var cameraPitch by remember { mutableFloatStateOf(-6f) }

    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var renamingSkin by remember { mutableStateOf<SkinEntry?>(null) }
    var renameDraft by remember { mutableStateOf("") }

    // Restore persisted selection once (survives panel navigation/restarts).
    LaunchedEffect(persistedSkinId, bundledSkins, localSkins) {
        if (restoredPersistedSelection) return@LaunchedEffect
        val all = bundledSkins + localSkins
        val match = all.find { it.id == persistedSkinId }
        if (match != null) {
            selectedSkin = match
            modelType = runCatching { SkinModelType.valueOf(persistedSkinModel) }.getOrDefault(match.modelType)
        }
        restoredPersistedSelection = true
    }

    // Fetch live account skin when switching official accounts.
    // Do NOT override an explicitly persisted local/bundled selection.
    LaunchedEffect(activeAccount?.id, activeAccount?.skinUrl, restoredPersistedSelection) {
        if (!restoredPersistedSelection) return@LaunchedEffect
        if (activeAccount?.isOfficial == true) {
            val fetched = withContext(Dispatchers.IO) {
                SkinLibraryManager.fetchAccountSkin(
                    url = activeAccount.skinUrl,
                    uuid = activeAccount.id,
                    username = activeAccount.username,
                )
            }
            accountSkin = fetched
            val persistedMatchesLocalOrBundled = (bundledSkins + localSkins).any { it.id == persistedSkinId }
            if (fetched != null && (!persistedMatchesLocalOrBundled || selectedSkin.id == fetched.id)) {
                // Auto-select account skin only when no explicit local/bundled selection is persisted.
                if (!persistedMatchesLocalOrBundled) {
                    selectedSkin = fetched
                    modelType = runCatching { SkinModelType.valueOf(persistedSkinModel) }.getOrDefault(fetched.modelType)
                }
            }
        } else {
            val wasAccount = selectedSkin.isAccount
            accountSkin = null
            if (wasAccount) {
                selectedSkin = localSkins.firstOrNull() ?: fallbackSkin
                modelType = selectedSkin.modelType
                onPersistSelection(selectedSkin.id, modelType)
            }
        }
    }

    val windowLayout = com.moddy.moddylauncher.presentation.theme.LocalWindowLayout.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(
                horizontal = if (windowLayout.isCompact) 14.dp else (28f * style.spacingScale).dp,
                vertical = if (windowLayout.isCompact) 12.dp else (20f * style.spacingScale).dp,
            ),
    ) {
        // Header Row
        if (windowLayout.isCompact) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = tr("skins.title"),
                    color = L4DColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    L4DButton(
                        text = "Default",
                        icon = L4DIcons.Refresh,
                        variant = L4DButtonVariant.Secondary,
                        onClick = {
                            val defaultPreview = if (activeAccount?.isOfficial == true && accountSkin != null) {
                                accountSkin!!
                            } else {
                                fallbackSkin
                            }
                            selectedSkin = defaultPreview
                            modelType = defaultPreview.modelType
                            onPersistSelection("", SkinModelType.CLASSIC)
                            statusMessage = if (activeAccount?.isOfficial == true) {
                                "Reset to default skin (using official Microsoft account skin)."
                            } else {
                                "Reset to default skin (Minecraft Steve/Alex)."
                            }
                            isError = false
                        },
                        modifier = Modifier.weight(1f),
                    )
                    L4DButton(
                        text = tr("skins.import_png"),
                        icon = L4DIcons.Upload,
                        variant = L4DButtonVariant.Primary,
                        onClick = {
                            scope.launch {
                                val chosen = FilePickerController.pick(
                                    mode = FilePickerMode.OPEN_FILE,
                                    title = "Add Minecraft Skin (.png)",
                                    filters = listOf(FilePickerFilter("Minecraft Skin (*.png)", listOf("png"))),
                                ) ?: return@launch
                                val res = withContext(Dispatchers.IO) { SkinLibraryManager.importSkinFile(chosen) }
                                res.onSuccess { entry ->
                                    localSkins = SkinLibraryManager.loadLocalSkins()
                                    selectedSkin = entry
                                    modelType = entry.modelType
                                    onPersistSelection(entry.id, modelType)
                                    statusMessage = "Imported: ${entry.name}"
                                    isError = false
                                }.onFailure { err ->
                                    statusMessage = err.message ?: "Invalid skin PNG."
                                    isError = true
                                }
                            }
                        },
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
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = tr("skins.title"),
                        color = L4DColors.TextPrimary,
                        fontSize = (26f * style.fontScale).sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = tr("skins.subtitle"),
                        color = L4DColors.TextSecondary,
                        fontSize = (12.5f * style.fontScale).sp,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    L4DButton(
                        text = "Default Skin",
                        icon = L4DIcons.Refresh,
                        variant = L4DButtonVariant.Secondary,
                        onClick = {
                            val defaultPreview = if (activeAccount?.isOfficial == true && accountSkin != null) {
                                accountSkin!!
                            } else {
                                fallbackSkin
                            }
                            selectedSkin = defaultPreview
                            modelType = defaultPreview.modelType
                            onPersistSelection("", SkinModelType.CLASSIC)
                            statusMessage = if (activeAccount?.isOfficial == true) {
                                "Reset to default skin (using official Microsoft account skin)."
                            } else {
                                "Reset to default skin (Minecraft Steve/Alex)."
                            }
                            isError = false
                        },
                    )

                    L4DButton(
                        text = tr("skins.import_png"),
                        icon = L4DIcons.Upload,
                        variant = L4DButtonVariant.Primary,
                        onClick = {
                            scope.launch {
                                val chosen = FilePickerController.pick(
                                    mode = FilePickerMode.OPEN_FILE,
                                    title = "Add Minecraft Skin (.png)",
                                    filters = listOf(FilePickerFilter("Minecraft Skin (*.png)", listOf("png"))),
                                ) ?: return@launch
                                val res = withContext(Dispatchers.IO) { SkinLibraryManager.importSkinFile(chosen) }
                                res.onSuccess { entry ->
                                    localSkins = SkinLibraryManager.loadLocalSkins()
                                    selectedSkin = entry
                                    modelType = entry.modelType
                                    onPersistSelection(entry.id, modelType)
                                    statusMessage = "Imported: ${entry.name}"
                                    isError = false
                                }.onFailure { err ->
                                    statusMessage = err.message ?: "Invalid skin PNG."
                                    isError = true
                                }
                            }
                        },
                    )
                }
            }
        }

        if (!statusMessage.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = statusMessage!!,
                color = if (isError) L4DColors.DangerBright else L4DColors.StatusReady,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Spacer(Modifier.height(if (windowLayout.isCompact) 10.dp else 16.dp))

        val previewPane: @Composable (Modifier) -> Unit = { paneMod ->
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = paneMod,
            ) {
                Skin3DViewport(
                    pixels64x64 = selectedSkin.pixels64x64,
                    modelType = modelType,
                    showOuterLayer = showOuterLayer,
                    animateWalk = animateWalk,
                    cameraYawDeg = cameraYaw,
                    cameraPitchDeg = cameraPitch,
                    onCameraDelta = { dy, dp ->
                        cameraYaw = (cameraYaw + dy) % 360f
                        cameraPitch = (cameraPitch + dp).coerceIn(-48f, 48f)
                    },
                    modifier = if (windowLayout.isNarrow) {
                        Modifier.fillMaxWidth().height(290.dp)
                    } else {
                        Modifier.weight(1f).fillMaxWidth()
                    },
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    L4DButton(
                        text = if (modelType == SkinModelType.CLASSIC) tr("skins.model_classic") else tr("skins.model_slim"),
                        variant = L4DButtonVariant.Secondary,
                        onClick = {
                            modelType = if (modelType == SkinModelType.CLASSIC) SkinModelType.SLIM else SkinModelType.CLASSIC
                            onPersistSelection(selectedSkin.id, modelType)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    L4DButton(
                        text = if (showOuterLayer) tr("skins.layer_on") else tr("skins.layer_off"),
                        variant = L4DButtonVariant.Secondary,
                        onClick = { showOuterLayer = !showOuterLayer },
                        modifier = Modifier.weight(1f),
                    )
                    L4DButton(
                        text = if (animateWalk) tr("skins.anim_walk") else tr("skins.anim_idle"),
                        variant = L4DButtonVariant.Secondary,
                        onClick = { animateWalk = !animateWalk },
                        modifier = Modifier.weight(1f),
                    )
                    L4DButton(
                        text = tr("skins.reset_camera"),
                        icon = L4DIcons.Refresh,
                        variant = L4DButtonVariant.Ghost,
                        onClick = {
                            cameraYaw = -18f
                            cameraPitch = -6f
                        },
                    )
                }
            }
        }

        val libraryPane: @Composable (Modifier) -> Unit = { paneMod ->
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = paneMod
                    .clip(panelShape)
                    .background(L4DColors.PanelBg)
                    .border(1.dp, L4DColors.Border, panelShape)
                    .then(if (windowLayout.isNarrow) Modifier else Modifier.verticalScroll(rememberScrollState()))
                    .padding(if (windowLayout.isCompact) 14.dp else 18.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = tr("skins.library_title"),
                        color = L4DColors.TextPrimary,
                        fontSize = (15f * style.fontScale).sp,
                        fontWeight = FontWeight.Bold,
                    )
                    L4DBadge(
                        text = selectedSkin.name,
                        accentColor = L4DColors.AccentBright,
                    )
                }

                accountSkin?.let { acc ->
                    SkinSectionLabel("Current Account")
                    SkinSelectorRow(
                        entry = acc,
                        active = acc.id == selectedSkin.id,
                        itemShape = itemShape,
                        onSelect = {
                            selectedSkin = acc
                            modelType = acc.modelType
                            onPersistSelection(acc.id, modelType)
                        },
                        onDelete = null,
                    )
                    if (onApplySkin != null) {
                        L4DButton(
                            text = if (activeAccount?.isOfficial == true) "Apply to Minecraft account" else "Apply (official account required)",
                            icon = L4DIcons.Upload,
                            variant = L4DButtonVariant.Primary,
                            enabled = !applyingSkin && activeAccount?.isOfficial == true,
                            onClick = { onApplySkin(selectedSkin, modelType) },
                        )
                        if (applyingSkin) {
                            Text(
                                text = "Applying skin to Mojang profile...",
                                color = L4DColors.TextSecondary,
                                fontSize = 11.sp,
                            )
                        }
                        if (!applyStatusMessage.isNullOrBlank()) {
                            Text(
                                text = applyStatusMessage,
                                color = if (applyStatusError) L4DColors.Danger else L4DColors.StatusReady,
                                fontSize = 11.sp,
                            )
                        }
                    }
                    HorizontalDivider(color = L4DColors.Border)
                }

                if (accountSkin == null && onApplySkin != null) {
                    L4DButton(
                        text = if (activeAccount?.isOfficial == true) "Upload to Minecraft account" else "Upload (official account optional)",
                        icon = L4DIcons.Upload,
                        variant = L4DButtonVariant.Secondary,
                        enabled = !applyingSkin && activeAccount?.isOfficial == true,
                        onClick = { onApplySkin(selectedSkin, modelType) },
                    )
                    Text(
                        text = if (activeAccount?.isOfficial == true)
                            "Selected skin is automatically applied locally on launch. Upload to sync it to your official Mojang profile for multiplayer."
                        else
                            "Selected skin is automatically applied in-game on launch (works offline without uploading).",
                        color = L4DColors.TextSecondary,
                        fontSize = 11.sp,
                    )
                    if (applyingSkin) {
                        Text(
                            text = "Applying skin to Mojang profile...",
                            color = L4DColors.TextSecondary,
                            fontSize = 11.sp,
                        )
                    }
                    if (!applyStatusMessage.isNullOrBlank()) {
                        Text(
                            text = applyStatusMessage,
                            color = if (applyStatusError) L4DColors.Danger else L4DColors.StatusReady,
                            fontSize = 11.sp,
                        )
                    }
                    HorizontalDivider(color = L4DColors.Border)
                }

                if (localSkins.isNotEmpty()) {
                    SkinSectionLabel("Saved Skins (${localSkins.size})")

                    renamingSkin?.let { target ->
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(itemShape)
                                .background(L4DColors.SurfaceElevated)
                                .border(1.dp, L4DColors.Accent, itemShape)
                                .padding(10.dp),
                        ) {
                            com.moddy.moddylauncher.presentation.components.L4DTextField(
                                value = renameDraft,
                                onValueChange = { renameDraft = it },
                                label = "Rename Skin",
                                placeholder = target.name,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                L4DButton(
                                    text = tr("common.save"),
                                    icon = L4DIcons.Check,
                                    variant = L4DButtonVariant.Primary,
                                    enabled = renameDraft.isNotBlank(),
                                    onClick = {
                                        val res = SkinLibraryManager.renameLocalSkin(target, renameDraft)
                                        res.onSuccess { updated ->
                                            localSkins = SkinLibraryManager.loadLocalSkins()
                                            if (selectedSkin.id == target.id) {
                                                selectedSkin = updated
                                                onPersistSelection(updated.id, modelType)
                                            }
                                            renamingSkin = null
                                            renameDraft = ""
                                            statusMessage = "Renamed to: ${updated.name}"
                                            isError = false
                                        }.onFailure { err ->
                                            statusMessage = err.message ?: "Failed to rename skin."
                                            isError = true
                                        }
                                    },
                                )
                                L4DButton(
                                    text = tr("common.cancel"),
                                    variant = L4DButtonVariant.Ghost,
                                    onClick = {
                                        renamingSkin = null
                                        renameDraft = ""
                                    },
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        localSkins.forEach { entry ->
                            SkinSelectorRow(
                                entry = entry,
                                active = entry.id == selectedSkin.id,
                                itemShape = itemShape,
                                onSelect = {
                                    selectedSkin = entry
                                    modelType = entry.modelType
                                    onPersistSelection(entry.id, modelType)
                                },
                                onRename = {
                                    renamingSkin = entry
                                    renameDraft = entry.name
                                },
                                onDelete = {
                                    if (renamingSkin?.id == entry.id) {
                                        renamingSkin = null
                                        renameDraft = ""
                                    }
                                    SkinLibraryManager.deleteLocalSkin(entry)
                                    val refreshed = SkinLibraryManager.loadLocalSkins()
                                    localSkins = refreshed
                                    if (selectedSkin.id == entry.id) {
                                        selectedSkin = accountSkin ?: refreshed.firstOrNull() ?: fallbackSkin
                                        modelType = selectedSkin.modelType
                                        onPersistSelection(selectedSkin.id, modelType)
                                    }
                                },
                            )
                        }
                    }
                    HorizontalDivider(color = L4DColors.Border)
                }

                SkinSectionLabel("Default Skins (${bundledSkins.size})")
                if (bundledSkins.isEmpty()) {
                    Text(
                        text = "No bundled skins found in resources/skins/.",
                        color = L4DColors.TextDim,
                        fontSize = 12.sp,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        bundledSkins.forEach { entry ->
                            SkinSelectorRow(
                                entry = entry,
                                active = entry.id == selectedSkin.id,
                                itemShape = itemShape,
                                onSelect = {
                                    selectedSkin = entry
                                    modelType = entry.modelType
                                    onPersistSelection(entry.id, modelType)
                                },
                                onRename = null,
                                onDelete = null,
                            )
                        }
                    }
                }
            }
        }

        if (windowLayout.isNarrow) {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                previewPane(Modifier.fillMaxWidth())
                libraryPane(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                previewPane(Modifier.weight(1.05f).fillMaxHeight())
                libraryPane(Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun SkinSectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        color = L4DColors.TextSecondary,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
    )
}

@Composable
private fun SkinSelectorRow(
    entry: SkinEntry,
    active: Boolean,
    itemShape: RoundedCornerShape,
    onSelect: () -> Unit,
    onRename: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(itemShape)
            .background(if (active) L4DColors.SurfaceElevated else L4DColors.InputBg)
            .border(
                width = 1.dp,
                color = if (active) L4DColors.Accent else L4DColors.Border,
                shape = itemShape,
            )
            .clickable(onClick = onSelect)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = if (active) L4DIcons.Check else L4DIcons.Skin,
                contentDescription = null,
                tint = if (active) L4DColors.AccentBright else L4DColors.TextSecondary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = entry.name,
                color = L4DColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            L4DBadge(
                text = if (entry.modelType == SkinModelType.SLIM) tr("skins.badge_slim") else tr("skins.badge_classic"),
                accentColor = if (active) L4DColors.AccentBright else L4DColors.TextSecondary,
            )
            if (onRename != null) {
                Icon(
                    imageVector = L4DIcons.Edit,
                    contentDescription = tr("common.edit"),
                    tint = L4DColors.TextSecondary,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable(onClick = onRename)
                        .pointerHoverIcon(PointerIcon.Hand),
                )
            }
            if (onDelete != null) {
                Icon(
                    imageVector = L4DIcons.Delete,
                    contentDescription = tr("common.delete"),
                    tint = L4DColors.DangerBright,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable(onClick = onDelete)
                        .pointerHoverIcon(PointerIcon.Hand),
                )
            }
        }
    }
}
