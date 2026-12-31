package com.moddy.moddylauncher.core.discord

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.Closeable
import java.io.EOFException
import java.io.IOException
import java.io.RandomAccessFile
import java.net.StandardProtocolFamily
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.SelectionKey
import java.nio.channels.Selector
import java.nio.channels.SocketChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.UUID

data class IpcFrame(
    val opcode: Int,
    val payload: String,
)

interface DiscordIpcTransport : Closeable {
    fun writeFrame(opcode: Int, payloadJson: String)
    fun readFrame(timeoutMs: Long): IpcFrame?
    fun isOpen(): Boolean
}

interface DiscordIpcTransportFactory {
    fun connect(timeoutMs: Long): DiscordIpcTransport?
}

/**
 * Pure Kotlin/JVM Discord IPC v1 wire codec and cross-platform socket/pipe discovery.
 * Uses JDK 16+ [UnixDomainSocketAddress] on Linux/macOS (including Flatpak and Snap paths)
 * and standard Windows Named Pipes (`\\.\pipe\discord-ipc-0..9`) on Windows with zero native binaries.
 */
object DiscordIpcProtocol {
    const val OP_HANDSHAKE = 0
    const val OP_FRAME = 1
    const val OP_CLOSE = 2
    const val OP_PING = 3
    const val OP_PONG = 4

    const val HEADER_BYTES = 8
    const val MAX_FRAME_BYTES = 1024 * 1024 // 1 MiB safety cap
    const val IPC_PIPE_SLOTS = 10 // discord-ipc-0 .. discord-ipc-9

    private val UNIX_SUBDIRS = listOf(
        "",
        "app/com.discordapp.Discord",
        "app/com.discordapp.DiscordCanary",
        "app/com.discordapp.DiscordPTB",
        "snap.discord",
        "snap.discord-canary",
        "snap.discord-ptb",
        ".flatpak/dev.vencord.Vesktop/xdg-run",
    )

    fun encodeFrame(opcode: Int, payloadJson: String): ByteArray {
        val payloadBytes = payloadJson.toByteArray(Charsets.UTF_8)
        val buffer = ByteBuffer.allocate(HEADER_BYTES + payloadBytes.size)
            .order(ByteOrder.LITTLE_ENDIAN)
        buffer.putInt(opcode)
        buffer.putInt(payloadBytes.size)
        buffer.put(payloadBytes)
        return buffer.array()
    }

    fun decodeHeader(header: ByteArray): Pair<Int, Int> {
        require(header.size >= HEADER_BYTES) { "IPC header must be at least $HEADER_BYTES bytes" }
        val buffer = ByteBuffer.wrap(header, 0, HEADER_BYTES).order(ByteOrder.LITTLE_ENDIAN)
        val opcode = buffer.int
        val length = buffer.int
        return opcode to length
    }

    fun buildHandshakePayload(clientId: String): String =
        buildJsonObject {
            put("v", 1)
            put("client_id", clientId)
        }.toString()

    fun buildSetActivityPayload(
        pid: Long,
        activity: DiscordActivity?,
        nonce: String = UUID.randomUUID().toString(),
    ): String = buildJsonObject {
        put("cmd", "SET_ACTIVITY")
        put(
            "args",
            buildJsonObject {
                put("pid", pid)
                if (activity == null) {
                    put("activity", JsonNull)
                } else {
                    put("activity", buildActivityJson(activity))
                }
            },
        )
        put("nonce", nonce)
    }.toString()

    fun buildActivityJson(activity: DiscordActivity): JsonObject = buildJsonObject {
        put("details", activity.details)
        put("state", activity.state)

        activity.startTimestampSeconds?.let { start ->
            put(
                "timestamps",
                buildJsonObject {
                    put("start", start)
                },
            )
        }

        put(
            "assets",
            buildJsonObject {
                put("large_image", activity.largeImageKey)
                put("large_text", activity.largeImageText)
                if (!activity.smallImageKey.isNullOrBlank()) {
                    put("small_image", activity.smallImageKey)
                    if (!activity.smallImageText.isNullOrBlank()) {
                        put("small_text", activity.smallImageText)
                    }
                }
            },
        )

        if (activity.buttons.isNotEmpty()) {
            put(
                "buttons",
                buildJsonArray {
                    activity.buttons.take(2).forEach { button ->
                        addJsonObject {
                            put("label", button.label.take(32))
                            put("url", button.url.take(512))
                        }
                    }
                },
            )
        }
    }

    fun discoverWindowsPipePaths(): List<String> =
        (0 until IPC_PIPE_SLOTS).map { slot -> """\\.\pipe\discord-ipc-$slot""" }

