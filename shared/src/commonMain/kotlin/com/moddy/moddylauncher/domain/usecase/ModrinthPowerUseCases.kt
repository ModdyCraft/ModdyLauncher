package com.moddy.moddylauncher.domain.usecase

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.InstanceIcon
import com.moddy.moddylauncher.domain.model.InstanceLogFileInfo
import com.moddy.moddylauncher.domain.model.InstanceScreenshotInfo
import com.moddy.moddylauncher.domain.model.ModrinthModpackIndex
import com.moddy.moddylauncher.domain.model.VersionType
import com.moddy.moddylauncher.domain.repository.DownloadRepository
import com.moddy.moddylauncher.domain.repository.DownloadStateTracker
import com.moddy.moddylauncher.domain.repository.SettingsRepository
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * Duplicates an existing instance (DB config + mods, config, shaders, resourcepacks, datapacks, options.txt).
 */
class DuplicateInstanceUseCase(
    private val saveInstance: SaveInstanceUseCase,
) {
    operator fun invoke(
        source: InstanceData,
        newName: String = "${source.instanceName} (Copia)",
        profilesDir: File = LauncherPaths.profiles,
    ): InstanceData {
        val created = saveInstance(
            source.copy(
                id = 0,
                directory = "",
                instanceName = newName.trim().ifBlank { "${source.instanceName} (Copia)" },
            ),
        )
        val sourceRoot = com.moddy.moddylauncher.core.config.InstancePaths.resolveProfileDir(source, profilesDir)
        val targetRoot = com.moddy.moddylauncher.core.config.InstancePaths.resolveProfileDir(created, profilesDir).apply { mkdirs() }

        val foldersToCopy = listOf("mods", "config", "defaultconfigs", "shaderpacks", "resourcepacks", "datapacks", "saves", "kubejs")
        foldersToCopy.forEach { folderName ->
            val src = File(sourceRoot, folderName)
            val dst = File(targetRoot, folderName)
            if (src.exists() && src.isDirectory) {
                src.copyRecursively(dst, overwrite = true)
            }
        }
        listOf("options.txt", "servers.dat", ".moddy_resources.json").forEach { fileName ->
            val src = File(sourceRoot, fileName)
            if (src.exists() && src.isFile) {
                src.copyTo(File(targetRoot, fileName), overwrite = true)
            }
        }
        return created
    }
}

/**
 * Exports an instance to a standard Modrinth .mrpack archive (modrinth.index.json + overrides/).
 */
