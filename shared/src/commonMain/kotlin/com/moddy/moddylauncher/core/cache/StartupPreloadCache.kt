package com.moddy.moddylauncher.core.cache

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.logging.LauncherActivityLogger
import com.moddy.moddylauncher.domain.model.InstanceDiskSummary
import com.moddy.moddylauncher.domain.model.InstanceWorldInfo
import com.moddy.moddylauncher.domain.model.ModPlatform
import com.moddy.moddylauncher.domain.model.RecentWorldInfo
import com.moddy.moddylauncher.domain.model.ResourceSearchPage
import com.moddy.moddylauncher.domain.model.ResourceType
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Thread-safe in-memory session cache populated in parallel during the splash screen so
 * Home (Recent Worlds / Continue strip, instance readiness, disk summaries), Create Instance
 * (Minecraft versions, JRE options), and Resource Browser (initial page 1) render immediately
 * without blank loading states or post-splash flicker.
 */
class StartupPreloadCache {

    data class HomeSnapshot(
        val recentWorlds: List<RecentWorldInfo>,
        val worldsByInstanceId: Map<Int, List<InstanceWorldInfo>>,
        val readyInstanceIds: Set<Int>,
        val diskSummaries: Map<Int, InstanceDiskSummary>,
    )

    data class BrowseCacheKey(
        val platform: ModPlatform,
        val resourceType: ResourceType,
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

    private val browsePage1Cache = ConcurrentHashMap<BrowseCacheKey, ResourceSearchPage>()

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

    fun updateBrowsePage1(
        platform: ModPlatform,
        resourceType: ResourceType,
        page: ResourceSearchPage,
    ) {
        if (page.page == 0 && page.items.isNotEmpty()) {
            browsePage1Cache[BrowseCacheKey(platform, resourceType)] = page
        }
    }

    fun getBrowsePage1(
        platform: ModPlatform,
        resourceType: ResourceType,
    ): ResourceSearchPage? = browsePage1Cache[BrowseCacheKey(platform, resourceType)]

    fun clearAll() {
        homeSnapshot = null
        releaseVersionIds = null
        jreVersions = null
        browsePage1Cache.clear()
    }

    companion object {
        /**
         * Safely clears ONLY disposable temporary/session cache files inside [cacheDir]
         * (default `.ModdyLauncher/cache/`). Never touches user instances (`profiles/`),
         * accounts, settings, skins, or downloaded Minecraft game files (`meta/`).
         */
        fun clearSessionDiskCache(cacheDir: File = LauncherPaths.cacheDir): Int {
            val canonicalCache = runCatching { cacheDir.canonicalFile }.getOrNull() ?: return 0
            if (!canonicalCache.exists() || !canonicalCache.isDirectory) return 0
            var deletedCount = 0
            runCatching {
                canonicalCache.listFiles().orEmpty().forEach { child ->
                    if (child.isDirectory) {
                        child.walkBottomUp().forEach { entry ->
                            if (entry != canonicalCache && entry.delete()) {
                                deletedCount++
                            }
                        }
                    } else if (child.delete()) {
                        deletedCount++
                    }
                }
            }.onFailure { err ->
                LauncherActivityLogger.warn("CACHE", "Failed to clear session disk cache: ${err.message}")
            }
            if (deletedCount > 0) {
                LauncherActivityLogger.info("CACHE", "Cleared $deletedCount disposable cache entries on exit.")
            }
            return deletedCount
        }
    }
}
