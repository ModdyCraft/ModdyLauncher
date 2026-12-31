package com.moddy.moddylauncher.core.platform

import java.lang.management.ManagementFactory

actual fun detectPlatformPhysicalMemoryBytes(): Long {
    val osBean = ManagementFactory.getOperatingSystemMXBean()
    // JDK 14+ com.sun.management.OperatingSystemMXBean#getTotalMemorySize
    val total = invokeLongGetter(osBean, "getTotalMemorySize")
        ?: invokeLongGetter(osBean, "getTotalPhysicalMemorySize")
        ?: 0L
    return total
}

private fun invokeLongGetter(target: Any, methodName: String): Long? =
    runCatching {
        val method = target.javaClass.getMethod(methodName)
        method.isAccessible = true
        (method.invoke(target) as? Number)?.toLong()?.takeIf { it > 0L }
    }.getOrNull()
