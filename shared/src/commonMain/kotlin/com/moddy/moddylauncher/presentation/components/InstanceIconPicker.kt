package com.moddy.moddylauncher.presentation.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.moddy.moddylauncher.core.icon.IconImportErrorCode
import com.moddy.moddylauncher.core.icon.IconImportException
import com.moddy.moddylauncher.core.icon.InstanceIconManager
import com.moddy.moddylauncher.domain.model.InstanceIcon
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.L4DTheme
import com.moddy.moddylauncher.presentation.theme.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moddylauncher.shared.generated.resources.INSTANCE_DEFAULT
import moddylauncher.shared.generated.resources.Res
import moddylauncher.shared.generated.resources.allDrawableResources
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

data class BuiltInInstanceIconOption(
    val resourceName: String,
    val key: String,
    val label: String,
    val drawable: DrawableResource,
)

/**
 * Dynamically scans Compose drawable resources and exposes ONLY images whose
 * filename/resource name contains the word "instance" (case-insensitive).
 */
fun discoverBuiltInInstanceIcons(): List<BuiltInInstanceIconOption> {
    val all = Res.allDrawableResources
    val filteredNames = InstanceIconManager.filterInstanceDrawableNames(all.keys)
    return filteredNames.mapNotNull { name ->
        val drawable = all[name] ?: return@mapNotNull null
        BuiltInInstanceIconOption(
            resourceName = name,
            key = InstanceIconManager.normalizeBuiltInIconKey(name),
            label = InstanceIconManager.displayLabelForResourceName(name),
            drawable = drawable,
        )
    }
}

private val CachedBuiltInInstanceIcons: List<BuiltInInstanceIconOption> by lazy {
    discoverBuiltInInstanceIcons()
}

fun drawableForInstanceIcon(iconKey: String?): DrawableResource {
    if (iconKey.isNullOrBlank() || InstanceIconManager.isCustomIconKey(iconKey)) {
        return Res.drawable.INSTANCE_DEFAULT
    }
    val normalized = iconKey.trim().lowercase()
    val match = CachedBuiltInInstanceIcons.firstOrNull { opt ->
        opt.key.equals(normalized, ignoreCase = true) ||
            opt.resourceName.equals(normalized, ignoreCase = true)
    }
    return match?.drawable ?: Res.drawable.INSTANCE_DEFAULT
}

/**
 * Unified instance icon renderer used across the entire launcher (Discover, Library,
 * TopBar search, Instance Detail, Instance Editor, Modpack modal, and Legacy theme).
 *
 * Automatically resolves managed custom icons ("custom:<file>.png") from the launcher's
 * internal icons directory, falling back smoothly to the built-in default icon if missing.
 */
@Composable
fun InstanceIconImage(
    iconKey: String?,
    contentDescription: String? = null,
    contentScale: ContentScale = ContentScale.Crop,
    modifier: Modifier = Modifier,
) {
    val customFile = remember(iconKey) {
        InstanceIconManager.resolveCustomIconFile(iconKey)
    }
    if (customFile != null) {
        LocalFileBitmap(
            filePath = customFile.absolutePath,
            modifier = modifier,
            fallback = {
                Image(
                    painter = painterResource(Res.drawable.INSTANCE_DEFAULT),
                    contentDescription = contentDescription,
                    contentScale = contentScale,
                    modifier = modifier,
                )
            },
        )
    } else {
        Image(
            painter = painterResource(drawableForInstanceIcon(iconKey)),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier,
        )
    }
}

/**
 * Sleek compact Instance Icon selector showing the current icon preview alongside a
 * "Change Icon" control that opens a tidy modal picker with:
 * 1) Dynamically discovered built-in icons containing "instance" in their filename
 * 2) Custom image upload (.png, .jpg, .jpeg, .webp) with local resize + safe caching
 */
