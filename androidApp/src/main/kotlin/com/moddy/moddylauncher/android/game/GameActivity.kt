package com.moddy.moddylauncher.android.game

import android.app.Application
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.Process as AndroidProcess
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.IntentCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.moddy.moddylauncher.android.controls.AndroidRendererProfile
import com.moddy.moddylauncher.android.controls.GlfwKeyCodes
import com.moddy.moddylauncher.android.controls.TouchControlsOverlay
import com.moddy.moddylauncher.android.controls.TouchControlsPreferences
import com.moddy.moddylauncher.android.runtime.AndroidRuntimeDiagnostics
import com.moddy.moddylauncher.android.runtime.AndroidRuntimeManager
import com.moddy.moddylauncher.android.runtime.AndroidRuntimeRegistry
import com.moddy.moddylauncher.android.runtime.NativeGameBridge
import com.moddy.moddylauncher.android.runtime.RuntimeProvisionProgress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import org.koin.core.context.GlobalContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/**
 * Dedicated full-screen landscape Activity running inside an isolated `android:process=":game"`.
 *
 * Process isolation guarantees:
 * 1. OpenJDK (`JNI_CreateJavaVM`), `libglfw.so`, and lazy render-thread `libgl4es_114.so`
 *    cannot collide with the main launcher process's Compose/Skia HWUI `RenderThread`.
 * 2. Every game launch starts with a fresh OS process so HotSpot's single-JVM-per-process rule
 *    never blocks subsequent launches.
 * 3. Live console output, exit codes, and remote Stop requests cross process boundaries cleanly
 *    over a bidirectional Binder [Messenger].
 */
class GameActivity : ComponentActivity() {

    private val json = Json { ignoreUnknownKeys = true }
    private lateinit var touchPrefs: TouchControlsPreferences
    private var activeSession: ActiveGameSession? = null
    private var launchSpec: GameLaunchSpec? = null
    private var mainProcessMessenger: Messenger? = null
    private var gameControlMessenger: Messenger? = null
    private val localLogs = MutableStateFlow<List<String>>(emptyList())
    private val jvmStarted = AtomicBoolean(false)
    private val exitReported = AtomicBoolean(false)
    private val lastExitCode = AtomicInteger(0)

    @Volatile
    private var currentSurface: Surface? = null

    @Volatile
    private var currentSurfaceW: Int = 0

    @Volatile
    private var currentSurfaceH: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enterImmersiveMode()

        touchPrefs = TouchControlsPreferences(this)
        val sessionId = intent.getStringExtra(EXTRA_SESSION_ID)
        activeSession = GameSessionRegistry.get(sessionId)
        launchSpec = loadLaunchSpec()
        mainProcessMessenger = IntentCompat.getParcelableExtra(
            intent,
            EXTRA_SESSION_MESSENGER,
            Messenger::class.java,
        )

        // Attach reverse control Messenger so the main launcher Stop button can end this :game Activity
        gameControlMessenger = Messenger(
            Handler(Looper.getMainLooper()) { msg ->
                if (msg.what == GameProcessIpc.MSG_STOP_GAME) {
                    emitSessionLog("[GAME-ACTIVITY] Stop requested from launcher.")
                    finishGameSession(exitCode = 0)
                }
                true
            },
        )
        mainProcessMessenger?.let { main ->
            runCatching {
                val attachMsg = Message.obtain(null, GameProcessIpc.MSG_ATTACH_CONTROL).apply {
                    replyTo = gameControlMessenger
                }
                main.send(attachMsg)
            }
        }

        activeSession?.finishActivityCallback = {
            runOnUiThread {
                if (!isFinishing) finish()
            }
        }

        NativeGameBridge.ensureLoaded(this)
        NativeGameBridge.setLogListener { line ->
            emitSessionLog(line)
        }
        NativeGameBridge.setJvmExitListener { code ->
            notifySessionExited(code)
        }

