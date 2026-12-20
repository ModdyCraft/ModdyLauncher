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
import com.moddy.moddylauncher.presentation.theme.L4DColors
import moddylauncher.shared.generated.resources.INSTANCE_DEFAULT
import moddylauncher.shared.generated.resources.Res
import org.jetbrains.compose.resources.painterResource

/**
 * Atmospheric dark foggy Left 4 Dead-inspired backdrop with slow drifting mist,
 * gritty vignette, subtle film scanlines, and a low-key Moddy mascot silhouette.
 */
@Composable
fun L4DBackground(
    modifier: Modifier = Modifier,
    showMascotSilhouette: Boolean = true,
    dimForOverlay: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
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
            .background(L4DColors.Background),
    ) {
        // Layer 1: Base moody fog + distant warm tungsten glow
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Deep atmospheric vertical base gradient
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A0D0B),
                        Color(0xFF101612),
                        Color(0xFF080A09),
                    ),
                ),
            )

            // Drifting olive-green night mist (classic L4D mood)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF223025).copy(alpha = 0.34f * fogPulse),
                        Color(0xFF141C16).copy(alpha = 0.14f),
                        Color.Transparent,
                    ),
                    center = Offset(w * (0.28f + fogShiftX), h * 0.32f),
                    radius = w * 0.65f,
                ),
                center = Offset(w * (0.28f + fogShiftX), h * 0.32f),
                radius = w * 0.65f,
            )

            // Distant warm amber-orange streetlight glow on right side
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        L4DColors.Accent.copy(alpha = 0.16f * fogPulse),
                        Color(0xFF3A210D).copy(alpha = 0.09f),
                        Color.Transparent,
                    ),
                    center = Offset(w * (0.78f - fogShiftX * 0.6f), h * 0.42f),
                    radius = w * 0.50f,
                ),
                center = Offset(w * (0.78f - fogShiftX * 0.6f), h * 0.42f),
                radius = w * 0.50f,
            )

            // Lower rolling ground fog
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFF161E18).copy(alpha = 0.25f),
                        Color(0xFF050706).copy(alpha = 0.90f),
                    ),
                    startY = h * 0.55f,
                    endY = h,
                ),
            )
        }

        // Layer 2: Subtle cinematic Moddy mascot silhouette in the right shadow
        if (showMascotSilhouette) {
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

        // Layer 3: Film vignette & subtle 35mm scanlines
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Left-to-right readability shadow behind menu column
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

            // Subtle gritty scanlines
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

            if (dimForOverlay) {
                drawRect(Color.Black.copy(alpha = 0.28f))
            }
        }

        // Layer 4: Foreground UI
        content()
    }
}
