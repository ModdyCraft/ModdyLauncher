package com.moddy.moddylauncher.presentation.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.domain.model.InstanceIcon
import com.moddy.moddylauncher.presentation.theme.L4DColors
import moddylauncher.shared.generated.resources.INSTANCE_DEFAULT
import moddylauncher.shared.generated.resources.Res
import moddylauncher.shared.generated.resources.instance_end
import moddylauncher.shared.generated.resources.instance_hardcore
import moddylauncher.shared.generated.resources.instance_modded
import moddylauncher.shared.generated.resources.instance_nether
import moddylauncher.shared.generated.resources.instance_redstone
import moddylauncher.shared.generated.resources.instance_survival
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

fun drawableForInstanceIcon(iconKey: String?): DrawableResource = when (InstanceIcon.fromKey(iconKey)) {
    InstanceIcon.DEFAULT -> Res.drawable.INSTANCE_DEFAULT
    InstanceIcon.SURVIVAL -> Res.drawable.instance_survival
    InstanceIcon.NETHER -> Res.drawable.instance_nether
    InstanceIcon.END -> Res.drawable.instance_end
    InstanceIcon.REDSTONE -> Res.drawable.instance_redstone
    InstanceIcon.HARDCORE -> Res.drawable.instance_hardcore
    InstanceIcon.MODDED -> Res.drawable.instance_modded
}

@Composable
fun InstanceIconPicker(
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeIcon = InstanceIcon.fromKey(selectedKey)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "ICONO DE INSTANCIA",
                color = L4DColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
            )
            Text(
                text = activeIcon.label.uppercase(),
                color = L4DColors.AccentBright,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
            )
        }
        Spacer(Modifier.height(6.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            InstanceIcon.entries.forEach { icon ->
                val selected = icon == activeIcon
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            if (selected) L4DColors.Accent.copy(alpha = 0.20f) else L4DColors.InputBg,
                        )
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) L4DColors.Accent else L4DColors.Border,
                            shape = RoundedCornerShape(3.dp),
                        )
                        .clickable { onSelect(icon.key) }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .padding(4.dp),
                ) {
                    Image(
                        painter = painterResource(drawableForInstanceIcon(icon.key)),
                        contentDescription = icon.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(2.dp)),
                    )
                }
            }
        }
    }
}