        val initialSpec = launchSpec
        val initialDiagnostics = AndroidRuntimeRegistry.inspectDiagnostics(
            context = this,
            jreMajorVersion = initialSpec?.jreMajorVersion ?: 21,
            rendererProfile = initialSpec?.rendererProfile ?: AndroidRendererProfile.GL4ES,
        )

        emitInitialDiagnostics(initialSpec, initialDiagnostics)

        setContent {
            val scope = rememberCoroutineScope()
            var controlsConfig by remember { mutableStateOf(touchPrefs.load()) }
            var showLogsDrawer by remember { mutableStateOf(false) }
            var diagnostics by remember { mutableStateOf(initialDiagnostics) }
            var showDiagnosticsBanner by remember { mutableStateOf(!initialDiagnostics.isReadyForFullJvmExecution) }
            var provisioningBusy by remember { mutableStateOf(false) }
            var provisioningProgress by remember { mutableStateOf<RuntimeProvisionProgress?>(null) }
            var provisioningError by remember { mutableStateOf<String?>(null) }

            val telemetry by NativeGameBridge.telemetry.collectAsState()
            val cursorGrabbed by NativeGameBridge.cursorGrabbed.collectAsState()
            val sessionLogs by localLogs.collectAsState()

            // Auto-switch between virtual cursor (menus) and camera drag (in-game) when Minecraft toggles cursor grab
            LaunchedEffect(cursorGrabbed) {
                val desiredVirtualCursor = !cursorGrabbed
                if (controlsConfig.virtualMouseMode != desiredVirtualCursor && jvmStarted.get()) {
                    controlsConfig = controlsConfig.copy(virtualMouseMode = desiredVirtualCursor)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
            ) {
                // 1. Underlying Native SurfaceView for OpenGL ES / LWJGL rendering
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        SurfaceView(ctx).apply {
                            keepScreenOn = true
                            holder.addCallback(
                                object : SurfaceHolder.Callback {
                                    override fun surfaceCreated(holder: SurfaceHolder) {
                                        val frame = holder.surfaceFrame
                                        val w = frame.width().coerceAtLeast(1)
                                        val h = frame.height().coerceAtLeast(1)
                                        currentSurface = holder.surface
                                        currentSurfaceW = w
                                        currentSurfaceH = h
                                        NativeGameBridge.attachSurface(holder.surface, w, h)
                                        maybeStartNativeJvm(launchSpec, diagnostics)
                                    }

                                    override fun surfaceChanged(
                                        holder: SurfaceHolder,
                                        format: Int,
                                        width: Int,
                                        height: Int,
                                    ) {
                                        currentSurface = holder.surface
                                        currentSurfaceW = width
                                        currentSurfaceH = height
                                        NativeGameBridge.resizeSurface(width, height)
                                    }

                                    override fun surfaceDestroyed(holder: SurfaceHolder) {
                                        currentSurface = null
                                        NativeGameBridge.detachSurface()
                                    }
                                },
                            )
                        }
                    },
                )

                // 2. Runtime Diagnostics & Real DOWNLOAD RUNTIME Overlay (only when components are missing)
                if (showDiagnosticsBanner) {
                    RuntimeDiagnosticsOverlayCard(
                        spec = launchSpec,
                        diagnostics = diagnostics,
                        provisioningBusy = provisioningBusy,
                        provisioningProgress = provisioningProgress,
                        provisioningError = provisioningError,
                        telemetrySummary = "${telemetry.lastEventSummary} (${telemetry.totalEventsForwarded} events)",
                        onProvisionRuntime = {
                            if (provisioningBusy) return@RuntimeDiagnosticsOverlayCard
                            provisioningBusy = true
                            provisioningError = null
                            provisioningProgress = RuntimeProvisionProgress(
                                stageTitle = "Preparing Android arm64-v8a runtime...",
                                detail = "Checking OpenJDK & LWJGL/GL4ES libraries",
                                fraction = 0f,
                            )
                            scope.launch {
                                val major = launchSpec?.jreMajorVersion ?: 21
                                val profile = launchSpec?.rendererProfile ?: AndroidRendererProfile.GL4ES
                                val result = runCatching {
                                    val runtimeManager = GlobalContext.get().get<AndroidRuntimeManager>()
                                    runtimeManager.provisionFullRuntime(
                                        jreMajorVersion = major,
                                        rendererProfile = profile,
                                        onProgress = { progress -> provisioningProgress = progress },
                                        output = { msg -> emitSessionLog(msg) },
                                    )
                                }

                                // Re-attach SurfaceView if native bridge just loaded
                                NativeGameBridge.ensureLoaded(this@GameActivity)
                                val liveSurface = currentSurface
                                if (liveSurface != null && liveSurface.isValid && NativeGameBridge.isNativeLoaded) {
                                    NativeGameBridge.attachSurface(
                                        liveSurface,
                                        currentSurfaceW.coerceAtLeast(1),
                                        currentSurfaceH.coerceAtLeast(1),
                                    )
                                }

                                val refreshed = AndroidRuntimeRegistry.inspectDiagnostics(
                                    context = this@GameActivity,
                                    jreMajorVersion = major,
                                    rendererProfile = profile,
                                )
                                diagnostics = refreshed
                                provisioningBusy = false

                                if (result.isSuccess && refreshed.isReadyForFullJvmExecution) {
                                    // Refresh launchSpec paths with freshly extracted JRE & runtime libs
                                    val updatedSpec = launchSpec?.let { spec ->
                                        val freshJreRoot = refreshed.jreRootDir
                                        val freshLibJvm = refreshed.libJvmFile?.absolutePath ?: spec.libJvmPath
                                        val freshLibJli = refreshed.libJliFile?.absolutePath ?: spec.libJliPath
                                        val freshRendererPath = refreshed.rendererLibFile?.absolutePath
                                        val freshEnv = spec.envVars.toMutableMap().apply {
                                            put("JAVA_HOME", freshJreRoot.absolutePath)
                                            put("MODDY_NATIVE_LIB_DIR", applicationInfo.nativeLibraryDir)
                                            put("MODDY_RUNTIME_LIBS_DIR", refreshed.lwjglNativeDir.absolutePath)
                                            val mergedLd = listOf(
                                                applicationInfo.nativeLibraryDir,
                                                refreshed.lwjglNativeDir.absolutePath,
                                                File(freshJreRoot, "lib").absolutePath,
                                                File(freshJreRoot, "lib/jli").absolutePath,
                                                File(freshJreRoot, "lib/server").absolutePath,
                                                File(freshJreRoot, "lib/aarch64").absolutePath,
                                                File(freshJreRoot, "lib/aarch64/server").absolutePath,
                                            ).distinct().joinToString(":")
                                            put("LD_LIBRARY_PATH", mergedLd)
                                        }
                                        val refreshedOptions = spec.jvmOptions.map { opt ->
                                            if (freshRendererPath != null && opt.startsWith("-Dorg.lwjgl.opengl.libname=")) {
                                                "-Dorg.lwjgl.opengl.libname=$freshRendererPath"
                                            } else {
                                                opt
                                            }
                                        }
                                        spec.copy(
                                            jreRoot = freshJreRoot.absolutePath,
                                            libJvmPath = freshLibJvm,
                                            libJliPath = freshLibJli,
                                            jvmOptions = refreshedOptions,
                                            envVars = freshEnv,
                                        )
                                    }
                                    if (updatedSpec != null) {
                                        launchSpec = updatedSpec
                                    }
                                    provisioningProgress = RuntimeProvisionProgress(
                                        stageTitle = "Runtime ready!",
                                        detail = "Starting Minecraft...",
                                        fraction = 1f,
                                    )
                                    showDiagnosticsBanner = false
                                    maybeStartNativeJvm(launchSpec, refreshed)
                                } else {
                                    provisioningError = result.exceptionOrNull()?.message
                                        ?: refreshed.missingArtifacts.firstOrNull()
                                        ?: "Runtime setup incomplete. Check network connection and retry."
                                }
                            }
                        },
                        onDismiss = { showDiagnosticsBanner = false },
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 24.dp),
                    )
                }

