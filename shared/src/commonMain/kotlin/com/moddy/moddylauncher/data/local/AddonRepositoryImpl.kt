package com.moddy.moddylauncher.data.local

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.lua.VisualLuaEngine
import com.moddy.moddylauncher.core.util.ColorHexUtil
import com.moddy.moddylauncher.domain.model.AddonPaletteConfig
import com.moddy.moddylauncher.domain.model.AddonStyleConfig
import com.moddy.moddylauncher.domain.model.AppTheme
import com.moddy.moddylauncher.domain.model.ButtonStyleVariant
import com.moddy.moddylauncher.domain.model.InstalledLauncherAddon
import com.moddy.moddylauncher.domain.model.LauncherAddonManifest
import com.moddy.moddylauncher.domain.model.LauncherLayoutMode
import com.moddy.moddylauncher.domain.model.LauncherSettings
import com.moddy.moddylauncher.domain.model.LauncherVisualStyle
import com.moddy.moddylauncher.domain.repository.AddonRepository
import com.moddy.moddylauncher.domain.repository.ResolvedLauncherAppearance
import com.moddy.moddylauncher.presentation.theme.L4DPalette
import com.moddy.moddylauncher.presentation.theme.paletteFor
import com.moddy.moddylauncher.presentation.theme.visualStyleFor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.zip.ZipInputStream

