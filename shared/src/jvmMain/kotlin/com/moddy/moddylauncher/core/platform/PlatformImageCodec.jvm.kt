package com.moddy.moddylauncher.core.platform

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import java.awt.AlphaComposite
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

actual fun platformDecodeAndDownscaleBitmap(bytes: ByteArray, maxDimensionPx: Int): ImageBitmap? = runCatching {
    SkiaImage.makeFromEncoded(bytes).use { source ->
        val srcW = source.width
        val srcH = source.height
        if (srcW <= 0 || srcH <= 0) return@use null

        val maxSide = max(srcW, srcH)
        if (maxSide <= maxDimensionPx || maxDimensionPx <= 0) {
            return@use source.toComposeImageBitmap()
        }

        val scale = maxDimensionPx.toFloat() / maxSide.toFloat()
        val dstW = (srcW * scale).roundToInt().coerceAtLeast(1)
        val dstH = (srcH * scale).roundToInt().coerceAtLeast(1)

        Surface.makeRasterN32Premul(dstW, dstH).use { surface ->
            surface.canvas.drawImageRect(
                image = source,
                src = Rect.makeWH(srcW.toFloat(), srcH.toFloat()),
                dst = Rect.makeWH(dstW.toFloat(), dstH.toFloat()),
                samplingMode = SamplingMode.LINEAR,
                paint = null,
                strict = true,
            )
            surface.makeImageSnapshot().use { scaled ->
                scaled.toComposeImageBitmap()
            }
        }
    }
}.getOrNull()

actual fun platformDecodeToArgb(bytes: ByteArray): DecodedArgbImage? {
    val img = decodeBufferedImage(bytes) ?: return null
    val w = img.width
    val h = img.height
    if (w <= 0 || h <= 0) return null
    val pixels = IntArray(w * h)
    img.getRGB(0, 0, w, h, pixels, 0, w)
    return DecodedArgbImage(width = w, height = h, argbPixels = pixels)
}

actual fun platformEncodeArgbToPng(width: Int, height: Int, argbPixels: IntArray): ByteArray {
    val img = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
    img.setRGB(0, 0, width, height, argbPixels, 0, width)
    val out = ByteArrayOutputStream()
    ImageIO.write(img, "png", out)
    return out.toByteArray()
}

actual fun platformCenterCropAndResizeToPng(bytes: ByteArray, maxSize: Int): ByteArray? = runCatching {
    val source = decodeBufferedImage(bytes) ?: return null
    val srcW = source.width.coerceAtLeast(1)
    val srcH = source.height.coerceAtLeast(1)
    val cropSize = min(srcW, srcH)
    val cropX = (srcW - cropSize) / 2
    val cropY = (srcH - cropSize) / 2
    val targetSize = min(cropSize, maxSize).coerceAtLeast(1)

    val output = BufferedImage(targetSize, targetSize, BufferedImage.TYPE_INT_ARGB)
    val g2d = output.createGraphics()
    try {
        g2d.composite = AlphaComposite.Src
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
        g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g2d.drawImage(
            source,
            0,
            0,
            targetSize,
            targetSize,
            cropX,
            cropY,
            cropX + cropSize,
            cropY + cropSize,
            null,
        )
    } finally {
        g2d.dispose()
    }
    val out = ByteArrayOutputStream()
    val written = ImageIO.write(output, "png", out)
    if (written && out.size() > 0) out.toByteArray() else null
}.getOrNull()

private fun decodeBufferedImage(bytes: ByteArray): BufferedImage? {
    val standard = runCatching {
        ImageIO.read(ByteArrayInputStream(bytes))
    }.getOrNull()
    if (standard != null && standard.width > 0 && standard.height > 0) {
        return standard
    }

    return runCatching {
        val skiaImg = SkiaImage.makeFromEncoded(bytes)
        try {
            val pngData = skiaImg.encodeToData(EncodedImageFormat.PNG) ?: return@runCatching null
            ImageIO.read(ByteArrayInputStream(pngData.bytes))
        } finally {
            skiaImg.close()
        }
    }.getOrNull()?.takeIf { it.width > 0 && it.height > 0 }
}
