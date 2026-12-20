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
import com.moddy.moddylauncher.presentation.theme.L4DColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image as SkiaImage
import java.io.File
import java.net.URI

private object BitmapLruCache {
    private const val MAX_ENTRIES = 120
    private val map = object : LinkedHashMap<String, ImageBitmap>(MAX_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?): Boolean {
            return size > MAX_ENTRIES
        }
    }

    @Synchronized
    fun get(key: String): ImageBitmap? = map[key]

    @Synchronized
    fun put(key: String, bitmap: ImageBitmap) {
        map[key] = bitmap
    }
}

/**
 * Lightweight remote image loader with Skia decoding (supports PNG, JPEG, WebP, GIF)
 * and an in-memory LRU cache so resource logos appear smoothly without extra dependencies.
 */
@Composable
fun RemoteResourceLogo(
    url: String?,
    fallbackLetter: String,
    modifier: Modifier = Modifier,
) {
    var bitmap by remember(url) {
        mutableStateOf(url?.let(BitmapLruCache::get))
    }

    LaunchedEffect(url) {
        if (url.isNullOrBlank() || bitmap != null) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val connection = URI(url).toURL().openConnection().apply {
                    connectTimeout = 6_000
                    readTimeout = 8_000
                    setRequestProperty("User-Agent", "ModdyLauncher")
                }
                val bytes = connection.getInputStream().use { it.readBytes() }
                SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap()
            }.getOrNull()
        }
        if (loaded != null) {
            BitmapLruCache.put(url, loaded)
            bitmap = loaded
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(3.dp))
            .background(L4DColors.SurfaceElevated)
            .border(1.dp, L4DColors.Border, RoundedCornerShape(3.dp)),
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
                color = L4DColors.AccentBright,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

/**
 * Loads a local PNG/JPG image from disk (e.g. a Minecraft singleplayer world's icon.png).
 */
@Composable
fun LocalFileBitmap(
    filePath: String?,
    modifier: Modifier = Modifier,
    fallback: @Composable () -> Unit,
) {
    var bitmap by remember(filePath) {
        mutableStateOf(filePath?.let(BitmapLruCache::get))
    }

    LaunchedEffect(filePath) {
        if (filePath.isNullOrBlank() || bitmap != null) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val file = File(filePath)
                if (!file.exists()) return@runCatching null
                SkiaImage.makeFromEncoded(file.readBytes()).toComposeImageBitmap()
            }.getOrNull()
        }
        if (loaded != null) {
            BitmapLruCache.put(filePath, loaded)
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
