package com.moddy.moddylauncher

import android.os.Build

class AndroidPlatform : Platform {
    override val name: String = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
    override val isAndroid: Boolean = true
}

actual fun getPlatform(): Platform = AndroidPlatform()
