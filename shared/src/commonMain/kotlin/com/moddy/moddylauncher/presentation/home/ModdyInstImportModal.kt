package com.moddy.moddylauncher.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moddy.moddylauncher.core.util.ByteFormatter
import com.moddy.moddylauncher.domain.usecase.InstanceArchivePreview
import com.moddy.moddylauncher.presentation.components.ModdyButton
import com.moddy.moddylauncher.presentation.components.ModdyButtonVariant
import com.moddy.moddylauncher.presentation.components.ModdyIcons
import com.moddy.moddylauncher.presentation.components.ModdyTextField
import com.moddy.moddylauncher.presentation.components.RegisterModalBlur
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.tr

/**
 * Preloaded Import Instance modal opened automatically when a `.moddyinst` file is
 * double-clicked in the OS file explorer, passed via CLI args, forwarded via single-instance IPC,
 * or picked manually in the launcher.
 */
@Composable
fun ModdyInstImportModal(
    preview: InstanceArchivePreview,
    instanceName: String,
    importing: Boolean,
    error: String?,
    onNameChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    RegisterModalBlur()
    val modalShape = RoundedCornerShape(14.dp)
    val cardShape = RoundedCornerShape(10.dp)

    Dialog(
        onDismissRequest = { if (!importing) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth(0.90f)
                .clip(modalShape)
                .background(ModdyColors.Background)
                .padding(22.dp),
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(ModdyColors.Accent.copy(alpha = 0.16f)),
                    ) {
                        Icon(
                            imageVector = ModdyIcons.Upload,
                            contentDescription = null,
                            tint = ModdyColors.Accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column {
                        Text(
                            text = tr("moddyinst.import_title"),
                            color = ModdyColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = preview.archiveFile.name,
                            color = ModdyColors.TextSecondary,
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(ModdyColors.PanelBg)
                        .clickable(enabled = !importing, onClick = onDismiss)
                        .pointerHoverIcon(if (importing) PointerIcon.Default else PointerIcon.Hand),
                ) {
                    Icon(
                        imageVector = ModdyIcons.Close,
                        contentDescription = tr("common.close"),
                        tint = ModdyColors.TextPrimary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            // Editable Instance Name
            ModdyTextField(
                value = instanceName,
                onValueChange = onNameChange,
                label = tr("moddyinst.instance_name_label"),
                placeholder = preview.instanceName,
                enabled = !importing,
                modifier = Modifier.fillMaxWidth(),
            )

            // Package Metadata Summary
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(ModdyColors.PanelBg)
                    .padding(14.dp),
            ) {
                val loaderDisplay = if (preview.loaderVersion.isNotBlank()) {
                    "${preview.loaderName} ${preview.loaderVersion}"
                } else {
                    preview.loaderName
                }
                ArchiveMetadataRow(
                    label = tr("moddyinst.mc_version"),
                    value = preview.minecraftVersion,
                )
                ArchiveMetadataRow(
                    label = tr("moddyinst.loader"),
                    value = loaderDisplay,
                )
                ArchiveMetadataRow(
                    label = tr("moddyinst.size"),
                    value = "${ByteFormatter.format(preview.archiveSizeBytes)} (${tr("moddyinst.est_size", ByteFormatter.format(preview.estimatedUncompressedBytes))})",
                )
                ArchiveMetadataRow(
                    label = tr("moddyinst.contents"),
                    value = buildString {
                        append("${preview.modCount} mods")
                        if (preview.includesSaves) {
                            append(" \u2022 ${tr("moddyinst.includes_worlds")}")
                        }
                    },
                )
            }

            // Sandbox Safety Note
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(ModdyColors.Accent.copy(alpha = 0.10f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Icon(
                    imageVector = ModdyIcons.Shield,
                    contentDescription = null,
                    tint = ModdyColors.Accent,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = tr("moddyinst.sandbox_note"),
                    color = ModdyColors.TextSecondary,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                )
            }

            if (!error.isNullOrBlank()) {
                Text(
                    text = error,
                    color = ModdyColors.DangerBright,
                    fontSize = 12.sp,
                )
            }

            Spacer(Modifier.height(2.dp))

            // Footer Actions
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ModdyButton(
                    text = tr("common.cancel"),
                    variant = ModdyButtonVariant.Secondary,
                    enabled = !importing,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                ModdyButton(
                    text = if (importing) tr("common.loading") else tr("moddyinst.import_button"),
                    icon = ModdyIcons.Check,
                    variant = ModdyButtonVariant.Primary,
                    enabled = !importing && instanceName.trim().isNotBlank(),
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ArchiveMetadataRow(
    label: String,
    value: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            color = ModdyColors.TextSecondary,
            fontSize = 12.sp,
        )
        Text(
            text = value,
            color = ModdyColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
