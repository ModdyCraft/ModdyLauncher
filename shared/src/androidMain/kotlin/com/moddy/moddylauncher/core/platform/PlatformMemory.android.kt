package com.moddy.moddylauncher.core.platform

import android.app.ActivityManager
import android.content.Context

actual fun detectPlatformPhysicalMemoryBytes(): Long {
    val ctx = AndroidContextHolder.getOrNull() ?: return 0L
    return runCatching {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 0L
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        memInfo.totalMem.takeIf { it > 0L } ?: 0L
    }.getOrDefault(0L)
}
