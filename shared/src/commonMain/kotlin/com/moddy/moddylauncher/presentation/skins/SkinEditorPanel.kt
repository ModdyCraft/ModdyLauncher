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
    var modelType by remember { mutableStateOf(fallbackSkin.modelType) }
    var showOuterLayer by remember { mutableStateOf(true) }
    var animateWalk by remember { mutableStateOf(true) }
    var cameraYaw by remember { mutableFloatStateOf(-18f) }
    var cameraPitch by remember { mutableFloatStateOf(-6f) }

    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    // Fetch live account skin when switching official accounts
    LaunchedEffect(activeAccount?.id, activeAccount?.skinUrl) {
        if (activeAccount?.isOfficial == true) {
            val fetched = withContext(Dispatchers.IO) {
                SkinLibraryManager.fetchAccountSkin(
                    url = activeAccount.skinUrl,
                    uuid = activeAccount.id,
                    username = activeAccount.username,
                )
            }
            accountSkin = fetched
            if (fetched != null) {
                selectedSkin = fetched
                modelType = fetched.modelType
            }
        } else {
            val wasAccount = selectedSkin.isAccount
            accountSkin = null
            if (wasAccount) {
                selectedSkin = localSkins.firstOrNull() ?: fallbackSkin
                modelType = selectedSkin.modelType
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = (28f * style.spacingScale).dp, vertical = (20f * style.spacingScale).dp),
    ) {
        // Header Row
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
                            statusMessage = entry.name
                            isError = false
                        }.onFailure { err ->
                            statusMessage = err.message ?: "Invalid skin PNG."
                            isError = true
                        }
                    }
                },
            )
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

        Spacer(Modifier.height(16.dp))

        // Main Two-Column Stage: Left 3D Preview + Right Clean Skin Library
        Row(
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            // Left: 3D Preview + View Controls
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1.05f).fillMaxHeight(),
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
                    modifier = Modifier.weight(1f).fillMaxWidth(),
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

            // Right: Skin Selector Library (Modrinth App-style)
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(panelShape)
                    .background(L4DColors.PanelBg)
                    .border(1.dp, L4DColors.Border, panelShape)
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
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
                        },
                        onDelete = null,
                    )
                    HorizontalDivider(color = L4DColors.Border)
                }

                if (localSkins.isNotEmpty()) {
                    SkinSectionLabel("Saved Skins (${localSkins.size})")
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        localSkins.forEach { entry ->
                            SkinSelectorRow(
                                entry = entry,
                                active = entry.id == selectedSkin.id,
                                itemShape = itemShape,
                                onSelect = {
                                    selectedSkin = entry
                                    modelType = entry.modelType
                                },
                                onDelete = {
                                    SkinLibraryManager.deleteLocalSkin(entry)
                                    val refreshed = SkinLibraryManager.loadLocalSkins()
                                    localSkins = refreshed
                                    if (selectedSkin.id == entry.id) {
                                        selectedSkin = accountSkin ?: refreshed.firstOrNull() ?: fallbackSkin
                                        modelType = selectedSkin.modelType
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
                                },
                                onDelete = null,
                            )
                        }
                    }
                }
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
    onDelete: (() -> Unit)?,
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
