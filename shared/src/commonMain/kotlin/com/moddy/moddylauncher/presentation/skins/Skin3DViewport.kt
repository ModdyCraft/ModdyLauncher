package com.moddy.moddylauncher.presentation.skins

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.PointerEventType
import com.moddy.moddylauncher.presentation.components.onPlatformPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.core.skin.SkinLibraryManager
import com.moddy.moddylauncher.core.skin.SkinModelType
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
import com.moddy.moddylauncher.presentation.theme.tr
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class Vec3(val x: Float, val y: Float, val z: Float)

private data class UvRect(val u: Int, val v: Int, val w: Int, val h: Int)

private data class CubePart(
    val width: Float,
    val height: Float,
    val depth: Float,
    val pivot: Vec3,       // Joint origin in model space (Y up)
    val offset: Vec3,      // Center relative to pivot
    val rotX: Float = 0f,
    val rotY: Float = 0f,
    val rotZ: Float = 0f,
    val frontUv: UvRect,
    val backUv: UvRect,
    val leftUv: UvRect,
    val rightUv: UvRect,
    val topUv: UvRect,
    val bottomUv: UvRect,
    val isOverlay: Boolean = false,
)

private data class ProjectedTexel(
    val p0: Offset,
    val p1: Offset,
    val p2: Offset,
    val p3: Offset,
    val depth: Float,
    val color: Color,
)

