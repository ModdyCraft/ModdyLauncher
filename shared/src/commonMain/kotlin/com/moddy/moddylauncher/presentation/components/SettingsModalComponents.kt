package com.moddy.moddylauncher.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme

/**
 * Shared navigation item used in both Global Settings and Instance Settings floating sidebars.
 * Displays a subtle tinted background, vertical #FF7719 indicator bar on the left,
 * and crisp primary text when active across both Dark and Light themes.
 */
@Composable
fun SettingsModalNavItem(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDanger: Boolean = false,
    betaBadge: Boolean = false,
    trailingStatusDot: Boolean = false,
) {
    val style = ModdyTheme.style
    val itemShape = RoundedCornerShape(style.buttonCornerRadiusDp.dp)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(itemShape)
            .background(
                when {
                    active && isDanger -> ModdyColors.Danger.copy(alpha = 0.16f)
                    active -> ModdyColors.Accent.copy(alpha = 0.16f)
                    else -> Color.Transparent
                },
            )
            .clickable(onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 10.dp, vertical = if (style.compactMode) 8.dp else 10.dp),
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(16.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(
                    when {
                        active && isDanger -> ModdyColors.DangerBright
                        active -> ModdyColors.Accent
                        else -> Color.Transparent
                    },
                ),
        )
        Text(
            text = label,
            color = when {
                active && isDanger -> ModdyColors.DangerBright
                active -> ModdyColors.TextPrimary
                else -> ModdyColors.TextSecondary
            },
            fontSize = (13f * style.fontScale).sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (betaBadge) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(ModdyColors.Accent.copy(alpha = 0.18f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = "Beta",
                    color = ModdyColors.Accent,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        if (trailingStatusDot) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(ModdyColors.StatusReady),
            )
        }
    }
}

/**
 * Shared inner settings card used inside the floating right content container of both
 * Global Settings and Instance Settings modals.
 */
@Composable
fun SettingsModalCard(
    modifier: Modifier = Modifier,
    borderColor: Color = ModdyColors.Border,
    content: @Composable ColumnScope.() -> Unit,
) {
    val style = ModdyTheme.style
    val cardShape = RoundedCornerShape(style.inputCornerRadiusDp.dp)
    Column(
        verticalArrangement = Arrangement.spacedBy((10f * style.spacingScale).dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(ModdyColors.InputBg)
            .then(
                if (style.showBorders || borderColor != ModdyColors.Border) {
                    Modifier.border(style.borderWidthDp.coerceAtLeast(1f).dp, borderColor, cardShape)
                } else {
                    Modifier
                },
            )
            .padding((14f * style.spacingScale).dp),
        content = content,
    )
}
