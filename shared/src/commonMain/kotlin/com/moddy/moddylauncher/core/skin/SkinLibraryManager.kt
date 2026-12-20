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
    val filePath: String? = null,
    val pixels64x64: IntArray, // ARGB 64*64
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SkinEntry) return false
        return id == other.id && name == other.name && modelType == other.modelType && builtIn == other.builtIn && filePath == other.filePath
    }

    override fun hashCode(): Int = id.hashCode()
}

/**
 * Manages built-in procedural skins, local skin files under `LauncherPaths.skinsDir`,
 * remote Mojang/MC-Heads account skin fetching, 64x32->64x64 normalization, and PNG export.
 */
object SkinLibraryManager {

    const val SKIN_SIZE = 64

    fun builtInPresets(): List<SkinEntry> = listOf(
        SkinEntry(
            id = "preset_steve",
            name = "Classic Steve",
            modelType = SkinModelType.CLASSIC,
            builtIn = true,
            pixels64x64 = generateProceduralSkin(
                skinBase = 0xFFC69C72.toInt(),
                hair = 0xFF3E2723.toInt(),
                eyes = 0xFF4555A5.toInt(),
                shirt = 0xFF00A8B5.toInt(),
                pants = 0xFF364385.toInt(),
                shoes = 0xFF4A4A4A.toInt(),
                hatAccent = 0x00000000,
            ),
        ),
        SkinEntry(
            id = "preset_alex",
            name = "Slim Alex",
            modelType = SkinModelType.SLIM,
            builtIn = true,
            pixels64x64 = generateProceduralSkin(
                skinBase = 0xFFF0C6A8.toInt(),
                hair = 0xFFD97228.toInt(),
                eyes = 0xFF4E8C3A.toInt(),
                shirt = 0xFF6B9E3D.toInt(),
                pants = 0xFF5D4635.toInt(),
                shoes = 0xFF6E6E6E.toInt(),
                hatAccent = 0x00000000,
            ),
        ),
        SkinEntry(
            id = "preset_knight",
            name = "Obsidian Knight",
            modelType = SkinModelType.CLASSIC,
            builtIn = true,
            pixels64x64 = generateProceduralSkin(
                skinBase = 0xFFD7B194.toInt(),
                hair = 0xFF1E1E24.toInt(),
                eyes = 0xFF38BDF8.toInt(),
                shirt = 0xFF3B4252.toInt(),
                pants = 0xFF2E3440.toInt(),
                shoes = 0xFF1F232A.toInt(),
                hatAccent = 0xFF4C566A.toInt(),
            ),
        ),
        SkinEntry(
            id = "preset_cyber",
            name = "Cyber Runner",
            modelType = SkinModelType.SLIM,
            builtIn = true,
            pixels64x64 = generateProceduralSkin(
                skinBase = 0xFFE5BCA0.toInt(),
                hair = 0xFF161622.toInt(),
                eyes = 0xFF00E5FF.toInt(),
                shirt = 0xFF1C2233.toInt(),
                pants = 0xFF131722.toInt(),
                shoes = 0xFF0078F2.toInt(),
                hatAccent = 0xFF0078F2.toInt(),
            ),
        ),
        SkinEntry(
            id = "preset_emerald",
            name = "Emerald Explorer",
            modelType = SkinModelType.CLASSIC,
            builtIn = true,
            pixels64x64 = generateProceduralSkin(
                skinBase = 0xFFD2A47E.toInt(),
                hair = 0xFF2B1D14.toInt(),
                eyes = 0xFF22C55E.toInt(),
                shirt = 0xFF15803D.toInt(),
                pants = 0xFF3F2E21.toInt(),
                shoes = 0xFF261C15.toInt(),
                hatAccent = 0xFF166534.toInt(),
            ),
        ),
    )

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
                    val bytes = stream.readBytes()
                    decodeSkinBytes(bytes)
                }
            }.getOrNull()
            if (loaded != null) {
                return SkinEntry(
                    id = "account_$username",
                    name = username,
                    modelType = SkinModelType.CLASSIC,
                    builtIn = true,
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
        LauncherActivityLogger.info("SKIN", "Imported skin '${dest.name}'")
        SkinEntry(
            id = "local_${dest.name}",
            name = dest.nameWithoutExtension.replace('_', ' '),
            modelType = SkinModelType.CLASSIC,
            builtIn = false,
            filePath = dest.absolutePath,
            pixels64x64 = pixels,
        )
    }

    fun saveCustomSkin(
        name: String,
        pixels64x64: IntArray,
        modelType: SkinModelType,
        dir: File = LauncherPaths.skinsDir,
    ): Result<SkinEntry> = runCatching {
        dir.mkdirs()
        val safeBase = name.trim().replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "custom_skin" }
        val suffix = if (modelType == SkinModelType.SLIM && !safeBase.endsWith("_slim")) "_slim" else ""
        val dest = File(dir, "$safeBase$suffix.png")
        writeSkinPng(pixels64x64, dest)
        LauncherActivityLogger.info("SKIN", "Saved custom skin '${dest.name}'")
        SkinEntry(
            id = "local_${dest.name}",
            name = name.trim().ifBlank { "Custom Skin" },
            modelType = modelType,
            builtIn = false,
            filePath = dest.absolutePath,
            pixels64x64 = pixels64x64.copyOf(),
        )
    }

    fun exportSkinPng(pixels64x64: IntArray, destination: File): File {
        val out = if (destination.name.endsWith(".png", ignoreCase = true)) {
            destination
        } else {
            File(destination.parentFile, "${destination.name}.png")
        }
        out.parentFile?.mkdirs()
        writeSkinPng(pixels64x64, out)
        LauncherActivityLogger.info("SKIN", "Exported skin to ${out.name}")
        return out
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

    /**
     * Recolors a named body region on a copy of [pixels64x64] for instant live customization.
     */
    fun applyRegionTint(pixels64x64: IntArray, region: SkinPaintRegion, argbColor: Int): IntArray {
        val copy = pixels64x64.copyOf()
        when (region) {
            SkinPaintRegion.HAIR_HAT -> {
                fillRect(copy, 0, 0, 32, 8, argbColor)
                fillRect(copy, 32, 0, 32, 16, argbColor)
            }
            SkinPaintRegion.SHIRT -> {
                fillRect(copy, 16, 16, 24, 16, argbColor)
                fillRect(copy, 40, 16, 16, 10, argbColor)
                fillRect(copy, 32, 48, 16, 10, argbColor)
            }
            SkinPaintRegion.PANTS -> {
                fillRect(copy, 0, 16, 16, 13, argbColor)
                fillRect(copy, 16, 48, 16, 13, argbColor)
            }
            SkinPaintRegion.SHOES -> {
                fillRect(copy, 0, 29, 16, 3, argbColor)
                fillRect(copy, 16, 61, 16, 3, argbColor)
            }
            SkinPaintRegion.EYES -> {
                copy[12 * 64 + 9] = argbColor
                copy[12 * 64 + 14] = argbColor
            }
            SkinPaintRegion.SKIN_TONE -> {
                fillRect(copy, 8, 8, 8, 8, argbColor)
                fillRect(copy, 0, 8, 8, 8, argbColor)
                fillRect(copy, 16, 8, 8, 8, argbColor)
                fillRect(copy, 24, 8, 8, 8, argbColor)
                // Preserve eyes & mouth contrast
                copy[12 * 64 + 9] = 0xFFFFFFFF.toInt()
                copy[12 * 64 + 10] = 0xFF2B3A67.toInt()
                copy[12 * 64 + 13] = 0xFF2B3A67.toInt()
                copy[12 * 64 + 14] = 0xFFFFFFFF.toInt()
                fillRect(copy, 40, 26, 16, 6, argbColor)
                fillRect(copy, 32, 58, 16, 6, argbColor)
            }
        }
        return copy
    }

    private fun writeSkinPng(pixels64x64: IntArray, file: File) {
        val img = BufferedImage(SKIN_SIZE, SKIN_SIZE, BufferedImage.TYPE_INT_ARGB)
        img.setRGB(0, 0, SKIN_SIZE, SKIN_SIZE, pixels64x64, 0, SKIN_SIZE)
        ImageIO.write(img, "png", file)
    }

    private fun generateProceduralSkin(
        skinBase: Int,
        hair: Int,
        eyes: Int,
        shirt: Int,
        pants: Int,
        shoes: Int,
        hatAccent: Int,
    ): IntArray {
        val px = IntArray(SKIN_SIZE * SKIN_SIZE) { 0x00000000 }
        val skinShade = darken(skinBase, 0.88f)
        val shirtShade = darken(shirt, 0.84f)
        val pantsShade = darken(pants, 0.86f)

        // Head base (0..31, 0..15)
        fillRect(px, 0, 0, 32, 16, skinBase)
        // Hair cap (top + back + sides + bangs)
        fillRect(px, 8, 0, 8, 8, hair)
        fillRect(px, 24, 8, 8, 8, hair)
        fillRect(px, 0, 8, 8, 4, hair)
        fillRect(px, 16, 8, 8, 4, hair)
        fillRect(px, 8, 8, 8, 2, hair)
        px[10 * 64 + 8] = hair
        px[10 * 64 + 15] = hair
        // Eyes (face is 8..15, 8..15)
        px[12 * 64 + 9] = 0xFFFFFFFF.toInt()
        px[12 * 64 + 10] = eyes
        px[12 * 64 + 13] = eyes
        px[12 * 64 + 14] = 0xFFFFFFFF.toInt()
        // Nose & smile
        px[13 * 64 + 11] = skinShade
        px[13 * 64 + 12] = skinShade
        px[14 * 64 + 10] = skinShade
        px[14 * 64 + 11] = darken(skinBase, 0.72f)
        px[14 * 64 + 12] = darken(skinBase, 0.72f)
        px[14 * 64 + 13] = skinShade

        // Optional hat / visor overlay (32..63, 0..15)
        if ((hatAccent ushr 24) > 0) {
            fillRect(px, 40, 0, 8, 8, hatAccent)
            fillRect(px, 32, 8, 32, 3, hatAccent)
        }

        // Torso (16..39, 16..31)
        fillRect(px, 16, 16, 24, 16, shirt)
        fillRect(px, 20, 20, 8, 2, shirtShade)
        fillRect(px, 20, 30, 8, 2, shirtShade)

        // Right Arm (40..55, 16..31) + Left Arm (32..47, 48..63)
        fillRect(px, 40, 16, 16, 10, shirt)
        fillRect(px, 40, 26, 16, 6, skinBase)
        fillRect(px, 32, 48, 16, 10, shirt)
        fillRect(px, 32, 58, 16, 6, skinBase)

        // Right Leg (0..15, 16..31) + Left Leg (16..31, 48..63)
        fillRect(px, 0, 16, 16, 13, pants)
        fillRect(px, 0, 20, 16, 2, pantsShade)
        fillRect(px, 0, 29, 16, 3, shoes)
        fillRect(px, 16, 48, 16, 13, pants)
        fillRect(px, 16, 52, 16, 2, pantsShade)
        fillRect(px, 16, 61, 16, 3, shoes)

        return px
    }

    private fun fillRect(px: IntArray, x0: Int, y0: Int, w: Int, h: Int, color: Int) {
        for (y in y0 until (y0 + h).coerceAtMost(SKIN_SIZE)) {
            for (x in x0 until (x0 + w).coerceAtMost(SKIN_SIZE)) {
                px[y * SKIN_SIZE + x] = color
            }
        }
    }

    private fun copyRect(px: IntArray, srcX: Int, srcY: Int, dstX: Int, dstY: Int, w: Int, h: Int) {
        for (y in 0 until h) {
            for (x in 0 until w) {
                px[(dstY + y) * SKIN_SIZE + (dstX + x)] = px[(srcY + y) * SKIN_SIZE + (srcX + x)]
            }
        }
    }

    private fun darken(argb: Int, factor: Float): Int {
        val a = (argb ushr 24) and 0xFF
        val r = (((argb ushr 16) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val g = (((argb ushr 8) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val b = ((argb and 0xFF) * factor).toInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }
}

enum class SkinPaintRegion(val labelKey: String) {
    HAIR_HAT("skins.region_hair"),
    SHIRT("skins.region_shirt"),
    PANTS("skins.region_pants"),
    SHOES("skins.region_shoes"),
    EYES("skins.region_eyes"),
    SKIN_TONE("skins.region_tone"),
}
