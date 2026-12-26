package com.moddy.moddylauncher

interface Platform {
    val name: String
    val isAndroid: Boolean
    val isDesktop: Boolean get() = !isAndroid
}

expect fun getPlatform(): Platform