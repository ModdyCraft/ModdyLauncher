package com.moddy.moddylauncher.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.moddy.moddylauncher.core.util.ByteFormatter
import com.moddy.moddylauncher.domain.model.DownloadNotificationState
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
import com.moddy.moddylauncher.presentation.theme.tr

/**
 * Non-blocking in-app download toast styled with Personalization tokens.
 * Clicking opens the full Downloads queue drawer.
 */
@Composable
fun DownloadNotificationHud(
    state: DownloadNotificationState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenDownloads: () -> Unit = {},
) {
    val visible = state.isActive || state.completed || !state.error.isNullOrBlank()
    val style = ModdyTheme.style
    androidx.compose.runtime.LaunchedEffect(state.completed, state.isActive, state.taskId) {
        if (state.completed && !state.isActive && state.error.isNullOrBlank()) {
            kotlinx.coroutines.delay(1400L)
            onDismiss()
        }
    }
    val animatedProgress by animateFloatAsState(
        targetValue = state.progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = style.animMs(180)),
        label = "hud_download_progress",
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(style.animMs(180))) + slideInVertically(tween(style.animMs(180))) { -it / 2 },
        exit = fadeOut(tween(style.animMs(150))) + slideOutVertically(tween(style.animMs(150))) { -it / 2 },
        modifier = modifier,
    ) {
        val statusColor = when {
            !state.error.isNullOrBlank() -> ModdyColors.DangerBright
            state.completed -> ModdyColors.StatusReady
            else -> ModdyColors.Accent
        }
        val cardShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
        val percent = (animatedProgress * 100).toInt().coerceIn(0, 100)
        val speedText = ByteFormatter.formatSpeed(state.speedBytesPerSec)

        Row(
            modifier = Modifier
                .width(360.dp)
                .clip(cardShape)
                .background(ModdyColors.SurfaceElevated)
                .then(
                    if (style.showBorders) {
                        Modifier.border(style.borderWidthDp.dp, ModdyColors.BorderStrong, cardShape)
                    } else {
                        Modifier
                    },
                )
                .clickable(onClick = onOpenDownloads)
                .pointerHoverIcon(PointerIcon.Hand),
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(if (state.isActive) 92.dp else 72.dp)
                    .background(statusColor),
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = when {
                                !state.error.isNullOrBlank() -> ModdyIcons.Warning
                                state.completed -> ModdyIcons.Check
                                else -> ModdyIcons.Download
                            },
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = state.title.ifBlank { tr("downloads.title") },
                            color = ModdyColors.TextPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (state.activeCount > 1) {
                            Spacer(Modifier.width(6.dp))
                            ModdyBadge(text = "+${state.activeCount - 1}", accentColor = ModdyColors.AccentBright)
                        }
                    }

                    if (state.isActive) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (speedText.isNotBlank()) {
                                Text(
                                    text = speedText,
                                    color = ModdyColors.TextSecondary,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                            Text(
                                text = "$percent%",
                                color = statusColor,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    } else {
                        Icon(
                            imageVector = ModdyIcons.Close,
                            contentDescription = tr("common.close"),
                            tint = ModdyColors.TextSecondary,
                            modifier = Modifier
                                .size(15.dp)
                                .clickable(onClick = onDismiss)
                                .pointerHoverIcon(PointerIcon.Hand),
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))

                Text(
                    text = state.stage,
                    color = ModdyColors.TextMenuIdle,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (state.detail.isNotBlank()) {
                    Text(
                        text = state.detail,
                        color = if (!state.error.isNullOrBlank()) ModdyColors.DangerBright else ModdyColors.TextDim,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (state.isActive) {
                    Spacer(Modifier.height(8.dp))
                    val barShape = RoundedCornerShape(3.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(barShape)
                            .background(ModdyColors.Border),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animatedProgress)
                                .clip(barShape)
                                .background(statusColor),
                        )
                    }
                }
            }
        }
    }
}
