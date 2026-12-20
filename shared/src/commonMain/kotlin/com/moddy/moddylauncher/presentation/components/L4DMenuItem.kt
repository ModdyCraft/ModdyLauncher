package com.moddy.moddylauncher.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.presentation.theme.L4DColors

/**
 * Iconic Left 4 Dead typographic menu entry: clean uppercase text,
 * sharp left accent indicator, subtle gradient sweep and gentle slide on hover.
 */
@Composable
fun L4DMenuItem(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    selected: Boolean = false,
    isPrimary: Boolean = false,
    isDanger: Boolean = false,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val highlighted = (hovered || selected) && enabled

    val accentColor = when {
        isDanger -> L4DColors.DangerBright
        else -> L4DColors.Accent
    }

    val targetTextColor = when {
        !enabled -> L4DColors.TextDim
        isDanger && highlighted -> L4DColors.DangerBright
        isPrimary && highlighted -> L4DColors.AccentBright
        isPrimary -> L4DColors.TextPrimary
        highlighted -> Color.White
        else -> L4DColors.TextMenuIdle
    }

    val textColor by animateColorAsState(
        targetValue = targetTextColor,
        animationSpec = tween(durationMillis = 120),
        label = "menu_text_color",
    )

    val slideX by animateDpAsState(
        targetValue = if (highlighted) 8.dp else 0.dp,
        animationSpec = tween(durationMillis = 120),
        label = "menu_slide_x",
    )

    val barWidth by animateDpAsState(
        targetValue = if (highlighted) 3.dp else 0.dp,
        animationSpec = tween(durationMillis = 120),
        label = "menu_bar_width",
    )

    val rowBackground = if (highlighted) {
        Brush.horizontalGradient(
            colors = listOf(
                accentColor.copy(alpha = if (isPrimary) 0.20f else 0.14f),
                Color.White.copy(alpha = 0.04f),
                Color.Transparent,
            ),
        )
    } else {
        Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .background(rowBackground)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
            .padding(vertical = if (isPrimary) 12.dp else 9.dp),
    ) {
        // Sharp Left 4 Dead selection bar
        Box(
            modifier = Modifier
                .width(barWidth)
                .height(if (subtitle != null) 34.dp else 22.dp)
                .background(accentColor),
        )

        Spacer(Modifier.width(if (highlighted) 12.dp else 15.dp))

        Column(
            modifier = Modifier.offset(x = slideX),
        ) {
            Text(
                text = label.uppercase(),
                color = textColor,
                fontSize = if (isPrimary) 24.sp else 16.5.sp,
                fontWeight = if (isPrimary || highlighted) FontWeight.ExtraBold else FontWeight.SemiBold,
                letterSpacing = if (isPrimary) 2.6.sp else 1.7.sp,
                maxLines = 1,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = if (highlighted) L4DColors.TextPrimary.copy(alpha = 0.8f) else L4DColors.TextSecondary,
                    fontSize = 12.sp,
                    letterSpacing = 0.6.sp,
                )
            }
        }
    }
}
