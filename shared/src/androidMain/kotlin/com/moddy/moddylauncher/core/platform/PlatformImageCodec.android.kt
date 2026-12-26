package com.moddy.moddylauncher.core.platform

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

actual fun platformDecodeAndDownscaleBitmap(bytes: ByteArray, maxDimensionPx: Int): ImageBitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val srcW = bounds.outWidth
    val srcH = bounds.outHeight
    if (srcW <= 0 || srcH <= 0) return null

    var sampleSize = 1
    if (maxDimensionPx > 0) {
        val maxSide = max(srcW, srcH)
        while ((maxSide / (sampleSize * 2)) >= maxDimensionPx) {
            sampleSize *= 2
        }
    }

    val decodeOpts = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts) ?: return null

    val maxDecoded = max(decoded.width, decoded.height)
    if (maxDimensionPx <= 0 || maxDecoded <= maxDimensionPx) {
        return decoded.asImageBitmap()
    }

    val scale = maxDimensionPx.toFloat() / maxDecoded.toFloat()
    val dstW = (decoded.width * scale).roundToInt().coerceAtLeast(1)
    val dstH = (decoded.height * scale).roundToInt().coerceAtLeast(1)
    val scaled = Bitmap.createScaledBitmap(decoded, dstW, dstH, true)
    if (scaled !== decoded) {
        decoded.recycle()
    }
    scaled.asImageBitmap()
}.getOrNull()

actual fun platformDecodeToArgb(bytes: ByteArray): DecodedArgbImage? = runCatching {
    val opts = BitmapFactory.Options().apply {
        inPreferredConfig = Bitmap.Config.ARGB_8888
        inPremultiplied = false
    }
    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
    try {
        val w = bmp.width
        val h = bmp.height
        if (w <= 0 || h <= 0) return null
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        DecodedArgbImage(width = w, height = h, argbPixels = pixels)
    } finally {
        bmp.recycle()
    }
}.getOrNull()

actual fun platformEncodeArgbToPng(width: Int, height: Int, argbPixels: IntArray): ByteArray {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    try {
        bmp.setPixels(argbPixels, 0, width, 0, 0, width, height)
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        return out.toByteArray()
    } finally {
        bmp.recycle()
    }
}

actual fun platformCenterCropAndResizeToPng(bytes: ByteArray, maxSize: Int): ByteArray? = runCatching {
    val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
    val source = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
    var cropped: Bitmap? = null
    var scaled: Bitmap? = null
    try {
        val srcW = source.width.coerceAtLeast(1)
        val srcH = source.height.coerceAtLeast(1)
        val cropSize = min(srcW, srcH)
        val cropX = (srcW - cropSize) / 2
        val cropY = (srcH - cropSize) / 2
        cropped = Bitmap.createBitmap(source, cropX, cropY, cropSize, cropSize)

        val targetSize = min(cropSize, maxSize).coerceAtLeast(1)
        scaled = if (cropSize != targetSize) {
            Bitmap.createScaledBitmap(cropped, targetSize, targetSize, true)
        } else {
            cropped
        }

        val out = ByteArrayOutputStream()
        val ok = scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
        if (ok && out.size() > 0) out.toByteArray() else null
    } finally {
        if (scaled != null && scaled !== cropped && scaled !== source) scaled.recycle()
        if (cropped != null && cropped !== source) cropped.recycle()
        source.recycle()
    }
}.getOrNull()
