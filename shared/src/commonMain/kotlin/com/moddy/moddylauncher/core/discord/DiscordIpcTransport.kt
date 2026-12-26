package com.moddy.moddylauncher.core.discord

/**
 * Provides the platform-appropriate Discord local IPC transport factory:
 * - Desktop (`jvmMain`): Unix domain sockets + Windows named pipes
 * - Android (`androidMain`): no-op transport (Discord desktop IPC is unavailable on mobile)
 */
expect fun createDefaultDiscordIpcTransportFactory(): DiscordIpcTransportFactory
