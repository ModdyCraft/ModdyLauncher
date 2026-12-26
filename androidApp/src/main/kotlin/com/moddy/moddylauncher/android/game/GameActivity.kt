package com.moddy.moddylauncher.android.game

import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.moddy.moddylauncher.android.controls.AndroidRendererProfile
import com.moddy.moddylauncher.android.controls.GlfwKeyCodes
import com.moddy.moddylauncher.android.controls.TouchControlsConfig
import com.moddy.moddylauncher.android.controls.TouchControlsOverlay
import com.moddy.moddylauncher.android.controls.TouchControlsPreferences
import com.moddy.moddylauncher.android.runtime.AndroidRuntimeDiagnostics
import com.moddy.moddylauncher.android.runtime.AndroidRuntimeRegistry
import com.moddy.moddylauncher.android.runtime.NativeGameBridge
import kotlinx.serialization.json.Json
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * Dedicated full-screen landscape Activity hosting Minecraft's native `SurfaceView`
 * and ModdyLauncher's customizable Compose [TouchControlsOverlay].
 *
 * Lifecycle:
 * 1. Enters sticky-immersive mode (hides status & navigation bars).
 * 2. Binds `SurfaceHolder.Callback` to [NativeGameBridge] (`ANativeWindow_fromSurface`).
 * 3. Runs [AndroidRuntimeRegistry.inspectDiagnostics] and either launches the arm64-v8a JVM
 *    via `NativeGameBridge.launchJvm` or displays an accurate diagnostic banner listing the
 *    exact native runtime artifacts required (while keeping touch controls & input forwarding active).
 * 4. Forwards physical keyboard & mouse events from Android directly into GLFW event codes.
 */
class GameActivity : ComponentActivity() {

