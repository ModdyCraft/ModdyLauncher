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
import com.moddy.moddylauncher.domain.model.DownloadNotificationState
import com.moddy.moddylauncher.presentation.theme.L4DColors

/**
 * In-app Left 4 Dead HUD notification showing real-time instance file downloads.
 */
@Composable
fun DownloadNotificationHud(
    state: DownloadNotificationState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visible = state.isActive || state.completed || !state.error.isNullOrBlank()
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

        val percent = (animatedProgress * 100).toInt().coerceIn(0, 100)

        Row(
            modifier = Modifier
                .width(340.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(L4DColors.PanelBg.copy(alpha = 0.95f))
                .border(1.dp, statusColor.copy(alpha = 0.65f), RoundedCornerShape(3.dp)),
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(if (state.isActive) 86.dp else 68.dp)
                    .background(statusColor),
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
                                state.completed -> L4DIcons.Check
                                else -> L4DIcons.Download
                            },
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = state.title.ifBlank { "DESCARGA" }.uppercase(),
                            color = L4DColors.TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.3.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (state.isActive) {
                        Text(
                            text = "$percent%",
                            color = statusColor,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                        )
                    } else {
                        Icon(
                            imageVector = L4DIcons.Close,
                            contentDescription = "Cerrar notificacion",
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
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (state.detail.isNotBlank()) {
                    Text(
                        text = state.detail,
                        color = if (!state.error.isNullOrBlank()) L4DColors.DangerBright else L4DColors.TextDim,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (state.isActive) {
                    Spacer(Modifier.height(7.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(L4DColors.SurfaceElevated),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animatedProgress)
                                .background(statusColor),
                        )
                    }
                }
            }
        }
    }
}
