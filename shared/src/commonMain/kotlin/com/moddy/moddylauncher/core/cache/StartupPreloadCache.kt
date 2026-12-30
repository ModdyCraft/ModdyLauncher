package com.moddy.moddylauncher.core.cache

import com.moddy.moddylauncher.domain.model.InstanceDiskSummary
import com.moddy.moddylauncher.domain.model.InstanceWorldInfo
import com.moddy.moddylauncher.domain.model.RecentWorldInfo

/**
 * Thread-safe in-memory cache populated in parallel during the splash screen so
 * Home (Recent Worlds / Continue strip, instance readiness, disk summaries) and
 * Create Instance (Minecraft versions, JRE options) render immediately without
 * duplicate disk scans or post-splash loading flicker.
 */
class StartupPreloadCache {

    data class HomeSnapshot(
        val recentWorlds: List<RecentWorldInfo>,
        val worldsByInstanceId: Map<Int, List<InstanceWorldInfo>>,
        val readyInstanceIds: Set<Int>,
        val diskSummaries: Map<Int, InstanceDiskSummary>,
    )

    @Volatile
    var homeSnapshot: HomeSnapshot? = null
        private set

    @Volatile
    var releaseVersionIds: List<String>? = null
        private set

    @Volatile
    var jreVersions: List<Int>? = null
        private set

    fun updateHomeSnapshot(
        recentWorlds: List<RecentWorldInfo>,
        worldsByInstanceId: Map<Int, List<InstanceWorldInfo>>,
        readyInstanceIds: Set<Int>,
        diskSummaries: Map<Int, InstanceDiskSummary>,
    ) {
        homeSnapshot = HomeSnapshot(
            recentWorlds = recentWorlds,
            worldsByInstanceId = worldsByInstanceId,
            readyInstanceIds = readyInstanceIds,
            diskSummaries = diskSummaries,
        )
    }

    fun updateReleaseVersions(versions: List<String>) {
        if (versions.isNotEmpty()) {
            releaseVersionIds = versions
        }
    }

    fun updateJreVersions(jres: List<Int>) {
        if (jres.isNotEmpty()) {
            jreVersions = jres
        }
    }

    fun invalidateHomeSnapshot() {
        homeSnapshot = null
    }
}
