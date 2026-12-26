package com.moddy.moddylauncher.core.platform

import androidx.compose.ui.graphics.ImageBitmap

data class DecodedArgbImage(
    val width: Int,
    val height: Int,
    val argbPixels: IntArray,
)

/**
 * Decodes raw image bytes (PNG, JPEG, WebP, GIF, BMP) and downscales proportionally
 * so neither dimension exceeds [maxDimensionPx].
 */
expect fun platformDecodeAndDownscaleBitmap(bytes: ByteArray, maxDimensionPx: Int): ImageBitmap?

/**
 * Decodes raw image bytes into a raw ARGB pixel buffer (used by the 3D skin library).
 */
expect fun platformDecodeToArgb(bytes: ByteArray): DecodedArgbImage?

/**
 * Encodes an ARGB pixel buffer into PNG bytes.
 */
expect fun platformEncodeArgbToPng(width: Int, height: Int, argbPixels: IntArray): ByteArray

/**
 * Decodes raw image bytes, center-crops to a square, downscales smoothly to at most
 * [maxSize]x[maxSize], and encodes to PNG bytes (used by InstanceIconManager).
 */
expect fun platformCenterCropAndResizeToPng(bytes: ByteArray, maxSize: Int): ByteArray?
