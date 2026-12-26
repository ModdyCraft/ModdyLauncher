package com.moddy.moddylauncher.core.skin

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.logging.LauncherActivityLogger
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import javax.imageio.ImageIO

enum class SkinModelType {
    CLASSIC, // 4px wide arms (Steve)
    SLIM,    // 3px wide arms (Alex)
}

data class SkinEntry(
    val id: String,
    val name: String,
    val modelType: SkinModelType,
    val builtIn: Boolean,
    val isAccount: Boolean = false,
    val filePath: String? = null,
    val pixels64x64: IntArray, // ARGB 64*64
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SkinEntry) return false
        return id == other.id &&
            name == other.name &&
            modelType == other.modelType &&
            builtIn == other.builtIn &&
            isAccount == other.isAccount &&
            filePath == other.filePath
    }

    override fun hashCode(): Int = id.hashCode()
}

/**
 * Manages bundled default skins from `resources/skins/`, local user skins in
 * `LauncherPaths.skinsDir`, remote Mojang/MC-Heads account skin fetching, and
 * 64x32 -> 64x64 PNG normalization.
 */
object SkinLibraryManager {

    const val SKIN_SIZE = 64
    private const val BUNDLED_SKINS_RESOURCE_DIR = "skins"
    private const val BUNDLED_SKINS_INDEX = "$BUNDLED_SKINS_RESOURCE_DIR/skins_index.txt"

