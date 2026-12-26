package com.moddy.moddylauncher.presentation.components.epic

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.imageResource
import moddylauncher.shared.generated.resources.Res
import moddylauncher.shared.generated.resources.skin
import kotlin.math.abs

/**
 * Lightweight shared pointer position (root/window coordinates).
 * Root writes [positionInRoot]; only the head reads it, so only the head recomposes on moves.
 */
@Stable
class PointerPositionState {
    var positionInRoot: Offset? by mutableStateOf(null)
}

val LocalPointerPositionState = compositionLocalOf { PointerPositionState() }

/**
 * Small Minecraft head (cropped from bundled skin.png) that subtly rotates toward the cursor.
 * Draws base head (8,8,8,8) and outer hat/overlay (40,8,8,8) from a standard 64x64 skin.
 *
 * Reads pointer position from [LocalPointerPositionState] so tracking works across the whole window
 * without recomposing the root container.
 */
@Composable
fun TrackingSkinHead(
    modifier: Modifier = Modifier,
    sizeDp: Int = 28,
) {
    val skinBitmap: ImageBitmap = imageResource(Res.drawable.skin)
    val pointerState = LocalPointerPositionState.current
    // Reading pointerState.positionInRoot here means ONLY this composable recomposes on pointer moves.
    val pointerPositionInRoot = pointerState.positionInRoot

    var centerInRoot by remember { mutableStateOf(Offset.Zero) }

    val target = remember(pointerPositionInRoot, centerInRoot) {
        val p = pointerPositionInRoot
        if (p == null || centerInRoot == Offset.Zero) {
            0f to 0f
        } else {
            val dx = p.x - centerInRoot.x
            val dy = p.y - centerInRoot.y
            // Limit rotation so it stays subtle/unobtrusive.
            val yaw = (dx / 220f).coerceIn(-1f, 1f) * 28f
            val pitch = (dy / 220f).coerceIn(-1f, 1f) * 18f
            yaw to pitch
        }
    }

    val yaw by animateFloatAsState(
        targetValue = target.first,
        animationSpec = tween(durationMillis = 90, easing = LinearOutSlowInEasing),
        label = "skinHeadYaw",
    )
    val pitch by animateFloatAsState(
        targetValue = target.second,
        animationSpec = tween(durationMillis = 90, easing = LinearOutSlowInEasing),
        label = "skinHeadPitch",
    )

    Canvas(
        modifier = modifier
            .size(sizeDp.dp)
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                val s = coords.size
                centerInRoot = Offset(pos.x + s.width / 2f, pos.y + s.height / 2f)
            }
    ) {
        drawMinecraftHead(
            skin = skinBitmap,
            yawDeg = yaw,
            pitchDeg = pitch,
        )
    }
}

private fun DrawScope.drawMinecraftHead(
    skin: ImageBitmap,
    yawDeg: Float,
    pitchDeg: Float,
) {
    // Simulate 3D-ish look by shifting the "face" and drawing side/top hints.
    // Lightweight (no 3D projection) but reads as a head turning toward cursor.
    val w = size.width
    val h = size.height
    val headSize = minOf(w, h) * 0.78f
    val left = (w - headSize) / 2f
    val top = (h - headSize) / 2f

    val yawNorm = (yawDeg / 28f).coerceIn(-1f, 1f)
    val pitchNorm = (pitchDeg / 18f).coerceIn(-1f, 1f)
    val maxShift = headSize * 0.18f
    val shiftX = yawNorm * maxShift
    val shiftY = pitchNorm * maxShift

    // Subtle squash to sell rotation.
    val scaleX = 1f - (abs(yawNorm) * 0.06f)
    val scaleY = 1f - (abs(pitchNorm) * 0.04f)

    withTransform({
        translate(left = w / 2f, top = h / 2f)
        scale(scaleX = scaleX, scaleY = scaleY)
        translate(left = -w / 2f, top = -h / 2f)
    }) {
        // Side depth hint when turning.
        val sideW = (abs(shiftX) * 0.65f).coerceAtLeast(0f)
        if (sideW > 0.5f) {
            val fromRight = shiftX < 0f
            val sideSrcX = if (fromRight) 0 else 16 // use left/right head texture column
            val sideDstLeft = if (fromRight) left + headSize - sideW else left
            drawImage(
                image = skin,
                srcOffset = IntOffset(sideSrcX, 8),
                srcSize = IntSize(8, 8),
                dstOffset = IntOffset(sideDstLeft.toInt(), (top + shiftY * 0.15f).toInt()),
                dstSize = IntSize(sideW.toInt().coerceAtLeast(1), headSize.toInt()),
                filterQuality = FilterQuality.None,
            )
        }

        // Top/bottom hint.
        val topH = (abs(shiftY) * 0.55f).coerceAtLeast(0f)
        if (topH > 0.5f) {
            val showTop = shiftY > 0f
            val srcY = if (showTop) 0 else 16 // top or bottom UV
            val dstTop = if (showTop) top else top + headSize - topH
            drawImage(
                image = skin,
                srcOffset = IntOffset(8, srcY),
                srcSize = IntSize(8, 8),
                dstOffset = IntOffset((left + shiftX * 0.15f).toInt(), dstTop.toInt()),
                dstSize = IntSize(headSize.toInt(), topH.toInt().coerceAtLeast(1)),
                filterQuality = FilterQuality.None,
            )
        }

        // Front face.
        val faceLeft = left + shiftX
        val faceTop = top + shiftY
        drawImage(
            image = skin,
            srcOffset = IntOffset(8, 8),
            srcSize = IntSize(8, 8),
            dstOffset = IntOffset(faceLeft.toInt(), faceTop.toInt()),
            dstSize = IntSize(headSize.toInt(), headSize.toInt()),
            filterQuality = FilterQuality.None,
        )

        // Outer layer / hat overlay.
        drawImage(
            image = skin,
            srcOffset = IntOffset(40, 8),
            srcSize = IntSize(8, 8),
            dstOffset = IntOffset((faceLeft - headSize * 0.06f).toInt(), (faceTop - headSize * 0.06f).toInt()),
            dstSize = IntSize((headSize * 1.12f).toInt(), (headSize * 1.12f).toInt()),
            filterQuality = FilterQuality.None,
        )
    }
}
