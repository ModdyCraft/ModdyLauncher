package com.moddy.moddylauncher.core.config

import com.moddy.moddylauncher.core.platform.PlatformPaths
import java.io.File

object LauncherPaths {

    val os: String = System.getProperty("os.name").orEmpty().lowercase()
    val osVersion: String = System.getProperty("os.version") ?: ""

    val isAndroid: Boolean get() = PlatformPaths.isAndroid
    val isWindows: Boolean get() = !isAndroid && os.contains("win")
    val isMac: Boolean get() = !isAndroid && os.contains("mac")
    val isLinux: Boolean get() = !isAndroid && !isWindows && !isMac

    /** Carpeta raiz de datos del launcher (instancias, mods, assets, JSONs) */
    val launcher: File get() = PlatformPaths.dataRootDir()

    /** Carpeta privada ejecutable (en Android: Context.filesDir para .so y runtimes; nunca external storage) */
    val privateExecRoot: File get() = PlatformPaths.privateExecDir()

    /** Archivo de configuracion global del launcher */
    val settingsFile: File get() = File(launcher, "settings.json")

    /** Archivo de cuentas (Microsoft oficiales y Offline) */
    val accountsFile: File get() = File(launcher, "accounts.json")

    /** Estadisticas de uso (tiempo jugado y ultimo lanzamiento) por instancia */
    val instanceStatsFile: File get() = File(launcher, "instance_stats.json")

    /** Carpeta para descargas de actualizaciones del launcher */
    val updatesDir: File get() = File(launcher, "updates")

    /** Carpeta donde se instala y auto-actualiza el helper autoupdater */
    val updaterDir: File get() = File(launcher, "updater")

    /** Archivo de registro del proceso autoupdater */
    val updaterLogFile: File get() = File(launcherLogs, "updater.log")

    /** Carpeta de archivos XML de traducciones del launcher */
    val languagesDir: File get() = File(launcher, "languages")

    /** Carpeta gestionada de iconos personalizados y de modpacks (redimensionados a PNG) */
    val iconsDir: File get() = File(launcher, "icons")

    /** Carpeta de cache en disco para imagenes remotas (logos de mods, modpacks, etc.) */
    val imageCacheDir: File get() = File(File(launcher, "cache"), "images")

    /** Carpeta de skins guardadas para el editor/visor 3D */
    val skinsDir: File get() = File(launcher, "skins")

    /** Archivo oculto opcional que permite usar cuentas offline sin iniciar sesion oficial */
    val offlineBypassFile: File get() = File(launcher, ".offline_bypass")

    /** Carpeta de runtimes JRE gestionados (en Android: filesDir/runtimes) */
    val javaJRE: File get() = if (isAndroid) File(privateExecRoot, "runtimes") else File(launcher, "jre")

    /** Carpeta de logs del launcher */
    val launcherLogs: File get() = File(launcher, "logs")

    /** Carpeta de metadatos y archivos compartidos del juego */
    val meta: File get() = File(launcher, "meta")

    /** Cache local del manifest de versiones de Mojang */
    val manifestCache: File get() = File(meta, "version_manifest_v2.json")

    /** Carpeta de los assets del juego */
    val assets: File get() = File(meta, "assets")

    /** Carpeta de los natives de Minecraft (en Android: filesDir/natives para evitar AccessDeniedException) */
    val nativeDirectory: File get() = if (isAndroid) File(privateExecRoot, "natives") else File(meta, "native_directory")

    /** Carpeta donde se guardan los indices de assets */
    val index: File get() = File(assets, "indexes")

    /** Carpeta donde se guardan los objetos de assets */
    val objects: File get() = File(assets, "objects")

    /** Carpeta de dependencias del juego */
    val libraries: File get() = File(meta, "libraries")

    /** Carpeta de configuraciones de logs */
    val logConfigs: File get() = File(meta, "log_configs")

    /** Carpeta de versiones del juego */
    val versions: File get() = File(meta, "versions")

    /** Carpeta de perfiles/instancias creados */
    val profiles: File get() = File(launcher, "profiles")

    /** Nombre del sistema operativo en formato Mojang ("windows", "osx", "linux"). */
    fun currentMojangOs(): String = when {
        isWindows -> "windows"
        isMac -> "osx"
        else -> "linux"
    }

    /** Resuelve el ejecutable de Java adecuado para el SO actual dentro de un JRE (o libjvm.so en Android). */
    fun resolveJavaExecutable(jreRoot: File): File {
        val candidates = when {
            isAndroid -> listOf(
                jreRoot.resolve("lib").resolve("server").resolve("libjvm.so"),
                jreRoot.resolve("lib").resolve("aarch64").resolve("server").resolve("libjvm.so"),
                jreRoot.resolve("jre").resolve("lib").resolve("aarch64").resolve("server").resolve("libjvm.so"),
                jreRoot.resolve("bin").resolve("java"),
            )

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

    /** Verifica si un JRE gestionado por el launcher (ej. 8, 17, 21, 25) esta instalado localmente. */
    fun isManagedJreInstalled(majorVersion: Int): Boolean {
        val candidates = if (isAndroid) {
            listOf(File(javaJRE, "java-$majorVersion"), File(javaJRE, "$majorVersion-jre"))
        } else {
            listOf(File(javaJRE, "$majorVersion-jre"))
        }
        return candidates.any { dir -> dir.exists() && resolveJavaExecutable(dir).exists() }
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