    /**
     * Loads all default skins bundled inside `shared/src/commonMain/resources/skins/`.
     * Uses `skins_index.txt` so discovery works identically in dev runs and packaged JARs.
     */
    fun loadBundledSkins(): List<SkinEntry> {
        val loader = SkinLibraryManager::class.java.classLoader
        val indexText = loader?.getResourceAsStream(BUNDLED_SKINS_INDEX)
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { it.readText() }
            .orEmpty()

        return indexText.lineSequence()
            .map { it.trim().removePrefix("\uFEFF") }
            .filter { it.isNotBlank() && it.endsWith(".png", ignoreCase = true) }
            .mapNotNull { fileName ->
                val bytes = loader?.getResourceAsStream("$BUNDLED_SKINS_RESOURCE_DIR/$fileName")
                    ?.use { it.readBytes() }
                    ?: return@mapNotNull null
                val pixels = runCatching { decodeSkinBytes(bytes) }.getOrNull() ?: return@mapNotNull null
                val baseName = fileName.substringBeforeLast('.')
                val isSlim = baseName.endsWith("_slim", ignoreCase = true)
                val displayName = baseName
                    .removeSuffix("_slim")
                    .replace('_', ' ')
                    .split(' ')
                    .filter { it.isNotBlank() }
                    .joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }
                SkinEntry(
                    id = "bundled_$fileName",
                    name = displayName.ifBlank { baseName },
                    modelType = if (isSlim) SkinModelType.SLIM else SkinModelType.CLASSIC,
                    builtIn = true,
                    pixels64x64 = pixels,
                )
            }
            .toList()
    }

    /** Backwards-compatible alias for [loadBundledSkins]. */
    fun builtInPresets(): List<SkinEntry> = loadBundledSkins()

    fun loadLocalSkins(dir: File = LauncherPaths.skinsDir): List<SkinEntry> {
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        return dir.listFiles()
            .orEmpty()
            .filter { it.isFile && it.extension.equals("png", ignoreCase = true) }
            .sortedByDescending { it.lastModified() }
            .mapNotNull { file ->
                val pixels = runCatching { decodeSkinFile(file) }.getOrNull() ?: return@mapNotNull null
                val slim = file.nameWithoutExtension.endsWith("_slim", ignoreCase = true)
                SkinEntry(
                    id = "local_${file.name}",
                    name = file.nameWithoutExtension.removeSuffix("_slim").replace('_', ' '),
                    modelType = if (slim) SkinModelType.SLIM else SkinModelType.CLASSIC,
                    builtIn = false,
                    filePath = file.absolutePath,
                    pixels64x64 = pixels,
                )
            }
    }

    fun fetchAccountSkin(url: String?, uuid: String?, username: String): SkinEntry? {
        val candidates = buildList {
            if (!url.isNullOrBlank()) add(url)
            val cleanUuid = uuid?.replace("-", "")?.takeIf { it.length >= 16 }
            if (cleanUuid != null) add("https://mc-heads.net/skin/$cleanUuid")
        }
        for (candidate in candidates) {
            val loaded = runCatching {
                val conn = URI(candidate).toURL().openConnection() as HttpURLConnection
                conn.connectTimeout = 5_000
                conn.readTimeout = 8_000
                conn.setRequestProperty("User-Agent", "ModdyLauncher")
                conn.inputStream.use { stream ->
                    decodeSkinBytes(stream.readBytes())
                }
            }.getOrNull()
            if (loaded != null) {
                return SkinEntry(
                    id = "account_${uuid ?: username}",
                    name = username,
                    modelType = SkinModelType.CLASSIC,
                    builtIn = true,
                    isAccount = true,
                    pixels64x64 = loaded,
                )
            }
        }
        return null
    }

    fun importSkinFile(sourceFile: File, dir: File = LauncherPaths.skinsDir): Result<SkinEntry> = runCatching {
        require(sourceFile.exists() && sourceFile.isFile) { "Skin file not found." }
        val pixels = decodeSkinFile(sourceFile)
        dir.mkdirs()
        val safeBase = sourceFile.nameWithoutExtension.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "skin" }
        var dest = File(dir, "$safeBase.png")
        var idx = 1
        while (dest.exists()) {
            dest = File(dir, "${safeBase}_$idx.png")
            idx++
        }
        writeSkinPng(pixels, dest)
        val isSlim = dest.nameWithoutExtension.endsWith("_slim", ignoreCase = true)
        LauncherActivityLogger.info("SKIN", "Imported skin '${dest.name}'")
        SkinEntry(
            id = "local_${dest.name}",
            name = dest.nameWithoutExtension.removeSuffix("_slim").replace('_', ' '),
            modelType = if (isSlim) SkinModelType.SLIM else SkinModelType.CLASSIC,
            builtIn = false,
            filePath = dest.absolutePath,
            pixels64x64 = pixels,
        )
    }

    fun renameLocalSkin(
        entry: SkinEntry,
        newName: String,
        dir: File = LauncherPaths.skinsDir,
    ): Result<SkinEntry> = runCatching {
        require(!entry.builtIn && !entry.isAccount) { "Only manually added skins can be renamed." }
        val sourcePath = entry.filePath ?: error("Skin file path is missing.")
        val sourceFile = File(sourcePath)
        require(sourceFile.exists() && sourceFile.isFile) { "Skin file not found on disk." }

        val cleaned = newName.trim()
        require(cleaned.isNotBlank()) { "Skin name cannot be empty." }

        val preserveSlim = entry.modelType == SkinModelType.SLIM ||
            sourceFile.nameWithoutExtension.endsWith("_slim", ignoreCase = true)
        val safeBase = cleaned
            .replace(Regex("[^A-Za-z0-9._ -]"), "_")
            .trim()
            .replace(Regex("\\s+"), "_")
            .removeSuffix("_slim")
            .ifBlank { "skin" }
        val targetBase = if (preserveSlim) "${safeBase}_slim" else safeBase

        val parentDir = sourceFile.parentFile ?: dir
        parentDir.mkdirs()
        var dest = File(parentDir, "$targetBase.png")
        if (!dest.absolutePath.equals(sourceFile.absolutePath, ignoreCase = true)) {
            var idx = 1
            while (dest.exists()) {
                dest = File(parentDir, "${targetBase}_$idx.png")
                idx++
            }
            if (!sourceFile.renameTo(dest)) {
                sourceFile.copyTo(dest, overwrite = true)
                sourceFile.delete()
            }
        }

        val displayName = dest.nameWithoutExtension.removeSuffix("_slim").replace('_', ' ')
        LauncherActivityLogger.info("SKIN", "Renamed local skin '${sourceFile.name}' -> '${dest.name}'")
        entry.copy(
            id = "local_${dest.name}",
            name = displayName.ifBlank { cleaned },
            filePath = dest.absolutePath,
        )
    }

    fun resolveSkinById(
        skinId: String,
        localDir: File = LauncherPaths.skinsDir,
    ): SkinEntry? {
        if (skinId.isBlank() || skinId.startsWith("account_")) return null
        return loadLocalSkins(localDir).firstOrNull { it.id == skinId }
            ?: loadBundledSkins().firstOrNull { it.id == skinId }
    }

    fun deleteLocalSkin(entry: SkinEntry) {
        if (entry.builtIn) return
        val path = entry.filePath ?: return
        runCatching { File(path).delete() }
    }

    fun decodeSkinFile(file: File): IntArray = decodeSkinBytes(file.readBytes())

    fun decodeSkinBytes(bytes: ByteArray): IntArray {
        val img = ImageIO.read(ByteArrayInputStream(bytes))
            ?: error("Invalid PNG skin image.")
        require(img.width == 64 && (img.height == 64 || img.height == 32)) {
            "Minecraft skins must be 64x64 or 64x32 PNG (got ${img.width}x${img.height})."
        }
        val out = IntArray(SKIN_SIZE * SKIN_SIZE)
        for (y in 0 until img.height) {
            for (x in 0 until img.width) {
                out[y * SKIN_SIZE + x] = img.getRGB(x, y)
            }
        }
        // Upgrade legacy 64x32 skin to 64x64 by mirroring right leg -> left leg & right arm -> left arm
        if (img.height == 32) {
            copyRect(out, 0, 16, 16, 48, 16, 16)  // Right leg -> Left leg
            copyRect(out, 40, 16, 32, 48, 16, 16) // Right arm -> Left arm
        }
        return out
    }

    private fun writeSkinPng(pixels64x64: IntArray, file: File) {
        val img = BufferedImage(SKIN_SIZE, SKIN_SIZE, BufferedImage.TYPE_INT_ARGB)
        img.setRGB(0, 0, SKIN_SIZE, SKIN_SIZE, pixels64x64, 0, SKIN_SIZE)
        ImageIO.write(img, "png", file)
    }

    /** Encodes a 64x64 ARGB skin pixel buffer to PNG bytes (for Mojang upload / export). */
    fun encodeSkinPngBytes(pixels64x64: IntArray): ByteArray {
        require(pixels64x64.size == SKIN_SIZE * SKIN_SIZE) {
            "Expected ${SKIN_SIZE * SKIN_SIZE} pixels, got ${pixels64x64.size}"
        }
        val img = BufferedImage(SKIN_SIZE, SKIN_SIZE, BufferedImage.TYPE_INT_ARGB)
        img.setRGB(0, 0, SKIN_SIZE, SKIN_SIZE, pixels64x64, 0, SKIN_SIZE)
        val out = java.io.ByteArrayOutputStream()
        ImageIO.write(img, "png", out)
        return out.toByteArray()
    }

    private fun copyRect(px: IntArray, srcX: Int, srcY: Int, dstX: Int, dstY: Int, w: Int, h: Int) {
        for (y in 0 until h) {
            for (x in 0 until w) {
                px[(dstY + y) * SKIN_SIZE + (dstX + x)] = px[(srcY + y) * SKIN_SIZE + (srcX + x)]
            }
        }
    }
}
