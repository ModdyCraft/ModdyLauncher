package com.moddy.moddylauncher.core.platform

/**
 * Platform-specific physical RAM detection in bytes.
 * - Desktop (JVM): OperatingSystemMXBean.
 * - Android: ActivityManager.MemoryInfo.totalMem.
 */
expect fun detectPlatformPhysicalMemoryBytes(): Long
