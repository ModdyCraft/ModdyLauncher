package com.moddy.moddylauncher.core.system

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.logging.LauncherActivityLogger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.io.RandomAccessFile
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.util.concurrent.atomic.AtomicBoolean

/**
 * In-process reactive bus that delivers `.moddyinst` file open requests
 * (from initial CLI `args`, secondary instance IPC, or macOS Finder open events)
 * to the Compose UI layer.
 */
object PendingFileImportBus {
    private val _pendingArchive = MutableStateFlow<File?>(null)
    val pendingArchive: StateFlow<File?> = _pendingArchive.asStateFlow()

    fun submit(file: File) {
        if (file.exists() && file.isFile) {
            _pendingArchive.value = file.canonicalFile
        }
    }

    fun clear() {
        _pendingArchive.value = null
    }
}

/**
 * Single-Instance coordinator using a per-user `FileLock` + localhost TCP loopback IPC socket.
 *
 * - If another ModdyLauncher instance is already running, forwards any `.moddyinst` file path
 *   (or a `FOCUS` command) to the primary instance so it brings its window to the front and opens
 *   the preloaded Import Instance dialog, then signals the caller to exit cleanly.
 * - If this process is the primary instance, binds a loopback listener thread until [close] is called.
 */
class SingleInstanceBridge(
    private val baseDir: File = LauncherPaths.launcher,
) : AutoCloseable {

    private var lockChannel: FileChannel? = null
    private var fileLock: FileLock? = null
    private var serverSocket: ServerSocket? = null
    private var listenerThread: Thread? = null
    private val closed = AtomicBoolean(false)

    @Volatile
    private var onBringToFront: (() -> Unit)? = null

    @Volatile
    private var onOpenArchive: ((File) -> Unit)? = null

    private val lockFile: File get() = File(baseDir, ".instance.lock")
    private val portFile: File get() = File(baseDir, ".instance.port")

    fun setHandlers(
        onBringToFront: () -> Unit,
        onOpenArchive: (File) -> Unit,
    ) {
        this.onBringToFront = onBringToFront
        this.onOpenArchive = onOpenArchive
    }

    /**
     * Attempts to become the primary instance.
     * Returns `true` if this process is now the primary instance, or `false` if another instance
     * is already running and the request was forwarded to it.
     */
    fun tryAcquireOrForward(incomingArchive: File?): Boolean {
        baseDir.mkdirs()

        val channel = runCatching { RandomAccessFile(lockFile, "rw").channel }.getOrNull()
        val acquired = runCatching { channel?.tryLock() }.getOrNull()

        if (acquired == null) {
            runCatching { channel?.close() }
            val forwarded = forwardToRunningInstance(incomingArchive)
            if (forwarded) {
                return false
            }
            // Stale lock fallback: allow startup if no running instance responded
            LauncherActivityLogger.warn("IPC", "Lock busy but no primary IPC responded; proceeding as standalone instance")
            return true
        }

        lockChannel = channel
        fileLock = acquired

        val server = runCatching {
            ServerSocket(0, 16, InetAddress.getLoopbackAddress())
        }.getOrNull()

        if (server != null) {
            serverSocket = server
            runCatching { portFile.writeText(server.localPort.toString(), Charsets.UTF_8) }
            listenerThread = Thread(
                { listenLoop(server) },
                "ModdyLauncher-SingleInstance-IPC",
            ).apply {
                isDaemon = true
                start()
            }
        }

        return true
    }

    private fun forwardToRunningInstance(incomingArchive: File?): Boolean {
        val port = runCatching {
            portFile.takeIf { it.isFile }?.readText(Charsets.UTF_8)?.trim()?.toIntOrNull()
        }.getOrNull() ?: return false

        return runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(InetAddress.getLoopbackAddress(), port), 1500)
                socket.soTimeout = 1500
                val writer = OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8)
                val payload = if (incomingArchive != null) {
                    "$CMD_OPEN_FILE${incomingArchive.canonicalPath}\n"
                } else {
                    "$CMD_FOCUS\n"
                }
                writer.write(payload)
                writer.flush()
                val ack = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8)).readLine()
                ack == ACK_RESPONSE
            }
        }.getOrDefault(false)
    }

    private fun listenLoop(server: ServerSocket) {
        while (!closed.get() && !server.isClosed) {
            val client = runCatching { server.accept() }.getOrNull() ?: break
            runCatching {
                client.use { sock ->
                    sock.soTimeout = 2000
                    val line = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8)).readLine()
                        ?.trim()
                        .orEmpty()
                    val writer = OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8)
                    writer.write("$ACK_RESPONSE\n")
                    writer.flush()

                    if (line.startsWith(CMD_OPEN_FILE)) {
                        val path = line.removePrefix(CMD_OPEN_FILE).trim()
                        val file = File(path)
                        if (isModdyInstanceArchive(file)) {
                            onOpenArchive?.invoke(file.canonicalFile)
                        }
                        onBringToFront?.invoke()
                    } else if (line == CMD_FOCUS) {
                        onBringToFront?.invoke()
                    }
                }
            }
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        runCatching { serverSocket?.close() }
        runCatching { fileLock?.release() }
        runCatching { lockChannel?.close() }
        runCatching { portFile.delete() }
    }

    companion object {
        private const val CMD_OPEN_FILE = "OPEN_FILE|"
        private const val CMD_FOCUS = "FOCUS"
        private const val ACK_RESPONSE = "MODDY_ACK"

        fun isModdyInstanceArchive(file: File): Boolean =
            file.exists() && file.isFile && file.name.endsWith(FileAssociationManager.EXTENSION, ignoreCase = true)

        /**
         * Extracts the first valid `.moddyinst` file path from CLI arguments.
         */
        fun extractArchiveArg(args: Array<String>): File? =
            args.asSequence()
                .map { it.trim().trim('"') }
                .filter { it.isNotBlank() && !it.startsWith("-") }
                .map(::File)
                .firstOrNull { isModdyInstanceArchive(it) }
                ?.canonicalFile
    }
}
