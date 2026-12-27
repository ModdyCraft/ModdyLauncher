package com.moddy.moddylauncher.core.system

import java.lang.management.ManagementFactory

/**
 * Hardware capability inspection used to size JVM memory sliders and safety warnings
 * accurately for the host machine.
 */
object SystemHardware {

    data class MemoryProfile(
        val totalPhysicalGb: Int,
        val minAllocatableGb: Int,
        val maxAllocatableGb: Int,
        val recommendedGb: Int,
        val warningThresholdGb: Int,
    )

    private const val FALLBACK_TOTAL_GB = 8
    private const val BYTES_PER_GIB = 1024L * 1024L * 1024L

    val memoryProfile: MemoryProfile by lazy { detectMemoryProfile() }

    fun detectTotalPhysicalMemoryBytes(): Long {
        val osBean = ManagementFactory.getOperatingSystemMXBean()
        // JDK 14+ com.sun.management.OperatingSystemMXBean#getTotalMemorySize
        val total = invokeLongGetter(osBean, "getTotalMemorySize")
            ?: invokeLongGetter(osBean, "getTotalPhysicalMemorySize")
            ?: 0L
        return if (total > 0L) total else FALLBACK_TOTAL_GB.toLong() * BYTES_PER_GIB
    }

    fun computeMemoryProfile(totalPhysicalBytes: Long): MemoryProfile {
        val rawGb = ((totalPhysicalBytes + (BYTES_PER_GIB / 2L)) / BYTES_PER_GIB).toInt()
        val totalGb = rawGb.coerceAtLeast(2)
        val minGb = if (totalGb <= 4) 1 else 2
        // Reserve memory for the OS + launcher process; never allow allocating more than host RAM
        val reservedForOs = when {
            totalGb <= 4 -> 1
            totalGb <= 8 -> 2
            totalGb <= 16 -> 3
            else -> 4
        }
        val maxGb = (totalGb - reservedForOs).coerceIn(minGb, 64)
        val recommendedGb = when {
            totalGb <= 4 -> 2
            totalGb <= 8 -> 4
            totalGb <= 16 -> 6
            else -> 8
        }.coerceIn(minGb, maxGb)
        val warningThresholdGb = ((totalGb * 3) / 4).coerceIn(minGb, maxGb)
        return MemoryProfile(
            totalPhysicalGb = totalGb,
            minAllocatableGb = minGb,
            maxAllocatableGb = maxGb,
            recommendedGb = recommendedGb,
            warningThresholdGb = warningThresholdGb,
        )
    }

    /**
     * Preset GB chips tailored to the host's physical memory capacity.
     */
    fun ramPresetsForHost(profile: MemoryProfile = memoryProfile): List<Int> {
        val candidates = listOf(1, 2, 4, 6, 8, 12, 16, 24, 32)
        val filtered = candidates.filter { it in profile.minAllocatableGb..profile.maxAllocatableGb }
        return if (filtered.isNotEmpty()) filtered.take(6) else listOf(profile.minAllocatableGb, profile.maxAllocatableGb).distinct()
    }

    private fun detectMemoryProfile(): MemoryProfile =
        computeMemoryProfile(detectTotalPhysicalMemoryBytes())

    private fun invokeLongGetter(target: Any, methodName: String): Long? =
        runCatching {
            val method = target.javaClass.getMethod(methodName)
            method.isAccessible = true
            (method.invoke(target) as? Number)?.toLong()?.takeIf { it > 0L }
        }.getOrNull()
}
