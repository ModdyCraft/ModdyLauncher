package com.moddy.moddylauncher.core.platform

import androidx.compose.ui.graphics.ImageBitmap

data class DecodedSkinImage(
    val width: Int,
    val height: Int,
    val argbPixels: IntArray,
)

/**
 * Cross-platform image decoding, downscaling, center-crop, and PNG encoding.
 * - Desktop (JVM): Skiko + ImageIO / BufferedImage.
 * - Android: android.graphics.BitmapFactory / Bitmap.
 */
expect object PlatformImageCodec {
    fun decodeToImageBitmap(bytes: ByteArray, maxDimensionPx: Int): ImageBitmap?
    fun centerCropResizeToPng(bytes: ByteArray, maxSize: Int): ByteArray?
    fun decodeSkinRaw(bytes: ByteArray): DecodedSkinImage?
    fun encodeArgbToPng(width: Int, height: Int, argbPixels: IntArray): ByteArray
}
