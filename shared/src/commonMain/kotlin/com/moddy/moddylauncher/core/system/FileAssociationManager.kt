package com.moddy.moddylauncher.core.system

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.logging.LauncherActivityLogger
import java.io.File

data class FileAssociationResult(
    val success: Boolean,
    val message: String,
)

/**
 * Registers or repairs the native `.moddyinst` file association for portable / user-level
 * installations without requiring administrator/root privileges:
 * - Windows: writes `HKCU\Software\Classes\.moddyinst` and `ModdyLauncher.Instance` with `icon.ico`.
 * - Linux: installs `shared-mime-info` XML, `moddylauncher.desktop`, and `icon.png` under `~/.local/share`.
 * - macOS: handled via `CFBundleDocumentTypes` inside the `.app` bundle `Info.plist`.
 */
object FileAssociationManager {

    const val EXTENSION = ".moddyinst"
    const val MIME_TYPE = "application/x-moddyinst"
    const val PROG_ID = "ModdyLauncher.Instance"
    const val DESCRIPTION = "ModdyLauncher Instance Package"

    fun registerUserAssociation(): FileAssociationResult = when {
        LauncherPaths.isWindows -> registerWindowsHkcu()
        LauncherPaths.isLinux -> registerLinuxXdg()
        else -> FileAssociationResult(
            success = true,
            message = "macOS registers .moddyinst automatically via the .app bundle Info.plist.",
        )
    }

    private fun resolveLaunchCommand(): String {
        val currentCmd = runCatching { ProcessHandle.current().info().command().orElse(null) }.getOrNull()
        val exeFile = currentCmd?.let(::File)?.takeIf { it.exists() && it.isFile }
        if (exeFile != null && !exeFile.name.lowercase().startsWith("java")) {
            return "\"${exeFile.absolutePath}\" \"%1\""
        }
        // Fallback for portable/dev JVM execution
        val jarPath = runCatching {
            File(FileAssociationManager::class.java.protectionDomain.codeSource.location.toURI()).absolutePath
        }.getOrNull()
        return if (exeFile != null && jarPath != null && jarPath.endsWith(".jar", ignoreCase = true)) {
            "\"${exeFile.absolutePath}\" -jar \"$jarPath\" \"%1\""
        } else if (exeFile != null) {
            "\"${exeFile.absolutePath}\" \"%1\""
        } else {
            "\"ModdyLauncher\" \"%1\""
        }
    }

    private fun extractResourceToFile(resourceName: String, target: File): File? = runCatching {
        val stream = Thread.currentThread().contextClassLoader?.getResourceAsStream(resourceName)
            ?: ClassLoader.getSystemResourceAsStream(resourceName)
            ?: return null
        target.parentFile?.mkdirs()
        stream.use { input ->
            target.outputStream().buffered().use { output -> input.copyTo(output) }
        }
        target
    }.getOrNull()