@Composable
fun InstanceIconPicker(
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    previewSize: Dp = 64.dp,
    enabled: Boolean = true,
) {
    val isModern = L4DTheme.isModern
    val cardShape = RoundedCornerShape(if (isModern) 8.dp else 3.dp)
    val previewShape = RoundedCornerShape(if (isModern) 10.dp else 3.dp)
    var showPickerModal by remember { mutableStateOf(false) }

    val builtInIcons = remember { CachedBuiltInInstanceIcons }
    val isCustom = InstanceIconManager.isCustomIconKey(selectedKey) &&
        InstanceIconManager.resolveCustomIconFile(selectedKey) != null
    val activeLabel = remember(selectedKey, builtInIcons, isCustom) {
        if (isCustom) {
            null
        } else {
            builtInIcons.firstOrNull {
                it.key.equals(selectedKey, ignoreCase = true) ||
                    it.resourceName.equals(selectedKey, ignoreCase = true)
            }?.label ?: InstanceIcon.fromKey(selectedKey).label
        }
    }

    val previewInteraction = remember { MutableInteractionSource() }
    val previewHovered by previewInteraction.collectIsHoveredAsState()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(if (isModern) L4DColors.SurfaceElevated else L4DColors.InputBg)
            .border(1.dp, L4DColors.Border, cardShape)
            .padding(12.dp),
    ) {
        // Clickable rounded preview with subtle hover overlay
        Box(
            modifier = Modifier
                .size(previewSize)
                .clip(previewShape)
                .background(L4DColors.InputBg)
                .border(
                    width = if (previewHovered && enabled) 1.5.dp else 1.dp,
                    color = if (previewHovered && enabled) L4DColors.Accent else L4DColors.BorderStrong,
                    shape = previewShape,
                )
                .hoverable(previewInteraction)
                .clickable(enabled = enabled) { showPickerModal = true }
                .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default),
        ) {
            InstanceIconImage(
                iconKey = selectedKey,
                contentDescription = activeLabel ?: tr("icon.custom_badge"),
                modifier = Modifier.fillMaxSize(),
            )
            if (previewHovered && enabled) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(L4DColors.Background.copy(alpha = 0.62f)),
                ) {
                    Icon(
                        imageVector = L4DIcons.Edit,
                        contentDescription = tr("icon.change_button"),
                        tint = L4DColors.TextPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = tr("icon.section_label").uppercase(),
                color = L4DColors.TextSecondary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = activeLabel ?: tr("icon.custom_label"),
                    color = L4DColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                L4DBadge(
                    text = if (isCustom) tr("icon.custom_badge") else tr("icon.builtin_badge"),
                    accentColor = if (isCustom) L4DColors.Info else L4DColors.Accent,
                )
            }
            Text(
                text = tr("icon.picker_hint"),
                color = L4DColors.TextDim,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        L4DButton(
            text = tr("icon.change_button"),
            icon = L4DIcons.Edit,
            variant = L4DButtonVariant.Secondary,
            enabled = enabled,
            onClick = { showPickerModal = true },
        )
    }

    if (showPickerModal) {
        InstanceIconPickerModal(
            selectedKey = selectedKey,
            builtInIcons = builtInIcons,
            onSelect = { key ->
                onSelect(key)
                showPickerModal = false
            },
            onDismiss = { showPickerModal = false },
        )
    }
}

