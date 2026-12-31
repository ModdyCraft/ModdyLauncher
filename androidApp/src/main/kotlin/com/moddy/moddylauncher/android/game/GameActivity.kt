package com.moddy.moddylauncher.android.game

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.LocalSocket
import android.net.LocalSocketAddress
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import com.moddy.moddylauncher.android.runtime.AndroidLaunchContract
import com.moddy.moddylauncher.android.runtime.AndroidRendererBackend
import com.moddy.moddylauncher.android.runtime.AndroidRuntimeManager
import java.io.BufferedWriter
import java.io.File
import java.io.OutputStreamWriter
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * Isolated fullscreen game activity running in `android:process=":game"`.
 * Hosts a hardware `SurfaceView` wired to `ANativeWindow` + EGL/GL4ES/Zink-Turnip,
 * embeds OpenJDK ARM64 via `JNI_CreateJavaVM`, and layers Compose [TouchControlsOverlay] on top.
 */
class GameActivity : ComponentActivity(), SurfaceHolder.Callback {

    private var statusText by mutableStateOf("Initializing Surface...")
    private var rendererText by mutableStateOf("gl4es")

    private val jvmStarted = AtomicBoolean(false)
    private var logSocket: LocalSocket? = null
    private var logWriter: BufferedWriter? = null

    private var instanceId: Int = -1
    private var mainClass: String = ""
    private var libJvmPath: String = ""
    private var jreRootPath: String = ""
    private var rendererBackendId: String = AndroidRendererBackend.GL4ES.id
    private var jvmArgs: Array<String> = emptyArray()
    private var gameArgs: Array<String> = emptyArray()