    /**
     * Produces ordered candidate Unix domain socket paths covering native Linux/macOS,
     * Flatpak (`app/com.discordapp.Discord*`), and Snap (`snap.discord*`) Discord installs.
     */
    fun discoverUnixSocketPaths(
        env: Map<String, String> = System.getenv(),
        linuxUid: String? = detectLinuxUid(),
    ): List<Path> {
        val baseDirs = linkedSetOf<Path>()

        fun addBaseDir(raw: String?) {
            val cleaned = raw?.trim().orEmpty()
            if (cleaned.isNotEmpty()) {
                runCatching { Paths.get(cleaned) }.getOrNull()?.let(baseDirs::add)
            }
        }

        addBaseDir(env["XDG_RUNTIME_DIR"])
        if (!linuxUid.isNullOrBlank()) {
            addBaseDir("/run/user/$linuxUid")
        }
        addBaseDir(env["TMPDIR"])
        addBaseDir(env["TMP"])
        addBaseDir(env["TEMP"])
        addBaseDir("/tmp")

        val candidates = linkedSetOf<Path>()
        for (base in baseDirs) {
            for (subdir in UNIX_SUBDIRS) {
                val dir = if (subdir.isEmpty()) base else base.resolve(subdir)
                for (slot in 0 until IPC_PIPE_SLOTS) {
                    candidates.add(dir.resolve("discord-ipc-$slot"))
                }
            }
        }
        return candidates.toList()
    }

    private fun detectLinuxUid(): String? {
        val statusFile = Paths.get("/proc/self/status")
        if (!Files.isReadable(statusFile)) return null
        return runCatching {
            Files.readAllLines(statusFile)
                .firstOrNull { it.startsWith("Uid:") }
                ?.removePrefix("Uid:")
                ?.trim()
                ?.split(Regex("\\s+"))
                ?.firstOrNull()
                ?.takeIf { it.all(Char::isDigit) }
        }.getOrNull()
    }
}

class UnixDomainSocketIpcTransport private constructor(
    private val channel: SocketChannel,
) : DiscordIpcTransport {

    override fun writeFrame(opcode: Int, payloadJson: String) {
        val data = DiscordIpcProtocol.encodeFrame(opcode, payloadJson)
        val buffer = ByteBuffer.wrap(data)
        val deadline = System.currentTimeMillis() + DEFAULT_WRITE_TIMEOUT_MS
        while (buffer.hasRemaining()) {
            val written = channel.write(buffer)
            if (written == 0) {
                val remaining = deadline - System.currentTimeMillis()
                if (remaining <= 0L) throw IOException("Timed out writing Discord IPC frame")
                Selector.open().use { selector ->
                    channel.register(selector, SelectionKey.OP_WRITE)
                    if (selector.select(remaining) <= 0) {
                        throw IOException("Timed out waiting to write Discord IPC frame")
                    }
                }
            }
        }
    }

    override fun readFrame(timeoutMs: Long): IpcFrame? {
        val deadline = System.currentTimeMillis() + timeoutMs
        val header = readExact(DiscordIpcProtocol.HEADER_BYTES, deadline, allowInitialTimeout = true)
            ?: return null
        val (opcode, length) = DiscordIpcProtocol.decodeHeader(header)
        if (length < 0 || length > DiscordIpcProtocol.MAX_FRAME_BYTES) {
            throw IOException("Invalid Discord IPC payload length: $length")
        }
        val payloadBytes = if (length == 0) {
            ByteArray(0)
        } else {
            readExact(length, deadline, allowInitialTimeout = false)
                ?: throw IOException("Timed out reading Discord IPC payload")
        }
        return IpcFrame(opcode = opcode, payload = String(payloadBytes, Charsets.UTF_8))
    }

    private fun readExact(size: Int, deadlineMs: Long, allowInitialTimeout: Boolean): ByteArray? {
        val buffer = ByteBuffer.allocate(size)
        while (buffer.hasRemaining()) {
            val read = channel.read(buffer)
            if (read == -1) {
                throw EOFException("Discord IPC socket closed by peer")
            }
            if (read == 0) {
                val remaining = deadlineMs - System.currentTimeMillis()
                if (remaining <= 0L) {
                    return if (allowInitialTimeout && buffer.position() == 0) null else throw IOException("Timed out reading Discord IPC data")
                }
                Selector.open().use { selector ->
                    channel.register(selector, SelectionKey.OP_READ)
                    val selected = selector.select(remaining)
                    if (selected <= 0) {
                        return if (allowInitialTimeout && buffer.position() == 0) null else throw IOException("Timed out reading Discord IPC data")
                    }
                }
            }
        }
        return buffer.array()
    }

    override fun isOpen(): Boolean = channel.isOpen && channel.isConnected

    override fun close() {
        runCatching { channel.close() }
    }

    companion object {
        private const val DEFAULT_WRITE_TIMEOUT_MS = 3_000L

        fun tryConnect(socketPath: Path, timeoutMs: Long): UnixDomainSocketIpcTransport? {
            if (!Files.exists(socketPath)) return null
            val channel = try {
                val unixFamily = StandardProtocolFamily::class.java.enumConstants
                    ?.firstOrNull { it.name == "UNIX" } ?: return null
                val openMethod = SocketChannel::class.java.getMethod(
                    "open",
                    java.net.ProtocolFamily::class.java,
                )
                openMethod.invoke(null, unixFamily) as? SocketChannel ?: return null
            } catch (_: Throwable) {
                return null
            }

            return try {
                channel.configureBlocking(false)
                val udsClass = Class.forName("java.net.UnixDomainSocketAddress")
                val ofMethod = udsClass.getMethod("of", Path::class.java)
                val address = ofMethod.invoke(null, socketPath) as java.net.SocketAddress
                if (!channel.connect(address)) {
                    Selector.open().use { selector ->
                        channel.register(selector, SelectionKey.OP_CONNECT)
                        if (selector.select(timeoutMs) <= 0 || !channel.finishConnect()) {
                            channel.close()
                            return null
                        }
                    }
                }
                UnixDomainSocketIpcTransport(channel)
            } catch (_: Throwable) {
                runCatching { channel.close() }
                null
            }
        }
    }
}

