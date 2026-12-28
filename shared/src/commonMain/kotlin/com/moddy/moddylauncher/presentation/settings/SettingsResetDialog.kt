package com.moddy.moddylauncher.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.process.SandboxEnvironmentInfo
import com.moddy.moddylauncher.core.process.SandboxMechanism
import com.moddy.moddylauncher.core.util.ColorHexUtil
import com.moddy.moddylauncher.domain.model.AccentColorPreset
import com.moddy.moddylauncher.domain.model.BorderIntensity
import com.moddy.moddylauncher.domain.model.CornerRadiusPreset
import com.moddy.moddylauncher.domain.model.JavaRequirementInfo
import com.moddy.moddylauncher.domain.model.LauncherSettings
import com.moddy.moddylauncher.domain.model.MemoryRam
import com.moddy.moddylauncher.domain.model.SidebarStyle
import com.moddy.moddylauncher.domain.model.UiScalePreset
import com.moddy.moddylauncher.presentation.components.ModdyBadge
import com.moddy.moddylauncher.presentation.components.ModdyButton
import com.moddy.moddylauncher.presentation.components.ModdyButtonVariant
import com.moddy.moddylauncher.presentation.components.ModdyDropdown
import com.moddy.moddylauncher.presentation.components.ModdyIcons
import com.moddy.moddylauncher.presentation.components.ModdySegmentedChoice
import com.moddy.moddylauncher.presentation.components.ModdyTextField
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
import com.moddy.moddylauncher.presentation.theme.contrastOn
import com.moddy.moddylauncher.presentation.theme.tr
import org.koin.compose.viewmodel.koinViewModel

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
                        text = "â€¢  $bullet",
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