    private val json = Json { ignoreUnknownKeys = true }
    private lateinit var touchPrefs: TouchControlsPreferences
    private var activeSession: ActiveGameSession? = null
    private var launchSpec: GameLaunchSpec? = null
    private val jvmStarted = AtomicBoolean(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enterImmersiveMode()

        touchPrefs = TouchControlsPreferences(this)
        val sessionId = intent.getStringExtra(EXTRA_SESSION_ID)
        activeSession = GameSessionRegistry.get(sessionId)
        launchSpec = activeSession?.spec ?: intent.getStringExtra(EXTRA_LAUNCH_SPEC_JSON)?.let { raw ->
            runCatching { json.decodeFromString<GameLaunchSpec>(raw) }.getOrNull()
        }

        activeSession?.finishActivityCallback = {
            runOnUiThread {
                if (!isFinishing) finish()
            }
        }

        val spec = launchSpec
        val diagnostics = AndroidRuntimeRegistry.inspectDiagnostics(
            context = this,
            jreMajorVersion = spec?.jreMajorVersion ?: 21,
            rendererProfile = spec?.rendererProfile ?: AndroidRendererProfile.GL4ES,
        )

        emitInitialDiagnostics(spec, diagnostics)

        setContent {
            var controlsConfig by remember { mutableStateOf(touchPrefs.load()) }
            var showLogsDrawer by remember { mutableStateOf(false) }
            var showDiagnosticsBanner by remember { mutableStateOf(!diagnostics.isReadyForFullJvmExecution) }

            val telemetry by NativeGameBridge.telemetry.collectAsState()
            val sessionLogs by (activeSession?.logs ?: remember { kotlinx.coroutines.flow.MutableStateFlow(emptyList()) })
                .collectAsState()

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
                                        NativeGameBridge.attachSurface(
                                            surface = holder.surface,
                                            width = frame.width().coerceAtLeast(1),
                                            height = frame.height().coerceAtLeast(1),
                                        )
                                        maybeStartNativeJvm(spec, diagnostics)
                                    }

                                    override fun surfaceChanged(
                                        holder: SurfaceHolder,
                                        format: Int,
                                        width: Int,
                                        height: Int,
                                    ) {
                                        NativeGameBridge.resizeSurface(width, height)
                                    }

                                    override fun surfaceDestroyed(holder: SurfaceHolder) {
                                        NativeGameBridge.detachSurface()
                                    }
                                },
                            )
                        }
                    },
                )

                // 2. Transparent Runtime Diagnostics Banner (only shown when external native binaries are missing)
                if (showDiagnosticsBanner) {
                    RuntimeDiagnosticsOverlayCard(
                        spec = spec,
                        diagnostics = diagnostics,
                        telemetrySummary = "${telemetry.lastEventSummary} (${telemetry.totalEventsForwarded} events)",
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
        NativeGameBridge.detachSurface()
        activeSession?.finish(0)
    }

    private fun enterImmersiveMode() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun emitInitialDiagnostics(spec: GameLaunchSpec?, diagnostics: AndroidRuntimeDiagnostics) {
        val session = activeSession ?: return
        session.log("[GAME-ACTIVITY] Surface host initialized (ABI=${diagnostics.deviceAbi})")
        if (spec != null) {
            session.log("[GAME-ACTIVITY] Target: ${spec.instanceName} • MC ${spec.mcVersion} (${spec.loaderName})")
            session.log("[GAME-ACTIVITY] MainClass: ${spec.mainClass}")
            session.log("[GAME-ACTIVITY] Renderer: ${spec.rendererProfile.displayName} | RAM: ${spec.allocatedRamMb} MiB")
        }
        if (diagnostics.missingArtifacts.isNotEmpty()) {
            session.log("[BRIDGE-DIAGNOSTIC] Native runtime artifacts missing for full JVM gameplay:")
            diagnostics.missingArtifacts.forEach { item ->
                session.log("[BRIDGE-DIAGNOSTIC]   • $item")
            }
            session.log("[BRIDGE-DIAGNOSTIC] See ANDROID_EXPERIMENT.md for arm64-v8a JRE/GL4ES/LWJGL setup instructions.")
        }
    }

    private fun maybeStartNativeJvm(spec: GameLaunchSpec?, diagnostics: AndroidRuntimeDiagnostics) {
        if (spec == null || !diagnostics.isReadyForFullJvmExecution) return
        if (!jvmStarted.compareAndSet(false, true)) return

        val rendererPath = diagnostics.rendererLibFile?.absolutePath.orEmpty()
        val nativeLibDir = applicationInfo.nativeLibraryDir
        val libJliPath = diagnostics.libJliFile?.absolutePath ?: spec.libJliPath

        thread(isDaemon = true, name = "moddy-android-jvm") {
            activeSession?.log("[BRIDGE] Initializing native renderer: $rendererPath")
            val bridgeOk = NativeGameBridge.initBridge(rendererPath, nativeLibDir)
            if (!bridgeOk) {
                activeSession?.logError("Failed to initialize OpenGL ES renderer library: $rendererPath")
                return@thread
            }

            activeSession?.log("[BRIDGE] Launching arm64-v8a JVM via JLI_Launch ($libJliPath)...")
            val exitCode = NativeGameBridge.launchJvm(
                libJliPath = libJliPath,
                jvmArgs = spec.jvmArgs.toTypedArray(),
                envVars = spec.envVars,
            )
            activeSession?.log("[BRIDGE] JVM exited with code $exitCode")
            runOnUiThread {
                finishGameSession(exitCode)
            }
        }
    }

    private fun finishGameSession(exitCode: Int) {
        activeSession?.finish(exitCode)
        if (!isFinishing) {
            finish()
        }
    }

    companion object {
        const val EXTRA_SESSION_ID = "moddy_session_id"
        const val EXTRA_LAUNCH_SPEC_JSON = "moddy_launch_spec_json"
    }
}

@Composable
private fun RuntimeDiagnosticsOverlayCard(
    spec: GameLaunchSpec?,
    diagnostics: AndroidRuntimeDiagnostics,
    telemetrySummary: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .widthIn(max = 560.dp)
            .clip(shape)
            .background(Color(0xE610131A))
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
            text = "Native runtime bridge is scaffolded & touch controls are live, but external arm64-v8a runtime binaries are required before Minecraft's JVM can render frames:",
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

        Spacer(Modifier.height(2.dp))
        Text(
            text = "Live Input Telemetry: $telemetrySummary",
            color = Color(0xFF6EE7B7),
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
        )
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
                        line.contains("[ERROR]") || line.contains("[STDERR]") -> Color(0xFFFF8A8A)
                        line.contains("[BRIDGE") -> Color(0xFFFFD166)
                        else -> Color(0xFFD5DFEE)
                    },
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}
