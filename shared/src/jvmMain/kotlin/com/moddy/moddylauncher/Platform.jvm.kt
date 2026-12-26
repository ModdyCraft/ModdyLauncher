package com.moddy.moddylauncher

class JVMPlatform : Platform {
    override val name: String = "Java ${System.getProperty("java.version")}"
    override val isAndroid: Boolean = false
}

actual fun getPlatform(): Platform = JVMPlatform()