    private val stopReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val targetId = intent?.getIntExtra(AndroidLaunchContract.EXTRA_INSTANCE_ID, -1) ?: -1
            if (targetId == -1 || targetId == instanceId) {
                sendLog("[GAME] Stop signal received from launcher.")
                NativeMinecraftBridge.nativeRequestShutdown()
                finishAndKillProcess(0)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        NativeMinecraftBridge.ensureLoaded()

        instanceId = intent.getIntExtra(AndroidLaunchContract.EXTRA_INSTANCE_ID, -1)
        val instanceName = intent.getStringExtra(AndroidLaunchContract.EXTRA_INSTANCE_NAME).orEmpty()
        val versionId = intent.getStringExtra(AndroidLaunchContract.EXTRA_VERSION_ID).orEmpty()
        mainClass = intent.getStringExtra(AndroidLaunchContract.EXTRA_MAIN_CLASS).orEmpty()
        libJvmPath = intent.getStringExtra(AndroidLaunchContract.EXTRA_LIBJVM_PATH).orEmpty()
        jreRootPath = intent.getStringExtra(AndroidLaunchContract.EXTRA_JRE_ROOT).orEmpty()
        rendererBackendId = intent.getStringExtra(AndroidLaunchContract.EXTRA_RENDERER_BACKEND)
            ?: AndroidRendererBackend.GL4ES.id
        jvmArgs = intent.getStringArrayExtra(AndroidLaunchContract.EXTRA_JVM_ARGS) ?: emptyArray()
        gameArgs = intent.getStringArrayExtra(AndroidLaunchContract.EXTRA_GAME_ARGS) ?: emptyArray()
        val logSocketName = intent.getStringExtra(AndroidLaunchContract.EXTRA_LOG_SOCKET_NAME)

        connectLogSocket(logSocketName)
        registerStopReceiver()

        statusText = "$instanceName ($versionId)"
        val backend = AndroidRendererBackend.entries.firstOrNull { it.id == rendererBackendId }
            ?: AndroidRendererBackend.GL4ES
        val customRendererLib = AndroidRuntimeManager.resolveRendererLibrary(backend)
        NativeMinecraftBridge.nativeConfigureRenderer(
            backendId = backend.id,
            customLibPath = if (customRendererLib.exists()) customRendererLib.absolutePath else "",
        )
        rendererText = NativeMinecraftBridge.nativeGetActiveRenderer()

        val openAlLib = AndroidRuntimeManager.resolveOpenAlLibrary()
        val audioLoaded = NativeMinecraftBridge.nativeInitAudio(
            if (openAlLib.exists()) openAlLib.absolutePath else "",
        )
        sendLog("[ANDROID-NATIVE] Renderer=$rendererText | OpenAL=${if (audioLoaded) "loaded" else "fallback/muted"}")

        val rootContainer = FrameLayout(this)

        val surfaceView = SurfaceView(this).apply {
            holder.addCallback(this@GameActivity)
            keepScreenOn = true
        }
        rootContainer.addView(
            surfaceView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        val overlayView = ComposeView(this).apply {
            setContent {
                TouchControlsOverlay(
                    statusLabel = statusText,
                    rendererLabel = rendererText,
                    onExitRequested = {
                        NativeMinecraftBridge.nativeRequestShutdown()
                        finishAndKillProcess(0)
                    },
                )
            }
        }
        rootContainer.addView(
            overlayView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        setContentView(rootContainer)
        enableImmersiveFullscreen()
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        val frame = holder.surfaceFrame
        val ok = NativeMinecraftBridge.nativeSetSurface(
            holder.surface,
            frame.width().coerceAtLeast(1),
            frame.height().coerceAtLeast(1),
        )
        sendLog("[ANDROID-SURFACE] Surface created (${frame.width()}x${frame.height()}, egl=$ok)")
        if (ok && jvmStarted.compareAndSet(false, true)) {
            startMinecraftJvmThread()
        }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        NativeMinecraftBridge.nativeSetSurface(holder.surface, width, height)
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        NativeMinecraftBridge.nativeDestroySurface()
    }

    private fun startMinecraftJvmThread() {
        thread(isDaemon = false, name = "mc-android-jvm") {
            sendLog("[ANDROID-JVM] Starting OpenJDK ARM64 via JNI_CreateJavaVM...")
            val jliPath = AndroidRuntimeManager.resolveLibJli(File(jreRootPath))?.absolutePath.orEmpty()
            val exitCode = runCatching {
                NativeMinecraftBridge.nativeLaunchJvm(
                    libJvmPath = libJvmPath,
                    libJliPath = jliPath,
                    mainClass = mainClass,
                    jvmArgs = jvmArgs,
                    gameArgs = gameArgs,
                )
            }.getOrElse { err ->
                sendLog("[ERROR] Native JVM launch crashed: ${err.message}")
                -1
            }
            sendLog("[ANDROID-JVM] Minecraft exited with code $exitCode")
            finishAndKillProcess(exitCode)
        }
    }

    private fun connectLogSocket(socketName: String?) {
        if (socketName.isNullOrBlank()) return
        thread(isDaemon = true, name = "game-log-connect") {
            runCatching {
                val sock = LocalSocket()
                sock.connect(LocalSocketAddress(socketName))
                logSocket = sock
                logWriter = BufferedWriter(OutputStreamWriter(sock.outputStream, Charsets.UTF_8))
            }
        }
    }

    @Synchronized
    private fun sendLog(line: String) {
        runCatching {
            logWriter?.apply {
                write(line)
                newLine()
                flush()
            }
        }
    }

    private fun registerStopReceiver() {
        val filter = IntentFilter(AndroidLaunchContract.ACTION_STOP_GAME)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(stopReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(stopReceiver, filter)
        }
    }

    private fun enableImmersiveFullscreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.let { controller ->
                controller.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                controller.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                    View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                )
        }
    }

    private fun finishAndKillProcess(exitCode: Int) {
        sendLog("${AndroidLaunchContract.EXIT_CODE_PREFIX}$exitCode")
        runCatching { logWriter?.close() }
        runCatching { logSocket?.close() }
        runOnUiThread { finish() }
        // Terminate only the isolated :game process so the main launcher stays completely unaffected.
        Process.killProcess(Process.myPid())
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(stopReceiver) }
        NativeMinecraftBridge.nativeDestroySurface()
        super.onDestroy()
    }
}
