package com.moddy.moddylauncher.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.L4DTheme
import com.moddy.moddylauncher.presentation.theme.contrastOn

/**
 * Dual-mode navigation entry:
 * - Modern: sleek Epic Games Launcher rounded sidebar pill with leading icon, subtle elevation, and optional badge.
 * - Old: iconic Left 4 Dead uppercase typographic menu entry with left accent bar and gradient sweep.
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
    icon: ImageVector? = null,
    badgeCount: Int = 0,
) {
    val isModern = L4DTheme.isModern
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val highlighted = (hovered || selected) && enabled

    val accentColor = if (isDanger) L4DColors.DangerBright else L4DColors.Accent

    if (isModern) {
        val pillShape = RoundedCornerShape(L4DTheme.style.buttonCornerRadiusDp.coerceIn(6f, 14f).dp)
        val targetBg = when {
            !enabled -> Color.Transparent
            selected && isDanger -> L4DColors.Danger.copy(alpha = 0.16f)
            selected -> L4DColors.SurfaceElevated
            hovered && isDanger -> L4DColors.Danger.copy(alpha = 0.10f)
            hovered -> L4DColors.SurfaceHover.copy(alpha = 0.72f)
            else -> Color.Transparent
        }
        val bgColor by animateColorAsState(targetBg, animationSpec = tween(120), label = "modern_nav_bg")

        val targetTextColor = when {
            !enabled -> L4DColors.TextDim
            isDanger && highlighted -> L4DColors.DangerBright
            selected -> L4DColors.TextPrimary
            hovered -> L4DColors.TextPrimary
            else -> L4DColors.TextMenuIdle
        }
        val textColor by animateColorAsState(targetTextColor, animationSpec = tween(120), label = "modern_nav_text")

        val targetIconColor = when {
            !enabled -> L4DColors.TextDim
            isDanger -> L4DColors.DangerBright
            selected -> L4DColors.AccentBright
            hovered -> L4DColors.TextPrimary
            else -> L4DColors.TextSecondary
        }
        val iconColor by animateColorAsState(targetIconColor, animationSpec = tween(120), label = "modern_nav_icon")

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = modifier
                .fillMaxWidth()
                .clip(pillShape)
                .background(bgColor)
                .border(
                    width = 1.dp,
                    color = if (selected) L4DColors.BorderStrong else Color.Transparent,
                    shape = pillShape,
                )
                .clickable(
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                )
                .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(18.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(accentColor),
                )
            }
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(17.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    color = textColor,
                    fontSize = 13.5.sp,
                    fontWeight = if (selected || isPrimary) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = L4DColors.TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (badgeCount > 0) {
                val badgeBg = L4DColors.Accent
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(badgeBg)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = badgeCount.toString(),
                        color = contrastOn(badgeBg),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        return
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
            modifier = Modifier
                .weight(1f)
                .offset(x = slideX),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = label.uppercase(),
                    color = textColor,
                    fontSize = if (isPrimary) 24.sp else 16.5.sp,
                    fontWeight = if (isPrimary || highlighted) FontWeight.ExtraBold else FontWeight.SemiBold,
                    letterSpacing = if (isPrimary) 2.6.sp else 1.7.sp,
                    maxLines = 1,
                )
                if (badgeCount > 0) {
                    L4DBadge(text = badgeCount.toString(), accentColor = L4DColors.AccentBright)
                }
            }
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