class AddonRepositoryImpl(
    private val json: Json,
    private val addonsDir: File = LauncherPaths.addonsDir,
) : AddonRepository {

    private val prettyJson = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    private val _addons = MutableStateFlow<List<InstalledLauncherAddon>>(emptyList())

    init {
        ensureBuiltInAddonsInstalled()
        reloadAddons()
    }

    override fun observeAddons(): StateFlow<List<InstalledLauncherAddon>> = _addons.asStateFlow()

    override fun ensureBuiltInAddonsInstalled() {
        runCatching {
            addonsDir.mkdirs()

            val builtInDefinitions = listOf(
                BuiltInThemeSpec(
                    id = addonIdFor(AppTheme.MODERN),
                    theme = AppTheme.MODERN,
                    name = "Modern (Official)",
                    description = "Epic Games Launcher inspired matte obsidian surfaces, sleek sidebar rail, crisp 1px borders and electric blue accents.",
                    style = AddonStyleConfig(
                        layoutMode = LauncherLayoutMode.MODERN.name,
                        buttonStyle = ButtonStyleVariant.SOLID.name,
                        buttonCornerRadiusDp = 8f,
                        panelCornerRadiusDp = 12f,
                        inputCornerRadiusDp = 8f,
                        badgeCornerRadiusDp = 6f,
                        buttonBorderWidthDp = 1f,
                        buttonUppercase = false,
                        showScanlines = false,
                        showMascotSilhouette = false,
                    ),
                ),
                BuiltInThemeSpec(
                    id = addonIdFor(AppTheme.OLD),
                    theme = AppTheme.OLD,
                    name = "Old — Left 4 Dead (Official)",
                    description = "Classic gritty Left 4 Dead inspired theme with dark nocturnal fog, amber tactical accents and sharp retro borders.",
                    style = AddonStyleConfig(
                        layoutMode = LauncherLayoutMode.OLD.name,
                        buttonStyle = ButtonStyleVariant.SOLID.name,
                        buttonCornerRadiusDp = 3f,
                        panelCornerRadiusDp = 4f,
                        inputCornerRadiusDp = 2f,
                        badgeCornerRadiusDp = 2f,
                        buttonBorderWidthDp = 1f,
                        buttonUppercase = true,
                        showScanlines = true,
                        showMascotSilhouette = true,
                    ),
                ),
                BuiltInThemeSpec(
                    id = addonIdFor(AppTheme.L4D_CLASSIC),
                    theme = AppTheme.L4D_CLASSIC,
                    name = "L4D Classic",
                    description = "Warm amber tactical HUD with dark nocturnal fog.",
                    style = AddonStyleConfig(
                        layoutMode = LauncherLayoutMode.OLD.name,
                        buttonStyle = ButtonStyleVariant.SOLID.name,
                        buttonCornerRadiusDp = 3f,
                        panelCornerRadiusDp = 4f,
                        inputCornerRadiusDp = 2f,
                        badgeCornerRadiusDp = 2f,
                        buttonBorderWidthDp = 1f,
                        buttonUppercase = true,
                        showScanlines = true,
                        showMascotSilhouette = true,
                    ),
                ),
                BuiltInThemeSpec(
                    id = addonIdFor(AppTheme.MODRINTH_NOCTURNE),
                    theme = AppTheme.MODRINTH_NOCTURNE,
                    name = "Modrinth Nocturne",
                    description = "Emerald accents on deep graphite with modern rounded buttons.",
                    style = AddonStyleConfig(
                        layoutMode = LauncherLayoutMode.MODERN.name,
                        buttonStyle = ButtonStyleVariant.SOLID.name,
                        buttonCornerRadiusDp = 8f,
                        panelCornerRadiusDp = 10f,
                        inputCornerRadiusDp = 6f,
                        badgeCornerRadiusDp = 6f,
                        buttonBorderWidthDp = 1f,
                        buttonUppercase = false,
                        showScanlines = false,
                        showMascotSilhouette = false,
                    ),
                ),
                BuiltInThemeSpec(
                    id = addonIdFor(AppTheme.BLOOD_HARVEST),
                    theme = AppTheme.BLOOD_HARVEST,
                    name = "Blood Harvest",
                    description = "Crimson and dark steel with sharp square tactical corners.",
                    style = AddonStyleConfig(
                        layoutMode = LauncherLayoutMode.OLD.name,
                        buttonStyle = ButtonStyleVariant.SOLID.name,
                        buttonCornerRadiusDp = 2f,
                        panelCornerRadiusDp = 3f,
                        inputCornerRadiusDp = 2f,
                        badgeCornerRadiusDp = 2f,
                        buttonBorderWidthDp = 1f,
                        buttonUppercase = true,
                        showScanlines = true,
                        showMascotSilhouette = true,
                    ),
                ),
                BuiltInThemeSpec(
                    id = addonIdFor(AppTheme.DARK_CARNIVAL),
                    theme = AppTheme.DARK_CARNIVAL,
                    name = "Dark Carnival",
                    description = "Toxic green highlights with crisp outline button styling.",
                    style = AddonStyleConfig(
                        layoutMode = LauncherLayoutMode.OLD.name,
                        buttonStyle = ButtonStyleVariant.OUTLINE.name,
                        buttonCornerRadiusDp = 5f,
                        panelCornerRadiusDp = 6f,
                        inputCornerRadiusDp = 4f,
                        badgeCornerRadiusDp = 3f,
                        buttonBorderWidthDp = 1.5f,
                        buttonUppercase = true,
                        showScanlines = true,
                        showMascotSilhouette = true,
                    ),
                ),
                BuiltInThemeSpec(
                    id = addonIdFor(AppTheme.DEAD_CENTER),
                    theme = AppTheme.DEAD_CENTER,
                    name = "Dead Center",
                    description = "Cold steel blue fog with translucent glass buttons.",
                    style = AddonStyleConfig(
                        layoutMode = LauncherLayoutMode.OLD.name,
                        buttonStyle = ButtonStyleVariant.GLASS.name,
                        buttonCornerRadiusDp = 6f,
                        panelCornerRadiusDp = 6f,
                        inputCornerRadiusDp = 4f,
                        badgeCornerRadiusDp = 3f,
                        buttonBorderWidthDp = 1f,
                        buttonUppercase = true,
                        showScanlines = true,
                        showMascotSilhouette = true,
                    ),
                ),
            )

            builtInDefinitions.forEach { spec ->
                val folder = File(addonsDir, spec.id)
                val manifestFile = File(folder, MANIFEST_FILE)
                if (!manifestFile.exists()) {
                    folder.mkdirs()
                    val manifest = LauncherAddonManifest(
                        id = spec.id,
                        name = spec.name,
                        author = "ModdyLauncher",
                        version = "1.0.10",
                        description = spec.description,
                        builtIn = true,
                        isTheme = true,
                        palette = paletteToConfig(paletteFor(spec.theme)),
                        style = spec.style,
                        luaScript = null,
                    )
                    manifestFile.writeText(prettyJson.encodeToString(manifest))
                }
            }

            // Bundled visual Lua sample addon (disabled by default; can be toggled or edited)
            val luaFolder = File(addonsDir, SAMPLE_LUA_ADDON_ID)
            val luaManifestFile = File(luaFolder, MANIFEST_FILE)
            val luaScriptFile = File(luaFolder, "visual.lua")
            if (!luaManifestFile.exists()) {
                luaFolder.mkdirs()
                val manifest = LauncherAddonManifest(
                    id = SAMPLE_LUA_ADDON_ID,
                    name = "Neon Pill (Lua Visual)",
                    author = "ModdyLauncher",
                    version = "1.0.0",
                    description = "Visual-only Lua script demo: gradient pill buttons, rounded panels and dynamic neon tint.",
                    builtIn = true,
                    isTheme = false,
                    palette = null,
                    style = null,
                    luaScript = "visual.lua",
                )
                luaManifestFile.writeText(prettyJson.encodeToString(manifest))
                if (!luaScriptFile.exists()) {
                    luaScriptFile.writeText(DEFAULT_SAMPLE_LUA_SCRIPT)
                }
            }

            val readmeFile = File(addonsDir, "README.txt")
            if (!readmeFile.exists()) {
                readmeFile.writeText(ADDONS_README_TEXT)
            }
        }
    }

    override fun reloadAddons(): List<InstalledLauncherAddon> {
        ensureBuiltInAddonsInstalled()
        val loaded = mutableListOf<InstalledLauncherAddon>()
        val children = addonsDir.listFiles()?.sortedBy { it.name.lowercase() }.orEmpty()

        children.forEach { entry ->
            if (!entry.isDirectory) return@forEach
            val manifestFile = File(entry, MANIFEST_FILE)
            if (!manifestFile.exists()) return@forEach

            val manifest = runCatching {
                json.decodeFromString<LauncherAddonManifest>(manifestFile.readText())
            }.getOrNull() ?: return@forEach

            val luaSource = manifest.luaScript
                ?.takeIf { it.isNotBlank() }
                ?.let { scriptName ->
                    val scriptFile = File(entry, scriptName)
                    if (scriptFile.exists() && scriptFile.isFile) {
                        runCatching { scriptFile.readText() }.getOrNull()
                    } else {
                        null
                    }
                }

            loaded.add(
                InstalledLauncherAddon(
                    manifest = manifest,
                    folderPath = entry.absolutePath,
                    luaSource = luaSource,
                ),
            )
        }

        val sorted = loaded.sortedWith(
            compareByDescending<InstalledLauncherAddon> { it.manifest.isTheme }
                .thenByDescending { it.manifest.builtIn }
                .thenBy { it.manifest.name.lowercase() },
        )
        _addons.value = sorted
        return sorted
    }

    override fun resolveAppearance(settings: LauncherSettings): ResolvedLauncherAppearance {
        val allAddons = _addons.value.ifEmpty { reloadAddons() }
        val byId = allAddons.associateBy { it.id }

        val targetThemeId = settings.activeThemeAddonId
            .takeIf { it.isNotBlank() && byId.containsKey(it) }
            ?: addonIdFor(settings.theme)

        var palette = paletteFor(settings.theme)
        var style = visualStyleFor(settings.theme)
        val luaErrors = linkedMapOf<String, String>()
        val luaLogs = linkedMapOf<String, List<String>>()

        fun applyAddon(addon: InstalledLauncherAddon) {
            addon.manifest.palette?.let { cfg ->
                palette = applyPaletteConfig(palette, cfg)
            }
            addon.manifest.style?.let { cfg ->
                style = applyStyleConfig(style, cfg)
            }
            val script = addon.luaSource
            if (!script.isNullOrBlank()) {
                val patch = VisualLuaEngine.evaluate(script, paletteToMap(palette))
                if (patch.colorOverrides.isNotEmpty()) {
                    palette = applyColorMap(palette, patch.colorOverrides)
                }
                style = style.copy(
                    layoutMode = patch.layoutMode ?: style.layoutMode,
                    buttonStyle = patch.buttonStyle ?: style.buttonStyle,
                    buttonCornerRadiusDp = patch.buttonCornerRadiusDp ?: style.buttonCornerRadiusDp,
                    panelCornerRadiusDp = patch.panelCornerRadiusDp ?: style.panelCornerRadiusDp,
                    inputCornerRadiusDp = patch.inputCornerRadiusDp ?: style.inputCornerRadiusDp,
                    badgeCornerRadiusDp = patch.badgeCornerRadiusDp ?: style.badgeCornerRadiusDp,
                    buttonBorderWidthDp = patch.buttonBorderWidthDp ?: style.buttonBorderWidthDp,
                    buttonUppercase = patch.buttonUppercase ?: style.buttonUppercase,
                    showScanlines = patch.showScanlines ?: style.showScanlines,
                    showMascotSilhouette = patch.showMascotSilhouette ?: style.showMascotSilhouette,
                    bannerText = patch.bannerText ?: style.bannerText,
                )
                if (patch.logs.isNotEmpty()) luaLogs[addon.id] = patch.logs
                if (!patch.error.isNullOrBlank()) luaErrors[addon.id] = patch.error
            }
        }

        // 1. Base theme addon
        byId[targetThemeId]?.let(::applyAddon)

        // 2. Additional enabled visual addons (including Lua visual mods)
        settings.enabledVisualAddonIds
            .distinct()
            .filter { it != targetThemeId }
            .mapNotNull { byId[it] }
            .forEach(::applyAddon)

        // 3. Optional manual button/panel style override from Settings
        if (settings.overrideVisualStyle) {
            style = style.copy(
                buttonStyle = settings.buttonStyleVariant,
                buttonCornerRadiusDp = settings.buttonCornerRadiusDp,
                panelCornerRadiusDp = settings.panelCornerRadiusDp,
            )
        }

        return ResolvedLauncherAppearance(
            palette = palette,
            style = style.normalized(),
            activeThemeAddonId = targetThemeId,
            luaErrors = luaErrors,
            luaLogs = luaLogs,
        )
    }

    override fun importAddon(sourceFile: File): InstalledLauncherAddon {
        require(sourceFile.exists()) { "Addon file not found: ${sourceFile.absolutePath}" }
        addonsDir.mkdirs()

        val ext = sourceFile.extension.lowercase()
        val importedId = when (ext) {
            "json" -> importJsonAddon(sourceFile)
            "lua" -> importLuaAddon(sourceFile)
            "zip" -> importZipAddon(sourceFile)
            else -> throw IllegalArgumentException("Unsupported addon format: .$ext (use .zip, .json, or .lua)")
        }

        val reloaded = reloadAddons()
        return reloaded.firstOrNull { it.id == importedId }
            ?: throw IllegalStateException("Addon imported but failed to parse manifest")
    }

    override fun exportStyleAsAddon(
        name: String,
        description: String,
        palette: L4DPalette,
        style: LauncherVisualStyle,
        luaScript: String?,
    ): InstalledLauncherAddon {
        val cleanName = name.trim().ifBlank { "Custom Theme" }
        val baseId = sanitizeId(cleanName)
        var id = baseId
        var suffix = 2
        while (File(addonsDir, id).exists()) {
            id = "${baseId}_$suffix"
            suffix++
        }

        val folder = File(addonsDir, id).apply { mkdirs() }
        val scriptFilename = if (!luaScript.isNullOrBlank()) {
            File(folder, "visual.lua").writeText(luaScript)
            "visual.lua"
        } else {
            null
        }

        val manifest = LauncherAddonManifest(
            id = id,
            name = cleanName,
            author = "User",
            version = "1.0.0",
            description = description.trim().ifBlank { "Exported custom visual addon." },
            builtIn = false,
            isTheme = true,
            palette = paletteToConfig(palette),
            style = AddonStyleConfig(
                layoutMode = style.layoutMode.name,
                buttonStyle = style.buttonStyle.name,
                buttonCornerRadiusDp = style.buttonCornerRadiusDp,
                panelCornerRadiusDp = style.panelCornerRadiusDp,
                inputCornerRadiusDp = style.inputCornerRadiusDp,
                badgeCornerRadiusDp = style.badgeCornerRadiusDp,
                buttonBorderWidthDp = style.buttonBorderWidthDp,
                buttonUppercase = style.buttonUppercase,
                showScanlines = style.showScanlines,
                showMascotSilhouette = style.showMascotSilhouette,
                bannerText = style.bannerText.takeIf { it.isNotBlank() },
            ),
            luaScript = scriptFilename,
        )
        File(folder, MANIFEST_FILE).writeText(prettyJson.encodeToString(manifest))
        val reloaded = reloadAddons()
        return reloaded.first { it.id == id }
    }

    override fun saveLuaScript(addonId: String, luaScript: String): InstalledLauncherAddon {
        val existing = _addons.value.firstOrNull { it.id == addonId }
            ?: throw IllegalArgumentException("Addon not found: $addonId")
        val folder = File(existing.folderPath)
        val scriptName = existing.manifest.luaScript?.takeIf { it.isNotBlank() } ?: "visual.lua"
        File(folder, scriptName).writeText(luaScript)
        if (existing.manifest.luaScript.isNullOrBlank()) {
            val updatedManifest = existing.manifest.copy(luaScript = scriptName)
            File(folder, MANIFEST_FILE).writeText(prettyJson.encodeToString(updatedManifest))
        }
        val reloaded = reloadAddons()
        return reloaded.first { it.id == addonId }
    }

    override fun deleteAddon(addonId: String): Boolean {
        val existing = _addons.value.firstOrNull { it.id == addonId } ?: return false
        if (existing.manifest.builtIn) return false
        val folder = File(existing.folderPath)
        val addonsCanonical = addonsDir.canonicalFile.path
        val folderCanonical = folder.canonicalFile.path
        if (!folderCanonical.startsWith(addonsCanonical + File.separator)) return false
        val deleted = folder.deleteRecursively()
        reloadAddons()
        return deleted
    }

    private fun importJsonAddon(sourceFile: File): String {
        val parsed = json.decodeFromString<LauncherAddonManifest>(sourceFile.readText())
        val safeId = sanitizeId(parsed.id.ifBlank { parsed.name })
        val folder = File(addonsDir, safeId).apply { mkdirs() }
        val normalized = parsed.copy(id = safeId, builtIn = false)
        File(folder, MANIFEST_FILE).writeText(prettyJson.encodeToString(normalized))
        return safeId
    }

    private fun importLuaAddon(sourceFile: File): String {
        val rawName = sourceFile.nameWithoutExtension.ifBlank { "lua_visual" }
        val safeId = sanitizeId(rawName)
        val folder = File(addonsDir, safeId).apply { mkdirs() }
        File(folder, "visual.lua").writeText(sourceFile.readText())
        val manifest = LauncherAddonManifest(
            id = safeId,
            name = rawName.replace('_', ' ').replace('-', ' ').trim()
                .replaceFirstChar { it.uppercaseChar() },
            author = "Community",
            version = "1.0.0",
            description = "Imported visual Lua addon.",
            builtIn = false,
            isTheme = false,
            luaScript = "visual.lua",
        )
        File(folder, MANIFEST_FILE).writeText(prettyJson.encodeToString(manifest))
        return safeId
    }

    private fun importZipAddon(zipFile: File): String {
        val tempDir = File(addonsDir, ".import_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            val tempCanonical = tempDir.canonicalFile.path
            ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val out = File(tempDir, entry.name)
                    val outCanonical = out.canonicalFile.path
                    if (outCanonical.startsWith(tempCanonical + File.separator)) {
                        if (entry.isDirectory) {
                            out.mkdirs()
                        } else {
                            out.parentFile?.mkdirs()
                            out.outputStream().use { zis.copyTo(it) }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            val manifestFile = tempDir.walkTopDown().firstOrNull { it.isFile && it.name == MANIFEST_FILE }
                ?: throw IllegalArgumentException("ZIP archive does not contain $MANIFEST_FILE")
            val sourceRoot = manifestFile.parentFile
            val parsed = json.decodeFromString<LauncherAddonManifest>(manifestFile.readText())
            val safeId = sanitizeId(parsed.id.ifBlank { parsed.name })
            val destFolder = File(addonsDir, safeId)
            if (destFolder.exists()) destFolder.deleteRecursively()
            destFolder.mkdirs()
            sourceRoot.copyRecursively(destFolder, overwrite = true)
            File(destFolder, MANIFEST_FILE).writeText(
                prettyJson.encodeToString(parsed.copy(id = safeId, builtIn = false)),
            )
            return safeId
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private fun sanitizeId(raw: String): String {
        val clean = raw.lowercase()
            .replace(Regex("[^a-z0-9_\\-]+"), "_")
            .trim('_')
        return clean.ifBlank { "custom_addon" }.take(40)
    }

    private data class BuiltInThemeSpec(
        val id: String,
        val theme: AppTheme,
        val name: String,
        val description: String,
        val style: AddonStyleConfig,
    )

    companion object {
        const val MANIFEST_FILE = "addon.json"
        const val SAMPLE_LUA_ADDON_ID = "neon_pill_lua"

        fun addonIdFor(theme: AppTheme): String = when (theme) {
            AppTheme.MODERN -> "modern"
            AppTheme.OLD -> "old"
            AppTheme.L4D_CLASSIC -> "l4d_classic"
            AppTheme.MODRINTH_NOCTURNE -> "modrinth_nocturne"
            AppTheme.BLOOD_HARVEST -> "blood_harvest"
            AppTheme.DARK_CARNIVAL -> "dark_carnival"
            AppTheme.DEAD_CENTER -> "dead_center"
        }

        fun appThemeForAddonId(addonId: String): AppTheme? = when (addonId) {
            "modern" -> AppTheme.MODERN
            "old" -> AppTheme.OLD
            "l4d_classic" -> AppTheme.L4D_CLASSIC
            "modrinth_nocturne" -> AppTheme.MODRINTH_NOCTURNE
            "blood_harvest" -> AppTheme.BLOOD_HARVEST
            "dark_carnival" -> AppTheme.DARK_CARNIVAL
            "dead_center" -> AppTheme.DEAD_CENTER
            else -> null
        }

        fun paletteToConfig(p: L4DPalette): AddonPaletteConfig = AddonPaletteConfig(
            background = ColorHexUtil.toHex(p.background),
            backgroundTop = ColorHexUtil.toHex(p.backgroundTop),
            backgroundMid = ColorHexUtil.toHex(p.backgroundMid),
            backgroundBottom = ColorHexUtil.toHex(p.backgroundBottom),
            mistPrimary = ColorHexUtil.toHex(p.mistPrimary),
            mistSecondary = ColorHexUtil.toHex(p.mistSecondary),
            panelBg = ColorHexUtil.toHex(p.panelBg),
            surfaceElevated = ColorHexUtil.toHex(p.surfaceElevated),
            surfaceHover = ColorHexUtil.toHex(p.surfaceHover),
            inputBg = ColorHexUtil.toHex(p.inputBg),
            border = ColorHexUtil.toHex(p.border),
            borderStrong = ColorHexUtil.toHex(p.borderStrong),
            textPrimary = ColorHexUtil.toHex(p.textPrimary),
            textMenuIdle = ColorHexUtil.toHex(p.textMenuIdle),
            textSecondary = ColorHexUtil.toHex(p.textSecondary),
            textDim = ColorHexUtil.toHex(p.textDim),
            accent = ColorHexUtil.toHex(p.accent),
            accentBright = ColorHexUtil.toHex(p.accentBright),
            accentMuted = ColorHexUtil.toHex(p.accentMuted),
            statusReady = ColorHexUtil.toHex(p.statusReady),
            danger = ColorHexUtil.toHex(p.danger),
            dangerBright = ColorHexUtil.toHex(p.dangerBright),
            info = ColorHexUtil.toHex(p.info),
        )

        fun paletteToMap(p: L4DPalette): Map<String, String> = mapOf(
            "background" to ColorHexUtil.toHex(p.background),
            "backgroundTop" to ColorHexUtil.toHex(p.backgroundTop),
            "backgroundMid" to ColorHexUtil.toHex(p.backgroundMid),
            "backgroundBottom" to ColorHexUtil.toHex(p.backgroundBottom),
            "mistPrimary" to ColorHexUtil.toHex(p.mistPrimary),
            "mistSecondary" to ColorHexUtil.toHex(p.mistSecondary),
            "panelBg" to ColorHexUtil.toHex(p.panelBg),
            "surfaceElevated" to ColorHexUtil.toHex(p.surfaceElevated),
            "surfaceHover" to ColorHexUtil.toHex(p.surfaceHover),
            "inputBg" to ColorHexUtil.toHex(p.inputBg),
            "border" to ColorHexUtil.toHex(p.border),
            "borderStrong" to ColorHexUtil.toHex(p.borderStrong),
            "textPrimary" to ColorHexUtil.toHex(p.textPrimary),
            "textMenuIdle" to ColorHexUtil.toHex(p.textMenuIdle),
            "textSecondary" to ColorHexUtil.toHex(p.textSecondary),
            "textDim" to ColorHexUtil.toHex(p.textDim),
            "accent" to ColorHexUtil.toHex(p.accent),
            "accentBright" to ColorHexUtil.toHex(p.accentBright),
            "accentMuted" to ColorHexUtil.toHex(p.accentMuted),
            "statusReady" to ColorHexUtil.toHex(p.statusReady),
            "danger" to ColorHexUtil.toHex(p.danger),
            "dangerBright" to ColorHexUtil.toHex(p.dangerBright),
            "info" to ColorHexUtil.toHex(p.info),
        )

        fun applyPaletteConfig(base: L4DPalette, cfg: AddonPaletteConfig): L4DPalette = base.copy(
            background = ColorHexUtil.parseHexColor(cfg.background) ?: base.background,
            backgroundTop = ColorHexUtil.parseHexColor(cfg.backgroundTop) ?: base.backgroundTop,
            backgroundMid = ColorHexUtil.parseHexColor(cfg.backgroundMid) ?: base.backgroundMid,
            backgroundBottom = ColorHexUtil.parseHexColor(cfg.backgroundBottom) ?: base.backgroundBottom,
            mistPrimary = ColorHexUtil.parseHexColor(cfg.mistPrimary) ?: base.mistPrimary,
            mistSecondary = ColorHexUtil.parseHexColor(cfg.mistSecondary) ?: base.mistSecondary,
            panelBg = ColorHexUtil.parseHexColor(cfg.panelBg) ?: base.panelBg,
            surfaceElevated = ColorHexUtil.parseHexColor(cfg.surfaceElevated) ?: base.surfaceElevated,
            surfaceHover = ColorHexUtil.parseHexColor(cfg.surfaceHover) ?: base.surfaceHover,
            inputBg = ColorHexUtil.parseHexColor(cfg.inputBg) ?: base.inputBg,
            border = ColorHexUtil.parseHexColor(cfg.border) ?: base.border,
            borderStrong = ColorHexUtil.parseHexColor(cfg.borderStrong) ?: base.borderStrong,
            textPrimary = ColorHexUtil.parseHexColor(cfg.textPrimary) ?: base.textPrimary,
            textMenuIdle = ColorHexUtil.parseHexColor(cfg.textMenuIdle) ?: base.textMenuIdle,
            textSecondary = ColorHexUtil.parseHexColor(cfg.textSecondary) ?: base.textSecondary,
            textDim = ColorHexUtil.parseHexColor(cfg.textDim) ?: base.textDim,
            accent = ColorHexUtil.parseHexColor(cfg.accent) ?: base.accent,
            accentBright = ColorHexUtil.parseHexColor(cfg.accentBright) ?: base.accentBright,
            accentMuted = ColorHexUtil.parseHexColor(cfg.accentMuted) ?: base.accentMuted,
            statusReady = ColorHexUtil.parseHexColor(cfg.statusReady) ?: base.statusReady,
            danger = ColorHexUtil.parseHexColor(cfg.danger) ?: base.danger,
            dangerBright = ColorHexUtil.parseHexColor(cfg.dangerBright) ?: base.dangerBright,
            info = ColorHexUtil.parseHexColor(cfg.info) ?: base.info,
        )

        fun applyColorMap(base: L4DPalette, overrides: Map<String, String>): L4DPalette = base.copy(
            background = ColorHexUtil.parseHexColor(overrides["background"]) ?: base.background,
            backgroundTop = ColorHexUtil.parseHexColor(overrides["backgroundTop"]) ?: base.backgroundTop,
            backgroundMid = ColorHexUtil.parseHexColor(overrides["backgroundMid"]) ?: base.backgroundMid,
            backgroundBottom = ColorHexUtil.parseHexColor(overrides["backgroundBottom"]) ?: base.backgroundBottom,
            mistPrimary = ColorHexUtil.parseHexColor(overrides["mistPrimary"]) ?: base.mistPrimary,
            mistSecondary = ColorHexUtil.parseHexColor(overrides["mistSecondary"]) ?: base.mistSecondary,
            panelBg = ColorHexUtil.parseHexColor(overrides["panelBg"]) ?: base.panelBg,
            surfaceElevated = ColorHexUtil.parseHexColor(overrides["surfaceElevated"]) ?: base.surfaceElevated,
            surfaceHover = ColorHexUtil.parseHexColor(overrides["surfaceHover"]) ?: base.surfaceHover,
            inputBg = ColorHexUtil.parseHexColor(overrides["inputBg"]) ?: base.inputBg,
            border = ColorHexUtil.parseHexColor(overrides["border"]) ?: base.border,
            borderStrong = ColorHexUtil.parseHexColor(overrides["borderStrong"]) ?: base.borderStrong,
            textPrimary = ColorHexUtil.parseHexColor(overrides["textPrimary"]) ?: base.textPrimary,
            textMenuIdle = ColorHexUtil.parseHexColor(overrides["textMenuIdle"]) ?: base.textMenuIdle,
            textSecondary = ColorHexUtil.parseHexColor(overrides["textSecondary"]) ?: base.textSecondary,
            textDim = ColorHexUtil.parseHexColor(overrides["textDim"]) ?: base.textDim,
            accent = ColorHexUtil.parseHexColor(overrides["accent"]) ?: base.accent,
            accentBright = ColorHexUtil.parseHexColor(overrides["accentBright"]) ?: base.accentBright,
            accentMuted = ColorHexUtil.parseHexColor(overrides["accentMuted"]) ?: base.accentMuted,
            statusReady = ColorHexUtil.parseHexColor(overrides["statusReady"]) ?: base.statusReady,
            danger = ColorHexUtil.parseHexColor(overrides["danger"]) ?: base.danger,
            dangerBright = ColorHexUtil.parseHexColor(overrides["dangerBright"]) ?: base.dangerBright,
            info = ColorHexUtil.parseHexColor(overrides["info"]) ?: base.info,
        )

        fun applyStyleConfig(base: LauncherVisualStyle, cfg: AddonStyleConfig): LauncherVisualStyle = base.copy(
            layoutMode = cfg.layoutMode?.let { LauncherLayoutMode.fromName(it) } ?: base.layoutMode,
            buttonStyle = cfg.buttonStyle?.let { ButtonStyleVariant.fromName(it) } ?: base.buttonStyle,
            buttonCornerRadiusDp = cfg.buttonCornerRadiusDp ?: base.buttonCornerRadiusDp,
            panelCornerRadiusDp = cfg.panelCornerRadiusDp ?: base.panelCornerRadiusDp,
            inputCornerRadiusDp = cfg.inputCornerRadiusDp ?: base.inputCornerRadiusDp,
            badgeCornerRadiusDp = cfg.badgeCornerRadiusDp ?: base.badgeCornerRadiusDp,
            buttonBorderWidthDp = cfg.buttonBorderWidthDp ?: base.buttonBorderWidthDp,
            buttonUppercase = cfg.buttonUppercase ?: base.buttonUppercase,
            showScanlines = cfg.showScanlines ?: base.showScanlines,
            showMascotSilhouette = cfg.showMascotSilhouette ?: base.showMascotSilhouette,
            bannerText = cfg.bannerText ?: base.bannerText,
        )

        private val DEFAULT_SAMPLE_LUA_SCRIPT = """
-- ModdyLauncher Visual-Only Lua Addon Demo
-- Safe sandbox: only visual styling functions are exposed via `ui` (also `theme` / `launcher`).

local primary = "#A855F7"
local bright = ui.lighten(primary, 0.25)
local muted = ui.darken(primary, 0.45)

ui.setPalette({
    accent = primary,
    accentBright = bright,
    accentMuted = muted,
    mistPrimary = "#2A1542",
    mistSecondary = "#162A4A",
    border = "#352647",
    borderStrong = "#553B75"
})

ui.setButtonStyle("GRADIENT")
ui.setButtonRadius(18)
ui.setPanelRadius(12)
ui.setInputRadius(10)
ui.setBadgeRadius(8)
ui.setShowScanlines(false)
ui.setBannerText("LUA VISUAL MODE")
        """.trimIndent()

        private val ADDONS_README_TEXT = """
ModdyLauncher Visual Addons
===========================

Each subfolder in this directory is a launcher addon containing an `addon.json` manifest
and optionally a visual-only Lua script (e.g., `visual.lua`).

Available Lua visual API (`ui`, `theme`, or `launcher`):
  ui.setColor(token, "#RRGGBB")
  ui.getColor(token)
  ui.setPalette({ accent = "#1BD96A", panelBg = "#111615" })
  ui.setButtonStyle("SOLID" | "OUTLINE" | "GLASS" | "GRADIENT" | "SOFT")
  ui.setButtonRadius(0..24)
  ui.setPanelRadius(0..24)
  ui.setInputRadius(0..20)
  ui.setBadgeRadius(0..16)
  ui.setButtonBorderWidth(0.5..3.0)
  ui.setButtonUppercase(true | false)
  ui.setShowScanlines(true | false)
  ui.setShowMascot(true | false)
  ui.setBannerText("Custom footer badge")
  ui.mixColor("#hexA", "#hexB", 0.5)
  ui.lighten("#hex", 0.2)
  ui.darken("#hex", 0.2)

Lua scripts run in a strict visual-only sandbox with no OS, file, or network access.
        """.trimIndent()
    }
}
