package com.moddy.moddylauncher.data.local

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.domain.model.InstancePlayStats
import com.moddy.moddylauncher.domain.model.InstanceStatsStore
import com.moddy.moddylauncher.domain.repository.InstanceStatsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class InstanceStatsRepositoryImpl(
    private val json: Json,
    private val file: File = LauncherPaths.instanceStatsFile,
) : InstanceStatsRepository {

    private val lock = Any()
    private val _stats = MutableStateFlow(readStore())

    override fun observeStats(): StateFlow<Map<Int, InstancePlayStats>> = _stats.asStateFlow()

    override fun getStats(instanceId: Int): InstancePlayStats =
        _stats.value[instanceId] ?: InstancePlayStats()

    override fun recordPlaySession(instanceId: Int, durationSeconds: Long) {
        synchronized(lock) {
            val now = System.currentTimeMillis()
            val today = java.time.LocalDate.now().toString()
            val existing = _stats.value[instanceId] ?: InstancePlayStats()
            val updated = existing.copy(
                playTimeSeconds = existing.playTimeSeconds + durationSeconds.coerceAtLeast(0L),
                lastPlayedEpochMillis = now,
                sessionCount = existing.sessionCount + 1,
                activeDays = existing.activeDays + today,
                firstPlayedEpochMillis = if (existing.firstPlayedEpochMillis > 0L) existing.firstPlayedEpochMillis else now,
            )
            val nextMap = _stats.value + (instanceId to updated)
            _stats.value = nextMap
            persistStore(nextMap)
        }
    }

    override fun deleteStats(instanceId: Int) {
        synchronized(lock) {
            if (!_stats.value.containsKey(instanceId)) return
            val nextMap = _stats.value - instanceId
            _stats.value = nextMap
            persistStore(nextMap)
        }
    }

    override fun clearAll() {
        synchronized(lock) {
            _stats.value = emptyMap()
            runCatching { if (file.exists()) file.delete() }
        }
    }

    private fun persistStore(map: Map<Int, InstancePlayStats>) {
        runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(json.encodeToString(InstanceStatsStore(map)))
            try {
                java.nio.file.Files.move(
                    tmp.toPath(),
                    file.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: Exception) {
                java.nio.file.Files.move(
                    tmp.toPath(),
                    file.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                )
            }
        }
    }

    private fun readStore(): Map<Int, InstancePlayStats> {
        if (!file.exists()) return emptyMap()
        return runCatching {
            json.decodeFromString<InstanceStatsStore>(file.readText()).stats
        }.getOrDefault(emptyMap())
    }
}
