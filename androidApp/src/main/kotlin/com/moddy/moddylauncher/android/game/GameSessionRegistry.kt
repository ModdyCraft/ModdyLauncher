package com.moddy.moddylauncher.android.game

import com.moddy.moddylauncher.android.controls.AndroidRendererProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.OutputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@Serializable
data class GameLaunchSpec(
    val sessionId: String,
    val instanceId: Int,
    val instanceName: String,
    val mcVersion: String,
    val loaderName: String,
    val loaderVersion: String,
    val mainClass: String,
    val gameDir: String,
    val jreRoot: String,
    val libJvmPath: String = "",
    val libJliPath: String = "",
    val jreMajorVersion: Int,
    val classpath: String,
    val jvmOptions: List<String> = emptyList(),
    val jvmArgs: List<String> = emptyList(),
    val gameArgs: List<String> = emptyList(),
    val envVars: Map<String, String>,
    val rendererProfile: AndroidRendererProfile,
    val allocatedRamMb: Int,
    val requestedWidth: Int,
    val requestedHeight: Int,
)

/**
 * Cross-process Binder [android.os.Messenger] protocol between the main launcher process
 * and the isolated `android:process=":game"` hosting [GameActivity].
 */
object GameProcessIpc {
    const val MSG_LOG = 1
    const val MSG_ERROR = 2
    const val MSG_EXITED = 3
    const val MSG_ATTACH_CONTROL = 4
    const val MSG_STOP_GAME = 5

    const val KEY_LINE = "line"
}

/**
 * Ensures all native extraction and temp directories exist before `JNI_CreateJavaVM` starts
 * so JNA, LWJGL, Netty, and Minecraft's crash diagnostics never see `<no such file>`.
 */
data class AndroidNativeTempDirs(
    val tmpDir: java.io.File,
    val jnaTmpDir: java.io.File,
    val lwjglExtractDir: java.io.File,
    val nettyWorkDir: java.io.File,
) {
    companion object {
        fun ensureCreated(cacheDir: java.io.File): AndroidNativeTempDirs {
            val base = cacheDir.apply { mkdirs() }
            return AndroidNativeTempDirs(
                tmpDir = java.io.File(base, "tmp").apply { mkdirs() },
                jnaTmpDir = java.io.File(base, "jna").apply { mkdirs() },
                lwjglExtractDir = java.io.File(base, "lwjgl").apply { mkdirs() },
                nettyWorkDir = java.io.File(base, "netty").apply { mkdirs() },
            )
        }
    }
}

/**
 * Reads the top section of the newest Minecraft crash report (`crash-reports/crash-*.txt`)
 * created during the current session and emits it to the console, along with actionable
 * Android backend diagnostics when `libSDL3.so` / SDL3 or JNA errors are detected.
 */
object MinecraftCrashReportHelper {

    fun emitLatestCrashReport(
        profileDir: java.io.File,
        launchStartedMs: Long,
        mcVersion: String,
        emit: (String) -> Unit,
    ): Boolean {
        val crashDir = java.io.File(profileDir, "crash-reports")
        val latest = crashDir.listFiles()
            ?.filter { f ->
                f.isFile &&
                    f.name.startsWith("crash-") &&
                    f.name.endsWith(".txt") &&
                    f.lastModified() >= launchStartedMs - 2_000L
            }
            ?.maxByOrNull { it.lastModified() }
            ?: return false

        var mentionsSdl3 = false
        var mentionsControlify = false
        var mentionsJna = false

        runCatching {
            emit("[MC-CRASH] === Minecraft Crash Report: ${latest.name} ===")
            var emittedLines = 0
            var stoppedAtDetails = false
            latest.bufferedReader().useLines { lines ->
                for (rawLine in lines) {
                    val line = rawLine.trimEnd()
                    if (line.contains("libSDL3.so", ignoreCase = true) ||
                        line.contains("SDL Platform: ERROR", ignoreCase = true) ||
                        line.contains("org.lwjgl.sdl", ignoreCase = true)
                    ) {
                        mentionsSdl3 = true
                    }
                    if (line.contains("controlify", ignoreCase = true) ||
                        line.contains("sdl-backend", ignoreCase = true)
                    ) {
                        mentionsControlify = true
                    }
                    if (line.contains("com.sun.jna.Native", ignoreCase = true)) {
                        mentionsJna = true
                    }

                    if (!stoppedAtDetails) {
                        if (line.startsWith("-- System Details --") || emittedLines >= 95) {
                            stoppedAtDetails = true
                            continue
                        }
                        emit("[MC-CRASH] $line")
                        emittedLines++
                    }
                }
            }
            emit("[MC-CRASH] === End of Crash Report Header (full file: ${latest.absolutePath}) ===")

            if (mentionsSdl3) {
                if (mentionsControlify) {
                    emit(
                        "[BRIDGE-DIAGNOSTIC] Detected Controlify / SDL3 backend failure (libSDL3.so not found). " +
                            "Disable Controlify's SDL backend or remove Controlify on Android unless arm64-v8a libSDL3.so is installed.",
                    )
                } else {
                    emit(
                        "[BRIDGE-DIAGNOSTIC] Minecraft $mcVersion uses LWJGL 3.4.3's SDL3 backend (libSDL3.so) instead of GLFW. " +
                            "ModdyLauncher Android currently bundles libglfw.so (for Minecraft <= 26.2) and does not yet bundle an Android arm64-v8a libSDL3.so shim. " +
                            "Test Minecraft <= 26.2 (e.g. 1.21.11 or 26.1/26.2) with the bundled GLFW bridge, or place an arm64-v8a libSDL3.so in .ModdyLauncher/android_runtime_libs/arm64-v8a/.",
                    )
                }
            }
            if (mentionsJna) {
                emit(
                    "[BRIDGE-DIAGNOSTIC] JNA native initialization failed. Ensure arm64-v8a libjnidispatch.so is present in .ModdyLauncher/android_runtime_libs/arm64-v8a/ (tap DOWNLOAD RUNTIME if missing).",
                )
            }
        }
        return true
    }
}