class WindowsNamedPipeIpcTransport private constructor(
    private val pipe: RandomAccessFile,
) : DiscordIpcTransport {

    @Volatile
    private var open: Boolean = true

    override fun writeFrame(opcode: Int, payloadJson: String) {
        if (!open) throw IOException("Discord IPC pipe is closed")
        val packet = DiscordIpcProtocol.encodeFrame(opcode, payloadJson)
        pipe.write(packet)
    }

    override fun readFrame(timeoutMs: Long): IpcFrame? {
        if (!open) throw IOException("Discord IPC pipe is closed")
        val deadline = System.currentTimeMillis() + timeoutMs
        while (open) {
            val available = try {
                pipe.length()
            } catch (_: IOException) {
                // If length() fails on a broken pipe, attempt readFully which surfaces the real IOException.
                -1L
            }
            if (available != 0L) break
            if (System.currentTimeMillis() >= deadline) return null
            try {
                Thread.sleep(POLL_INTERVAL_MS)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                return null
            }
        }
        if (!open) throw IOException("Discord IPC pipe is closed")

        val header = ByteArray(DiscordIpcProtocol.HEADER_BYTES)
        pipe.readFully(header)
        val (opcode, length) = DiscordIpcProtocol.decodeHeader(header)
        if (length < 0 || length > DiscordIpcProtocol.MAX_FRAME_BYTES) {
            throw IOException("Invalid Discord IPC payload length: $length")
        }
        val payloadBytes = ByteArray(length)
        if (length > 0) {
            pipe.readFully(payloadBytes)
        }
        return IpcFrame(opcode = opcode, payload = String(payloadBytes, Charsets.UTF_8))
    }

    override fun isOpen(): Boolean = open

    override fun close() {
        open = false
        runCatching { pipe.close() }
    }

    companion object {
        private const val POLL_INTERVAL_MS = 25L

        fun tryConnect(pipePath: String): WindowsNamedPipeIpcTransport? =
            try {
                WindowsNamedPipeIpcTransport(RandomAccessFile(pipePath, "rw"))
            } catch (_: Throwable) {
                null
            }
    }
}

class PlatformDiscordIpcTransportFactory(
    private val isWindows: Boolean = System.getProperty("os.name").orEmpty().lowercase().contains("win"),
    private val unixSocketPathsProvider: () -> List<Path> = { DiscordIpcProtocol.discoverUnixSocketPaths() },
    private val windowsPipePathsProvider: () -> List<String> = { DiscordIpcProtocol.discoverWindowsPipePaths() },
) : DiscordIpcTransportFactory {

    override fun connect(timeoutMs: Long): DiscordIpcTransport? {
        if (isWindows) {
            for (pipePath in windowsPipePathsProvider()) {
                val transport = WindowsNamedPipeIpcTransport.tryConnect(pipePath)
                if (transport != null) return transport
            }
            return null
        }

        for (socketPath in unixSocketPathsProvider()) {
            val transport = UnixDomainSocketIpcTransport.tryConnect(socketPath, timeoutMs)
            if (transport != null) return transport
        }
        return null
    }
}

/**
 * Stateful Discord IPC v1 client managing handshake, activity updates, ping/pong handling, and clean teardown.
 */
