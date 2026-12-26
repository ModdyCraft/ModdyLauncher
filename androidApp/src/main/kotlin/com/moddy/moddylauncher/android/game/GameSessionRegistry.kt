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
