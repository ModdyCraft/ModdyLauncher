package com.moddy.moddylauncher.core.skin

import com.moddy.moddylauncher.core.logging.LauncherActivityLogger
import com.moddy.moddylauncher.domain.model.LauncherSettings
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Applies the launcher's currently selected local/bundled skin in-game without
 * requiring an online Mojang upload.
 *
 * Works across Vanilla, Fabric, Forge, NeoForge, and Quilt (and both offline & online
 * profiles) by generating a lightweight, auto-enabled resource pack inside the instance's
 * `resourcepacks/` folder that overrides Minecraft's default player textures (both legacy
 * `steve.png`/`alex.png` and modern 1.19.3+ `player/wide/<name>.png` + `player/slim/<name>.png`).
 */
object LocalSkinInjector {

    const val PACK_FILE_NAME = "ModdyLauncher_LocalSkin.zip"
    private const val PACK_ENTRY_TOKEN = "\"file/$PACK_FILE_NAME\""

    private val MODERN_DEFAULT_SKIN_NAMES = listOf(
        "steve",
        "alex",
        "ari",
        "efe",
        "kai",
        "makena",
        "noor",
        "sunny",
        "zuri",
    )

    private const val OVERRIDE_MARKER_FILE = ".moddy_skin_override"

    /**
     * Synchronizes the instance's local skin right before launching Minecraft.
     * - If a local or bundled skin is selected in [settings], writes [PACK_FILE_NAME] and
     *   enables it in `<profile>/options.txt` (works for offline mode & default skins).
     *   Additionally, if [activeAccount] is an official Microsoft account with a Mojang skin URL,
     *   writes the selected local skin into Minecraft's local skin cache (`<assetsDir>/skins/<2>/<hash>`)
     *   so Minecraft prioritizes and renders the selected local skin over the official Mojang skin.
     * - If Default Skin (`selectedSkinId == ""`) or the official account skin (`account_*`) is selected,
     *   cleans up both [PACK_FILE_NAME] and any cached Mojang skin override so offline mode uses
     *   default Steve/Alex and official mode uses the player's real Microsoft account skin.
     */
    fun syncForLaunch(
        profileDir: File,
        settings: LauncherSettings,
        mcVersion: String,
        output: (String) -> Unit = {},
        localSkinsDir: File = com.moddy.moddylauncher.core.config.LauncherPaths.skinsDir,
        activeAccount: com.moddy.moddylauncher.domain.model.MinecraftAccount? = null,
        assetsDir: File = com.moddy.moddylauncher.core.config.LauncherPaths.assets,
    ): Boolean {
        val resourcePacksDir = File(profileDir, "resourcepacks")
        val packFile = File(resourcePacksDir, PACK_FILE_NAME)
        val optionsFile = File(profileDir, "options.txt")

        val selected = SkinLibraryManager.resolveSkinById(settings.selectedSkinId, localSkinsDir)
        if (selected == null) {
            cleanupInjectedPack(packFile, optionsFile)
            cleanupOfficialSkinCacheOverride(assetsDir, activeAccount?.skinUrl)
            return false
        }

        return runCatching {
            val pngBytes = SkinLibraryManager.encodeSkinPngBytes(selected.pixels64x64)
            writeSkinResourcePack(packFile, pngBytes, mcVersion, selected.name)
            ensurePackEnabledInOptions(optionsFile)

            // Prioritize selected local skin over official Mojang account skin when online
            val overriddenOnline = if (activeAccount?.isOfficial == true) {
                applyOfficialSkinCacheOverride(assetsDir, activeAccount.skinUrl, pngBytes)
            } else {
                false
            }

            val suffix = if (overriddenOnline) " (prioritized over official account skin)" else ""
            output("[SKIN] Applied local skin '${selected.name}' (${settings.selectedSkinModel}) via $PACK_FILE_NAME$suffix")
            LauncherActivityLogger.info(
                "SKIN",
                "Injected local skin '${selected.name}' (${selected.id}) into '${profileDir.name}'$suffix",
            )
            true
        }.getOrElse { err ->
            LauncherActivityLogger.warn("SKIN", "Failed to inject local skin '${selected.name}': ${err.message}")
            output("[WARN] Could not apply local skin '${selected.name}': ${err.message}")
            false
        }
    }

    internal fun extractMojangTextureHash(skinUrl: String?): String? {
        if (skinUrl.isNullOrBlank()) return null
        val candidate = skinUrl.trim().substringBefore('?').substringAfterLast('/')
        return candidate.takeIf { it.length >= 16 && it.all { ch -> ch.isLetterOrDigit() } }
    }

    private fun applyOfficialSkinCacheOverride(
        assetsDir: File,
        skinUrl: String?,
        pngBytes: ByteArray,
    ): Boolean {
        val hash = extractMojangTextureHash(skinUrl) ?: return false
        return runCatching {
            val skinsRoot = File(assetsDir, "skins")
            val subDir = File(skinsRoot, hash.take(2))
            subDir.mkdirs()
            File(subDir, hash).writeBytes(pngBytes)
            File(skinsRoot, OVERRIDE_MARKER_FILE).writeText(hash, Charsets.UTF_8)
            true
        }.getOrDefault(false)
    }

