package com.moddy.moddylauncher.domain.usecase

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.icon.InstanceIconManager
import com.moddy.moddylauncher.core.logging.LauncherActivityLogger
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.InstanceIcon
import com.moddy.moddylauncher.domain.repository.SettingsRepository
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

@Serializable
data class ExportedInstanceManifest(
    val formatVersion: Int = 1,
    val instanceName: String,
    val versionFilter: String = "release",
    val clientFilter: String = "vanilla",
    val version: String,
    val loaderVersion: String = "",
    val javaExec: String = "Default",
    val jvmArgs: String = "",
    val width: Long = 0L,
    val height: Long = 0L,
    val fullWindow: Boolean = false,
    val iconKey: String = InstanceIcon.DEFAULT.key,
    val exportedAtMillis: Long = System.currentTimeMillis(),
)

data class InstanceArchivePreview(
    val archiveFile: File,
    val instanceName: String,
    val minecraftVersion: String,
    val loaderName: String,
    val loaderVersion: String,
    val archiveSizeBytes: Long,
    val estimatedUncompressedBytes: Long,
    val modCount: Int,
    val includesSaves: Boolean,
)

/**
 * Inspects a `.moddyinst` archive without extracting it, returning readable metadata
 * for the preloaded Import Instance confirmation modal.
 */
class InspectInstanceArchiveUseCase(
    private val json: Json = Json { ignoreUnknownKeys = true; isLenient = true },
) {
    operator fun invoke(archiveFile: File): InstanceArchivePreview {
        require(archiveFile.exists() && archiveFile.isFile) { "Instance archive not found." }
        var modCount = 0
        var includesSaves = false
        var uncompressedTotal = 0L

        val manifest = ZipFile(archiveFile).use { zip ->
            val entry = zip.getEntry(ExportInstanceArchiveUseCase.MANIFEST_ENTRY)
                ?: error("Archive does not contain a valid ${ExportInstanceArchiveUseCase.MANIFEST_ENTRY}.")
            val parsed = json.decodeFromString<ExportedInstanceManifest>(
                zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).readText(),
            )
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val e = entries.nextElement()
                if (e.isDirectory) continue
                if (e.size > 0L) uncompressedTotal += e.size
                if (e.name.startsWith("files/mods/") && e.name.endsWith(".jar", ignoreCase = true)) {
                    modCount++
                }
                if (e.name.startsWith("files/saves/")) {
                    includesSaves = true
                }
            }
            parsed
        }

        val resolvedLoader = com.moddy.moddylauncher.domain.model.ClientType.fromName(manifest.clientFilter)
        return InstanceArchivePreview(
            archiveFile = archiveFile,
            instanceName = manifest.instanceName.ifBlank { archiveFile.nameWithoutExtension },
            minecraftVersion = manifest.version.ifBlank { "Unknown" },
            loaderName = resolvedLoader.displayName,
            loaderVersion = manifest.loaderVersion,
            archiveSizeBytes = archiveFile.length(),
            estimatedUncompressedBytes = uncompressedTotal.coerceAtLeast(archiveFile.length()),
            modCount = modCount,
            includesSaves = includesSaves,
        )
    }
}

/**
 * Exports a complete ModdyLauncher instance archive (`.moddyinst` / `.zip`) containing
 * `moddy_instance.json`, custom icon if present, and profile contents (`mods`, `config`,
 * `shaderpacks`, `resourcepacks`, `datapacks`, `saves`, `options.txt`).
 */
