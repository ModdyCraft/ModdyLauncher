package com.moddy.moddylauncher.core.icon

import com.moddy.moddylauncher.core.config.LauncherPaths
import java.awt.AlphaComposite
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import java.net.URI
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.zip.ZipFile
import javax.imageio.ImageIO
import javax.swing.JFileChooser
import javax.swing.SwingUtilities
import javax.swing.filechooser.FileNameExtensionFilter
import kotlin.math.min

enum class IconImportErrorCode {
    FILE_NOT_FOUND,
    UNSUPPORTED_FORMAT,
    FILE_TOO_LARGE,
    CORRUPT_OR_INVALID_IMAGE,
    DOWNLOAD_FAILED,
    IO_ERROR,
}

class IconImportException(
    val code: IconImportErrorCode,
    override val message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

/**
 * Manages instance icon discovery, safe local caching, resizing (<= 256x256 square PNG),
 * custom image import (.png/.jpg/.jpeg/.webp), and modpack auto-icon download/extraction.
 */
object InstanceIconManager {

    const val CUSTOM_ICON_PREFIX = "custom:"
    const val TARGET_ICON_SIZE = 256
    const val MAX_SOURCE_BYTES = 20L * 1024L * 1024L // 20 MB guard
    val SUPPORTED_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp")

    private val MRPACK_ICON_CANDIDATE_NAMES = listOf(
        "icon.png",
        "icon.webp",
        "icon.jpg",
        "icon.jpeg",
        "pack.png",
        "pack.webp",
        "pack.jpg",
        "pack.jpeg",
        "logo.png",
        "logo.webp",
        "logo.jpg",
        "logo.jpeg",
    )

    /**
     * Dynamically filters asset/resource names, keeping ONLY entries whose filename
     * contains the word "instance" (case-insensitive).
     */
    fun filterInstanceDrawableNames(names: Iterable<String>): List<String> {
        return names
            .asSequence()
            .filter { it.contains("instance", ignoreCase = true) }
            .distinct()
            .sortedWith(
                compareBy<String>(
                    { !it.equals("INSTANCE_DEFAULT", ignoreCase = true) },
                    { it.lowercase() },
                ),
            )
            .toList()
    }

    /**
     * Maps a Compose drawable resource name (e.g. "INSTANCE_DEFAULT", "instance_nether")
     * to a stable storage key (e.g. "default", "nether").
     */
    fun normalizeBuiltInIconKey(resourceName: String): String {
        val lower = resourceName.trim().lowercase()
        return when {
            lower == "instance_default" -> "default"
            lower.startsWith("instance_") && lower.length > "instance_".length ->
                lower.removePrefix("instance_")
            else -> lower
        }
    }

    /**
     * Formats a clean display name from a resource filename (e.g. "instance_hardcore" -> "Hardcore").
     */
    fun displayLabelForResourceName(resourceName: String): String {
        val cleaned = resourceName
            .substringBeforeLast('.')
            .replace(Regex("(?i)^instance[_-]?"), "")
            .ifBlank { "Default" }
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
        return cleaned
            .split(Regex("\\s+"))
            .joinToString(" ") { word ->
                word.lowercase().replaceFirstChar { ch -> ch.uppercase() }
            }
            .ifBlank { "Default" }
    }

    fun isCustomIconKey(iconKey: String?): Boolean =
        !iconKey.isNullOrBlank() && iconKey.startsWith(CUSTOM_ICON_PREFIX)

    /**
     * Resolves a managed custom icon key ("custom:<filename>") inside [iconsDir],
     * blocking any path-traversal attempts and returning null if missing or empty.
     */
    fun resolveCustomIconFile(
        iconKey: String?,
        iconsDir: File = LauncherPaths.iconsDir,
    ): File? {
        if (!isCustomIconKey(iconKey)) return null
        val fileName = iconKey!!.removePrefix(CUSTOM_ICON_PREFIX).trim()
        if (fileName.isBlank() || fileName.contains('/') || fileName.contains('\\') || fileName.contains("..")) {
            return null
        }
        val canonicalDir = runCatching { iconsDir.canonicalFile }.getOrNull() ?: return null
        val candidate = runCatching { File(canonicalDir, fileName).canonicalFile }.getOrNull() ?: return null
        if (candidate.parentFile != canonicalDir) return null
        return candidate.takeIf { it.exists() && it.isFile && it.length() > 0L }
    }

    /**
     * Imports a user-selected image file, resizes/center-crops it to <= 256x256 PNG,
     * and persists it inside [iconsDir]. The returned key ("custom:<hash>.png") never
     * depends on the original source file path.
     */
    fun importCustomIconFromFile(
        sourceFile: File,
        iconsDir: File = LauncherPaths.iconsDir,
    ): Result<String> {
        if (!sourceFile.exists() || !sourceFile.isFile) {
            return Result.failure(
                IconImportException(
                    IconImportErrorCode.FILE_NOT_FOUND,
                    "Selected image file does not exist.",
                ),
            )
        }
        val ext = sourceFile.extension.lowercase()
        if (ext.isNotBlank() && ext !in SUPPORTED_EXTENSIONS) {
            return Result.failure(
                IconImportException(
                    IconImportErrorCode.UNSUPPORTED_FORMAT,
                    "Unsupported image format '.$ext'. Use PNG, JPG, JPEG, or WebP.",
                ),
            )
        }
        if (sourceFile.length() <= 0L) {
            return Result.failure(
                IconImportException(
                    IconImportErrorCode.CORRUPT_OR_INVALID_IMAGE,
                    "The selected image file is empty or unreadable.",
                ),
            )
        }
        if (sourceFile.length() > MAX_SOURCE_BYTES) {
            return Result.failure(
                IconImportException(
                    IconImportErrorCode.FILE_TOO_LARGE,
                    "Image file is too large (maximum 20 MB).",
                ),
            )
        }
        val bytes = runCatching { sourceFile.readBytes() }.getOrElse { err ->
            return Result.failure(
                IconImportException(
                    IconImportErrorCode.IO_ERROR,
                    "Could not read selected image file: ${err.message}",
                    err,
                ),
            )
        }
        return importCustomIconFromBytes(bytes, iconsDir)
    }

    /**
     * Downloads a remote icon image (e.g., Modrinth or CurseForge modpack logo URL),
     * downscales and caches it into [iconsDir], returning the managed icon key.
     */
    fun importCustomIconFromUrl(
        url: String,
        iconsDir: File = LauncherPaths.iconsDir,
    ): Result<String> {
        val trimmed = url.trim()
        if (trimmed.isBlank() || (!trimmed.startsWith("http://") && !trimmed.startsWith("https://"))) {
            return Result.failure(
                IconImportException(
                    IconImportErrorCode.DOWNLOAD_FAILED,
                    "Invalid icon URL.",
                ),
            )
        }
        val bytes = runCatching {
            val conn = URI(trimmed).toURL().openConnection().apply {
                connectTimeout = 6_000
                readTimeout = 8_000
                setRequestProperty("User-Agent", "ModdyLauncher")
            }
            conn.getInputStream().use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_SOURCE_BYTES) {
                        throw IconImportException(
                            IconImportErrorCode.FILE_TOO_LARGE,
                            "Remote icon exceeds 20 MB limit.",
                        )
                    }
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            }
        }.getOrElse { err ->
            if (err is IconImportException) return Result.failure(err)
            return Result.failure(
                IconImportException(
                    IconImportErrorCode.DOWNLOAD_FAILED,
                    "Could not download icon: ${err.message}",
                    err,
                ),
            )
        }
        return importCustomIconFromBytes(bytes, iconsDir)
    }

    /**
     * Inspects a local `.mrpack` archive for bundled icon files (`icon.png`, `pack.png`,
     * `overrides/icon.png`, etc.), downscales and stores the first valid image inside
     * [iconsDir], and returns its managed icon key — or `null` cleanly if none is found.
     */
    fun extractIconFromMrpack(
        mrpackFile: File,
        iconsDir: File = LauncherPaths.iconsDir,
    ): String? {
        if (!mrpackFile.exists() || !mrpackFile.isFile) return null
        return runCatching {
            ZipFile(mrpackFile).use { zip ->
                val entries = zip.entries().toList().filter { !it.isDirectory }
                val prioritized = buildList {
                    MRPACK_ICON_CANDIDATE_NAMES.forEach { candidate ->
                        entries.find { it.name.equals(candidate, ignoreCase = true) }?.let(::add)
                        entries.find { it.name.equals("overrides/$candidate", ignoreCase = true) }?.let(::add)
                        entries.find { it.name.equals("client-overrides/$candidate", ignoreCase = true) }?.let(::add)
                    }
                }.distinctBy { it.name }

                for (entry in prioritized) {
                    if (entry.size > MAX_SOURCE_BYTES) continue
                    val bytes = runCatching {
                        zip.getInputStream(entry).use { it.readBytes() }
                    }.getOrNull() ?: continue
                    val imported = importCustomIconFromBytes(bytes, iconsDir).getOrNull()
                    if (imported != null) return@use imported
                }
                null
            }
        }.getOrNull()
    }

    /**
     * Decodes arbitrary image bytes (PNG, JPG, JPEG, WebP, GIF), center-crops to a crisp square,
     * downscales to at most [TARGET_ICON_SIZE]x[TARGET_ICON_SIZE], and writes a managed PNG copy
     * into [iconsDir] using an atomic temp-file swap.
     */
    fun importCustomIconFromBytes(
        bytes: ByteArray,
        iconsDir: File = LauncherPaths.iconsDir,
    ): Result<String> {
        if (bytes.isEmpty()) {
            return Result.failure(
                IconImportException(
                    IconImportErrorCode.CORRUPT_OR_INVALID_IMAGE,
                    "Image data is empty.",
                ),
            )
        }
        if (bytes.size > MAX_SOURCE_BYTES) {
            return Result.failure(
                IconImportException(
                    IconImportErrorCode.FILE_TOO_LARGE,
                    "Image data exceeds maximum allowed size.",
                ),
            )
        }

        val decoded = decodeImageBytes(bytes)
            ?: return Result.failure(
                IconImportException(
                    IconImportErrorCode.CORRUPT_OR_INVALID_IMAGE,
                    "Could not decode image. Ensure it is a valid PNG, JPG, JPEG, or WebP file.",
                ),
            )

        val processed = centerCropAndResize(decoded, TARGET_ICON_SIZE)

        return runCatching {
            iconsDir.mkdirs()
            val hash = sha256Prefix(bytes, 16)
            val fileName = "custom_$hash.png"
            val target = File(iconsDir, fileName)
            val temp = File(iconsDir, "$fileName.tmp.${System.nanoTime()}")
            try {
                val written = ImageIO.write(processed, "png", temp)
                if (!written || !temp.exists() || temp.length() <= 0L) {
                    throw IconImportException(
                        IconImportErrorCode.IO_ERROR,
                        "Failed to encode processed PNG icon.",
                    )
                }
                Files.move(
                    temp.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
                Files.move(
                    temp.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                )
            } finally {
                if (temp.exists()) temp.delete()
            }
            "$CUSTOM_ICON_PREFIX$fileName"
        }.recoverCatching { err ->
            if (err is IconImportException) throw err
            throw IconImportException(
                IconImportErrorCode.IO_ERROR,
                "Failed to save custom icon: ${err.message}",
                err,
            )
        }
    }

    /**
     * Center-crops [source] to a square and downscales smoothly to at most [maxSize]x[maxSize].
     * Never upscales tiny source images above their native square crop to avoid blurry pixel art.
     */
    internal fun centerCropAndResize(source: BufferedImage, maxSize: Int = TARGET_ICON_SIZE): BufferedImage {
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
        return output
    }

    private fun decodeImageBytes(bytes: ByteArray): BufferedImage? {
        // 1. Standard JVM ImageIO (handles PNG, JPEG, GIF, BMP cleanly without native Skiko dependency)
        val standard = runCatching {
            ImageIO.read(ByteArrayInputStream(bytes))
        }.getOrNull()
        if (standard != null && standard.width > 0 && standard.height > 0) {
            return standard
        }

        // 2. Skiko fallback (handles WebP and edge-case encodings in Desktop runtime)
        return runCatching {
            val skiaImg = org.jetbrains.skia.Image.makeFromEncoded(bytes)
            try {
                val pngData = skiaImg.encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG) ?: return@runCatching null
                ImageIO.read(ByteArrayInputStream(pngData.bytes))
            } finally {
                skiaImg.close()
            }
        }.getOrNull()?.takeIf { it.width > 0 && it.height > 0 }
    }

    private fun sha256Prefix(bytes: ByteArray, hexChars: Int): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) {
            sb.append(String.format("%02x", b))
        }
        return sb.toString().take(hexChars)
    }

    /**
     * Opens a native desktop file chooser filtered to PNG, JPG, JPEG, and WebP images.
     */
    fun openCustomIconFileChooser(dialogTitle: String = "Select Instance Icon"): File? {
        var chosen: File? = null
        val runner = Runnable {
            val chooser = JFileChooser().apply {
                this.dialogTitle = dialogTitle
                fileSelectionMode = JFileChooser.FILES_ONLY
                isAcceptAllFileFilterUsed = false
                fileFilter = FileNameExtensionFilter(
                    "Image Files (*.png, *.jpg, *.jpeg, *.webp)",
                    "png",
                    "jpg",
                    "jpeg",
                    "webp",
                )
            }
            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                chosen = chooser.selectedFile
            }
        }
        if (SwingUtilities.isEventDispatchThread()) {
            runner.run()
        } else {
            SwingUtilities.invokeAndWait(runner)
        }
        return chosen
    }
}