    private fun cleanupOfficialSkinCacheOverride(
        assetsDir: File,
        currentSkinUrl: String?,
    ) {
        runCatching {
            val skinsRoot = File(assetsDir, "skins")
            val marker = File(skinsRoot, OVERRIDE_MARKER_FILE)
            val recordedHash = marker.takeIf { it.exists() }?.readText(Charsets.UTF_8)?.trim()
            val hashesToClear = listOfNotNull(recordedHash, extractMojangTextureHash(currentSkinUrl))
                .filter { it.length >= 2 }
                .distinct()
            if (marker.exists()) {
                for (h in hashesToClear) {
                    val cached = File(File(skinsRoot, h.take(2)), h)
                    if (cached.exists()) cached.delete()
                }
                marker.delete()
            }
        }
    }

    internal fun writeSkinResourcePack(
        packFile: File,
        skinPngBytes: ByteArray,
        mcVersion: String,
        skinName: String,
    ) {
        packFile.parentFile?.mkdirs()
        val packFormat = packFormatForVersion(mcVersion)
        val mcmeta = """
            {
              "pack": {
                "pack_format": $packFormat,
                "supported_formats": { "min_inclusive": 1, "max_inclusive": 999 },
                "min_format": 1,
                "max_format": 999,
                "description": "ModdyLauncher Local Skin (${skinName.replace("\"", "")})"
              }
            }
        """.trimIndent().toByteArray(Charsets.UTF_8)

        ZipOutputStream(FileOutputStream(packFile)).use { zos ->
            fun putBytes(entryName: String, bytes: ByteArray) {
                zos.putNextEntry(ZipEntry(entryName))
                zos.write(bytes)
                zos.closeEntry()
            }

            putBytes("pack.mcmeta", mcmeta)
            // Legacy pre-1.19.3 paths
            putBytes("assets/minecraft/textures/entity/steve.png", skinPngBytes)
            putBytes("assets/minecraft/textures/entity/alex.png", skinPngBytes)
            // Modern 1.19.3+ wide & slim default player paths
            for (name in MODERN_DEFAULT_SKIN_NAMES) {
                putBytes("assets/minecraft/textures/entity/player/wide/$name.png", skinPngBytes)
                putBytes("assets/minecraft/textures/entity/player/slim/$name.png", skinPngBytes)
            }
        }
    }

    internal fun ensurePackEnabledInOptions(optionsFile: File) {
        optionsFile.parentFile?.mkdirs()
        if (!optionsFile.exists()) {
            optionsFile.writeText("resourcePacks:[\"vanilla\",$PACK_ENTRY_TOKEN]\n", Charsets.UTF_8)
            return
        }

        val lines = optionsFile.readLines(Charsets.UTF_8).toMutableList()
        val idx = lines.indexOfFirst { it.startsWith("resourcePacks:") }
        if (idx == -1) {
            lines.add("resourcePacks:[\"vanilla\",$PACK_ENTRY_TOKEN]")
        } else {
            val current = lines[idx].substringAfter("resourcePacks:").trim()
            val items = parseOptionsList(current).toMutableList()
            if (items.none { it == "\"vanilla\"" }) {
                items.add(0, "\"vanilla\"")
            }
            // Keep our local skin pack at the end (highest override priority)
            items.removeAll { it == PACK_ENTRY_TOKEN }
            items.add(PACK_ENTRY_TOKEN)
            lines[idx] = "resourcePacks:[${items.joinToString(",")}]"
        }
        optionsFile.writeText(lines.joinToString("\n") + "\n", Charsets.UTF_8)
    }

    internal fun cleanupInjectedPack(packFile: File, optionsFile: File) {
        runCatching {
            if (packFile.exists()) packFile.delete()
            if (!optionsFile.exists()) return
            val lines = optionsFile.readLines(Charsets.UTF_8).toMutableList()
            val idx = lines.indexOfFirst { it.startsWith("resourcePacks:") }
            if (idx != -1 && lines[idx].contains(PACK_ENTRY_TOKEN)) {
                val items = parseOptionsList(lines[idx].substringAfter("resourcePacks:").trim())
                    .filterNot { it == PACK_ENTRY_TOKEN }
                lines[idx] = "resourcePacks:[${items.joinToString(",")}]"
                optionsFile.writeText(lines.joinToString("\n") + "\n", Charsets.UTF_8)
            }
        }
    }

    private fun parseOptionsList(raw: String): List<String> {
        val inner = raw.trim().removePrefix("[").removeSuffix("]").trim()
        if (inner.isBlank()) return emptyList()
        return inner.split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    private fun packFormatForVersion(mcVersion: String): Int {
        val parts = mcVersion.split('.').mapNotNull { it.takeWhile(Char::isDigit).toIntOrNull() }
        val major = parts.getOrNull(0) ?: 1
        val minor = parts.getOrNull(1) ?: 21
        val patch = parts.getOrNull(2) ?: 0
        if (major >= 26) return 64
        return when {
            minor >= 21 && patch >= 4 -> 46
            minor >= 21 -> 34
            minor == 20 && patch >= 5 -> 32
            minor == 20 && patch >= 2 -> 18
            minor == 20 -> 15
            minor == 19 && patch >= 4 -> 13
            minor == 19 && patch >= 3 -> 12
            minor == 19 -> 9
            minor == 18 -> 8
            minor == 17 -> 7
            minor == 16 -> 6
            minor == 15 -> 5
            minor in 13..14 -> 4
            minor in 11..12 -> 3
            minor in 9..10 -> 2
            else -> 1
        }
    }
}