    private fun registerWindowsHkcu(): FileAssociationResult {
        return runCatching {
            val iconTarget = extractResourceToFile("icon.ico", File(LauncherPaths.launcher, "moddylauncher.ico"))
            val currentExe = runCatching { ProcessHandle.current().info().command().orElse(null) }.getOrNull()
            val iconValue = when {
                iconTarget != null && iconTarget.exists() -> "\"${iconTarget.absolutePath}\",0"
                !currentExe.isNullOrBlank() -> "\"$currentExe\",0"
                else -> ""
            }
            val openCommand = resolveLaunchCommand()

            val regCommands = buildList {
                add(listOf("reg", "add", "HKCU\\Software\\Classes\\$EXTENSION", "/ve", "/t", "REG_SZ", "/d", PROG_ID, "/f"))
                add(listOf("reg", "add", "HKCU\\Software\\Classes\\$EXTENSION", "/v", "Content Type", "/t", "REG_SZ", "/d", MIME_TYPE, "/f"))
                add(listOf("reg", "add", "HKCU\\Software\\Classes\\$PROG_ID", "/ve", "/t", "REG_SZ", "/d", DESCRIPTION, "/f"))
                if (iconValue.isNotBlank()) {
                    add(listOf("reg", "add", "HKCU\\Software\\Classes\\$PROG_ID\\DefaultIcon", "/ve", "/t", "REG_SZ", "/d", iconValue, "/f"))
                }
                add(listOf("reg", "add", "HKCU\\Software\\Classes\\$PROG_ID\\shell\\open\\command", "/ve", "/t", "REG_SZ", "/d", openCommand, "/f"))
            }

            for (cmd in regCommands) {
                val proc = ProcessBuilder(cmd).redirectErrorStream(true).start()
                val exit = proc.waitFor()
                if (exit != 0) {
                    val out = proc.inputStream.bufferedReader().readText().trim()
                    error("Registry update failed (exit $exit): $out")
                }
            }

            // Ask Windows Explorer to refresh shell icon cache without elevation
            runCatching {
                ProcessBuilder("ie4uinit.exe", "-show").start()
            }

            LauncherActivityLogger.info("OS", "Registered Windows HKCU file association for $EXTENSION")
            FileAssociationResult(
                success = true,
                message = "Registered $EXTENSION association for current user (HKCU).",
            )
        }.getOrElse { err ->
            LauncherActivityLogger.error("OS", "Failed to register Windows $EXTENSION association", err)
            FileAssociationResult(
                success = false,
                message = err.message ?: "Failed to register $EXTENSION association.",
            )
        }
    }

    private fun registerLinuxXdg(): FileAssociationResult {
        return runCatching {
            val xdgDataHome = System.getenv("XDG_DATA_HOME")?.takeIf { it.isNotBlank() }
                ?: "${System.getProperty("user.home")}/.local/share"
            val mimeDir = File(xdgDataHome, "mime/packages").apply { mkdirs() }
            val appsDir = File(xdgDataHome, "applications").apply { mkdirs() }
            val iconsDir = File(xdgDataHome, "icons/hicolor/256x256/apps").apply { mkdirs() }

            val mimeXml = File(mimeDir, "moddylauncher-moddyinst.xml")
            mimeXml.writeText(
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <mime-info xmlns="https://www.freedesktop.org/standards/shared-mime-info">
                    <mime-type type="$MIME_TYPE">
                        <comment>$DESCRIPTION</comment>
                        <sub-class-of type="application/zip"/>
                        <glob pattern="*$EXTENSION"/>
                        <icon name="moddylauncher"/>
                    </mime-type>
                </mime-info>
                """.trimIndent() + "\n",
                Charsets.UTF_8,
            )

            extractResourceToFile("icon.png", File(iconsDir, "moddylauncher.png"))

            val execCmd = resolveLaunchCommand().replace("\"%1\"", "%f")
            val desktopFile = File(appsDir, "moddylauncher.desktop")
            desktopFile.writeText(
                """
                [Desktop Entry]
                Type=Application
                Name=ModdyLauncher
                Comment=Open-source Minecraft Desktop Launcher
                Exec=$execCmd
                Icon=moddylauncher
                Terminal=false
                Categories=Game;
                MimeType=$MIME_TYPE;
                """.trimIndent() + "\n",
                Charsets.UTF_8,
            )

            runCatching { ProcessBuilder("update-mime-database", File(xdgDataHome, "mime").absolutePath).start().waitFor() }
            runCatching { ProcessBuilder("update-desktop-database", appsDir.absolutePath).start().waitFor() }
            runCatching { ProcessBuilder("xdg-mime", "default", "moddylauncher.desktop", MIME_TYPE).start().waitFor() }

            LauncherActivityLogger.info("OS", "Registered Linux XDG MIME & .desktop association for $EXTENSION")
            FileAssociationResult(
                success = true,
                message = "Registered $EXTENSION MIME type and .desktop launcher entry.",
            )
        }.getOrElse { err ->
            LauncherActivityLogger.error("OS", "Failed to register Linux $EXTENSION association", err)
            FileAssociationResult(
                success = false,
                message = err.message ?: "Failed to register $EXTENSION association.",
            )
        }
    }
}
