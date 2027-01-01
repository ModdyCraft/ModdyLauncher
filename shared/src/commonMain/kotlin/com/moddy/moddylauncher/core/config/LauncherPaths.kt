package com.moddy.moddylauncher.core.config

import java.io.File

object LauncherPaths {

    val os: String = System.getProperty("os.name").lowercase()
    val osVersion: String = System.getProperty("os.version") ?: ""

    val isWindows: Boolean get() = os.contains("win")
    val isMac: Boolean get() = os.contains("mac")
    val isLinux: Boolean get() = !isWindows && !isMac

    private val baseDir: String = when {
        isWindows -> System.getenv("APPDATA") ?: "${System.getProperty("user.home")}\\AppData\\Roaming"
        isMac -> "${System.getProperty("user.home")}/Library/Application Support"
        else -> System.getenv("XDG_CONFIG_HOME") ?: "${System.getProperty("user.home")}/.config"
    }

    /** Carpeta raiz del launcher */
    val launcher = File(baseDir, ".ModdyLauncher")

    /** Archivo de configuracion global del launcher */
    val settingsFile = File(launcher, "settings.json")

    /** Archivo de cuentas (Microsoft oficiales y Offline) */
    val accountsFile = File(launcher, "accounts.json")

    /** Estadisticas de uso (tiempo jugado y ultimo lanzamiento) por instancia */
    val instanceStatsFile = File(launcher, "instance_stats.json")

    /** Carpeta para descargas de actualizaciones del launcher */
    val updatesDir = File(launcher, "updates")

    /** Carpeta donde se instala y auto-actualiza el helper autoupdater */
    val updaterDir = File(launcher, "updater")

    /** Archivo de registro del proceso autoupdater */
    val updaterLogFile get() = File(updaterDir, "update.log")

    /** Carpeta de archivos XML de traducciones del launcher */
    val languagesDir = File(launcher, "languages")

    /** Carpeta gestionada de iconos personalizados y de modpacks (redimensionados a PNG) */
    val iconsDir = File(launcher, "icons")

    /** Carpeta de cache en disco para imagenes remotas (logos de mods, modpacks, etc.) */
    val imageCacheDir = File(File(launcher, "cache"), "images")

    /** Carpeta de skins guardadas para el editor/visor 3D */
    val skinsDir = File(launcher, "skins")

    /** Archivo oculto opcional que permite usar cuentas offline sin iniciar sesion oficial */
    val offlineBypassFile = File(launcher, ".offline_bypass")

    /** Carpeta de runtimes JRE gestionados */
    val javaJRE = File(launcher, "jre")

    /** Carpeta de logs del launcher */
    val launcherLogs = File(launcher, "logs")

    /** Carpeta de metadatos y archivos compartidos del juego */
    val meta = File(launcher, "meta")

    /** Cache local del manifest de versiones de Mojang */
    val manifestCache = File(meta, "version_manifest_v2.json")

    /** Carpeta de los assets del juego */
    val assets = File(meta, "assets")

    /** Carpeta de los natives de Minecraft */
    val nativeDirectory = File(meta, "native_directory")

    /** Carpeta donde se guardan los indices de assets */
    val index = File(assets, "indexes")

    /** Carpeta donde se guardan los objetos de assets */
    val objects = File(assets, "objects")

    /** Carpeta de dependencias del juego */
    val libraries = File(meta, "libraries")

    /** Carpeta de configuraciones de logs */
    val logConfigs = File(meta, "log_configs")

    /** Carpeta de versiones del juego */
    val versions = File(meta, "versions")

    /** Carpeta de perfiles/instancias creados */
    val profiles = File(launcher, "profiles")

    /** Nombre del sistema operativo en formato Mojang ("windows", "osx", "linux"). */
    fun currentMojangOs(): String = when {
        isWindows -> "windows"
        isMac -> "osx"
        else -> "linux"
    }

    /** Resuelve el ejecutable de Java adecuado para el SO actual dentro de un JRE. */
    fun resolveJavaExecutable(jreRoot: File): File {
        val candidates = when {
            isWindows -> listOf(
                jreRoot.resolve("bin").resolve("javaw.exe"),
                jreRoot.resolve("bin").resolve("java.exe"),
            )

            isMac -> listOf(
                jreRoot.resolve("Contents").resolve("Home").resolve("bin").resolve("java"),
                jreRoot.resolve("bin").resolve("java"),
            )

            else -> listOf(
                jreRoot.resolve("bin").resolve("java"),
            )
        }
        return candidates.firstOrNull { it.exists() } ?: candidates.first()
    }

    /** Verifica si un JRE gestionado por el launcher (ej. 8, 17, 21) esta instalado localmente. */
    fun isManagedJreInstalled(majorVersion: Int): Boolean {
        val dir = File(javaJRE, "$majorVersion-jre")
        return dir.exists() && resolveJavaExecutable(dir).exists()
    }

    class ProfileDirectory(val root: File) {
        val dataPacks = File(root, "datapacks")
        val crashReports = File(root, "crash-reports")
        val logs = File(root, "logs")
        val mods = File(root, "mods")
        val resourcepacks = File(root, "resourcepacks")
        val saves = File(root, "saves")
        val screenshots = File(root, "screenshots")
        val shaderpacks = File(root, "shaderpacks")

        init {
            listOf(root, dataPacks, crashReports, logs, mods, resourcepacks, saves, screenshots, shaderpacks)
                .forEach { folder ->
                    if (!folder.exists()) {
                        folder.mkdirs()
                    }
                }
        }
    }

    /** Inicializa y devuelve la estructura completa de un perfil en disco. */
    fun newProfile(profileName: String): ProfileDirectory {
        return ProfileDirectory(File(profiles, profileName))
    }

    /** Asegura que toda la estructura base del launcher exista en disco. */
    fun initBaseStructure() {
        val baseFolders = listOf(
            launcher,
            updatesDir,
            updaterDir,
            languagesDir,
            iconsDir,
            skinsDir,
            javaJRE,
            launcherLogs,
            meta,
            assets,
            nativeDirectory,
            libraries,
            logConfigs,
            versions,
            profiles,
            index,
            objects,
        )
        baseFolders.forEach { if (!it.exists()) it.mkdirs() }
    }
}