@Composable
private fun InstanceIconPickerModal(
    selectedKey: String,
    builtInIcons: List<BuiltInInstanceIconOption>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val isModern = L4DTheme.isModern
    val modalShape = RoundedCornerShape(if (isModern) 10.dp else 4.dp)
    val itemShape = RoundedCornerShape(if (isModern) 8.dp else 3.dp)
    val scope = rememberCoroutineScope()

    var importing by remember { mutableStateOf(false) }
    var importError by remember { mutableStateOf<String?>(null) }

    val chooserTitle = tr("icon.file_chooser_title")
    val errNotFound = tr("icon.error_not_found")
    val errUnsupported = tr("icon.error_unsupported")
    val errTooLarge = tr("icon.error_too_large")
    val errCorrupt = tr("icon.error_corrupt")
    val errIo = tr("icon.error_io")

    fun localizeIconError(err: Throwable): String {
        val typed = err as? IconImportException ?: return err.message ?: errIo
        return when (typed.code) {
            IconImportErrorCode.FILE_NOT_FOUND -> errNotFound
            IconImportErrorCode.UNSUPPORTED_FORMAT -> errUnsupported
            IconImportErrorCode.FILE_TOO_LARGE -> errTooLarge
            IconImportErrorCode.CORRUPT_OR_INVALID_IMAGE -> errCorrupt
            IconImportErrorCode.DOWNLOAD_FAILED,
            IconImportErrorCode.IO_ERROR -> errIo
        }
    }

    Dialog(onDismissRequest = { if (!importing) onDismiss() }) {
        Column(
            modifier = Modifier
                .widthIn(min = 440.dp, max = 560.dp)
                .heightIn(max = 600.dp)
                .clip(modalShape)
                .background(L4DColors.PanelBg)
                .border(1.dp, L4DColors.BorderStrong, modalShape)
                .padding(20.dp),
        ) {
            // Modal header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("icon.modal_title"),
                        color = L4DColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tr("icon.modal_subtitle"),
                        color = L4DColors.TextSecondary,
                        fontSize = 12.sp,
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(L4DColors.SurfaceElevated)
                        .clickable(enabled = !importing, onClick = onDismiss)
                        .pointerHoverIcon(if (importing) PointerIcon.Default else PointerIcon.Hand),
                ) {
                    Icon(
                        imageVector = L4DIcons.Close,
                        contentDescription = tr("common.close"),
                        tint = L4DColors.TextSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(thickness = 1.dp, color = L4DColors.Border)
            Spacer(Modifier.height(14.dp))

            if (importing) {
                LinearProgressIndicator(
                    color = L4DColors.Accent,
                    trackColor = L4DColors.SurfaceElevated,
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                )
                Spacer(Modifier.height(10.dp))
            }

            if (!importError.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(itemShape)
                        .background(L4DColors.Danger.copy(alpha = 0.14f))
                        .border(1.dp, L4DColors.Danger.copy(alpha = 0.55f), itemShape)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    Icon(
                        imageVector = L4DIcons.Warning,
                        contentDescription = null,
                        tint = L4DColors.DangerBright,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = importError!!,
                        color = L4DColors.DangerBright,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(12.dp))
            }

            // Custom upload banner card
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(itemShape)
                    .background(L4DColors.SurfaceElevated)
                    .border(1.dp, L4DColors.Border, itemShape)
                    .padding(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("icon.custom_section_title"),
                        color = L4DColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tr("icon.custom_formats_hint"),
                        color = L4DColors.TextSecondary,
                        fontSize = 11.sp,
                    )
                }
                Spacer(Modifier.width(12.dp))
                L4DButton(
                    text = if (importing) tr("common.loading") else tr("icon.add_custom_button"),
                    icon = L4DIcons.Upload,
                    variant = L4DButtonVariant.Primary,
                    enabled = !importing,
                    onClick = {
                        importError = null
                        importing = true
                        scope.launch {
                            val chosen = withContext(Dispatchers.IO) {
                                runCatching { InstanceIconManager.openCustomIconFileChooser(chooserTitle) }.getOrNull()
                            }
                            if (chosen == null) {
                                importing = false
                                return@launch
                            }
                            val result = withContext(Dispatchers.IO) {
                                InstanceIconManager.importCustomIconFromFile(chosen)
                            }
                            importing = false
                            result.onSuccess { managedKey ->
                                onSelect(managedKey)
                            }.onFailure { err ->
                                importError = localizeIconError(err)
                            }
                        }
                    },
                )
            }

            Spacer(Modifier.height(16.dp))

            // Built-in instance-filtered icons header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = tr("icon.builtin_section_title").uppercase(),
                    color = L4DColors.TextSecondary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                )
                Text(
                    text = "${builtInIcons.size}",
                    color = L4DColors.TextDim,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Spacer(Modifier.height(10.dp))

            // Clean 4-column scrollable grid of dynamically discovered *instance* icons
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                builtInIcons.chunked(4).forEach { rowItems ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        rowItems.forEach { option ->
                            val selected = !InstanceIconManager.isCustomIconKey(selectedKey) && (
                                option.key.equals(selectedKey, ignoreCase = true) ||
                                    option.resourceName.equals(selectedKey, ignoreCase = true)
                                )
                            val hoverInteraction = remember { MutableInteractionSource() }
                            val hovered by hoverInteraction.collectIsHoveredAsState()

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(itemShape)
                                    .background(
                                        when {
                                            selected -> L4DColors.Accent.copy(alpha = 0.16f)
                                            hovered -> L4DColors.SurfaceHover
                                            else -> L4DColors.SurfaceElevated
                                        },
                                    )
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = when {
                                            selected -> L4DColors.Accent
                                            hovered -> L4DColors.BorderStrong
                                            else -> L4DColors.Border
                                        },
                                        shape = itemShape,
                                    )
                                    .hoverable(hoverInteraction)
                                    .clickable(enabled = !importing) { onSelect(option.key) }
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .padding(10.dp),
                            ) {
                                Box(modifier = Modifier.size(56.dp)) {
                                    Image(
                                        painter = painterResource(option.drawable),
                                        contentDescription = option.label,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(if (isModern) 8.dp else 2.dp)),
                                    )
                                    if (selected) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .align(Alignment.TopEnd)
                                                .padding(2.dp)
                                                .clip(CircleShape)
                                                .background(L4DColors.Accent),
                                        ) {
                                            Icon(
                                                imageVector = L4DIcons.Check,
                                                contentDescription = null,
                                                tint = L4DColors.TextPrimary,
                                                modifier = Modifier.size(11.dp),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = option.label,
                                    color = if (selected) L4DColors.TextPrimary else L4DColors.TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        repeat(4 - rowItems.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth(),
            ) {
                L4DButton(
                    text = tr("common.close"),
                    variant = L4DButtonVariant.Secondary,
                    enabled = !importing,
                    onClick = onDismiss,
                )
            }
        }
    }
}