class ExportMrpackUseCase(
    private val json: Json,
) {
    operator fun invoke(
        instance: InstanceData,
        destinationFile: File,
        profilesDir: File = LauncherPaths.profiles,
    ): File {
        val outFile = if (destinationFile.name.endsWith(".mrpack", ignoreCase = true)) {
            destinationFile
        } else {
            File(destinationFile.parentFile, "${destinationFile.name}.mrpack")
        }
        outFile.parentFile?.mkdirs()

        val loader = ClientType.fromName(instance.clientFilter)
        val dependencies = buildMap {
            if (instance.version.isNotBlank()) put("minecraft", instance.version)
            val loaderVer = instance.loaderVersion.ifBlank { "latest" }
            when (loader) {
                ClientType.fabric -> put("fabric-loader", loaderVer)
                ClientType.quilt -> put("quilt-loader", loaderVer)
                ClientType.forge -> put("forge", loaderVer)
                ClientType.neo_forge -> put("neoforge", loaderVer)
                else -> Unit
            }
        }

        val index = ModrinthModpackIndex(
            formatVersion = 1,
            game = "minecraft",
            versionId = "1.0.0",
            name = instance.instanceName,
            summary = "Exportado desde ModdyLauncher",
            dependencies = dependencies,
            files = emptyList(),
        )

        val sourceRoot = com.moddy.moddylauncher.core.config.InstancePaths.resolveProfileDir(instance, profilesDir)
        val overrideFolders = listOf("mods", "config", "shaderpacks", "resourcepacks", "datapacks")

        ZipOutputStream(FileOutputStream(outFile).buffered()).use { zip ->
            zip.putNextEntry(ZipEntry("modrinth.index.json"))
            zip.write(json.encodeToString(index).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            overrideFolders.forEach { folderName ->
                val dir = File(sourceRoot, folderName)
                if (!dir.exists() || !dir.isDirectory) return@forEach
                dir.walkTopDown().filter { it.isFile }.forEach { file ->
                    val rel = file.relativeTo(sourceRoot).invariantSeparatorsPath
                    zip.putNextEntry(ZipEntry("overrides/$rel"))
                    file.inputStream().buffered().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }

            val optionsFile = File(sourceRoot, "options.txt")
            if (optionsFile.exists() && optionsFile.isFile) {
                zip.putNextEntry(ZipEntry("overrides/options.txt"))
                optionsFile.inputStream().buffered().use { it.copyTo(zip) }
                zip.closeEntry()
            }

            val customIconFile = com.moddy.moddylauncher.core.icon.InstanceIconManager
                .resolveCustomIconFile(instance.iconKey)
            if (customIconFile != null && customIconFile.exists()) {
                zip.putNextEntry(ZipEntry("icon.png"))
                customIconFile.inputStream().buffered().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        return outFile
    }
}

/**
 * Imports a local Modrinth .mrpack file into a brand-new instance, automatically reading MC version,
 * modloader + version from modrinth.index.json, extracting any bundled modpack icon, unpacking
 * overrides, and downloading all mod files.
 */
data class MrpackPreviewInfo(
    val file: File,
    val name: String,
    val versionId: String,
    val minecraftVersion: String,
    val loader: ClientType,
    val loaderVersion: String,
    val fileCount: Int,
)

class ImportMrpackUseCase(
    private val saveInstance: SaveInstanceUseCase,
    private val settingsRepository: SettingsRepository,
    private val downloader: DownloadRepository,
    private val downloadTracker: DownloadStateTracker,
    private val json: Json,
) {
    fun inspect(mrpackFile: File): MrpackPreviewInfo {
        require(mrpackFile.exists() && mrpackFile.isFile) { "Archivo .mrpack no encontrado." }
        val parsedIndex = ZipFile(mrpackFile).use { zip ->
            val entry = zip.getEntry("modrinth.index.json")
                ?: error("El archivo .mrpack no contiene modrinth.index.json valido.")
            json.decodeFromString<ModrinthModpackIndex>(zip.getInputStream(entry).bufferedReader().readText())
        }
        val deps = parsedIndex.dependencies
        val mcVersion = deps["minecraft"]?.takeIf { it.isNotBlank() } ?: "1.21.4"
        val (loader, loaderVersion) = resolveLoaderFromDependencies(deps)
        val packName = parsedIndex.name.takeIf { it.isNotBlank() } ?: mrpackFile.nameWithoutExtension
        return MrpackPreviewInfo(
            file = mrpackFile,
            name = packName,
            versionId = parsedIndex.versionId,
            minecraftVersion = mcVersion,
            loader = loader,
            loaderVersion = loaderVersion,
            fileCount = parsedIndex.files.size,
        )
    }

    suspend operator fun invoke(
        mrpackFile: File,
        customName: String? = null,
        minecraftVersionOverride: String? = null,
        profilesDir: File = LauncherPaths.profiles,
        iconsDir: File = LauncherPaths.iconsDir,
    ): InstanceData {
        require(mrpackFile.exists() && mrpackFile.isFile) { "Archivo .mrpack no encontrado." }

        val parsedIndex = ZipFile(mrpackFile).use { zip ->
            val entry = zip.getEntry("modrinth.index.json")
                ?: error("El archivo .mrpack no contiene modrinth.index.json valido.")
            json.decodeFromString<ModrinthModpackIndex>(zip.getInputStream(entry).bufferedReader().readText())
        }

        val deps = parsedIndex.dependencies
        val mcVersion = minecraftVersionOverride?.trim()?.takeIf { it.isNotBlank() }
            ?: deps["minecraft"]?.takeIf { it.isNotBlank() }
            ?: "1.21.4"
        val (loader, loaderVersion) = resolveLoaderFromDependencies(deps)
        val instanceName = customName?.trim()?.takeIf { it.isNotBlank() }
            ?: parsedIndex.name.takeIf { it.isNotBlank() }
            ?: mrpackFile.nameWithoutExtension

        val autoIconKey = com.moddy.moddylauncher.core.icon.InstanceIconManager
            .extractIconFromMrpack(mrpackFile, iconsDir)
            ?: InstanceIcon.MODDED.key

        val settings = settingsRepository.getSettings()
        val created = saveInstance(
            InstanceData(
                instanceName = instanceName,
                versionFilter = VersionType.release.name,
                clientFilter = loader.name,
                version = mcVersion,
                loaderVersion = loaderVersion,
                javaExec = settings.defaultJavaExec,
                jvmArgs = settings.defaultJvmArgs,
                width = settings.defaultWidth,
                height = settings.defaultHeight,
                fullWindow = settings.defaultFullWindow,
                iconKey = autoIconKey,
                sandboxEnabled = true,
            ),
        )

        val profileRoot = com.moddy.moddylauncher.core.config.InstancePaths.resolveProfileDir(created, profilesDir).apply { mkdirs() }.canonicalFile
        downloadTracker.start(
            instanceId = created.id,
            title = created.instanceName,
            stage = "Extrayendo overrides de ${mrpackFile.name}...",
        )

        try {
            ZipFile(mrpackFile).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    val rel = when {
                        entry.name.startsWith("overrides/") -> entry.name.removePrefix("overrides/")
                        entry.name.startsWith("client-overrides/") -> entry.name.removePrefix("client-overrides/")
                        else -> null
                    } ?: continue
                    if (rel.isBlank()) continue
                    val target = File(profileRoot, rel).canonicalFile
                    if (!target.path.startsWith(profileRoot.path + File.separator)) continue
                    if (entry.isDirectory) {
                        target.mkdirs()
                    } else {
                        target.parentFile?.mkdirs()
                        zip.getInputStream(entry).buffered().use { input ->
                            target.outputStream().buffered().use { output -> input.copyTo(output) }
                        }
                    }
                }
            }

            val filesToDownload = parsedIndex.files.mapNotNull { file ->
                val url = file.downloads.firstOrNull()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val dest = File(profileRoot, file.path).canonicalFile
                if (!dest.path.startsWith(profileRoot.path + File.separator)) return@mapNotNull null
                url to dest
            }

            if (filesToDownload.isNotEmpty()) {
                downloadTracker.updateProgress(
                    stage = "Descargando archivos de ${created.instanceName}...",
                    detail = "0 / ${filesToDownload.size}",
                    progress = 0.25f,
                )
                downloader.downloadFilesInParallel(
                    files = filesToDownload,
                    maxParallelDownloads = 6,
                    onBatchProgress = { done, total ->
                        val ratio = if (total > 0) done.toFloat() / total else 1f
                        downloadTracker.updateProgress(
                            stage = "Descargando archivos de ${created.instanceName}...",
                            detail = "$done / $total archivos",
                            progress = 0.25f + ratio * 0.72f,
                        )
                    },
                )
            }

            downloadTracker.complete("Modpack '${created.instanceName}' importado correctamente.")
            return created
        } catch (e: Exception) {
            downloadTracker.fail(e.message ?: "Error importando .mrpack")
            throw e
        }
    }

    companion object {
        fun resolveLoaderFromDependencies(deps: Map<String, String>): Pair<ClientType, String> = when {
            !deps["fabric-loader"].isNullOrBlank() -> ClientType.fabric to deps.getValue("fabric-loader")
            !deps["quilt-loader"].isNullOrBlank() -> ClientType.quilt to deps.getValue("quilt-loader")
            !deps["neoforge"].isNullOrBlank() -> ClientType.neo_forge to deps.getValue("neoforge")
            !deps["forge"].isNullOrBlank() -> ClientType.forge to deps.getValue("forge")
            else -> ClientType.vanilla to ""
        }
    }
}

class GetInstanceLogsUseCase {
    operator fun invoke(
        instance: InstanceData,
        profilesDir: File = LauncherPaths.profiles,
    ): List<InstanceLogFileInfo> {
        val root = com.moddy.moddylauncher.core.config.InstancePaths.resolveProfileDir(instance, profilesDir)
        val items = mutableListOf<InstanceLogFileInfo>()

        val latestLog = File(root, "logs/latest.log")
        if (latestLog.exists() && latestLog.isFile) {
            items += InstanceLogFileInfo(
                name = "latest.log",
                path = latestLog.absolutePath,
                isCrashReport = false,
                lastModifiedMillis = latestLog.lastModified(),
                sizeBytes = latestLog.length(),
            )
        }

        val crashDir = File(root, "crash-reports")
        if (crashDir.exists() && crashDir.isDirectory) {
            crashDir.listFiles()
                .orEmpty()
                .filter { it.isFile && (it.name.endsWith(".txt", true) || it.name.endsWith(".log", true)) }
                .sortedByDescending { it.lastModified() }
                .take(15)
                .forEach { file ->
                    items += InstanceLogFileInfo(
                        name = file.name,
                        path = file.absolutePath,
                        isCrashReport = true,
                        lastModifiedMillis = file.lastModified(),
                        sizeBytes = file.length(),
                    )
                }
        }
        return items
    }

    fun readTail(filePath: String, maxLines: Int = 500): String {
        val file = File(filePath)
        if (!file.exists() || !file.isFile) return "Archivo de registro no encontrado."
        return runCatching {
            val all = file.readLines()
            if (all.size > maxLines) {
                "... (${all.size - maxLines} lineas anteriores omitidas) ...\n" +
                    all.takeLast(maxLines).joinToString("\n")
            } else {
                all.joinToString("\n")
            }
        }.getOrElse { "No se pudo leer el archivo: ${it.message}" }
    }
}

class GetInstanceScreenshotsUseCase {
    operator fun invoke(
        instance: InstanceData,
        profilesDir: File = LauncherPaths.profiles,
    ): List<InstanceScreenshotInfo> {
        val dir = File(com.moddy.moddylauncher.core.config.InstancePaths.resolveProfileDir(instance, profilesDir), "screenshots")
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        return dir.listFiles()
            .orEmpty()
            .filter {
                it.isFile && (it.name.endsWith(".png", true) || it.name.endsWith(".jpg", true) || it.name.endsWith(".jpeg", true))
            }
            .sortedByDescending { it.lastModified() }
            .map { file ->
                InstanceScreenshotInfo(
                    fileName = file.name,
                    absolutePath = file.absolutePath,
                    lastModifiedMillis = file.lastModified(),
                    sizeBytes = file.length(),
                )
            }
    }
}

class DeleteInstanceScreenshotUseCase {
    operator fun invoke(
        instance: InstanceData,
        fileName: String,
        profilesDir: File = LauncherPaths.profiles,
    ): Boolean {
        val dir = File(com.moddy.moddylauncher.core.config.InstancePaths.resolveProfileDir(instance, profilesDir), "screenshots").canonicalFile
        val target = File(dir, fileName).canonicalFile
        if (!target.path.startsWith(dir.path + File.separator)) return false
        return target.exists() && target.isFile && target.delete()
    }
}

object PlaytimeFormatter {
    fun format(totalSeconds: Long): String {
        if (totalSeconds <= 0L) return "Sin jugar"
        if (totalSeconds < 60L) return "< 1m"
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        return if (hours > 0L) "${hours}h ${minutes}m" else "${minutes}m"
    }
}
