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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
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
import com.moddy.moddylauncher.core.skin.SkinPaintRegion
import com.moddy.moddylauncher.domain.model.MinecraftAccount
import com.moddy.moddylauncher.presentation.components.L4DBadge
import com.moddy.moddylauncher.presentation.components.L4DButton
import com.moddy.moddylauncher.presentation.components.L4DButtonVariant
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.components.L4DTextField
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.L4DTheme
import com.moddy.moddylauncher.presentation.theme.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val PainterSwatches = listOf(
    Color(0xFF0078F2),
    Color(0xFF10B981),
    Color(0xFFEF4444),
    Color(0xFFF59E0B),
    Color(0xFF8B5CF6),
    Color(0xFFEC4899),
    Color(0xFF06B6D4),
    Color(0xFF1F2937),
    Color(0xFFE5E7EB),
    Color(0xFFC69C72),
    Color(0xFF5D4037),
    Color(0xFF22C55E),
)

/**
 * 3D Skin Editor / Viewer screen featuring the interactive mouse-tracking 3D player model,
 * built-in + official account + local skin library, native/custom PNG import & export,
 * Classic/Slim model switcher, and quick live region painter.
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

    val presets = remember { SkinLibraryManager.builtInPresets() }
    var localSkins by remember { mutableStateOf(SkinLibraryManager.loadLocalSkins()) }
    var accountSkin by remember { mutableStateOf<SkinEntry?>(null) }

    var selectedSkin by remember { mutableStateOf(presets.first()) }
    var activePixels by remember { mutableStateOf(presets.first().pixels64x64.copyOf()) }
    var modelType by remember { mutableStateOf(presets.first().modelType) }
    var showOuterLayer by remember { mutableStateOf(true) }
    var animateWalk by remember { mutableStateOf(true) }
    var cameraYaw by remember { mutableFloatStateOf(-18f) }
    var cameraPitch by remember { mutableFloatStateOf(-6f) }

    var activePaintRegion by remember { mutableStateOf(SkinPaintRegion.SHIRT) }
    var saveNameInput by remember { mutableStateOf("My Custom Skin") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    // Automatically load the signed-in official account's live skin if available
    LaunchedEffect(activeAccount?.id, activeAccount?.skinUrl) {
        if (activeAccount?.isOfficial == true) {
            val fetched = withContext(Dispatchers.IO) {
                SkinLibraryManager.fetchAccountSkin(
                    url = activeAccount.skinUrl,
                    uuid = activeAccount.id,
                    username = activeAccount.username,
                )
            }
            if (fetched != null) {
                accountSkin = fetched
                selectedSkin = fetched
                activePixels = fetched.pixels64x64.copyOf()
                modelType = fetched.modelType
            }
        }
    }

    val allSkins = remember(accountSkin, localSkins, presets) {
        buildList {
            accountSkin?.let { add(it) }
            addAll(localSkins)
            addAll(presets)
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

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                L4DButton(
                    text = tr("skins.import_png"),
                    icon = L4DIcons.Upload,
                    variant = L4DButtonVariant.Secondary,
                    onClick = {
                        scope.launch {
                            val chosen = FilePickerController.pick(
                                mode = FilePickerMode.OPEN_FILE,
                                title = "Import Minecraft Skin (.png)",
                                filters = listOf(FilePickerFilter("Minecraft Skin (*.png)", listOf("png"))),
                            ) ?: return@launch
                            val res = withContext(Dispatchers.IO) { SkinLibraryManager.importSkinFile(chosen) }
                            res.onSuccess { entry ->
                                localSkins = SkinLibraryManager.loadLocalSkins()
                                selectedSkin = entry
                                activePixels = entry.pixels64x64.copyOf()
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
                L4DButton(
                    text = tr("skins.export_png"),
                    icon = L4DIcons.Download,
                    variant = L4DButtonVariant.Primary,
                    onClick = {
                        scope.launch {
                            val safeName = selectedSkin.name.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "skin" }
                            val dest = FilePickerController.pick(
                                mode = FilePickerMode.SAVE_FILE,
                                title = "Export Minecraft Skin (.png)",
                                defaultFileName = "$safeName.png",
                                filters = listOf(FilePickerFilter("PNG Image (*.png)", listOf("png"))),
                            ) ?: return@launch
                            val res = runCatching {
                                withContext(Dispatchers.IO) { SkinLibraryManager.exportSkinPng(activePixels, dest) }
                            }
                            res.onSuccess { out ->
                                statusMessage = out.name
                                isError = false
                            }.onFailure { err ->
                                statusMessage = err.message ?: "Export failed."
                                isError = true
                            }
                        }
                    },
                )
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

        Spacer(Modifier.height(16.dp))

        // Main Two-Column Stage: Left 3D Interactive Viewport + Right Library & Painter
        Row(
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            // Left: 3D Viewport + Controls
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1.05f).fillMaxHeight(),
            ) {
                Skin3DViewport(
                    pixels64x64 = activePixels,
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

                // Viewport Quick Controls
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

            // Right: Skin Library + Quick Region Editor
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(panelShape)
                    .background(L4DColors.PanelBg)
                    .border(1.dp, L4DColors.Border, panelShape)
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
            ) {
                // 1. Skin Selector Library
                Text(
                    text = tr("skins.library_title"),
                    color = L4DColors.TextPrimary,
                    fontSize = (15f * style.fontScale).sp,
                    fontWeight = FontWeight.Bold,
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    allSkins.forEach { entry ->
                        val active = entry.id == selectedSkin.id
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
                                .clickable {
                                    selectedSkin = entry
                                    activePixels = entry.pixels64x64.copyOf()
                                    modelType = entry.modelType
                                    saveNameInput = "${entry.name} Custom"
                                }
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = L4DIcons.Skin,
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
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                L4DBadge(
                                    text = if (entry.modelType == SkinModelType.SLIM) tr("skins.badge_slim") else tr("skins.badge_classic"),
                                    accentColor = L4DColors.TextSecondary,
                                )
                                if (!entry.builtIn) {
                                    Icon(
                                        imageVector = L4DIcons.Delete,
                                        contentDescription = tr("common.delete"),
                                        tint = L4DColors.DangerBright,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable {
                                                SkinLibraryManager.deleteLocalSkin(entry)
                                                localSkins = SkinLibraryManager.loadLocalSkins()
                                                if (selectedSkin.id == entry.id) {
                                                    selectedSkin = presets.first()
                                                    activePixels = presets.first().pixels64x64.copyOf()
                                                }
                                            }
                                            .pointerHoverIcon(PointerIcon.Hand),
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = L4DColors.Border)

                // 2. Quick Live Skin Customizer (Region Tint)
                Text(
                    text = tr("skins.editor_title"),
                    color = L4DColors.TextPrimary,
                    fontSize = (15f * style.fontScale).sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = tr("skins.editor_desc"),
                    color = L4DColors.TextSecondary,
                    fontSize = 11.5.sp,
                )

                // Region selector chips
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    SkinPaintRegion.entries.take(3).forEach { reg ->
                        val active = reg == activePaintRegion
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(itemShape)
                                .background(if (active) L4DColors.Accent.copy(alpha = 0.2f) else L4DColors.InputBg)
                                .border(1.dp, if (active) L4DColors.Accent else L4DColors.Border, itemShape)
                                .clickable { activePaintRegion = reg }
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(vertical = 7.dp),
                        ) {
                            Text(
                                text = tr(reg.labelKey),
                                color = if (active) L4DColors.AccentBright else L4DColors.TextSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    SkinPaintRegion.entries.drop(3).forEach { reg ->
                        val active = reg == activePaintRegion
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(itemShape)
                                .background(if (active) L4DColors.Accent.copy(alpha = 0.2f) else L4DColors.InputBg)
                                .border(1.dp, if (active) L4DColors.Accent else L4DColors.Border, itemShape)
                                .clickable { activePaintRegion = reg }
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(vertical = 7.dp),
                        ) {
                            Text(
                                text = tr(reg.labelKey),
                                color = if (active) L4DColors.AccentBright else L4DColors.TextSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                // Color Swatches Grid
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    PainterSwatches.take(6).forEach { swatch ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(1.dp, L4DColors.BorderStrong, CircleShape)
                                .clickable {
                                    activePixels = SkinLibraryManager.applyRegionTint(
                                        activePixels,
                                        activePaintRegion,
                                        swatch.toArgb(),
                                    )
                                }
                                .pointerHoverIcon(PointerIcon.Hand),
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    PainterSwatches.drop(6).forEach { swatch ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(1.dp, L4DColors.BorderStrong, CircleShape)
                                .clickable {
                                    activePixels = SkinLibraryManager.applyRegionTint(
                                        activePixels,
                                        activePaintRegion,
                                        swatch.toArgb(),
                                    )
                                }
                                .pointerHoverIcon(PointerIcon.Hand),
                        )
                    }
                }

                // Save edited skin to library
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    L4DTextField(
                        value = saveNameInput,
                        onValueChange = { saveNameInput = it },
                        label = tr("skins.save_name_label"),
                        placeholder = "My Skin",
                        modifier = Modifier.weight(1f),
                    )
                    L4DButton(
                        text = tr("skins.save_to_library"),
                        icon = L4DIcons.Check,
                        variant = L4DButtonVariant.Primary,
                        onClick = {
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    SkinLibraryManager.saveCustomSkin(saveNameInput, activePixels, modelType)
                                }
                                res.onSuccess { saved ->
                                    localSkins = SkinLibraryManager.loadLocalSkins()
                                    selectedSkin = saved
                                    statusMessage = saved.name
                                    isError = false
                                }.onFailure { err ->
                                    statusMessage = err.message ?: "Failed to save skin."
                                    isError = true
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}
