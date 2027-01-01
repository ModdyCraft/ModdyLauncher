package com.moddy.moddylauncher.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
import com.moddy.moddylauncher.presentation.theme.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Shared animated modal shell used by both Global Launcher Settings and Instance Settings.
 * Provides consistent Dialog presentation, root backdrop blur (`RegisterModalBlur`),
 * scrim fade, smooth scale+fade open/close transitions (respecting Reduce Motion),
 * unified header bar with circular close button, and identical sizing/borders.
 */
@Composable
fun SettingsModalShell(
    onDismiss: () -> Unit,
    headerContent: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.(requestClose: () -> Unit) -> Unit,
) {
    RegisterModalBlur()
    val style = ModdyTheme.style
    val scope = rememberCoroutineScope()
    var visible by remember { mutableStateOf(style.reduceMotion) }
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        visible = true
    }

    val requestClose: () -> Unit = {
        if (!closing) {
            closing = true
            if (style.reduceMotion) {
                onDismiss()
            } else {
                visible = false
                scope.launch {
                    delay(145L)
                    onDismiss()
                }
            }
        }
    }

    val enterDuration = if (style.reduceMotion) 0 else 180
    val exitDuration = if (style.reduceMotion) 0 else 140
    val scrimAlpha by animateFloatAsState(
        targetValue = if (visible) 0.42f else 0f,
        animationSpec = tween(durationMillis = if (visible) enterDuration else exitDuration),
        label = "settings_modal_scrim",
    )

    Dialog(
        onDismissRequest = requestClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrimAlpha))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = requestClose,
                )
                .padding(horizontal = 24.dp, vertical = 20.dp),
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(enterDuration)) + scaleIn(initialScale = 0.96f, animationSpec = tween(enterDuration)),
                exit = fadeOut(tween(exitDuration)) + scaleOut(targetScale = 0.96f, animationSpec = tween(exitDuration)),
            ) {
                val modalShape = RoundedCornerShape(14.dp)
                val closeInteraction = remember { MutableInteractionSource() }
                val closeHovered by closeInteraction.collectIsHoveredAsState()

                Column(
                    modifier = Modifier
                        .widthIn(max = 1040.dp)
                        .heightIn(max = 920.dp)
                        .fillMaxWidth(0.92f)
                        .fillMaxHeight(0.86f)
                        .clip(modalShape)
                        .background(ModdyColors.Background)
                        .border(1.dp, ModdyColors.BorderStrong.copy(alpha = 0.55f), modalShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ModdyColors.InputBg)
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                            content = headerContent,
                        )

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(if (closeHovered) ModdyColors.SurfaceHover else ModdyColors.PanelBg)
                                .hoverable(closeInteraction)
                                .clickable(onClick = requestClose)
                                .pointerHoverIcon(PointerIcon.Hand),
                        ) {
                            Icon(
                                imageVector = ModdyIcons.Close,
                                contentDescription = tr("common.close"),
                                tint = ModdyColors.TextPrimary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }

                    content(requestClose)
                }
            }
        }
    }
}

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
