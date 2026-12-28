package com.moddy.moddylauncher.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.moddy.moddylauncher.presentation.theme.ModdyTheme

/**
 * Clean modern backdrop supporting standard obsidian matte dark and Pure Black (OLED) mode.
 */
@Composable
fun ModdyBackground(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") showMascotSilhouette: Boolean = false,
    @Suppress("UNUSED_PARAMETER") dimForOverlay: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = ModdyTheme.colors
    val style = ModdyTheme.style

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        if (!style.pureBlackOled) {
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
                            palette.accent.copy(alpha = 0.07f),
                            palette.mistPrimary.copy(alpha = 0.05f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.85f, h * 0.08f),
                        radius = w * 0.55f,
                    ),
                    center = Offset(w * 0.85f, h * 0.08f),
                    radius = w * 0.55f,
                )
            }
        }

        content()
    }
}
