package com.moddy.moddylauncher.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.core.util.ColorHexUtil
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Interactive circular HSV color wheel with a paired brightness slider.
 * Allows real-time accent color picking and stays synchronized with external
 * preset swatches, hex text inputs, and reset actions.
 */
@Composable
fun CircularColorPicker(
    selectedHex: String,
    onColorSelected: (String) -> Unit,
    wheelSize: Dp = 148.dp,
    modifier: Modifier = Modifier,
) {
    val parsedColor = remember(selectedHex) {
        ColorHexUtil.parseHexColor(selectedHex) ?: Color(0xFFFF7719)
    }

    var hue by remember { mutableFloatStateOf(24f) }
    var saturation by remember { mutableFloatStateOf(0.90f) }
    var value by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(selectedHex) {
        val hsv = rgbToHsv(parsedColor)
        hue = hsv[0]
        saturation = hsv[1]
        value = hsv[2]
    }

    fun emitColor(h: Float, s: Float, v: Float) {
        val color = hsvToColor(h, s, v)
        onColorSelected(ColorHexUtil.toHex(color))
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier,
    ) {
        // Circular Hue + Saturation Wheel
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(wheelSize),
        ) {
            val hueColors = remember {
                listOf(
                    Color.Red,
                    Color.Yellow,
                    Color.Green,
                    Color.Cyan,
                    Color.Blue,
                    Color.Magenta,
                    Color.Red,
                )
            }

            fun updateWheelFromOffset(pos: Offset, width: Float, height: Float) {
                val cx = width / 2f
                val cy = height / 2f
                val radius = minOf(cx, cy) - 4f
                if (radius <= 0f) return
                val dx = pos.x - cx
                val dy = pos.y - cy
                val dist = hypot(dx, dy).coerceAtMost(radius)
                val angleDeg = ((atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI) + 360.0) % 360.0
                val nextHue = angleDeg.toFloat()
                val nextSat = (dist / radius).coerceIn(0f, 1f)
                hue = nextHue
                saturation = nextSat
                emitColor(nextHue, nextSat, value)
            }

            Canvas(
                modifier = Modifier
                    .size(wheelSize)
                    .pointerHoverIcon(PointerIcon.Hand)
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            updateWheelFromOffset(offset, size.width.toFloat(), size.height.toFloat())
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            updateWheelFromOffset(change.position, size.width.toFloat(), size.height.toFloat())
                        }
                    },
            ) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = (minOf(size.width, size.height) / 2f) - 4f

                // 1. Hue sweep gradient
                drawCircle(
                    brush = Brush.sweepGradient(colors = hueColors, center = center),
                    radius = radius,
                    center = center,
                )
                // 2. Radial white-to-transparent saturation overlay
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, Color.Transparent),
                        center = center,
                        radius = radius,
                    ),
                    radius = radius,
                    center = center,
                )
                // 3. Brightness darkening overlay if value < 1f
                if (value < 0.999f) {
                    drawCircle(
                        color = Color.Black.copy(alpha = (1f - value).coerceIn(0f, 0.92f)),
                        radius = radius,
                        center = center,
                    )
                }
                // 4. Crisp outer ring border
                drawCircle(
                    color = Color.White.copy(alpha = 0.16f),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 1.5f),
                )

                // 5. Active selector thumb
                val rad = hue * PI / 180.0
                val thumbX = center.x + (cos(rad) * radius * saturation).toFloat()
                val thumbY = center.y + (sin(rad) * radius * saturation).toFloat()
                val thumbCenter = Offset(thumbX, thumbY)
                val activeColor = hsvToColor(hue, saturation, value)

                drawCircle(
                    color = Color.Black.copy(alpha = 0.55f),
                    radius = 9f,
                    center = thumbCenter,
                )
                drawCircle(
                    color = activeColor,
                    radius = 7f,
                    center = thumbCenter,
                )
                drawCircle(
                    color = Color.White,
                    radius = 7.5f,
                    center = thumbCenter,
                    style = Stroke(width = 2.2f),
                )
            }
        }

        // Compact Brightness / Value Slider
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "BRIGHTNESS",
                    color = ModdyColors.TextDim,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                )
                Text(
                    text = "${(value * 100f).roundToInt()}%",
                    color = ModdyColors.TextSecondary,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }

            val fullBrightColor = remember(hue, saturation) { hsvToColor(hue, saturation, 1f) }
            val barShape = RoundedCornerShape(6.dp)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(barShape)
                    .border(1.dp, ModdyColors.BorderStrong, barShape)
                    .pointerHoverIcon(PointerIcon.Hand)
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val nextVal = (offset.x / size.width.toFloat()).coerceIn(0.15f, 1f)
                            value = nextVal
                            emitColor(hue, saturation, nextVal)
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val nextVal = (change.position.x / size.width.toFloat()).coerceIn(0.15f, 1f)
                            value = nextVal
                            emitColor(hue, saturation, nextVal)
                        }
                    },
            ) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color(0xFF1A1A1A), fullBrightColor),
                    ),
                )
                val thumbX = (value.coerceIn(0.15f, 1f) * size.width).coerceIn(6f, size.width - 6f)
                drawCircle(
                    color = Color.White,
                    radius = 5.5f,
                    center = Offset(thumbX, size.height / 2f),
                )
                drawCircle(
                    color = Color.Black.copy(alpha = 0.5f),
                    radius = 5.5f,
                    center = Offset(thumbX, size.height / 2f),
                    style = Stroke(width = 1.5f),
                )
            }
        }
    }
}

private fun hsvToColor(hue: Float, saturation: Float, value: Float): Color {
    val h = ((hue % 360f) + 360f) % 360f
    val s = saturation.coerceIn(0f, 1f)
    val v = value.coerceIn(0f, 1f)
    val c = v * s
    val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
    val m = v - c
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
        alpha = 1f,
    )
}

private fun rgbToHsv(color: Color): FloatArray {
    val r = color.red
    val g = color.green
    val b = color.blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    val h = when {
        delta == 0f -> 0f
        max == r -> 60f * (((g - b) / delta) % 6f)
        max == g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }.let { if (it < 0f) it + 360f else it }
    val s = if (max == 0f) 0f else delta / max
    return floatArrayOf(h, s, max)
}