class ExportInstanceArchiveUseCase(
    private val json: Json,
) {
    operator fun invoke(
        instance: InstanceData,
        destinationFile: File,
        includeSaves: Boolean = true,
        profilesDir: File = LauncherPaths.profiles,
    ): File {
        val outFile = if (
            destinationFile.name.endsWith(".moddyinst", ignoreCase = true) ||
            destinationFile.name.endsWith(".zip", ignoreCase = true)
        ) {
            destinationFile
        } else {
            File(destinationFile.parentFile, "${destinationFile.name}.moddyinst")
        }
        outFile.parentFile?.mkdirs()

        val manifest = ExportedInstanceManifest(
            instanceName = instance.instanceName,
            versionFilter = instance.versionFilter,
            clientFilter = instance.clientFilter,
            version = instance.version,
            loaderVersion = instance.loaderVersion,
            javaExec = instance.javaExec,
            jvmArgs = instance.jvmArgs,
            width = instance.width,
            height = instance.height,
            fullWindow = instance.fullWindow,
            iconKey = if (InstanceIconManager.isCustomIconKey(instance.iconKey)) InstanceIcon.DEFAULT.key else instance.iconKey,
        )

        val sourceRoot = com.moddy.moddylauncher.core.config.InstancePaths.resolveProfileDir(instance, profilesDir)
        val folders = buildList {
            add("mods")
            add("config")
            add("shaderpacks")
            add("resourcepacks")
            add("datapacks")
            if (includeSaves) add("saves")
        }

        ZipOutputStream(FileOutputStream(outFile).buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(MANIFEST_ENTRY))
            zip.write(json.encodeToString(manifest).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            val customIconFile = InstanceIconManager.resolveCustomIconFile(instance.iconKey)
            if (customIconFile != null && customIconFile.exists()) {
                zip.putNextEntry(ZipEntry("icon.png"))
                customIconFile.inputStream().buffered().use { it.copyTo(zip) }
                zip.closeEntry()
            }

            folders.forEach { folderName ->
                val dir = File(sourceRoot, folderName)
                if (!dir.exists() || !dir.isDirectory) return@forEach
                dir.walkTopDown().filter { it.isFile }.forEach { file ->
                    val rel = file.relativeTo(sourceRoot).invariantSeparatorsPath
                    zip.putNextEntry(ZipEntry("files/$rel"))
                    file.inputStream().buffered().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }

            val optionsFile = File(sourceRoot, "options.txt")
            if (optionsFile.exists() && optionsFile.isFile) {
                zip.putNextEntry(ZipEntry("files/options.txt"))
                optionsFile.inputStream().buffered().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }

        LauncherActivityLogger.info("INSTANCE", "Exported instance '${instance.instanceName}' to ${outFile.name}")
        return outFile
    }

    companion object {
        const val MANIFEST_ENTRY = "moddy_instance.json"
    }
}

/**
 * Imports a ModdyLauncher instance archive (`.moddyinst` or `.zip`).
 *
 * Security:
 * - Protects against Zip-Slip path traversal when extracting files.
 * - Automatically enables **Sandbox Mode by default (`sandboxEnabled = true`)** on the newly
 *   imported instance so untrusted third-party mods/configs run isolated by default.
 */
class ImportInstanceArchiveUseCase(
    private val saveInstance: SaveInstanceUseCase,
    private val settingsRepository: SettingsRepository,
    private val json: Json,
) {
    operator fun invoke(
        archiveFile: File,
        customName: String? = null,
        profilesDir: File = LauncherPaths.profiles,
        iconsDir: File = LauncherPaths.iconsDir,
    ): InstanceData {
        require(archiveFile.exists() && archiveFile.isFile) { "Instance archive not found." }

        val manifest = ZipFile(archiveFile).use { zip ->
            val entry = zip.getEntry(ExportInstanceArchiveUseCase.MANIFEST_ENTRY)
                ?: error("Archive does not contain a valid ${ExportInstanceArchiveUseCase.MANIFEST_ENTRY}.")
            json.decodeFromString<ExportedInstanceManifest>(zip.getInputStream(entry).bufferedReader().readText())
        }

        val resolvedIconKey = ZipFile(archiveFile).use { zip ->
            val iconEntry = zip.getEntry("icon.png")
            if (iconEntry != null && !iconEntry.isDirectory) {
                val bytes = zip.getInputStream(iconEntry).readBytes()
                InstanceIconManager.importCustomIconFromBytes(bytes, iconsDir).getOrNull()
            } else {
                null
            }
        } ?: manifest.iconKey.ifBlank { InstanceIcon.DEFAULT.key }

        val defaults = settingsRepository.getSettings()
        val finalName = customName?.trim()?.takeIf { it.isNotBlank() }
            ?: manifest.instanceName.ifBlank { archiveFile.nameWithoutExtension }

        val created = saveInstance(
            InstanceData(
                instanceName = finalName,
                versionFilter = manifest.versionFilter.ifBlank { "release" },
                clientFilter = manifest.clientFilter.ifBlank { "vanilla" },
                version = manifest.version,
                loaderVersion = manifest.loaderVersion,
                javaExec = manifest.javaExec.ifBlank { defaults.defaultJavaExec },
                jvmArgs = manifest.jvmArgs.ifBlank { defaults.defaultJvmArgs },
                width = manifest.width,
                height = manifest.height,
                fullWindow = manifest.fullWindow,
                iconKey = resolvedIconKey,
                sandboxEnabled = true, // Enabled by default for imported instance safety
            ),
        )

        val profileRoot = com.moddy.moddylauncher.core.config.InstancePaths.resolveProfileDir(created, profilesDir).apply { mkdirs() }.canonicalFile
        ZipFile(archiveFile).use { zip ->
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (!entry.name.startsWith("files/")) continue
                val rel = entry.name.removePrefix("files/")
                if (rel.isBlank()) continue
                val target = File(profileRoot, rel).canonicalFile
                if (!target.path.startsWith(profileRoot.path + File.separator)) continue // Zip-Slip guard
                if (entry.isDirectory) {
                    target.mkdirs()
                } else {
                    target.parentFile?.mkdirs()
                    zip.getInputStream(entry).buffered().use { input ->
                        FileOutputStream(target).buffered().use { output ->
                            input.copyTo(output)
                        }
                    }
                }
            }
        }

        LauncherActivityLogger.info(
            "INSTANCE",
            "Imported instance '${created.instanceName}' (#${created.id}, MC ${created.version}, sandboxEnabled=true) from ${archiveFile.name}",
        )
        return created
    }
}