/**
 * Interactive 3D Minecraft character renderer written purely in Compose Canvas:
 * - Renders full articulated 6-part Minecraft player model + 6 outer overlay layers
 * - Smoothly tracks the mouse cursor with head yaw/pitch & subtle torso rotation
 * - Supports drag-to-orbit camera, Classic (4px) vs Slim (3px) arms, and walk animation
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun Skin3DViewport(
    pixels64x64: IntArray,
    modelType: SkinModelType,
    showOuterLayer: Boolean,
    animateWalk: Boolean,
    cameraYawDeg: Float,
    cameraPitchDeg: Float,
    onCameraDelta: (deltaYaw: Float, deltaPitch: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = ModdyTheme.style
    val viewportShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
    var viewportSize by remember { mutableStateOf(IntSize(400, 480)) }

    // Target head gaze angles driven by pointer position relative to viewport center
    var targetGazeYaw by remember { mutableFloatStateOf(0f) }
    var targetGazePitch by remember { mutableFloatStateOf(0f) }

    val smoothGazeYaw by animateFloatAsState(
        targetValue = targetGazeYaw,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "skin_gaze_yaw",
    )
    val smoothGazePitch by animateFloatAsState(
        targetValue = targetGazePitch,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "skin_gaze_pitch",
    )

    var walkPhase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(animateWalk, style.reduceMotion) {
        if (!animateWalk || style.reduceMotion) {
            walkPhase = 0f
            return@LaunchedEffect
        }
        while (true) {
            walkPhase = (walkPhase + 0.085f) % (2f * PI.toFloat())
            delay(16L)
        }
    }

    val bgTop = ModdyColors.SurfaceElevated
    val bgBottom = ModdyColors.Background
    val floorGlow = ModdyColors.Accent.copy(alpha = 0.20f)
    val borderCol = ModdyColors.Border

    Box(
        modifier = modifier
            .clip(viewportShape)
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
            .border(1.dp, borderCol, viewportShape)
            .onSizeChanged { viewportSize = it }
            .onPlatformPointerEvent(PointerEventType.Move) { event ->
                val pos = event.changes.firstOrNull()?.position ?: return@onPlatformPointerEvent
                val cx = viewportSize.width * 0.5f
                val cy = viewportSize.height * 0.36f // Approximate head vertical anchor
                val nx = ((pos.x - cx) / (viewportSize.width * 0.5f).coerceAtLeast(1f)).coerceIn(-1f, 1f)
                val ny = ((pos.y - cy) / (viewportSize.height * 0.5f).coerceAtLeast(1f)).coerceIn(-1f, 1f)
                targetGazeYaw = nx * 36f
                targetGazePitch = ny * 24f
            }
            .onPlatformPointerEvent(PointerEventType.Exit) {
                targetGazeYaw = 0f
                targetGazePitch = 0f
            }
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onCameraDelta(dragAmount.x * 0.55f, -dragAmount.y * 0.35f)
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Subtle floor spotlight beneath feet
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(floorGlow, Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.84f),
                    radius = size.minDimension * 0.32f,
                ),
                topLeft = Offset(size.width * 0.22f, size.height * 0.78f),
                size = androidx.compose.ui.geometry.Size(size.width * 0.56f, size.height * 0.12f),
            )

            val parts = buildPlayerParts(
                modelType = modelType,
                showOuterLayer = showOuterLayer,
                headYawDeg = smoothGazeYaw,
                headPitchDeg = smoothGazePitch,
                walkPhase = walkPhase,
            )

            renderPlayer3D(
                pixels = pixels64x64,
                parts = parts,
                cameraYawDeg = cameraYawDeg + smoothGazeYaw * 0.14f,
                cameraPitchDeg = cameraPitchDeg,
            )
        }

        // Subtle interactive hint pill
        Text(
            text = tr("skins.viewport_hint"),
            color = ModdyColors.TextDim,
            fontSize = 10.5.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp),
        )
    }
}

private fun buildPlayerParts(
    modelType: SkinModelType,
    showOuterLayer: Boolean,
    headYawDeg: Float,
    headPitchDeg: Float,
    walkPhase: Float,
): List<CubePart> {
    val armW = if (modelType == SkinModelType.SLIM) 3f else 4f
    val armUvW = if (modelType == SkinModelType.SLIM) 3 else 4
    val armCenterX = 4f + armW / 2f
    val swingRad = sin(walkPhase) * 0.42f
    val headYawRad = (headYawDeg * PI / 180.0).toFloat()
    val headPitchRad = (headPitchDeg * PI / 180.0).toFloat()

    // Coordinate system: Y up, model feet at Y = -16, head top at Y = +16 (total height = 32 MC pixels)
    val parts = mutableListOf(
        // Head (8x8x8) pivoted at neck Y = 8
        CubePart(
            width = 8f, height = 8f, depth = 8f,
            pivot = Vec3(0f, 8f, 0f),
            offset = Vec3(0f, 4f, 0f),
            rotX = headPitchRad,
            rotY = headYawRad,
            frontUv = UvRect(8, 8, 8, 8),
            backUv = UvRect(24, 8, 8, 8),
            rightUv = UvRect(0, 8, 8, 8),
            leftUv = UvRect(16, 8, 8, 8),
            topUv = UvRect(8, 0, 8, 8),
            bottomUv = UvRect(16, 0, 8, 8),
        ),
        // Torso (8x12x4)
        CubePart(
            width = 8f, height = 12f, depth = 4f,
            pivot = Vec3(0f, 2f, 0f),
            offset = Vec3(0f, 0f, 0f),
            frontUv = UvRect(20, 20, 8, 12),
            backUv = UvRect(32, 20, 8, 12),
            rightUv = UvRect(16, 20, 4, 12),
            leftUv = UvRect(28, 20, 4, 12),
            topUv = UvRect(20, 16, 8, 4),
            bottomUv = UvRect(28, 16, 8, 4),
        ),
        // Right Arm (model's right = viewer's left, X = -armCenterX)
        CubePart(
            width = armW, height = 12f, depth = 4f,
            pivot = Vec3(-armCenterX, 6f, 0f),
            offset = Vec3(0f, -4f, 0f),
            rotX = swingRad,
            frontUv = UvRect(44, 20, armUvW, 12),
            backUv = UvRect(44 + armUvW + 4, 20, armUvW, 12),
            rightUv = UvRect(40, 20, 4, 12),
            leftUv = UvRect(44 + armUvW, 20, 4, 12),
            topUv = UvRect(44, 16, armUvW, 4),
            bottomUv = UvRect(44 + armUvW, 16, armUvW, 4),
        ),
        // Left Arm (X = +armCenterX)
        CubePart(
            width = armW, height = 12f, depth = 4f,
            pivot = Vec3(armCenterX, 6f, 0f),
            offset = Vec3(0f, -4f, 0f),
            rotX = -swingRad,
            frontUv = UvRect(36, 52, armUvW, 12),
            backUv = UvRect(36 + armUvW + 4, 52, armUvW, 12),
            rightUv = UvRect(32, 52, 4, 12),
            leftUv = UvRect(36 + armUvW, 52, 4, 12),
            topUv = UvRect(36, 48, armUvW, 4),
            bottomUv = UvRect(36 + armUvW, 48, armUvW, 4),
        ),
        // Right Leg (X = -2)
        CubePart(
            width = 4f, height = 12f, depth = 4f,
            pivot = Vec3(-2f, -4f, 0f),
            offset = Vec3(0f, -6f, 0f),
            rotX = -swingRad,
            frontUv = UvRect(4, 20, 4, 12),
            backUv = UvRect(12, 20, 4, 12),
            rightUv = UvRect(0, 20, 4, 12),
            leftUv = UvRect(8, 20, 4, 12),
            topUv = UvRect(4, 16, 4, 4),
            bottomUv = UvRect(8, 16, 4, 4),
        ),
        // Left Leg (X = +2)
        CubePart(
            width = 4f, height = 12f, depth = 4f,
            pivot = Vec3(2f, -4f, 0f),
            offset = Vec3(0f, -6f, 0f),
            rotX = swingRad,
            frontUv = UvRect(20, 52, 4, 12),
            backUv = UvRect(28, 52, 4, 12),
            rightUv = UvRect(16, 52, 4, 12),
            leftUv = UvRect(24, 52, 4, 12),
            topUv = UvRect(20, 48, 4, 4),
            bottomUv = UvRect(24, 48, 4, 4),
        ),
    )

    if (showOuterLayer) {
        val infl = 0.55f
        // Hat overlay
        parts += CubePart(
            width = 8f + infl * 2f, height = 8f + infl * 2f, depth = 8f + infl * 2f,
            pivot = Vec3(0f, 8f, 0f),
            offset = Vec3(0f, 4f, 0f),
            rotX = headPitchRad,
            rotY = headYawRad,
            frontUv = UvRect(40, 8, 8, 8),
            backUv = UvRect(56, 8, 8, 8),
            rightUv = UvRect(32, 8, 8, 8),
            leftUv = UvRect(48, 8, 8, 8),
            topUv = UvRect(40, 0, 8, 8),
            bottomUv = UvRect(48, 0, 8, 8),
            isOverlay = true,
        )
        // Jacket overlay
        parts += CubePart(
            width = 8f + infl, height = 12f + infl, depth = 4f + infl,
            pivot = Vec3(0f, 2f, 0f),
            offset = Vec3(0f, 0f, 0f),
            frontUv = UvRect(20, 36, 8, 12),
            backUv = UvRect(32, 36, 8, 12),
            rightUv = UvRect(16, 36, 4, 12),
            leftUv = UvRect(28, 36, 4, 12),
            topUv = UvRect(20, 32, 8, 4),
            bottomUv = UvRect(28, 32, 8, 4),
            isOverlay = true,
        )
    }

    return parts
}

private fun DrawScope.renderPlayer3D(
    pixels: IntArray,
    parts: List<CubePart>,
    cameraYawDeg: Float,
    cameraPitchDeg: Float,
) {
    val camYaw = (cameraYawDeg * PI / 180.0).toFloat()
    val camPitch = (cameraPitchDeg * PI / 180.0).toFloat()
    val scale = size.minDimension * 0.0245f
    val fovDist = 68f
    val cx = size.width * 0.5f
    val cy = size.height * 0.52f

    val texels = ArrayList<ProjectedTexel>(1400)

    fun transformWorld(p: Vec3): Vec3 {
        // Rotate by camera yaw (Y axis) then camera pitch (X axis)
        val y1 = rotateY(p, camYaw)
        return rotateX(y1, camPitch)
    }

    fun project(cam: Vec3): Offset {
        val factor = fovDist / (fovDist - cam.z).coerceAtLeast(8f)
        return Offset(
            x = cx + cam.x * scale * factor,
            y = cy - cam.y * scale * factor,
        )
    }

    fun emitFace(
        part: CubePart,
        c00: Vec3, // top-left
        c10: Vec3, // top-right
        c11: Vec3, // bottom-right
        c01: Vec3, // bottom-left
        uv: UvRect,
        shade: Float,
    ) {
        val w00 = transformWorld(toWorld(part, c00))
        val w10 = transformWorld(toWorld(part, c10))
        val w11 = transformWorld(toWorld(part, c11))
        val w01 = transformWorld(toWorld(part, c01))

        // Back-face culling in screen space (overlay cubes kept double-sided only if facing camera)
        val p00 = project(w00)
        val p10 = project(w10)
        val p01 = project(w01)
        val crossZ = (p10.x - p00.x) * (p01.y - p00.y) - (p10.y - p00.y) * (p01.x - p00.x)
        if (crossZ <= 0f) return

        val stepU = 1f / uv.w.coerceAtLeast(1)
        val stepV = 1f / uv.h.coerceAtLeast(1)

        for (py in 0 until uv.h) {
            val v0 = py * stepV
            val v1 = (py + 1) * stepV
            for (px in 0 until uv.w) {
                val argb = samplePixel(pixels, uv.u + px, uv.v + py)
                val alpha = (argb ushr 24) and 0xFF
                if (alpha < 20) continue
                if (part.isOverlay && alpha < 128) continue

                val u0 = px * stepU
                val u1 = (px + 1) * stepU

                val q00 = bilerp(w00, w10, w01, w11, u0, v0)
                val q10 = bilerp(w00, w10, w01, w11, u1, v0)
                val q11 = bilerp(w00, w10, w01, w11, u1, v1)
                val q01 = bilerp(w00, w10, w01, w11, u0, v1)

                val avgZ = (q00.z + q10.z + q11.z + q01.z) * 0.25f + (if (part.isOverlay) 0.15f else 0f)
                texels += ProjectedTexel(
                    p0 = project(q00),
                    p1 = project(q10),
                    p2 = project(q11),
                    p3 = project(q01),
                    depth = avgZ,
                    color = shadedColor(argb, shade),
                )
            }
        }
    }

    for (part in parts) {
        val hx = part.width * 0.5f
        val hy = part.height * 0.5f
        val hz = part.depth * 0.5f
        val ox = part.offset.x
        val oy = part.offset.y
        val oz = part.offset.z

        // 8 corners of the box in part-local coordinates
        val flt = Vec3(ox - hx, oy + hy, oz + hz) // front-left-top
        val frt = Vec3(ox + hx, oy + hy, oz + hz) // front-right-top
        val frb = Vec3(ox + hx, oy - hy, oz + hz) // front-right-bottom
        val flb = Vec3(ox - hx, oy - hy, oz + hz) // front-left-bottom

        val blt = Vec3(ox - hx, oy + hy, oz - hz) // back-left-top
        val brt = Vec3(ox + hx, oy + hy, oz - hz) // back-right-top
        val brb = Vec3(ox + hx, oy - hy, oz - hz) // back-right-bottom
        val blb = Vec3(ox - hx, oy - hy, oz - hz) // back-left-bottom

        emitFace(part, flt, frt, frb, flb, part.frontUv, 1.00f)
        emitFace(part, brt, blt, blb, brb, part.backUv, 0.82f)
        emitFace(part, blt, flt, flb, blb, part.rightUv, 0.88f)
        emitFace(part, frt, brt, brb, frb, part.leftUv, 0.90f)
        emitFace(part, blt, brt, frt, flt, part.topUv, 1.06f)
        emitFace(part, flb, frb, brb, blb, part.bottomUv, 0.72f)
    }

    // Painter's algorithm: draw farthest Z first, closest Z last
    texels.sortBy { it.depth }
    val path = Path()
    for (t in texels) {
        path.reset()
        path.moveTo(t.p0.x, t.p0.y)
        path.lineTo(t.p1.x, t.p1.y)
        path.lineTo(t.p2.x, t.p2.y)
        path.lineTo(t.p3.x, t.p3.y)
        path.close()
        drawPath(path = path, color = t.color)
    }
}

private fun toWorld(part: CubePart, local: Vec3): Vec3 {
    val rx = rotateX(local, part.rotX)
    val ry = rotateY(rx, part.rotY)
    return Vec3(
        x = ry.x + part.pivot.x,
        y = ry.y + part.pivot.y,
        z = ry.z + part.pivot.z,
    )
}

private fun rotateX(v: Vec3, rad: Float): Vec3 {
    if (rad == 0f) return v
    val c = cos(rad)
    val s = sin(rad)
    return Vec3(v.x, v.y * c - v.z * s, v.y * s + v.z * c)
}

private fun rotateY(v: Vec3, rad: Float): Vec3 {
    if (rad == 0f) return v
    val c = cos(rad)
    val s = sin(rad)
    return Vec3(v.x * c + v.z * s, v.y, -v.x * s + v.z * c)
}

private fun bilerp(a: Vec3, b: Vec3, c: Vec3, d: Vec3, u: Float, v: Float): Vec3 {
    val topX = a.x + (b.x - a.x) * u
    val topY = a.y + (b.y - a.y) * u
    val topZ = a.z + (b.z - a.z) * u
    val botX = c.x + (d.x - c.x) * u
    val botY = c.y + (d.y - c.y) * u
    val botZ = c.z + (d.z - c.z) * u
    return Vec3(
        x = topX + (botX - topX) * v,
        y = topY + (botY - topY) * v,
        z = topZ + (botZ - topZ) * v,
    )
}

private fun samplePixel(pixels: IntArray, x: Int, y: Int): Int {
    val sx = x.coerceIn(0, SkinLibraryManager.SKIN_SIZE - 1)
    val sy = y.coerceIn(0, SkinLibraryManager.SKIN_SIZE - 1)
    return pixels[sy * SkinLibraryManager.SKIN_SIZE + sx]
}

private fun shadedColor(argb: Int, shade: Float): Color {
    val a = ((argb ushr 24) and 0xFF) / 255f
    val r = ((((argb ushr 16) and 0xFF) * shade).toInt().coerceIn(0, 255)) / 255f
    val g = ((((argb ushr 8) and 0xFF) * shade).toInt().coerceIn(0, 255)) / 255f
    val b = (((argb and 0xFF) * shade).toInt().coerceIn(0, 255)) / 255f
    return Color(r, g, b, a)
}
