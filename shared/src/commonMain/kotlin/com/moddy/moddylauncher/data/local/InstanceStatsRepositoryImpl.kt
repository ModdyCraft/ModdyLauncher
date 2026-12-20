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
            val existing = _stats.value[instanceId] ?: InstancePlayStats()
            val updated = existing.copy(
                playTimeSeconds = existing.playTimeSeconds + durationSeconds.coerceAtLeast(0L),
                lastPlayedEpochMillis = System.currentTimeMillis(),
            )
            val nextMap = _stats.value + (instanceId to updated)
            _stats.value = nextMap
            runCatching {
                file.parentFile?.mkdirs()
                file.writeText(json.encodeToString(InstanceStatsStore(nextMap)))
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