                // 3. Customizable On-Screen Touch Controls Overlay
                TouchControlsOverlay(
                    config = controlsConfig,
                    onConfigChange = { updated ->
                        val normalized = updated.normalized()
                        controlsConfig = normalized
                        touchPrefs.save(normalized)
                    },
                    onToggleLogs = { showLogsDrawer = !showLogsDrawer },
                    onExitSession = { finishGameSession(exitCode = 0) },
                    modifier = Modifier.fillMaxSize(),
                )

                // 4. Optional Live Session Log & Telemetry Drawer
                if (showLogsDrawer) {
                    LiveGameLogsPanel(
                        logs = sessionLogs,
                        telemetrySummary = "${telemetry.lastEventSummary} | Surface ${telemetry.surfaceWidth}x${telemetry.surfaceHeight}",
                        onClose = { showLogsDrawer = false },
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                    )
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enterImmersiveMode()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val glfwKey = GlfwKeyCodes.fromAndroidKeyCode(event.keyCode)
        if (glfwKey != -1) {
            when (event.action) {
                KeyEvent.ACTION_DOWN -> {
                    NativeGameBridge.sendKeyEvent(glfwKey, pressed = true)
                    val unicode = event.unicodeChar
                    if (unicode > 0) {
                        NativeGameBridge.sendCharEvent(unicode)
                    }
                    return true
                }

                KeyEvent.ACTION_UP -> {
                    NativeGameBridge.sendKeyEvent(glfwKey, pressed = false)
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if ((ev.source and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE) {
            when (ev.actionMasked) {
                MotionEvent.ACTION_HOVER_MOVE, MotionEvent.ACTION_MOVE -> {
                    NativeGameBridge.sendCursorPos(ev.x.toDouble(), ev.y.toDouble())
                    return true
                }

                MotionEvent.ACTION_SCROLL -> {
                    val vScroll = ev.getAxisValue(MotionEvent.AXIS_VSCROLL).toDouble()
                    val hScroll = ev.getAxisValue(MotionEvent.AXIS_HSCROLL).toDouble()
                    NativeGameBridge.sendScroll(hScroll, vScroll)
                    return true
                }
            }
        }
        return super.dispatchGenericMotionEvent(ev)
    }

    override fun onDestroy() {
        super.onDestroy()
        currentSurface = null
        NativeGameBridge.setLogListener(null)
        NativeGameBridge.setJvmExitListener(null)
        NativeGameBridge.detachSurface()
        notifySessionExited(lastExitCode.get())

        // HotSpot only permits one JNI_CreateJavaVM per OS process. Once this isolated :game
        // Activity finishes after launching a JVM, cleanly reap :game (via killProcess, never C exit)
        // so the next Minecraft launch starts with a fresh :game process and zero mutex teardown races.
        if (jvmStarted.get() && isRunningInIsolatedGameProcess()) {
            Handler(Looper.getMainLooper()).postDelayed(
                { AndroidProcess.killProcess(AndroidProcess.myPid()) },
                180L,
            )
        }
    }

    private fun loadLaunchSpec(): GameLaunchSpec? {
        activeSession?.spec?.let { return it }
        intent.getStringExtra(EXTRA_LAUNCH_SPEC_PATH)?.let { path ->
            val file = File(path)
            if (file.exists() && file.isFile) {
                runCatching { json.decodeFromString<GameLaunchSpec>(file.readText()) }
                    .getOrNull()
                    ?.let { return it }
            }
        }
        intent.getStringExtra(EXTRA_LAUNCH_SPEC_JSON)?.let { raw ->
            runCatching { json.decodeFromString<GameLaunchSpec>(raw) }
                .getOrNull()
                ?.let { return it }
        }
        return null
    }

    private fun isRunningInIsolatedGameProcess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Application.getProcessName().endsWith(":game")
        } else {
            true
        }
    }

    private fun emitSessionLog(line: String) {
        activeSession?.log(line)
        localLogs.update { prev ->
            val next = prev + line
            if (next.size > 400) next.takeLast(400) else next
        }
        mainProcessMessenger?.let { main ->
            runCatching {
                val msg = Message.obtain(null, GameProcessIpc.MSG_LOG).apply {
                    data = Bundle().apply { putString(GameProcessIpc.KEY_LINE, line) }
                }
                main.send(msg)
            }
        }
    }

    private fun emitSessionError(line: String) {
        activeSession?.logError(line)
        localLogs.update { prev ->
            val next = prev + "[ERROR] $line"
            if (next.size > 400) next.takeLast(400) else next
        }
        mainProcessMessenger?.let { main ->
            runCatching {
                val msg = Message.obtain(null, GameProcessIpc.MSG_ERROR).apply {
                    data = Bundle().apply { putString(GameProcessIpc.KEY_LINE, line) }
                }
                main.send(msg)
            }
        }
    }

    private fun notifySessionExited(exitCode: Int) {
        lastExitCode.set(exitCode)
        if (!exitReported.compareAndSet(false, true)) return
        activeSession?.finish(exitCode)
        mainProcessMessenger?.let { main ->
            runCatching {
                val msg = Message.obtain(null, GameProcessIpc.MSG_EXITED, exitCode, 0)
                main.send(msg)
            }
        }
    }

    private fun enterImmersiveMode() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun emitInitialDiagnostics(spec: GameLaunchSpec?, diagnostics: AndroidRuntimeDiagnostics) {
        emitSessionLog(
            "[GAME-ACTIVITY] Isolated :game surface host initialized " +
                "(ABI=${diagnostics.deviceAbi}, bridge=${diagnostics.isNativeBridgeLoaded}, glfw=${diagnostics.hasGlfwBridge})",
        )
        if (spec != null) {
            emitSessionLog("[GAME-ACTIVITY] Target: ${spec.instanceName} • MC ${spec.mcVersion} (${spec.loaderName})")
            emitSessionLog("[GAME-ACTIVITY] MainClass: ${spec.mainClass}")
            emitSessionLog("[GAME-ACTIVITY] Renderer: ${spec.rendererProfile.displayName} (deferred render-thread RTLD_LOCAL) | RAM: ${spec.allocatedRamMb} MiB")
        }
        if (diagnostics.missingArtifacts.isNotEmpty()) {
            emitSessionLog("[BRIDGE-DIAGNOSTIC] Missing runtime components:")
            diagnostics.missingArtifacts.forEach { item ->
                emitSessionLog("[BRIDGE-DIAGNOSTIC]   • $item")
            }
        } else {
            emitSessionLog("[GAME-ACTIVITY] All arm64-v8a runtime components verified and ready.")
        }
    }

    private fun maybeStartNativeJvm(spec: GameLaunchSpec?, diagnostics: AndroidRuntimeDiagnostics) {
        if (spec == null || !diagnostics.isReadyForFullJvmExecution) return
        val liveSurface = currentSurface
        if (liveSurface == null || !liveSurface.isValid) {
            emitSessionLog("[BRIDGE] Waiting for valid ANativeWindow before starting JVM...")
            return
        }
        if (!jvmStarted.compareAndSet(false, true)) return

        val rendererPath = diagnostics.rendererLibFile?.absolutePath.orEmpty()
        val nativeLibDir = applicationInfo.nativeLibraryDir
        val libJvmPath = diagnostics.libJvmFile?.absolutePath ?: spec.libJvmPath
        val vmOptions = spec.jvmOptions.ifEmpty {
            listOf("-Djava.class.path=${spec.classpath}")
        }
        val sessionStartMs = System.currentTimeMillis()

        thread(isDaemon = true, name = "moddy-android-jvm") {
            // 1. Guarantee all native temp/extract directories exist before JNI_CreateJavaVM
            AndroidNativeTempDirs.ensureCreated(cacheDir)

            // 2. Ensure native bridge + ANativeWindow are attached BEFORE Minecraft creates its window
            NativeGameBridge.ensureLoaded(this)
            if (!NativeGameBridge.telemetry.value.surfaceAttached && liveSurface.isValid) {
                NativeGameBridge.attachSurface(
                    liveSurface,
                    currentSurfaceW.coerceAtLeast(1),
                    currentSurfaceH.coerceAtLeast(1),
                )
            }
            emitSessionLog(
                "[BRIDGE] ANativeWindow ready (${currentSurfaceW.coerceAtLeast(1)}x${currentSurfaceH.coerceAtLeast(1)}, attached=${NativeGameBridge.telemetry.value.surfaceAttached})",
            )

            // 3. Only preload non-GL native libs (LWJGL/OpenAL/JNA). NEVER preload libgl4es_114.so here!
            val preloaded = NativeGameBridge.preloadRuntimeLibraries(
                runtimeLibsDir = diagnostics.lwjglNativeDir,
            )
            if (preloaded.isNotEmpty()) {
                emitSessionLog("[BRIDGE] Preloaded non-GL native libs: ${preloaded.joinToString(", ")}")
            }

            if (AndroidRuntimeRegistry.requiresSdl3Backend(spec.mcVersion) &&
                AndroidRuntimeRegistry.resolveSdl3Lib(this) == null
            ) {
                emitSessionLog(
                    "[BRIDGE-DIAGNOSTIC] Minecraft ${spec.mcVersion} requires libSDL3.so (LWJGL 3.4.3 SDL3 backend). " +
                        "Only libglfw.so (MC <= 26.2) is bundled; expect SDL3 window creation failure on ${spec.mcVersion} unless arm64-v8a libSDL3.so is provided.",
                )
            }

            emitSessionLog("[BRIDGE] Registering deferred render-thread renderer: $rendererPath")
            val bridgeOk = NativeGameBridge.initBridge(rendererPath, nativeLibDir)
            if (!bridgeOk) {
                emitSessionError("Failed to register OpenGL ES renderer library: $rendererPath")
                jvmStarted.set(false)
                return@thread
            }

            emitSessionLog("[BRIDGE] Launching arm64-v8a JVM purely in-process via JNI_CreateJavaVM ($libJvmPath)...")
            val exitCode = NativeGameBridge.launchJvm(
                libJvmPath = libJvmPath,
                workDir = spec.gameDir,
                mainClass = spec.mainClass,
                jvmOptions = vmOptions.toTypedArray(),
                gameArgs = spec.gameArgs.toTypedArray(),
                envVars = spec.envVars,
                terminateOnExitHook = isRunningInIsolatedGameProcess(),
            )
            MinecraftCrashReportHelper.emitLatestCrashReport(
                profileDir = File(spec.gameDir),
                launchStartedMs = sessionStartMs,
                mcVersion = spec.mcVersion,
            ) { crashLine ->
                emitSessionError(crashLine)
            }
            emitSessionLog("[BRIDGE] JVM exited with code $exitCode")
            runOnUiThread {
                finishGameSession(exitCode)
            }
        }
    }

    private fun finishGameSession(exitCode: Int) {
        notifySessionExited(exitCode)
        if (!isFinishing) {
            finish()
        }
    }

    companion object {
        const val EXTRA_SESSION_ID = "moddy_session_id"
        const val EXTRA_LAUNCH_SPEC_JSON = "moddy_launch_spec_json"
        const val EXTRA_LAUNCH_SPEC_PATH = "moddy_launch_spec_path"
        const val EXTRA_SESSION_MESSENGER = "moddy_session_messenger"
    }
}

@Composable
private fun RuntimeDiagnosticsOverlayCard(
    spec: GameLaunchSpec?,
    diagnostics: AndroidRuntimeDiagnostics,
    provisioningBusy: Boolean,
    provisioningProgress: RuntimeProvisionProgress?,
    provisioningError: String?,
    telemetrySummary: String,
    onProvisionRuntime: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .widthIn(max = 560.dp)
            .clip(shape)
            .background(Color(0xEB10131A))
            .border(1.dp, Color(0xFF33415C), shape)
            .padding(16.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = spec?.let { "${it.instanceName} • MC ${it.mcVersion}" } ?: "Android Game Surface",
                color = Color(0xFFF0F4FA),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "DISMISS",
                color = Color(0xFF6BA3FF),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }

        Text(
            text = "Android arm64-v8a runtime setup required before Minecraft can render:",
            color = Color(0xFF9AA7BD),
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
        )

        diagnostics.missingArtifacts.forEach { item ->
            Text(
                text = "• $item",
                color = Color(0xFFFFD166),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                lineHeight = 15.sp,
            )
        }

        if (provisioningBusy || provisioningProgress != null) {
            val frac = provisioningProgress?.fraction
            if (frac != null) {
                LinearProgressIndicator(
                    progress = { frac.coerceIn(0f, 1f) },
                    color = Color(0xFFFF7719),
                    trackColor = Color(0xFF1F2736),
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                )
            } else if (provisioningBusy) {
                LinearProgressIndicator(
                    color = Color(0xFFFF7719),
                    trackColor = Color(0xFF1F2736),
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                )
            }

            provisioningProgress?.let { p ->
                val pctSuffix = p.fraction?.let { " (${(it * 100).toInt()}%)" }.orEmpty()
                Text(
                    text = "${p.stageTitle}$pctSuffix",
                    color = Color(0xFFF0F4FA),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (p.detail.isNotBlank()) {
                    Text(
                        text = p.detail,
                        color = Color(0xFF9AA7BD),
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
        }

        if (!provisioningError.isNullOrBlank()) {
            Text(
                text = "Error: $provisioningError",
                color = Color(0xFFFF8A8A),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                lineHeight = 15.sp,
            )
        }

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Input: $telemetrySummary",
                color = Color(0xFF6EE7B7),
                fontSize = 10.5.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (provisioningBusy) Color(0xFF3A4458) else Color(0xFFFF7719))
                    .clickable(enabled = !provisioningBusy, onClick = onProvisionRuntime)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = if (provisioningBusy) "DOWNLOADING..." else "DOWNLOAD RUNTIME",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun LiveGameLogsPanel(
    logs: List<String>,
    telemetrySummary: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth(0.88f)
            .height(280.dp)
            .clip(shape)
            .background(Color(0xF00B0E14))
            .border(1.dp, Color(0xFF2B3447), shape)
            .padding(14.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                Text("Game Session Console", color = Color(0xFFF0F4FA), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(telemetrySummary, color = Color(0xFF6EE7B7), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            }
            Text(
                text = "CLOSE",
                color = Color(0xFF6BA3FF),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .clickable(onClick = onClose)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            items(logs) { line ->
                Text(
                    text = line,
                    color = when {
                        line.contains("[ERROR]") ||
                            line.contains("[STDERR]") ||
                            line.contains("[MC-CRASH]") ||
                            line.contains("[HS-ERR]") -> Color(0xFFFF8A8A)
                        line.contains("[BRIDGE") || line.contains("[GLFW") -> Color(0xFFFFD166)
                        else -> Color(0xFFD5DFEE)
                    },
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}
