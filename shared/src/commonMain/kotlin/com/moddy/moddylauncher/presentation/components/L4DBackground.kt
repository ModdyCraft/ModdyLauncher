package com.moddy.moddylauncher.presentation.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.moddy.moddylauncher.presentation.theme.L4DTheme
import moddylauncher.shared.generated.resources.INSTANCE_DEFAULT
import moddylauncher.shared.generated.resources.Res
import org.jetbrains.compose.resources.painterResource

/**
 * Dual-mode adaptive backdrop:
 * - Modern: sleek Epic Games-inspired deep matte obsidian with subtle ambient accent glow.
 * - Old: atmospheric dark foggy Left 4 Dead backdrop with drifting mist, vignette, and optional scanlines.
 */
@Composable
fun L4DBackground(
    modifier: Modifier = Modifier,
    showMascotSilhouette: Boolean = true,
    dimForOverlay: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = L4DTheme.colors
    val visualStyle = L4DTheme.style
    val isModern = L4DTheme.isModern

    if (isModern) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(palette.background),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            palette.backgroundTop,
                            palette.backgroundMid,
                            palette.backgroundBottom,
                        ),
                    ),
                )

                // Ultra-subtle ambient radial wash in top-right (Epic Games subtle lighting)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            palette.accent.copy(alpha = 0.08f),
                            palette.mistPrimary.copy(alpha = 0.06f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.85f, h * 0.08f),
                        radius = w * 0.55f,
                    ),
                    center = Offset(w * 0.85f, h * 0.08f),
                    radius = w * 0.55f,
                )

                if (visualStyle.showScanlines) {
                    val step = 4.dp.toPx()
                    var y = 0f
                    while (y < h) {
                        drawLine(
                            color = Color.Black.copy(alpha = 0.07f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1f,
                        )
                        y += step
                    }
                }
            }

            if (showMascotSilhouette && visualStyle.showMascotSilhouette) {
                val desaturateMatrix = ColorMatrix().apply { setToSaturation(0.25f) }
                Image(
                    painter = painterResource(Res.drawable.INSTANCE_DEFAULT),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.colorMatrix(desaturateMatrix),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 30.dp, y = 20.dp)
                        .size(340.dp)
                        .alpha(0.06f),
                )
            }

            content()
        }
        return
    }

    val transition = rememberInfiniteTransition(label = "l4d_fog")
    val fogShiftX by transition.animateFloat(
        initialValue = -0.08f,
        targetValue = 0.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "fog_x",
    )
    val fogPulse by transition.animateFloat(
        initialValue = 0.75f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "fog_pulse",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        palette.backgroundTop,
                        palette.backgroundMid,
                        palette.backgroundBottom,
                    ),
                ),
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.mistPrimary.copy(alpha = 0.36f * fogPulse),
                        palette.backgroundMid.copy(alpha = 0.14f),
                        Color.Transparent,
                    ),
                    center = Offset(w * (0.28f + fogShiftX), h * 0.32f),
                    radius = w * 0.65f,
                ),
                center = Offset(w * (0.28f + fogShiftX), h * 0.32f),
                radius = w * 0.65f,
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.accent.copy(alpha = 0.16f * fogPulse),
                        palette.mistSecondary.copy(alpha = 0.09f),
                        Color.Transparent,
                    ),
                    center = Offset(w * (0.78f - fogShiftX * 0.6f), h * 0.42f),
                    radius = w * 0.50f,
                ),
                center = Offset(w * (0.78f - fogShiftX * 0.6f), h * 0.42f),
                radius = w * 0.50f,
            )

            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        palette.backgroundMid.copy(alpha = 0.25f),
                        palette.backgroundBottom.copy(alpha = 0.90f),
                    ),
                    startY = h * 0.55f,
                    endY = h,
                ),
            )
        }

        if (showMascotSilhouette && visualStyle.showMascotSilhouette) {
            val desaturateMatrix = ColorMatrix().apply { setToSaturation(0.35f) }
            Image(
                painter = painterResource(Res.drawable.INSTANCE_DEFAULT),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.colorMatrix(desaturateMatrix),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset(x = 40.dp, y = 10.dp)
                    .size(420.dp)
                    .alpha(if (dimForOverlay) 0.05f else 0.14f),
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.72f),
                        Color.Black.copy(alpha = 0.35f),
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.48f),
                    ),
                ),
            )

            if (visualStyle.showScanlines) {
                val step = 4.dp.toPx()
                var y = 0f
                while (y < h) {
                    drawLine(
                        color = Color.Black.copy(alpha = 0.11f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1f,
                    )
                    y += step
                }
            }

            if (dimForOverlay) {
                drawRect(Color.Black.copy(alpha = 0.28f))
            }
        }

        content()
    }
}
