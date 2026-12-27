package com.moddy.moddylauncher

import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.discord.DiscordIpcClient
import com.moddy.moddylauncher.core.discord.DiscordIpcProtocol
import com.moddy.moddylauncher.core.discord.DiscordIpcTransport
import com.moddy.moddylauncher.core.discord.DiscordIpcTransportFactory
import com.moddy.moddylauncher.core.discord.DiscordPresenceFormatter
import com.moddy.moddylauncher.core.discord.DiscordRpcManager
import com.moddy.moddylauncher.core.discord.IpcFrame
import com.moddy.moddylauncher.core.discord.UnixDomainSocketIpcTransport
import com.moddy.moddylauncher.core.process.InstanceProcessManager
import com.moddy.moddylauncher.data.local.InstanceStatsRepositoryImpl
import com.moddy.moddylauncher.data.local.SettingsRepositoryImpl
import com.moddy.moddylauncher.data.local.TranslationRepositoryImpl
import com.moddy.moddylauncher.domain.manifest.ManifestV2
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.LauncherSettings
import com.moddy.moddylauncher.domain.repository.InstanceRepository
import com.moddy.moddylauncher.domain.repository.MinecraftRepository
import com.moddy.moddylauncher.domain.usecase.GetInstanceByIdUseCase
import com.moddy.moddylauncher.domain.usecase.LaunchMinecraftUseCase
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import java.io.File
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.ByteBuffer
import java.nio.channels.ServerSocketChannel
import java.nio.channels.SocketChannel
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DiscordRpcTest {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Test
    fun modLoaderAssetMappingMatchesSpecAndHandlesUnknownFallback() {
        assertEquals("vanilla" to "Vanilla", DiscordPresenceFormatter.resolveModLoaderAsset("vanilla")?.let { it.assetKey to it.displayName })
        assertEquals("fabric" to "Fabric", DiscordPresenceFormatter.resolveModLoaderAsset("FABRIC")?.let { it.assetKey to it.displayName })
        assertEquals("forge" to "Forge", DiscordPresenceFormatter.resolveModLoaderAsset("Forge")?.let { it.assetKey to it.displayName })
        assertEquals("neoforge" to "NeoForge", DiscordPresenceFormatter.resolveModLoaderAsset("neoforge")?.let { it.assetKey to it.displayName })
        assertEquals("neoforge" to "NeoForge", DiscordPresenceFormatter.resolveModLoaderAsset("neo_forge")?.let { it.assetKey to it.displayName })
        assertEquals("neoforge" to "NeoForge", DiscordPresenceFormatter.resolveModLoaderAsset("Neo-Forge")?.let { it.assetKey to it.displayName })
        assertEquals("quilt" to "Quilt", DiscordPresenceFormatter.resolveModLoaderAsset("Quilt")?.let { it.assetKey to it.displayName })

        assertNull(DiscordPresenceFormatter.resolveModLoaderAsset("optifine"))
        assertNull(DiscordPresenceFormatter.resolveModLoaderAsset("unknown-loader"))
        assertNull(DiscordPresenceFormatter.resolveModLoaderAsset(""))
        assertEquals("OptiFine", DiscordPresenceFormatter.resolveModLoaderLabel("optifine"))
    }

    @Test
    fun presenceFormatterProducesExactIdleAndPlayingPayloads() {
        assertEquals("1586299203292762215", AppConfig.DISCORD_APP_ID)

        val idle = DiscordPresenceFormatter.inLauncher(startTimestampSeconds = 1_700_000_000L)
        val idleJson = json.parseToJsonElement(
            DiscordIpcProtocol.buildSetActivityPayload(pid = 4242L, activity = idle, nonce = "n1"),
        ).jsonObject
        val idleActivity = idleJson["args"]!!.jsonObject["activity"]!!.jsonObject
        assertEquals("In the launcher", idleActivity["details"]!!.jsonPrimitive.content)
        assertEquals("ModdyLauncher", idleActivity["state"]!!.jsonPrimitive.content)
        assertEquals(1_700_000_000L, idleActivity["timestamps"]!!.jsonObject["start"]!!.jsonPrimitive.long)
        val idleAssets = idleActivity["assets"]!!.jsonObject
        assertEquals("default", idleAssets["large_image"]!!.jsonPrimitive.content)
        assertEquals("ModdyLauncher", idleAssets["large_text"]!!.jsonPrimitive.content)
        assertNull(idleAssets["small_image"])
        val idleButtons = idleActivity["buttons"]!!.jsonArray
        assertEquals(1, idleButtons.size)
        assertEquals("ModdyLauncher", idleButtons[0].jsonObject["label"]!!.jsonPrimitive.content)
        assertEquals("https://moddycraft.github.io/ModdyLauncher-Web/", idleButtons[0].jsonObject["url"]!!.jsonPrimitive.content)

        val playingQuilt = DiscordPresenceFormatter.playingInstance(
            instanceName = "Cozy SMP",
            minecraftVersion = "1.21.4",
            modLoader = "quilt",
            startTimestampSeconds = 1_700_000_500L,
        )
        val quiltActivity = DiscordIpcProtocol.buildActivityJson(playingQuilt)
        assertEquals("Playing Cozy SMP", quiltActivity["details"]!!.jsonPrimitive.content)
        assertEquals("Minecraft 1.21.4 (Quilt)", quiltActivity["state"]!!.jsonPrimitive.content)
        assertEquals("default", quiltActivity["assets"]!!.jsonObject["large_image"]!!.jsonPrimitive.content)
        assertEquals("quilt", quiltActivity["assets"]!!.jsonObject["small_image"]!!.jsonPrimitive.content)
        assertEquals("Quilt", quiltActivity["assets"]!!.jsonObject["small_text"]!!.jsonPrimitive.content)

        val playingNeoForge = DiscordPresenceFormatter.playingInstance(
            instanceName = "TechPack",
            minecraftVersion = "1.21.1",
            modLoader = "neo_forge",
            startTimestampSeconds = 1_700_000_600L,
        )
        val neoActivity = DiscordIpcProtocol.buildActivityJson(playingNeoForge)
        assertEquals("Minecraft 1.21.1 (NeoForge)", neoActivity["state"]!!.jsonPrimitive.content)
        assertEquals("neoforge", neoActivity["assets"]!!.jsonObject["small_image"]!!.jsonPrimitive.content)
        assertEquals("NeoForge", neoActivity["assets"]!!.jsonObject["small_text"]!!.jsonPrimitive.content)

        val playingUnknown = DiscordPresenceFormatter.playingInstance(
            instanceName = "Classic",
            minecraftVersion = "1.20.4",
            modLoader = "optifine",
            startTimestampSeconds = 1_700_000_700L,
        )
        val unknownAssets = DiscordIpcProtocol.buildActivityJson(playingUnknown)["assets"]!!.jsonObject
        assertEquals("default", unknownAssets["large_image"]!!.jsonPrimitive.content)
        assertNull(unknownAssets["small_image"])
        assertNull(unknownAssets["small_text"])
    }

    @Test
    fun unixSocketDiscoveryIncludesNativeFlatpakAndSnapPaths() {
        val paths = DiscordIpcProtocol.discoverUnixSocketPaths(
            env = mapOf(
                "XDG_RUNTIME_DIR" to "/run/user/1000",
                "TMPDIR" to "/var/folders/test",
            ),
            linuxUid = "1000",
        ).map { it.toString().replace('\\', '/') }

        assertTrue(paths.contains("/run/user/1000/discord-ipc-0"))
        assertTrue(paths.contains("/run/user/1000/app/com.discordapp.Discord/discord-ipc-0"))
        assertTrue(paths.contains("/run/user/1000/snap.discord/discord-ipc-0"))
        assertTrue(paths.contains("/var/folders/test/discord-ipc-0"))
        assertTrue(paths.contains("/tmp/discord-ipc-0"))
    }

    @Test
    fun settingsPersistenceAndLocalizationContainDiscordRichPresence() {
        val tempDir = Files.createTempDirectory("moddy-discord-settings").toFile()
        try {
            val settingsFile = File(tempDir, "settings.json")
            val repo = SettingsRepositoryImpl(json = json, file = settingsFile)
            assertTrue(repo.getSettings().discordRichPresenceEnabled)

            repo.updateSettings { it.copy(discordRichPresenceEnabled = false) }
            val reloaded = SettingsRepositoryImpl(json = json, file = settingsFile).getSettings()
            assertFalse(reloaded.discordRichPresenceEnabled)

            val langDir = File(tempDir, "languages")
            val translationRepo = TranslationRepositoryImpl(repo, languagesDir = langDir)
            translationRepo.setLanguage("en")
            val en = translationRepo.getCurrentCatalog()
            assertEquals("Discord Rich Presence", en.get("personalization.discord_rpc_title"))
            assertEquals("In the launcher", en.get("discord.presence_in_launcher"))
            assertEquals("Playing Survival", en.get("discord.presence_playing", "Survival"))

            translationRepo.setLanguage("es")
            val es = translationRepo.getCurrentCatalog()
            assertEquals("Discord Rich Presence", es.get("personalization.discord_rpc_title"))
            assertEquals("En el launcher", es.get("discord.presence_in_launcher"))
            assertEquals("Jugando Survival", es.get("discord.presence_playing", "Survival"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun realUnixDomainSocketHandshakePresenceToggleAndProcessTransitions() {
        val tempDir = Files.createTempDirectory("moddy-rpc-unix")
        val socketPath = tempDir.resolve("discord-ipc-0")
        val mockServer = MockDiscordUnixServer(socketPath)
        mockServer.start()

        val settingsRepo = SettingsRepositoryImpl(json = json, file = tempDir.resolve("settings.json").toFile())
        val translationRepo = TranslationRepositoryImpl(settingsRepo, languagesDir = tempDir.resolve("langs").toFile())
        val statsRepo = InstanceStatsRepositoryImpl(json = json, file = tempDir.resolve("stats.json").toFile())
        val instance = InstanceData(
            id = 7,
            instanceName = "Quilt Skyblock",
            versionFilter = "release",
            clientFilter = "quilt",
            version = "1.21.4",
        )
        val instanceRepo = SingleInstanceRepo(instance)
        val processManager = InstanceProcessManager(
            launchMinecraft = LaunchMinecraftUseCase(FakeProcessMinecraftRepo()),
            getInstanceById = GetInstanceByIdUseCase(instanceRepo),
            instanceStatsRepository = statsRepo,
        )

        val transportFactory = object : DiscordIpcTransportFactory {
            override fun connect(timeoutMs: Long): DiscordIpcTransport? =
                UnixDomainSocketIpcTransport.tryConnect(socketPath, timeoutMs)
        }
        val manager = DiscordRpcManager(
            settingsRepository = settingsRepo,
            processManager = processManager,
            translationRepository = translationRepo,
            client = DiscordIpcClient(transportFactory = transportFactory, ioTimeoutMs = 1_500L),
            reconnectIntervalMs = 150L,
            heartbeatIntervalMs = 60_000L,
        )

        try {
            manager.start()

            // 1. Handshake & initial "In the launcher" presence
            awaitCondition("initial handshake and idle presence") {
                mockServer.receivedFrames.any { it.opcode == DiscordIpcProtocol.OP_HANDSHAKE } &&
                    mockServer.activityDetails().contains("In the launcher")
            }
            val handshake = mockServer.receivedFrames.first { it.opcode == DiscordIpcProtocol.OP_HANDSHAKE }
            val handshakeJson = json.parseToJsonElement(handshake.payload).jsonObject
            assertEquals(AppConfig.DISCORD_APP_ID, handshakeJson["client_id"]!!.jsonPrimitive.content)

            // 2. Launching Minecraft transitions presence to "Playing <Instance Name>" with Quilt small image
            processManager.launchInstance(instance.id)
            awaitCondition("playing presence") {
                mockServer.receivedFrames.any { frame ->
                    frame.opcode == DiscordIpcProtocol.OP_FRAME &&
                        frame.payload.contains("\"Playing Quilt Skyblock\"") &&
                        frame.payload.contains("\"Minecraft 1.21.4 (Quilt)\"") &&
                        frame.payload.contains("\"small_image\":\"quilt\"")
                }
            }

            // 3. Stopping Minecraft automatically transitions presence back to "In the launcher"
            val beforeStopCount = mockServer.receivedFrames.size
            processManager.stopInstance(instance.id)
            awaitCondition("return to launcher presence after exit") {
                mockServer.receivedFrames.drop(beforeStopCount).any { frame ->
                    frame.opcode == DiscordIpcProtocol.OP_FRAME &&
                        frame.payload.contains("\"In the launcher\"")
                }
            }

            // 4. Toggling setting OFF clears presence and disconnects IPC
            val beforeDisableCount = mockServer.receivedFrames.size
            settingsRepo.updateSettings { it.copy(discordRichPresenceEnabled = false) }
            awaitCondition("clear activity and close IPC on toggle off") {
                val recent = mockServer.receivedFrames.drop(beforeDisableCount)
                recent.any { frame ->
                    frame.opcode == DiscordIpcProtocol.OP_FRAME &&
                        parseActivityElement(frame.payload) is JsonNull
                } && recent.any { it.opcode == DiscordIpcProtocol.OP_CLOSE }
            }

            // 5. Toggling setting ON reconnects and pushes current idle state
            val beforeReenableCount = mockServer.receivedFrames.size
            settingsRepo.updateSettings { it.copy(discordRichPresenceEnabled = true) }
            awaitCondition("reconnect and restore presence on toggle on") {
                val recent = mockServer.receivedFrames.drop(beforeReenableCount)
                recent.any { it.opcode == DiscordIpcProtocol.OP_HANDSHAKE } &&
                    recent.any { it.opcode == DiscordIpcProtocol.OP_FRAME && it.payload.contains("\"In the launcher\"") }
            }
        } finally {
            processManager.stopAll()
            manager.shutdown()
            mockServer.close()
            tempDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun missingDiscordDoesNotThrowOrBlockMinecraftLaunch() {
        val tempDir = Files.createTempDirectory("moddy-rpc-offline")
        val missingSocket = tempDir.resolve("does-not-exist-discord-ipc-0")
        val settingsRepo = SettingsRepositoryImpl(json = json, file = tempDir.resolve("settings.json").toFile())
        val translationRepo = TranslationRepositoryImpl(settingsRepo, languagesDir = tempDir.resolve("langs").toFile())
        val statsRepo = InstanceStatsRepositoryImpl(json = json, file = tempDir.resolve("stats.json").toFile())
        val instance = InstanceData(
            id = 9,
            instanceName = "Vanilla Offline Test",
            versionFilter = "release",
            clientFilter = "vanilla",
            version = "1.21.4",
        )
        val processManager = InstanceProcessManager(
            launchMinecraft = LaunchMinecraftUseCase(FakeFastExitMinecraftRepo()),
            getInstanceById = GetInstanceByIdUseCase(SingleInstanceRepo(instance)),
            instanceStatsRepository = statsRepo,
        )
        val offlineFactory = object : DiscordIpcTransportFactory {
            override fun connect(timeoutMs: Long): DiscordIpcTransport? =
                UnixDomainSocketIpcTransport.tryConnect(missingSocket, timeoutMs)
        }
        val manager = DiscordRpcManager(
            settingsRepository = settingsRepo,
            processManager = processManager,
            translationRepository = translationRepo,
            client = DiscordIpcClient(transportFactory = offlineFactory, ioTimeoutMs = 500L),
            reconnectIntervalMs = 200L,
            heartbeatIntervalMs = 1_000L,
        )

        try {
            manager.start()
            processManager.launchInstance(instance.id)

            awaitCondition("process completes cleanly with Discord closed") {
                val session = processManager.sessions.value[instance.id]
                session != null && !session.isRunning && session.lastExitCode == 0
            }
            assertNull(processManager.activePlayingInstance.value)
        } finally {
            manager.shutdown()
            tempDir.toFile().deleteRecursively()
        }
    }

    private fun parseActivityElement(payload: String) =
        runCatching {
            json.parseToJsonElement(payload).jsonObject["args"]?.jsonObject?.get("activity")
        }.getOrNull()

    private fun awaitCondition(label: String, timeoutMs: Long = 5_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (predicate()) return
            Thread.sleep(25L)
        }
        assertTrue(predicate(), "Timed out waiting for: $label")
    }

    private class MockDiscordUnixServer(
        private val socketPath: Path,
    ) : AutoCloseable {
        val receivedFrames = CopyOnWriteArrayList<IpcFrame>()
        private val running = AtomicBoolean(true)
        private val serverChannel: ServerSocketChannel = ServerSocketChannel.open(StandardProtocolFamily.UNIX).apply {
            Files.deleteIfExists(socketPath)
            bind(UnixDomainSocketAddress.of(socketPath))
        }
        private val clientThreads = CopyOnWriteArrayList<Thread>()
        private val json = Json { ignoreUnknownKeys = true; isLenient = true }
        private val acceptThread = Thread(
            {
                while (running.get()) {
                    val client = try {
                        serverChannel.accept()
                    } catch (_: Throwable) {
                        break
                    }
                    val t = Thread({ handleClient(client) }, "MockDiscordClient").apply { isDaemon = true }
                    clientThreads.add(t)
                    t.start()
                }
            },
            "MockDiscordAccept",
        ).apply { isDaemon = true }

        fun start() = acceptThread.start()

        fun activityDetails(): List<String> = receivedFrames.mapNotNull { frame ->
            if (frame.opcode != DiscordIpcProtocol.OP_FRAME) return@mapNotNull null
            runCatching {
                json.parseToJsonElement(frame.payload)
                    .jsonObject["args"]?.jsonObject
                    ?.get("activity")?.jsonObject
                    ?.get("details")?.jsonPrimitive?.content
            }.getOrNull()
        }

        private fun handleClient(channel: SocketChannel) {
            channel.use { ch ->
                while (running.get() && ch.isOpen) {
                    val header = readExact(ch, DiscordIpcProtocol.HEADER_BYTES) ?: break
                    val (opcode, length) = DiscordIpcProtocol.decodeHeader(header)
                    val bodyBytes = if (length > 0) readExact(ch, length) ?: break else ByteArray(0)
                    val payload = String(bodyBytes, Charsets.UTF_8)
                    receivedFrames.add(IpcFrame(opcode, payload))

                    when (opcode) {
                        DiscordIpcProtocol.OP_HANDSHAKE -> {
                            val ready = buildJsonObject {
                                put("cmd", "DISPATCH")
                                put("evt", "READY")
                            }.toString()
                            writeAll(ch, DiscordIpcProtocol.encodeFrame(DiscordIpcProtocol.OP_FRAME, ready))
                        }

                        DiscordIpcProtocol.OP_FRAME -> {
                            val nonce = runCatching {
                                json.parseToJsonElement(payload).jsonObject["nonce"]?.jsonPrimitive?.content
                            }.getOrNull().orEmpty()
                            val ack = buildJsonObject {
                                put("cmd", "SET_ACTIVITY")
                                put("nonce", nonce)
                            }.toString()
                            writeAll(ch, DiscordIpcProtocol.encodeFrame(DiscordIpcProtocol.OP_FRAME, ack))
                        }

                        DiscordIpcProtocol.OP_PING -> {
                            writeAll(ch, DiscordIpcProtocol.encodeFrame(DiscordIpcProtocol.OP_PONG, payload))
                        }

                        DiscordIpcProtocol.OP_CLOSE -> break
                    }
                }
            }
        }

        private fun readExact(ch: SocketChannel, size: Int): ByteArray? {
            val buf = ByteBuffer.allocate(size)
            while (buf.hasRemaining()) {
                val n = try {
                    ch.read(buf)
                } catch (_: Throwable) {
                    return null
                }
                if (n <= 0) return null
            }
            return buf.array()
        }

        private fun writeAll(ch: SocketChannel, data: ByteArray) {
            runCatching {
                val buf = ByteBuffer.wrap(data)
                while (buf.hasRemaining()) {
                    ch.write(buf)
                }
            }
        }

        override fun close() {
            running.set(false)
            runCatching { serverChannel.close() }
            runCatching { Files.deleteIfExists(socketPath) }
        }
    }

    private class SingleInstanceRepo(private val instance: InstanceData) : InstanceRepository {
        override fun getAll(): List<InstanceData> = listOf(instance)
        override fun getById(id: Int): InstanceData? = if (id == instance.id) instance else null
        override fun insert(instance: InstanceData) {}
        override fun update(instance: InstanceData) {}
        override fun delete(id: Int) {}
    }

    private open class FakeProcessMinecraftRepo : MinecraftRepository {
        override fun isInstanceReady(instance: InstanceData): Boolean = true
        override suspend fun prepareInstance(instance: InstanceData, output: (String) -> Unit) {}
        override suspend fun playVersion(
            instance: InstanceData,
            output: (String) -> Unit,
            sandboxOverride: Boolean?,
        ): Process {
            val isWindows = System.getProperty("os.name").orEmpty().lowercase().contains("win")
            return if (isWindows) {
                ProcessBuilder("cmd", "/c", "ping", "-n", "6", "127.0.0.1", ">nul").start()
            } else {
                ProcessBuilder("sleep", "5").start()
            }
        }

        override suspend fun repairInstance(
            instance: InstanceData,
            output: (String) -> Unit,
        ) = error("Not used")
    }

    private class FakeFastExitMinecraftRepo : FakeProcessMinecraftRepo() {
        override suspend fun playVersion(
            instance: InstanceData,
            output: (String) -> Unit,
            sandboxOverride: Boolean?,
        ): Process {
            val isWindows = System.getProperty("os.name").orEmpty().lowercase().contains("win")
            return if (isWindows) {
                ProcessBuilder("cmd", "/c", "exit", "0").start()
            } else {
                ProcessBuilder("true").start()
            }
        }
    }
}
