package com.moddy.moddylauncher.core.discord

import com.moddy.moddylauncher.core.platform.platformCurrentProcessId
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
import java.nio.ByteBuffer
import java.nio.ByteOrder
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

/**
 * Stateful Discord IPC v1 client managing handshake, activity updates, ping/pong handling, and clean teardown.
 */
class DiscordIpcClient(
    private val transportFactory: DiscordIpcTransportFactory = createDefaultDiscordIpcTransportFactory(),
    private val pidProvider: () -> Long = { platformCurrentProcessId() },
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