/**
 * In-process [Process] adapter representing an active Android `GameActivity` session.
 *
 * Allows ModdyLauncher's shared `InstanceProcessManager` to observe running state,
 * receive live stdout/stderr console lines, track playtime, and terminate the game
 * cleanly without Desktop `ProcessBuilder` assumptions.
 */
class AndroidGameSessionProcess(
    val spec: GameLaunchSpec,
    private val onRequestStop: () -> Unit,
) : Process() {

    private val exitLatch = CountDownLatch(1)
    private val exitCodeValue = AtomicInteger(0)
    private val terminated = AtomicBoolean(false)

    private val stdoutPipeOut = PipedOutputStream()
    private val stdoutPipeIn = PipedInputStream(stdoutPipeOut, 64 * 1024)
    private val stderrPipeOut = PipedOutputStream()
    private val stderrPipeIn = PipedInputStream(stderrPipeOut, 32 * 1024)

    fun emitStdout(line: String) {
        if (terminated.get()) return
        runCatching {
            stdoutPipeOut.write((line + "\n").toByteArray(Charsets.UTF_8))
            stdoutPipeOut.flush()
        }
    }

    fun emitStderr(line: String) {
        if (terminated.get()) return
        runCatching {
            stderrPipeOut.write((line + "\n").toByteArray(Charsets.UTF_8))
            stderrPipeOut.flush()
        }
    }

    fun complete(exitCode: Int) {
        if (!terminated.compareAndSet(false, true)) return
        exitCodeValue.set(exitCode)
        runCatching { stdoutPipeOut.close() }
        runCatching { stderrPipeOut.close() }
        exitLatch.countDown()
    }

    override fun getOutputStream(): OutputStream = OutputStream.nullOutputStream()

    override fun getInputStream(): InputStream = stdoutPipeIn

    override fun getErrorStream(): InputStream = stderrPipeIn

    override fun waitFor(): Int {
        exitLatch.await()
        return exitCodeValue.get()
    }

    override fun waitFor(timeout: Long, unit: TimeUnit): Boolean =
        exitLatch.await(timeout, unit)

    override fun exitValue(): Int {
        if (exitLatch.count > 0) throw IllegalThreadStateException("Android game session is still running")
        return exitCodeValue.get()
    }

    override fun isAlive(): Boolean = exitLatch.count > 0

    override fun destroy() {
        onRequestStop()
        complete(0)
    }

    override fun destroyForcibly(): Process {
        onRequestStop()
        complete(137)
        return this
    }
}

class ActiveGameSession(
    val spec: GameLaunchSpec,
    val process: AndroidGameSessionProcess,
    private val externalLogCallback: (String) -> Unit,
) {
    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs: StateFlow<List<String>> = _logs.asStateFlow()

    @Volatile
    var finishActivityCallback: (() -> Unit)? = null

    fun log(line: String) {
        externalLogCallback(line)
        process.emitStdout(line)
        _logs.update { prev ->
            val next = prev + line
            if (next.size > 400) next.takeLast(400) else next
        }
    }

    fun logError(line: String) {
        externalLogCallback("[STDERR] $line")
        process.emitStderr(line)
        _logs.update { prev ->
            val next = prev + "[ERROR] $line"
            if (next.size > 400) next.takeLast(400) else next
        }
    }

    fun finish(exitCode: Int) {
        process.complete(exitCode)
        GameSessionRegistry.clearIfMatches(spec.sessionId)
    }
}

object GameSessionRegistry {
    @Volatile
    private var activeSession: ActiveGameSession? = null

    fun register(session: ActiveGameSession) {
        activeSession?.finish(0)
        activeSession = session
    }

    fun get(sessionId: String?): ActiveGameSession? {
        val current = activeSession ?: return null
        return if (sessionId == null || current.spec.sessionId == sessionId) current else null
    }

    fun clearIfMatches(sessionId: String) {
        if (activeSession?.spec?.sessionId == sessionId) {
            activeSession = null
        }
    }
}
