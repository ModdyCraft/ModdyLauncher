package com.moddy.moddylauncher.presentation.instance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.presentation.components.ModdyButton
import com.moddy.moddylauncher.presentation.components.ModdyButtonVariant
import com.moddy.moddylauncher.presentation.components.ModdyIcons
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
import com.moddy.moddylauncher.presentation.theme.tr

@Composable
internal fun ExportInstanceWarningDialog(
    instanceName: String,
    selectedFormat: InstanceExportFormat,
    onSelectFormat: (InstanceExportFormat) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val style = ModdyTheme.style
    val modalShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
    val boxShape = RoundedCornerShape(style.inputCornerRadiusDp.dp)

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .width(500.dp)
                .clip(modalShape)
                .background(ModdyColors.PanelBg)
                .border(1.dp, ModdyColors.BorderStrong, modalShape)
                .padding(22.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = ModdyIcons.Shield,
                    contentDescription = null,
                    tint = ModdyColors.AccentBright,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = tr("instance_io.export_warning_title", instanceName),
                    color = ModdyColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            // Security Warning Card
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(boxShape)
                    .background(ModdyColors.Danger.copy(alpha = 0.12f))
                    .border(1.dp, ModdyColors.Danger.copy(alpha = 0.5f), boxShape)
                    .padding(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = ModdyIcons.Warning,
                        contentDescription = null,
                        tint = ModdyColors.DangerBright,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = tr("instance_io.export_security_heading"),
                        color = ModdyColors.DangerBright,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = tr("instance_io.export_security_body"),
                    color = ModdyColors.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
            }

            // Format Selector (Full Instance Archive vs Modrinth .mrpack)
            Text(
                text = tr("instance_io.export_format_label").uppercase(),
                color = ModdyColors.TextSecondary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                listOf(
                    InstanceExportFormat.MODDY_ARCHIVE to ("instance_io.format_full_title" to "instance_io.format_full_desc"),
                    InstanceExportFormat.MRPACK to ("instance_io.format_mrpack_title" to "instance_io.format_mrpack_desc"),
                ).forEach { (fmt, keys) ->
                    val active = fmt == selectedFormat
                    Column(
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(boxShape)
                            .background(if (active) ModdyColors.Accent.copy(alpha = 0.18f) else ModdyColors.SurfaceElevated)
                            .border(1.dp, if (active) ModdyColors.Accent else ModdyColors.Border, boxShape)
                            .clickable { onSelectFormat(fmt) }
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(12.dp),
                    ) {
                        Text(
                            text = tr(keys.first),
                            color = if (active) ModdyColors.AccentBright else ModdyColors.TextPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = tr(keys.second),
                            color = ModdyColors.TextSecondary,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth(),
            ) {
                ModdyButton(
                    text = tr("common.cancel"),
                    variant = ModdyButtonVariant.Secondary,
                    onClick = onDismiss,
                )
                Spacer(Modifier.width(8.dp))
                ModdyButton(
                    text = tr("instance_io.export_continue"),
                    icon = ModdyIcons.Upload,
                    variant = ModdyButtonVariant.Primary,
                    onClick = onConfirm,
                )
            }
        }
    }
}
