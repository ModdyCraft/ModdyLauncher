package com.moddy.moddylauncher.core.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

object ColorHexUtil {

    fun parseHexColor(raw: String?): Color? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim().removePrefix("#").removePrefix("0x").removePrefix("0X")
        return when (cleaned.length) {
            6 -> {
                val rgb = cleaned.toLongOrNull(16) ?: return null
                Color((0xFF000000L or rgb).toInt())
            }

            8 -> {
                val argb = cleaned.toLongOrNull(16) ?: return null
                Color(argb.toInt())
            }

            3 -> {
                val r = cleaned[0].digitToIntOrNull(16) ?: return null
                val g = cleaned[1].digitToIntOrNull(16) ?: return null
                val b = cleaned[2].digitToIntOrNull(16) ?: return null
                Color(
                    red = (r * 17) / 255f,
                    green = (g * 17) / 255f,
                    blue = (b * 17) / 255f,
                    alpha = 1f,
                )
            }

            else -> null
        }
    }

    fun toHex(color: Color, includeAlpha: Boolean = false): String {
        val argb = color.toArgb()
        return if (includeAlpha) {
            String.format("#%08X", argb)
        } else {
            String.format("#%06X", argb and 0xFFFFFF)
        }
    }

    fun mix(hexA: String, hexB: String, factor: Float): String {
        val a = parseHexColor(hexA) ?: return hexA
        val b = parseHexColor(hexB) ?: return hexA
        val t = factor.coerceIn(0f, 1f)
        val mixed = Color(
            red = a.red + (b.red - a.red) * t,
            green = a.green + (b.green - a.green) * t,
            blue = a.blue + (b.blue - a.blue) * t,
            alpha = a.alpha + (b.alpha - a.alpha) * t,
        )
        return toHex(mixed)
    }

    fun lighten(hex: String, amount: Float): String = mix(hex, "#FFFFFF", amount.coerceIn(0f, 1f))

    fun darken(hex: String, amount: Float): String = mix(hex, "#000000", amount.coerceIn(0f, 1f))
}
