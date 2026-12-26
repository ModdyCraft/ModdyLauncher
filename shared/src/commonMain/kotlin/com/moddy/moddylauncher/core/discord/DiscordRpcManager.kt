package com.moddy.moddylauncher.core.discord

import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.logging.LauncherActivityLogger
import com.moddy.moddylauncher.core.process.InstanceProcessManager
import com.moddy.moddylauncher.core.process.PlayingInstanceInfo
import com.moddy.moddylauncher.domain.repository.SettingsRepository
import com.moddy.moddylauncher.domain.repository.TranslationRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Non-blocking, lifecycle-aware Discord Rich Presence service.
 *
 * Observes launcher settings, active Minecraft instances, and active language on a background
 * dispatcher so UI interactions and game launches are never blocked. Silently reconnects when
 * Discord is closed, restarted, or not installed without throwing or spamming logs.
 */
class DiscordRpcManager(
    private val settingsRepository: SettingsRepository,
    private val processManager: InstanceProcessManager,
    private val translationRepository: TranslationRepository,
    private val client: DiscordIpcClient = DiscordIpcClient(),
    private val appId: String = AppConfig.DISCORD_APP_ID,
    private val reconnectIntervalMs: Long = DEFAULT_RECONNECT_INTERVAL_MS,
    private val heartbeatIntervalMs: Long = DEFAULT_HEARTBEAT_INTERVAL_MS,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clockEpochSeconds: () -> Long = { System.currentTimeMillis() / 1000L },
) {
    private val started = AtomicBoolean(false)
    private val shutdownCompleted = AtomicBoolean(false)

    @Volatile
    private var launcherStartEpochSeconds: Long = clockEpochSeconds()

    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val syncSignals = Channel<Unit>(Channel.CONFLATED)

    fun start() {
        if (shutdownCompleted.get() || !started.compareAndSet(false, true)) return
        launcherStartEpochSeconds = clockEpochSeconds()

        // Observe settings toggle
        scope.launch {
            settingsRepository.settings
                .map { it.discordRichPresenceEnabled }
                .distinctUntilChanged()
                .collect { triggerSync() }
        }

        // Observe running Minecraft instance transitions
        scope.launch {
            processManager.activePlayingInstance
                .collect { triggerSync() }
        }

        // Observe language catalog changes so localized details stay current
        scope.launch {
            translationRepository.observeCatalog()
                .map { it.languageCode }
                .distinctUntilChanged()
                .collect { triggerSync() }
        }

        // Dedicated single-coroutine IPC worker (serializes all socket/pipe I/O)
        scope.launch {
            runWorkerLoop()
        }

        triggerSync()
    }

    fun triggerSync() {
        if (!shutdownCompleted.get()) {
            syncSignals.trySend(Unit)
        }
    }

    /**
     * Cleanly clears presence and closes the IPC connection on launcher exit.
     * Safe to invoke multiple times and guaranteed not to throw or hang exit.
     */
    fun shutdown() {
        if (!shutdownCompleted.compareAndSet(false, true)) return
        syncSignals.close()
        scope.cancel()

        val cleanupThread = Thread(
            {
                runCatching { client.disconnect(clearFirst = true) }
            },
            "ModdyLauncher-DiscordRPC-Shutdown",
        ).apply { isDaemon = true }

        cleanupThread.start()
        runCatching { cleanupThread.join(SHUTDOWN_JOIN_TIMEOUT_MS) }
        if (cleanupThread.isAlive) {
            client.forceCloseSocket()
        }
    }

    private suspend fun runWorkerLoop() {
        var lastSentActivity: DiscordActivity? = null
        var lastSyncMillis = 0L

        while (scope.isActive && !shutdownCompleted.get()) {
            val enabled = runCatching { settingsRepository.getSettings().discordRichPresenceEnabled }
                .getOrDefault(true)

            if (!enabled) {
                if (client.isConnected) {
                    runCatching { client.disconnect(clearFirst = true) }
                    LauncherActivityLogger.info("DISCORD_RPC", "Rich Presence disabled; disconnected IPC.")
                }
                lastSentActivity = null
                lastSyncMillis = 0L
                val received = runCatching { syncSignals.receive() }.isSuccess
                if (!received) break
                continue
            }

            val desiredActivity = buildCurrentActivity(processManager.activePlayingInstance.value)

            if (!client.isConnected) {
                val connected = runCatching { client.connect(appId) }.getOrDefault(false)
                if (connected) {
                    LauncherActivityLogger.info("DISCORD_RPC", "Connected to Discord IPC.")
                    val pushed = runCatching { client.setActivity(desiredActivity) }.getOrDefault(false)
                    if (pushed) {
                        lastSentActivity = desiredActivity
                        lastSyncMillis = System.currentTimeMillis()
                        continue
                    } else {
                        runCatching { client.disconnect(clearFirst = false) }
                        lastSentActivity = null
                    }
                }
                awaitNextSignal(reconnectIntervalMs)
                continue
            }

            val now = System.currentTimeMillis()
            val needsUpdate = desiredActivity != lastSentActivity || (now - lastSyncMillis) >= heartbeatIntervalMs
            if (needsUpdate) {
                val pushed = runCatching { client.setActivity(desiredActivity) }.getOrDefault(false)
                if (pushed) {
                    lastSentActivity = desiredActivity
                    lastSyncMillis = System.currentTimeMillis()
                } else {
                    runCatching { client.disconnect(clearFirst = false) }
                    lastSentActivity = null
                    lastSyncMillis = 0L
                    LauncherActivityLogger.info("DISCORD_RPC", "Discord IPC disconnected; will reconnect silently.")
                    awaitNextSignal(reconnectIntervalMs)
                }
            } else {
                val waitMs = (heartbeatIntervalMs - (now - lastSyncMillis)).coerceAtLeast(100L)
                awaitNextSignal(waitMs)
            }
        }
    }

    private suspend fun awaitNextSignal(timeoutMs: Long) {
        withTimeoutOrNull(timeoutMs) {
            runCatching { syncSignals.receive() }
        }
    }

    private fun buildCurrentActivity(playing: PlayingInstanceInfo?): DiscordActivity {
        val catalog = runCatching { translationRepository.getCurrentCatalog() }.getOrNull()
        if (playing != null) {
            val playingTemplate = catalog
                ?.get(KEY_PRESENCE_PLAYING)
                ?.takeIf { it != KEY_PRESENCE_PLAYING && it.isNotBlank() }
                ?: DiscordPresenceFormatter.DEFAULT_PLAYING_TEMPLATE
            return DiscordPresenceFormatter.playingInstance(
                instanceName = playing.instanceName,
                minecraftVersion = playing.version,
                modLoader = playing.clientFilter,
                startTimestampSeconds = playing.startedAtEpochSeconds,
                playingTemplate = playingTemplate,
            )
        }

        val inLauncherLabel = catalog
            ?.get(KEY_PRESENCE_IN_LAUNCHER)
            ?.takeIf { it != KEY_PRESENCE_IN_LAUNCHER && it.isNotBlank() }
            ?: DiscordPresenceFormatter.DEFAULT_IN_LAUNCHER_DETAILS
        return DiscordPresenceFormatter.inLauncher(
            startTimestampSeconds = launcherStartEpochSeconds,
            inLauncherDetails = inLauncherLabel,
        )
    }

    companion object {
        const val DEFAULT_RECONNECT_INTERVAL_MS = 10_000L
        const val DEFAULT_HEARTBEAT_INTERVAL_MS = 30_000L
        private const val SHUTDOWN_JOIN_TIMEOUT_MS = 600L

        const val KEY_PRESENCE_IN_LAUNCHER = "discord.presence_in_launcher"
        const val KEY_PRESENCE_PLAYING = "discord.presence_playing"
    }
}
