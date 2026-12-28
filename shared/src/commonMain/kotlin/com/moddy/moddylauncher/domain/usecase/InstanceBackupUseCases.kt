package com.moddy.moddylauncher.domain.usecase

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.domain.model.InstanceData
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

data class InstanceBackupInfo(
    val file: File,
    val name: String,
    val sizeBytes: Long,
    val createdAtMillis: Long,
)

/**
 * Creates a safe, timestamped backup archive of an instance's worlds (`saves/`),
 * configs (`config/`, `options.txt`, `servers.dat`), and tracked resource metadata
 * (`.moddy_resources.json`) before loader/mod updates or on user request.
 */
class CreateInstanceBackupUseCase {

    operator fun invoke(
        instance: InstanceData,
        reason: String = "manual",
        includeSaves: Boolean = true,
        profilesDir: File = LauncherPaths.profiles,
    ): InstanceBackupInfo {
        val profileRoot = com.moddy.moddylauncher.core.config.InstancePaths.resolveProfileDir(instance, profilesDir)
        val backupsDir = File(profileRoot, BACKUPS_DIR_NAME).apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val safeReason = reason.lowercase().replace(Regex("[^a-z0-9_-]"), "").ifBlank { "manual" }
        val backupFile = File(backupsDir, "backup-$safeReason-$stamp.zip")

        val foldersToInclude = buildList {
            if (includeSaves) add("saves")
            add("config")
            add("defaultconfigs")
        }
        val filesToInclude = listOf("options.txt", "servers.dat", ".moddy_resources.json")

        ZipOutputStream(FileOutputStream(backupFile).buffered()).use { zos ->
            foldersToInclude.forEach { folderName ->
                val dir = File(profileRoot, folderName)
                if (dir.exists() && dir.isDirectory) {
                    dir.walkTopDown()
                        .filter { it.isFile }
                        .forEach { file ->
                            val rel = file.relativeTo(profileRoot).path.replace('\\', '/')
                            zos.putNextEntry(ZipEntry(rel))
                            file.inputStream().buffered().use { it.copyTo(zos) }
                            zos.closeEntry()
                        }
                }
            }
            filesToInclude.forEach { fileName ->
                val file = File(profileRoot, fileName)
                if (file.exists() && file.isFile) {
                    zos.putNextEntry(ZipEntry(fileName))
                    file.inputStream().buffered().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
        }

        // Prune oldest backups beyond MAX_BACKUPS_PER_INSTANCE to prevent unbounded disk growth
        backupsDir.listFiles { f -> f.isFile && f.name.endsWith(".zip", ignoreCase = true) }
            .orEmpty()
            .sortedByDescending { it.lastModified() }
            .drop(MAX_BACKUPS_PER_INSTANCE)
            .forEach { runCatching { it.delete() } }

        return InstanceBackupInfo(
            file = backupFile,
            name = backupFile.name,
            sizeBytes = backupFile.length(),
            createdAtMillis = backupFile.lastModified(),
        )
    }

    companion object {
        const val BACKUPS_DIR_NAME = ".moddy_backups"
        private const val MAX_BACKUPS_PER_INSTANCE = 10
    }
}

class ListInstanceBackupsUseCase {
    operator fun invoke(
        instanceId: Int,
        profilesDir: File = LauncherPaths.profiles,
    ): List<InstanceBackupInfo> {
        val backupsDir = File(File(profilesDir, instanceId.toString()), CreateInstanceBackupUseCase.BACKUPS_DIR_NAME)
        if (!backupsDir.exists() || !backupsDir.isDirectory) return emptyList()
        return backupsDir.listFiles { f -> f.isFile && f.name.endsWith(".zip", ignoreCase = true) }
            .orEmpty()
            .sortedByDescending { it.lastModified() }
            .map { file ->
                InstanceBackupInfo(
                    file = file,
                    name = file.name,
                    sizeBytes = file.length(),
                    createdAtMillis = file.lastModified(),
                )
            }
    }
}

class RestoreInstanceBackupUseCase {
    operator fun invoke(
        instanceId: Int,
        backupFile: File,
        profilesDir: File = LauncherPaths.profiles,
    ): Int {
        require(backupFile.exists() && backupFile.isFile) { "Backup file does not exist." }
        val profileRoot = File(profilesDir, instanceId.toString()).canonicalFile.apply { mkdirs() }
        var restoredFiles = 0

        ZipFile(backupFile).use { zip ->
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (entry.name.isBlank() || entry.isDirectory) continue
                val target = File(profileRoot, entry.name).canonicalFile
                if (!target.path.startsWith(profileRoot.path + File.separator)) continue
                target.parentFile?.mkdirs()
                zip.getInputStream(entry).buffered().use { input ->
                    target.outputStream().buffered().use { output -> input.copyTo(output) }
                }
                restoredFiles++
            }
        }
        return restoredFiles
    }
}
