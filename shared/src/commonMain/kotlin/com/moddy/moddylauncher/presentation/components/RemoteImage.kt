package com.moddy.moddylauncher.presentation.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import java.io.File
import java.net.URI
import java.security.MessageDigest
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Byte-bounded in-memory LRU cache for downscaled ImageBitmaps.
 * Keeps native Skia memory tightly capped across Linux, Windows, and macOS.
 */
object BitmapLruCache {
    private const val MAX_ENTRIES = 96
    private const val MAX_BYTES = 24L * 1024L * 1024L // 24 MiB decoded RGBA budget

    private data class Entry(
        val bitmap: ImageBitmap,
        val byteSize: Long,
    )

    private var currentBytes: Long = 0L
    private val map = LinkedHashMap<String, Entry>(MAX_ENTRIES, 0.75f, true)

    @Synchronized
    fun get(key: String): ImageBitmap? = map[key]?.bitmap

    @Synchronized
    fun put(key: String, bitmap: ImageBitmap) {
        val bytes = bitmap.width.toLong() * bitmap.height.toLong() * 4L
        if (bytes <= 0L || bytes > MAX_BYTES / 2L) return

        map.remove(key)?.let { prev -> currentBytes -= prev.byteSize }
        map[key] = Entry(bitmap, bytes)
        currentBytes += bytes

        val iter = map.entries.iterator()
        while (iter.hasNext() && (map.size > MAX_ENTRIES || currentBytes > MAX_BYTES)) {
            val eldest = iter.next()
            currentBytes -= eldest.value.byteSize
            iter.remove()
        }
    }

    @Synchronized
    fun trimToHalf() {
        val targetBytes = MAX_BYTES / 2L
        val iter = map.entries.iterator()
        while (iter.hasNext() && currentBytes > targetBytes) {
            val eldest = iter.next()
            currentBytes -= eldest.value.byteSize
            iter.remove()
        }
    }

    @Synchronized
    fun clear() {
        map.clear()
        currentBytes = 0L
    }

    @Synchronized
    fun estimatedBytes(): Long = currentBytes
}

/**
 * SHA-256 keyed disk cache for remote image bytes. Avoids keeping rarely used
 * logos resident in RAM while preventing redundant network fetches on eviction.
 * Prunes oldest files down to 75% of [MAX_CACHE_BYTES] when over budget.
 */
private object ImageDiskCache {
    private const val MAX_CACHE_BYTES = 64L * 1024L * 1024L // 64 MiB on disk
    private const val MAX_SINGLE_FILE_BYTES = 4L * 1024L * 1024L // Skip caching huge >4 MiB images

    private fun keyToFile(url: String): File {
        val digest = MessageDigest.getInstance("SHA-256").digest(url.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return File(LauncherPaths.imageCacheDir, "$hex.img")
    }

    fun read(url: String): ByteArray? = runCatching {
        val file = keyToFile(url)
        if (!file.exists() || !file.isFile || file.length() == 0L) return null
        file.setLastModified(System.currentTimeMillis())
        file.readBytes()
    }.getOrNull()

    fun write(url: String, bytes: ByteArray) {
        if (bytes.isEmpty() || bytes.size > MAX_SINGLE_FILE_BYTES) return
        runCatching {
            val dir = LauncherPaths.imageCacheDir
            if (!dir.exists()) dir.mkdirs()
            val target = keyToFile(url)
            target.writeBytes(bytes)
            pruneIfNeeded(dir)
        }
    }

    private fun pruneIfNeeded(dir: File) {
        val files = dir.listFiles()?.filter { it.isFile } ?: return
        var total = files.sumOf { it.length() }
        if (total <= MAX_CACHE_BYTES) return
        val sortedOldestFirst = files.sortedBy { it.lastModified() }
        for (f in sortedOldestFirst) {
            if (total <= MAX_CACHE_BYTES * 3 / 4) break
            val len = f.length()
            if (f.delete()) total -= len
        }
    }
}

/**
 * Decodes raw image bytes with Skia and downscales to fit within [maxDimensionPx] x [maxDimensionPx]
 * so full-resolution 1024-4096px textures are never retained in RAM or uploaded to GPU memory.
 * Deterministically closes intermediate native Skia objects.
 */
private fun decodeAndDownscale(bytes: ByteArray, maxDimensionPx: Int): ImageBitmap? = runCatching {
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

/**
 * Lightweight remote image loader with Skia decoding (supports PNG, JPEG, WebP, GIF),
 * automatic downscaling, disk cache, and a byte-bounded in-memory LRU cache.
 */
@Composable
fun RemoteResourceLogo(
    url: String?,
    fallbackLetter: String,
    modifier: Modifier = Modifier,
    maxDimensionPx: Int = 128,
) {
    val cacheKey = remember(url, maxDimensionPx) {
        url?.takeIf { it.isNotBlank() }?.let { "url:$maxDimensionPx:$it" }
    }
    var bitmap by remember(cacheKey) {
        mutableStateOf(cacheKey?.let(BitmapLruCache::get))
    }

    LaunchedEffect(cacheKey) {
        if (url.isNullOrBlank() || cacheKey == null || bitmap != null) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = ImageDiskCache.read(url) ?: run {
                    val connection = URI(url).toURL().openConnection().apply {
                        connectTimeout = 6_000
                        readTimeout = 8_000
                        setRequestProperty("User-Agent", "ModdyLauncher")
                    }
                    connection.getInputStream().use { it.readBytes() }.also {
                        ImageDiskCache.write(url, it)
                    }
                }
                decodeAndDownscale(bytes, maxDimensionPx)
            }.getOrNull()
        }
        if (loaded != null) {
            BitmapLruCache.put(cacheKey, loaded)
            bitmap = loaded
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(3.dp))
            .background(ModdyColors.SurfaceElevated)
            .border(1.dp, ModdyColors.Border, RoundedCornerShape(3.dp)),
    ) {
        val current = bitmap
        if (current != null) {
            Image(
                bitmap = current,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = fallbackLetter.take(2).uppercase(),
                color = ModdyColors.AccentBright,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

/**
 * Loads a local PNG/JPG/WebP image from disk (e.g. a Minecraft singleplayer world's icon.png
 * or custom instance icon), downscaled to [maxDimensionPx] to keep RAM usage minimal.
 */
@Composable
fun LocalFileBitmap(
    filePath: String?,
    modifier: Modifier = Modifier,
    maxDimensionPx: Int = 256,
    fallback: @Composable () -> Unit,
) {
    val cacheKey = remember(filePath, maxDimensionPx) {
        filePath?.takeIf { it.isNotBlank() }?.let { "file:$maxDimensionPx:$it" }
    }
    var bitmap by remember(cacheKey) {
        mutableStateOf(cacheKey?.let(BitmapLruCache::get))
    }

    LaunchedEffect(cacheKey) {
        if (filePath.isNullOrBlank() || cacheKey == null || bitmap != null) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val file = File(filePath)
                if (!file.exists()) return@runCatching null
                decodeAndDownscale(file.readBytes(), maxDimensionPx)
            }.getOrNull()
        }
        if (loaded != null) {
            BitmapLruCache.put(cacheKey, loaded)
            bitmap = loaded
        }
    }

    val current = bitmap
    if (current != null) {
        Image(
            bitmap = current,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        fallback()
    }
}
