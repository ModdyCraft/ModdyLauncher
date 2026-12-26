package com.moddy.moddylauncher.core.discord

actual fun createDefaultDiscordIpcTransportFactory(): DiscordIpcTransportFactory =
    object : DiscordIpcTransportFactory {
        override fun connect(timeoutMs: Long): DiscordIpcTransport? = null
    }
