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

    /**
     * Synchronizes the instance's local skin resource pack right before launching Minecraft.
     * - If a local or bundled skin is selected in [settings], writes [PACK_FILE_NAME] and
     *   enables it in `<profile>/options.txt`.
     * - If no local skin is selected (or the player selected their official Mojang account skin),
     *   cleans up any previously injected pack so the default/Mojang skin renders untouched.
     */
    fun syncForLaunch(
        profileDir: File,
        settings: LauncherSettings,
        mcVersion: String,
        output: (String) -> Unit = {},
        localSkinsDir: File = com.moddy.moddylauncher.core.config.LauncherPaths.skinsDir,
    ): Boolean {
        val resourcePacksDir = File(profileDir, "resourcepacks")
        val packFile = File(resourcePacksDir, PACK_FILE_NAME)
        val optionsFile = File(profileDir, "options.txt")

        val selected = SkinLibraryManager.resolveSkinById(settings.selectedSkinId, localSkinsDir)
        if (selected == null) {
            cleanupInjectedPack(packFile, optionsFile)
            return false
        }

        return runCatching {
            val pngBytes = SkinLibraryManager.encodeSkinPngBytes(selected.pixels64x64)
            writeSkinResourcePack(packFile, pngBytes, mcVersion, selected.name)
            ensurePackEnabledInOptions(optionsFile)
            output("[SKIN] Applied local skin '${selected.name}' (${settings.selectedSkinModel}) via $PACK_FILE_NAME")
            LauncherActivityLogger.info(
                "SKIN",
                "Injected local skin '${selected.name}' (${selected.id}) into '${profileDir.name}'",
            )
            true
        }.getOrElse { err ->
            LauncherActivityLogger.warn("SKIN", "Failed to inject local skin '${selected.name}': ${err.message}")
            output("[WARN] Could not apply local skin '${selected.name}': ${err.message}")
            false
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
