package com.moddy.moddylauncher.core.config

import java.io.File

/**
 * Centralized, cached Desktop path definitions for Windows, Linux, and macOS.
 * All OS flags and directory paths are resolved once at startup using OS-native
 * file separators.
 */
object LauncherPaths {

    val os: String = System.getProperty("os.name").orEmpty().lowercase()
    val osVersion: String = System.getProperty("os.version").orEmpty()

    val isWindows: Boolean = os.contains("win")
    val isMac: Boolean = os.contains("mac") || os.contains("darwin")
    val isLinux: Boolean = !isWindows && !isMac

    private val mojangOs: String = when {
        isWindows -> "windows"
        isMac -> "osx"
        else -> "linux"
    }

    private val baseDir: File = run {
        val userHome = File(System.getProperty("user.home").orEmpty().ifBlank { "." })
        when {
            isWindows -> {
                val appData = System.getenv("APPDATA")?.trim()?.takeIf { it.isNotEmpty() }
                if (appData != null) File(appData) else File(File(userHome, "AppData"), "Roaming")
            }

            isMac -> File(File(userHome, "Library"), "Application Support")

            else -> {
                val xdgConfig = System.getenv("XDG_CONFIG_HOME")?.trim()?.takeIf { it.isNotEmpty() }
                if (xdgConfig != null) File(xdgConfig) else File(userHome, ".config")
            }
        }
    }

    /** Root launcher data directory (`.ModdyLauncher`). */
    val launcher: File = File(baseDir, ".ModdyLauncher")

    /** Global launcher settings JSON file. */
    val settingsFile: File = File(launcher, "settings.json")

    /** Saved accounts file (official Microsoft and offline profiles). */
    val accountsFile: File = File(launcher, "accounts.json")

    /** Per-instance playtime and last-played statistics file. */
    val instanceStatsFile: File = File(launcher, "instance_stats.json")

    /** Directory for downloaded launcher update archives. */
    val updatesDir: File = File(launcher, "updates")

    /** Directory for the standalone auto-updater helper and scripts. */
    val updaterDir: File = File(launcher, "updater")

    /** Auto-updater execution log file (`.ModdyLauncher/updater/update.log`). */
    val updaterLogFile: File = File(updaterDir, "update.log")

    /** Directory for XML translation catalogs. */
    val languagesDir: File = File(launcher, "languages")

    /** Directory for managed custom and modpack instance icons. */
    val iconsDir: File = File(launcher, "icons")

    /** Root disk cache directory. */
    val cacheDir: File = File(launcher, "cache")

    /** Disk cache directory for remote images (mod/modpack logos). */
    val imageCacheDir: File = File(cacheDir, "images")

    /** Directory for saved user skins. */
    val skinsDir: File = File(launcher, "skins")

    /** Persisted per-skin Classic/Slim arm-model metadata file (`.ModdyLauncher/skins/skin_models.json`). */
    val skinModelsFile: File = File(skinsDir, "skin_models.json")

    /** Optional hidden marker file allowing offline accounts without prior official sign-in. */
    val offlineBypassFile: File = File(launcher, ".offline_bypass")

    /** Directory for launcher-managed Adoptium JRE runtimes. */
    val javaJRE: File = File(launcher, "jre")

    /** Directory for daily rotating launcher activity logs. */
    val launcherLogs: File = File(launcher, "logs")

    /** Shared Minecraft metadata, assets, libraries, and versions directory. */
    val meta: File = File(launcher, "meta")

    /** Cached Mojang version manifest file. */
    val manifestCache: File = File(meta, "version_manifest_v2.json")

    /** Shared Minecraft assets directory. */
    val assets: File = File(meta, "assets")

    /** Extracted Minecraft native libraries directory. */
    val nativeDirectory: File = File(meta, "native_directory")

    /** Minecraft asset index files directory. */
    val index: File = File(assets, "indexes")

    /** Minecraft hashed asset objects directory. */
    val objects: File = File(assets, "objects")

    /** Shared Minecraft libraries directory. */
    val libraries: File = File(meta, "libraries")

    /** Shared Minecraft version jars and manifests directory. */
    val versions: File = File(meta, "versions")

    /** Root directory containing all user instance profiles. */
    val profiles: File = File(launcher, "profiles")

    /** Leaf directories whose creation guarantees the full base directory tree exists. */
    private val baseLeafDirectories: List<File> = listOf(
        updatesDir,
        updaterDir,
        languagesDir,
        iconsDir,
        imageCacheDir,
        skinsDir,
        javaJRE,
        launcherLogs,
        nativeDirectory,
        libraries,
        versions,
        profiles,
        index,
        objects,
    )

    /** Returns the current OS identifier in Mojang manifest format (`"windows"`, `"osx"`, `"linux"`). */
    fun currentMojangOs(): String = mojangOs

    /** Resolves the Java executable for the current OS inside [jreRoot]. */
    fun resolveJavaExecutable(jreRoot: File): File = when {
        isWindows -> {
            val binDir = File(jreRoot, "bin")
            val javaw = File(binDir, "javaw.exe")
            if (javaw.isFile) {
                javaw
            } else {
                val java = File(binDir, "java.exe")
                if (java.isFile) java else javaw
            }
        }

        isMac -> {
            val bundleJava = File(File(File(File(jreRoot, "Contents"), "Home"), "bin"), "java")
            if (bundleJava.isFile) {
                bundleJava
            } else {
                val directJava = File(File(jreRoot, "bin"), "java")
                if (directJava.isFile) directJava else bundleJava
            }
        }

        else -> File(File(jreRoot, "bin"), "java")
    }

    /** Returns `true` if a launcher-managed JRE (e.g. 8, 17, 21, 25) is installed locally. */
    fun isManagedJreInstalled(majorVersion: Int): Boolean {
        val dir = File(javaJRE, "$majorVersion-jre")
        return dir.isDirectory && resolveJavaExecutable(dir).isFile
    }

    class ProfileDirectory(val root: File) {
        val dataPacks: File = File(root, "datapacks")
        val crashReports: File = File(root, "crash-reports")
        val logs: File = File(root, "logs")
        val mods: File = File(root, "mods")
        val resourcepacks: File = File(root, "resourcepacks")
        val saves: File = File(root, "saves")
        val screenshots: File = File(root, "screenshots")
        val shaderpacks: File = File(root, "shaderpacks")

        init {
            arrayOf(dataPacks, crashReports, logs, mods, resourcepacks, saves, screenshots, shaderpacks)
                .forEach { folder ->
                    if (!folder.isDirectory) {
                        folder.mkdirs()
                    }
                }
        }
    }

    /** Initializes and returns the full directory structure for a profile on disk. */
    fun newProfile(profileName: String): ProfileDirectory =
        ProfileDirectory(File(profiles, profileName))

    /** Ensures the full base directory tree of ModdyLauncher exists on disk. */
    fun initBaseStructure() {
        baseLeafDirectories.forEach { dir ->
            if (!dir.isDirectory) {
                dir.mkdirs()
            }
        }
    }
}