class DiscordIpcClient(
    private val transportFactory: DiscordIpcTransportFactory = PlatformDiscordIpcTransportFactory(),
    private val pidProvider: () -> Long = { ProcessHandle.current().pid() },
    private val ioTimeoutMs: Long = DEFAULT_IO_TIMEOUT_MS,
    private val connectTimeoutMs: Long = DEFAULT_CONNECT_TIMEOUT_MS,
) {
    private val lock = Any()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Volatile
    private var transport: DiscordIpcTransport? = null

    val isConnected: Boolean
        get() = transport?.isOpen() == true

    fun connect(clientId: String): Boolean = synchronized(lock) {
        if (isConnected) return true
        val opened = runCatching { transportFactory.connect(connectTimeoutMs) }.getOrNull()
            ?: return false

        return try {
            opened.writeFrame(
                DiscordIpcProtocol.OP_HANDSHAKE,
                DiscordIpcProtocol.buildHandshakePayload(clientId),
            )
            val response = opened.readFrame(ioTimeoutMs)
            if (response == null || response.opcode != DiscordIpcProtocol.OP_FRAME || isErrorEvent(response.payload)) {
                runCatching { opened.close() }
                false
            } else {
                transport = opened
                true
            }
        } catch (_: Throwable) {
            runCatching { opened.close() }
            false
        }
    }

    fun setActivity(activity: DiscordActivity?): Boolean = synchronized(lock) {
        val current = transport ?: return false
        if (!current.isOpen()) {
            closeInternal()
            return false
        }

        return try {
            val nonce = UUID.randomUUID().toString()
            val payload = DiscordIpcProtocol.buildSetActivityPayload(
                pid = pidProvider(),
                activity = activity,
                nonce = nonce,
            )
            current.writeFrame(DiscordIpcProtocol.OP_FRAME, payload)
            awaitCommandResponse(current, nonce)
        } catch (_: Throwable) {
            closeInternal()
            false
        }
    }

    fun disconnect(clearFirst: Boolean = true) {
        val current = synchronized(lock) {
            val existing = transport
            if (!clearFirst) {
                transport = null
            }
            existing
        } ?: return

        if (clearFirst) {
            synchronized(lock) {
                val active = transport ?: return
                runCatching {
                    val payload = DiscordIpcProtocol.buildSetActivityPayload(
                        pid = pidProvider(),
                        activity = null,
                    )
                    active.writeFrame(DiscordIpcProtocol.OP_FRAME, payload)
                    active.readFrame(CLEAR_ACK_TIMEOUT_MS)
                }
                runCatching { active.writeFrame(DiscordIpcProtocol.OP_CLOSE, "{}") }
                closeInternal()
            }
        } else {
            runCatching { current.writeFrame(DiscordIpcProtocol.OP_CLOSE, "{}") }
            runCatching { current.close() }
        }
    }

    /**
     * Force-closes any active socket/pipe immediately without waiting for locks so app shutdown never hangs.
     */
    fun forceCloseSocket() {
        val current = transport
        transport = null
        runCatching { current?.close() }
    }

    private fun awaitCommandResponse(current: DiscordIpcTransport, expectedNonce: String): Boolean {
        repeat(MAX_FRAMES_PER_COMMAND) {
            val frame = current.readFrame(ioTimeoutMs) ?: run {
                closeInternal()
                return false
            }
            when (frame.opcode) {
                DiscordIpcProtocol.OP_PING -> {
                    current.writeFrame(DiscordIpcProtocol.OP_PONG, frame.payload)
                }

                DiscordIpcProtocol.OP_CLOSE -> {
                    closeInternal()
                    return false
                }

                DiscordIpcProtocol.OP_FRAME -> {
                    val parsed = parseJsonObject(frame.payload)
                    val nonce = parsed?.get("nonce")?.jsonPrimitive?.content
                    if (nonce == null || nonce == expectedNonce) {
                        return !isErrorEvent(frame.payload)
                    }
                }
            }
        }
        return true
    }

    private fun isErrorEvent(payload: String): Boolean {
        val evt = parseJsonObject(payload)?.get("evt")?.jsonPrimitive?.content
        return evt.equals("ERROR", ignoreCase = true)
    }

    private fun parseJsonObject(payload: String): JsonObject? =
        runCatching { json.parseToJsonElement(payload).jsonObject }.getOrNull()

    private fun closeInternal() {
        val current = transport
        transport = null
        runCatching { current?.close() }
    }

    companion object {
        const val DEFAULT_CONNECT_TIMEOUT_MS = 1_500L
        const val DEFAULT_IO_TIMEOUT_MS = 3_000L
        private const val CLEAR_ACK_TIMEOUT_MS = 350L
        private const val MAX_FRAMES_PER_COMMAND = 6
    }
}
