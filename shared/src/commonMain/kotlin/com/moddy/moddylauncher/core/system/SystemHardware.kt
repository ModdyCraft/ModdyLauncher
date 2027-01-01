package com.moddy.moddylauncher.core.system

import java.lang.management.ManagementFactory

/**
 * Hardware capability inspection used to size JVM memory sliders, enforce OS-safe
 * maximum RAM caps, and clamp legacy/saved configurations on the host machine.
 */
object SystemHardware {

    data class MemoryProfile(
        val totalPhysicalGb: Int,
        val minAllocatableGb: Int,
        val maxAllocatableGb: Int,
        val recommendedGb: Int,
        val warningThresholdGb: Int,
    ) {
        val reservedForOsGb: Int get() = (totalPhysicalGb - maxAllocatableGb).coerceAtLeast(0)
    }

    private const val FALLBACK_TOTAL_GB = 8
    private const val BYTES_PER_GIB = 1024L * 1024L * 1024L
    private const val MAX_HARD_CAP_GB = 64

    val memoryProfile: MemoryProfile by lazy { detectMemoryProfile() }

    fun detectTotalPhysicalMemoryBytes(): Long {
        val osBean = ManagementFactory.getOperatingSystemMXBean()
        // JDK 14+ com.sun.management.OperatingSystemMXBean#getTotalMemorySize
        val total = invokeLongGetter(osBean, "getTotalMemorySize")
            ?: invokeLongGetter(osBean, "getTotalPhysicalMemorySize")
            ?: 0L
        return if (total > 0L) total else FALLBACK_TOTAL_GB.toLong() * BYTES_PER_GIB
    }

    /**
     * Computes OS-safe RAM allocation bounds from physical host memory:
     * - Minimum: 1 GB (1024 MB)
     * - <= 4 GB total: reserves 1 GB for the OS (max = total - 1 GB, min 1 GB)
     * - 5..8 GB total: reserves 2 GB for the OS (max = total - 2 GB)
     * - > 8 GB total: caps at `min(total - reserve, floor(total * 0.75))` where reserve is
     *   3 GB for <= 16 GB and 4 GB for > 16 GB, never allowing 100% allocation.
     */
    fun computeMemoryProfile(totalPhysicalBytes: Long): MemoryProfile {
        val rawGb = ((totalPhysicalBytes + (BYTES_PER_GIB / 2L)) / BYTES_PER_GIB).toInt()
        val totalGb = rawGb.coerceAtLeast(2)
        val minGb = 1

        val maxGb = when {
            totalGb <= 4 -> (totalGb - 1).coerceAtLeast(minGb)
            totalGb <= 8 -> (totalGb - 2).coerceAtLeast(minGb)
            else -> {
                val reserve = if (totalGb <= 16) 3 else 4
                val byReserve = totalGb - reserve
                val byRatio = (totalGb * 3) / 4
                minOf(byReserve, byRatio).coerceIn(minGb, MAX_HARD_CAP_GB)
            }
        }

        val recommendedGb = when {
            totalGb <= 4 -> 2
            totalGb <= 8 -> 4
            totalGb <= 16 -> 6
            else -> 8
        }.coerceIn(minGb, maxGb)

        val warningThresholdGb = ((maxGb * 5) / 6).coerceIn(minGb, maxGb)
        return MemoryProfile(
            totalPhysicalGb = totalGb,
            minAllocatableGb = minGb,
            maxAllocatableGb = maxGb,
            recommendedGb = recommendedGb,
            warningThresholdGb = warningThresholdGb,
        )
    }

    /**
     * Clamps any requested RAM allocation (in GB) into `[minAllocatableGb, maxAllocatableGb]`.
     */
    fun clampRamGb(ramGb: Int, profile: MemoryProfile = memoryProfile): Int =
        ramGb.coerceIn(profile.minAllocatableGb, profile.maxAllocatableGb)

    /**
     * Clamps `-Xmx` / `-Xms` JVM memory flags in [tokens] so previously saved configs
     * exceeding the host's safe maximum cap cannot starve the OS at launch time.
     */
    fun clampJvmMemoryArgs(
        tokens: List<String>,
        profile: MemoryProfile = memoryProfile,
    ): List<String> {
        val minMb = profile.minAllocatableGb * 1024
        val maxMb = profile.maxAllocatableGb * 1024
        var resolvedMaxMb = maxMb

        val pass1 = tokens.map { token ->
            val mb = parseJvmMemMb(token, "-Xmx")
            if (mb != null) {
                val clamped = mb.coerceIn(minMb, maxMb)
                resolvedMaxMb = clamped
                formatJvmMemFlag("-Xmx", clamped)
            } else {
                token
            }
        }

        return pass1.map { token ->
            val mb = parseJvmMemMb(token, "-Xms")
            if (mb != null) {
                val clamped = mb.coerceIn(minMb, resolvedMaxMb)
                formatJvmMemFlag("-Xms", clamped)
            } else {
                token
            }
        }
    }

    private fun parseJvmMemMb(token: String, prefix: String): Int? {
        if (!token.startsWith(prefix, ignoreCase = false)) return null
        val raw = token.removePrefix(prefix).trim()
        if (raw.length < 2) return null
        val unit = raw.last().uppercaseChar()
        val amount = raw.dropLast(1).toIntOrNull() ?: return null
        return when (unit) {
            'G' -> amount * 1024
            'M' -> amount
            else -> null
        }
    }

    private fun formatJvmMemFlag(prefix: String, megabytes: Int): String =
        if (megabytes % 1024 == 0) "$prefix${megabytes / 1024}G" else "$prefix${megabytes}M"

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
