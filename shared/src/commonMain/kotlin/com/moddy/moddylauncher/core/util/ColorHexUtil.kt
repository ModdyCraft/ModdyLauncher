package com.moddy.moddylauncher.core.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

object ColorHexUtil {

    fun toHex(color: Color, includeAlpha: Boolean = false): String {
        val argb = color.toArgb()
        return if (includeAlpha) {
            String.format("#%08X", argb)
        } else {
            String.format("#%06X", argb and 0xFFFFFF)
        }
    }
}
