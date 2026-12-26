package com.moddy.moddylauncher.core.discord

import java.io.EOFException
import java.io.IOException
import java.io.RandomAccessFile
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.ByteBuffer
import java.nio.channels.SelectionKey
import java.nio.channels.Selector
import java.nio.channels.SocketChannel
import java.nio.file.Files
import java.nio.file.Path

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
                SocketChannel.open(StandardProtocolFamily.UNIX)
            } catch (_: Throwable) {
                return null
            }

            return try {
                channel.configureBlocking(false)
                val address = UnixDomainSocketAddress.of(socketPath)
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

actual fun createDefaultDiscordIpcTransportFactory(): DiscordIpcTransportFactory =
    PlatformDiscordIpcTransportFactory()
