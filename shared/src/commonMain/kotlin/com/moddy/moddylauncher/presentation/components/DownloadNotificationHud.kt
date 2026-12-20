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
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.L4DTheme
import com.moddy.moddylauncher.presentation.theme.tr

/**
 * Non-blocking in-app download toast adapting to Modern and Old themes.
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
    val isModern = L4DTheme.isModern
    val animatedProgress by animateFloatAsState(
        targetValue = state.progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 180),
        label = "hud_download_progress",
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut() + slideOutVertically { -it / 2 },
        modifier = modifier,
    ) {
        val statusColor = when {
            !state.error.isNullOrBlank() -> L4DColors.DangerBright
            state.completed -> L4DColors.StatusReady
            else -> L4DColors.Accent
        }
        val cardShape = RoundedCornerShape(if (isModern) 10.dp else 3.dp)
        val percent = (animatedProgress * 100).toInt().coerceIn(0, 100)
        val speedText = ByteFormatter.formatSpeed(state.speedBytesPerSec)

        Row(
            modifier = Modifier
                .width(360.dp)
                .clip(cardShape)
                .background(if (isModern) L4DColors.SurfaceElevated else L4DColors.PanelBg.copy(alpha = 0.96f))
                .border(1.dp, if (isModern) L4DColors.BorderStrong else statusColor.copy(alpha = 0.65f), cardShape)
                .clickable(onClick = onOpenDownloads)
                .pointerHoverIcon(PointerIcon.Hand),
        ) {
            Box(
                modifier = Modifier
                    .width(if (isModern) 3.dp else 4.dp)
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
                                !state.error.isNullOrBlank() -> L4DIcons.Warning
                                state.completed -> L4DIcons.Check
                                else -> L4DIcons.Download
                            },
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = if (isModern) {
                                state.title.ifBlank { tr("downloads.title") }
                            } else {
                                state.title.ifBlank { tr("downloads.title") }.uppercase()
                            },
                            color = L4DColors.TextPrimary,
                            fontSize = if (isModern) 12.5.sp else 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = if (isModern) 0.sp else 1.3.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (state.activeCount > 1) {
                            Spacer(Modifier.width(6.dp))
                            L4DBadge(text = "+${state.activeCount - 1}", accentColor = L4DColors.AccentBright)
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
                                    color = L4DColors.TextSecondary,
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
                            imageVector = L4DIcons.Close,
                            contentDescription = tr("common.close"),
                            tint = L4DColors.TextSecondary,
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
                    color = L4DColors.TextMenuIdle,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (state.detail.isNotBlank()) {
                    Text(
                        text = state.detail,
                        color = if (!state.error.isNullOrBlank()) L4DColors.DangerBright else L4DColors.TextDim,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (state.isActive) {
                    Spacer(Modifier.height(8.dp))
                    val barShape = RoundedCornerShape(if (isModern) 3.dp else 1.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (isModern) 4.dp else 3.dp)
                            .clip(barShape)
                            .background(L4DColors.Border),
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
