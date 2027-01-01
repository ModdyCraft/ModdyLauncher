package com.moddy.moddylauncher.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.moddy.moddylauncher.presentation.components.ModdyButton
import com.moddy.moddylauncher.presentation.components.ModdyButtonVariant
import com.moddy.moddylauncher.presentation.components.ModdyIcons
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
import com.moddy.moddylauncher.presentation.theme.tr

@Composable
internal fun FactoryResetConfirmationDialog(
    deleteInstances: Boolean,
    resetting: Boolean,
    error: String?,
    onToggleDeleteInstances: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val style = ModdyTheme.style
    val modalShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
    val boxShape = RoundedCornerShape(style.inputCornerRadiusDp.dp)

    Dialog(onDismissRequest = { if (!resetting) onDismiss() }) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .widthIn(min = 460.dp, max = 560.dp)
                .clip(modalShape)
                .background(ModdyColors.PanelBg)
                .border(1.dp, ModdyColors.Danger.copy(alpha = 0.7f), modalShape)
                .padding(22.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = ModdyIcons.Warning,
                    contentDescription = null,
                    tint = ModdyColors.DangerBright,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = tr("reset.dialog_title"),
                    color = ModdyColors.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            Text(
                text = tr("reset.dialog_warning"),
                color = ModdyColors.TextSecondary,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
            )

            // Summary list of what will be wiped
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(boxShape)
                    .background(ModdyColors.InputBg)
                    .border(1.dp, ModdyColors.Border, boxShape)
                    .padding(12.dp),
            ) {
                listOf(
                    tr("reset.wipe_settings"),
                    tr("reset.wipe_sessions"),
                    tr("reset.wipe_caches"),
                ).forEach { bullet ->
                    Text(
                        text = "\u2022  $bullet",
                        color = ModdyColors.TextMenuIdle,
                        fontSize = 12.sp,
                    )
                }
            }

            // Optional checkbox: keep or delete Minecraft instances & worlds
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(boxShape)
                    .background(
                        if (deleteInstances) ModdyColors.Danger.copy(alpha = 0.14f) else ModdyColors.SurfaceElevated,
                    )
                    .border(
                        width = 1.dp,
                        color = if (deleteInstances) ModdyColors.DangerBright else ModdyColors.Border,
                        shape = boxShape,
                    )
                    .clickable(enabled = !resetting) { onToggleDeleteInstances(!deleteInstances) }
                    .pointerHoverIcon(PointerIcon.Hand)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Checkbox(
                    checked = deleteInstances,
                    onCheckedChange = { if (!resetting) onToggleDeleteInstances(it) },
                    colors = CheckboxDefaults.colors(
                        checkedColor = ModdyColors.Danger,
                        uncheckedColor = ModdyColors.TextSecondary,
                        checkmarkColor = Color.White,
                    ),
                )
                Spacer(Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("reset.delete_instances_checkbox"),
                        color = if (deleteInstances) ModdyColors.DangerBright else ModdyColors.TextPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = tr("reset.delete_instances_hint"),
                        color = ModdyColors.TextSecondary,
                        fontSize = 11.sp,
                    )
                }
            }

            if (!error.isNullOrBlank()) {
                Text(
                    text = error,
                    color = ModdyColors.DangerBright,
                    fontSize = 11.5.sp,
                )
            }

            if (resetting) {
                LinearProgressIndicator(
                    color = ModdyColors.DangerBright,
                    trackColor = ModdyColors.SurfaceElevated,
                    modifier = Modifier.fillMaxWidth().height(3.dp),
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ModdyButton(
                    text = tr("common.cancel"),
                    variant = ModdyButtonVariant.Secondary,
                    enabled = !resetting,
                    onClick = onDismiss,
                )
                ModdyButton(
                    text = if (resetting) tr("reset.in_progress") else tr("reset.confirm_button"),
                    icon = ModdyIcons.Delete,
                    variant = ModdyButtonVariant.Danger,
                    enabled = !resetting,
                    onClick = onConfirm,
                )
            }
        }
    }
}

