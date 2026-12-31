package com.moddy.moddylauncher.core.platform

import android.content.ComponentName
import android.content.Intent
import android.net.LocalServerSocket
import com.moddy.moddylauncher.android.runtime.AndroidJvmPatcher
import com.moddy.moddylauncher.android.runtime.AndroidLaunchContract
import com.moddy.moddylauncher.android.runtime.AndroidRendererBackend
import com.moddy.moddylauncher.android.runtime.AndroidRuntimeManager
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

actual suspend fun ensurePlatformJavaRuntime(
    majorVersion: String,
    output: (String) -> Unit,
): File? {
    val major = majorVersion.toIntOrNull() ?: 21
    return AndroidRuntimeManager.ensureRuntimeInstalled(major, output)
}

actual suspend fun launchPlatformMinecraft(
    spec: PlatformLaunchSpec,
    output: (String) -> Unit,
): Process {
    val ctx = AndroidContextHolder.requireContext()
    val libJvm = if (spec.jreExecutableOrLib.name == "libjvm.so" && spec.jreExecutableOrLib.exists()) {
        spec.jreExecutableOrLib
    } else {
        AndroidRuntimeManager.resolveLibJvm(spec.jreRootDir)
            ?: error("libjvm.so not found inside ${spec.jreRootDir.absolutePath}")
    }

    val rendererBackend = AndroidRendererBackend.GL4ES
    val patchedJvmArgs = AndroidJvmPatcher.buildAndroidJvmArgs(
        baseJvmArgs = spec.jvmArgs,
        classpath = spec.classpath,
        profileDir = spec.profileDir,
        jreRootDir = spec.jreRootDir,
        rendererBackend = rendererBackend,
    )

    val socketName = "moddy_game_log_${UUID.randomUUID().toString().replace("-", "").take(12)}"
    val process = AndroidGameProcess(
        socketName = socketName,
        instanceId = spec.instanceId,
        output = output,
    )
    process.startLogListener()

    output("[ANDROID-LAUNCH] Runtime: ${libJvm.absolutePath}")
    output("[ANDROID-LAUNCH] MainClass: ${spec.mainClass}")
    output("[ANDROID-LAUNCH] Renderer: ${rendererBackend.id} | Process: :game")

    val intent = Intent().apply {
        component = ComponentName(ctx.packageName, AndroidLaunchContract.GAME_ACTIVITY_CLASS)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        putExtra(AndroidLaunchContract.EXTRA_INSTANCE_ID, spec.instanceId)
        putExtra(AndroidLaunchContract.EXTRA_INSTANCE_NAME, spec.instanceName)
        putExtra(AndroidLaunchContract.EXTRA_VERSION_ID, spec.versionId)
        putExtra(AndroidLaunchContract.EXTRA_MAIN_CLASS, spec.mainClass)
        putExtra(AndroidLaunchContract.EXTRA_LIBJVM_PATH, libJvm.absolutePath)
        putExtra(AndroidLaunchContract.EXTRA_JRE_ROOT, spec.jreRootDir.absolutePath)
        putExtra(AndroidLaunchContract.EXTRA_PROFILE_DIR, spec.profileDir.absolutePath)
        putExtra(AndroidLaunchContract.EXTRA_CLASSPATH, spec.classpath)
        putExtra(AndroidLaunchContract.EXTRA_JVM_ARGS, patchedJvmArgs.toTypedArray())
        putExtra(AndroidLaunchContract.EXTRA_GAME_ARGS, spec.gameArgs.toTypedArray())
        putExtra(AndroidLaunchContract.EXTRA_RENDERER_BACKEND, rendererBackend.id)
        putExtra(AndroidLaunchContract.EXTRA_LOG_SOCKET_NAME, socketName)
    }

    ctx.startActivity(intent)
    output("[PROCESS] GameActivity started in isolated :game process.")
    return process
}

/**
 * [Process] bridge representing the isolated `:game` Android process so [InstanceProcessManager]
 * receives live stdout/stderr logs, tracks running state, and can terminate the game cleanly.
 */
private class AndroidGameProcess(
    private val socketName: String,
    private val instanceId: Int,
    private val output: (String) -> Unit,
) : Process() {

    private val alive = AtomicBoolean(true)
    private val exitCode = AtomicInteger(0)
    private val exitLatch = CountDownLatch(1)
    @Volatile
    private var serverSocket: LocalServerSocket? = null

    fun startLogListener() {
        thread(isDaemon = true, name = "android-game-log-$instanceId") {
            try {
                val server = LocalServerSocket(socketName)
                serverSocket = server
                val client = server.accept()
                client.inputStream.bufferedReader().useLines { lines ->
                    for (line in lines) {
                        if (line.startsWith(AndroidLaunchContract.EXIT_CODE_PREFIX)) {
                            val parsed = line.removePrefix(AndroidLaunchContract.EXIT_CODE_PREFIX)
                                .trim()
                                .toIntOrNull() ?: 0
                            exitCode.set(parsed)
                        } else {
                            output(line)
                        }
                    }
                }
                runCatching { client.close() }
                runCatching { server.close() }
            } catch (e: Exception) {
                if (alive.get()) {
                    output("[ANDROID-IPC] Log stream closed: ${e.message}")
                }
            } finally {
                alive.set(false)
                exitLatch.countDown()
            }
        }
    }

    override fun getOutputStream(): OutputStream = ByteArrayOutputStream()
    override fun getInputStream(): InputStream = ByteArrayInputStream(ByteArray(0))
    override fun getErrorStream(): InputStream = ByteArrayInputStream(ByteArray(0))

    override fun waitFor(): Int {
        exitLatch.await()
        return exitCode.get()
    }

    override fun waitFor(timeout: Long, unit: TimeUnit): Boolean =
        exitLatch.await(timeout, unit)

    override fun exitValue(): Int {
        if (alive.get()) throw IllegalThreadStateException("Android game process still running")
        return exitCode.get()
    }

    override fun isAlive(): Boolean = alive.get()

    override fun destroy() {
        if (!alive.compareAndSet(true, false)) return
        val ctx = AndroidContextHolder.getOrNull()
        if (ctx != null) {
            runCatching {
                val stopIntent = Intent(AndroidLaunchContract.ACTION_STOP_GAME).apply {
                    `package` = ctx.packageName
                    putExtra(AndroidLaunchContract.EXTRA_INSTANCE_ID, instanceId)
                }
                ctx.sendBroadcast(stopIntent)
            }
        }
        runCatching { serverSocket?.close() }
        exitLatch.countDown()
    }

    override fun destroyForcibly(): Process {
        destroy()
        return this
    }
}
