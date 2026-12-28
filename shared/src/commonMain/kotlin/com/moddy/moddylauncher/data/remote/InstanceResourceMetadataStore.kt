package com.moddy.moddylauncher.data.remote

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.domain.model.InstalledResourceMetadata
import com.moddy.moddylauncher.domain.model.InstanceData
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Thread-safe, atomic persistence store for per-instance tracked resource metadata
 * stored in `<profile>/.moddy_resources.json`.
 */
internal class InstanceResourceMetadataStore(
    private val json: Json,
) {
    private val lock = Any()

    private fun metadataFile(instance: InstanceData): File =
        File(com.moddy.moddylauncher.core.config.InstancePaths.resolveProfileDir(instance), ".moddy_resources.json")

    fun loadMap(instance: InstanceData): Map<String, InstalledResourceMetadata> = synchronized(lock) {
        val file = metadataFile(instance)
        if (!file.exists()) return emptyMap()
        runCatching {
            json.decodeFromString<List<InstalledResourceMetadata>>(file.readText())
                .associateBy { it.fileName.removeSuffix(".disabled") }
        }.getOrDefault(emptyMap())
    }

    fun save(instance: InstanceData, metadata: InstalledResourceMetadata) {
        synchronized(lock) {
            runCatching {
                val map = loadMap(instance).toMutableMap()
                val key = metadata.fileName.removeSuffix(".disabled")
                map[key] = metadata.copy(fileName = key)
                writeAtomically(metadataFile(instance), map.values.toList())
            }
        }
    }

    fun remove(instance: InstanceData, baseFileName: String) {
        synchronized(lock) {
            runCatching {
                val file = metadataFile(instance)
                if (!file.exists()) return
                val map = loadMap(instance).toMutableMap()
                if (map.remove(baseFileName) != null) {
                    writeAtomically(file, map.values.toList())
                }
            }
        }
    }

    private fun writeAtomically(file: File, items: List<InstalledResourceMetadata>) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(json.encodeToString(items))
        try {
            Files.move(
                tmp.toPath(),
                file.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: Exception) {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }
}
