package com.moddy.moddylauncher.core.util

object ByteFormatter {
    fun format(bytes: Long): String {
        if (bytes < 0) return "Unknown"

        return when {
            bytes >= 1024L * 1024L * 1024L -> "%.2f GB".format(bytes / (1024.0 * 1024.0 * 1024.0))
            bytes >= 1024L * 1024L -> "%.2f MB".format(bytes / (1024.0 * 1024.0))
            bytes >= 1024L -> "%.2f KB".format(bytes / 1024.0)
            else -> "$bytes B"
        }
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return ""
        return "${format(bytesPerSec)}/s"
    }
}
