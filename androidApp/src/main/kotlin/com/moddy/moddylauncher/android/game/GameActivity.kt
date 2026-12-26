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
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import org.koin.core.context.GlobalContext
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * Dedicated full-screen landscape Activity hosting Minecraft's native `SurfaceView`,
 * live JVM stdout/stderr forwarding, automatic runtime provisioning retry, and
 * customizable Compose [TouchControlsOverlay].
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

        NativeGameBridge.setLogListener { line ->
            activeSession?.log(line)
        }

        val spec = launchSpec
        val initialDiagnostics = AndroidRuntimeRegistry.inspectDiagnostics(
            context = this,
            jreMajorVersion = spec?.jreMajorVersion ?: 21,
            rendererProfile = spec?.rendererProfile ?: AndroidRendererProfile.GL4ES,
        )

        emitInitialDiagnostics(spec, initialDiagnostics)

        setContent {
            val scope = rememberCoroutineScope()
            var controlsConfig by remember { mutableStateOf(touchPrefs.load()) }
            var showLogsDrawer by remember { mutableStateOf(false) }
            var diagnostics by remember { mutableStateOf(initialDiagnostics) }
            var showDiagnosticsBanner by remember { mutableStateOf(!initialDiagnostics.isReadyForFullJvmExecution) }
            var provisioningBusy by remember { mutableStateOf(false) }
            var provisioningStatus by remember { mutableStateOf<String?>(null) }

            val telemetry by NativeGameBridge.telemetry.collectAsState()
            val cursorGrabbed by NativeGameBridge.cursorGrabbed.collectAsState()
            val sessionLogs by (activeSession?.logs ?: remember { kotlinx.coroutines.flow.MutableStateFlow(emptyList()) })
                .collectAsState()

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

                // 2. Runtime Diagnostics & One-Tap Auto-Provisioning Banner (only when missing runtime components)
                if (showDiagnosticsBanner) {
                    RuntimeDiagnosticsOverlayCard(
                        spec = spec,
                        diagnostics = diagnostics,
                        provisioningBusy = provisioningBusy,
                        provisioningStatus = provisioningStatus,
                        telemetrySummary = "${telemetry.lastEventSummary} (${telemetry.totalEventsForwarded} events)",
                        onProvisionRuntime = {
                            if (provisioningBusy) return@RuntimeDiagnosticsOverlayCard
                            provisioningBusy = true
                            provisioningStatus = "Provisioning arm64-v8a runtime..."
                            scope.launch {
                                val result = runCatching {
                                    val runtimeManager = GlobalContext.get().get<AndroidRuntimeManager>()
                                    val major = spec?.jreMajorVersion ?: 21
                                    val profile = spec?.rendererProfile ?: AndroidRendererProfile.GL4ES
                                    runtimeManager.downloadAdoptium(major.toString()) { msg ->
                                        provisioningStatus = msg
                                        activeSession?.log(msg)
                                    }
                                    runtimeManager.ensureNativeRuntimeLibraries(profile) { msg ->
                                        provisioningStatus = msg
                                        activeSession?.log(msg)
                                    }
                                }
                                val refreshed = AndroidRuntimeRegistry.inspectDiagnostics(
                                    context = this@GameActivity,
                                    jreMajorVersion = spec?.jreMajorVersion ?: 21,
                                    rendererProfile = spec?.rendererProfile ?: AndroidRendererProfile.GL4ES,
                                )
                                diagnostics = refreshed
                                provisioningBusy = false
                                if (result.isSuccess && refreshed.isReadyForFullJvmExecution) {
                                    provisioningStatus = "Runtime ready! Launching Minecraft..."
                                    showDiagnosticsBanner = false
                                    maybeStartNativeJvm(spec, refreshed)
                                } else {
                                    provisioningStatus = result.exceptionOrNull()?.message
                                        ?: "Some native components are still missing."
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
        NativeGameBridge.setLogListener(null)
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
        session.log("[GAME-ACTIVITY] Surface host initialized (ABI=${diagnostics.deviceAbi}, bridge=${diagnostics.isNativeBridgeLoaded}, glfw=${diagnostics.hasGlfwBridge})")
        if (spec != null) {
            session.log("[GAME-ACTIVITY] Target: ${spec.instanceName} • MC ${spec.mcVersion} (${spec.loaderName})")
            session.log("[GAME-ACTIVITY] MainClass: ${spec.mainClass}")
            session.log("[GAME-ACTIVITY] Renderer: ${spec.rendererProfile.displayName} | RAM: ${spec.allocatedRamMb} MiB")
        }
        if (diagnostics.missingArtifacts.isNotEmpty()) {
            session.log("[BRIDGE-DIAGNOSTIC] Native runtime artifacts missing:")
            diagnostics.missingArtifacts.forEach { item ->
                session.log("[BRIDGE-DIAGNOSTIC]   • $item")
            }
        } else {
            session.log("[GAME-ACTIVITY] All arm64-v8a runtime components verified and ready.")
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
                jvmStarted.set(false)
                return@thread
            }

            activeSession?.log("[BRIDGE] Launching arm64-v8a JVM via JLI_Launch ($libJliPath)...")
            val exitCode = NativeGameBridge.launchJvm(
                libJliPath = libJliPath,
                workDir = spec.gameDir,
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
    provisioningBusy: Boolean,
    provisioningStatus: String?,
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
            text = "Some Android arm64-v8a runtime files are missing before Minecraft can render:",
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

        if (provisioningBusy) {
            LinearProgressIndicator(
                color = Color(0xFFFF7719),
                trackColor = Color(0xFF1F2736),
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
            )
        }

        if (!provisioningStatus.isNullOrBlank()) {
            Text(
                text = provisioningStatus,
                color = Color(0xFFD5DFEE),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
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
                        line.contains("[ERROR]") || line.contains("[STDERR]") -> Color(0xFFFF8A8A)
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
