package com.moddy.moddylauncher.android.controls

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moddy.moddylauncher.android.runtime.NativeGameBridge
import kotlin.math.abs
import kotlin.math.hypot

private val HudSurface = Color(0xFF10131A)
private val HudBorder = Color(0xFF2B3447)
private val HudAccent = Color(0xFF4C8DFF)
private val HudAccentActive = Color(0xFF6BA3FF)
private val HudText = Color(0xFFF0F4FA)
private val HudTextMuted = Color(0xFF9AA7BD)
private val HudDanger = Color(0xFFE05252)

/**
 * Customizable Compose on-screen touch controls overlay for Minecraft Java Edition on Android.
 *
 * Features:
 * - Background full-screen touch drag for Camera Look (mouse-lock mode) or Virtual Mouse Cursor (GUI/menus)
 * - Virtual D-Pad or Analog-style Thumbstick (`W`, `A`, `S`, `D`)
 * - Sprint toggle (`Left Ctrl`), Sneak (`Left Shift` hold/toggle), Jump (`Space`)
 * - Actions: Attack/Break (`LMB`), Use/Place (`RMB`), Drop (`Q`), Inventory (`E`), Pause (`Esc`), Chat (`T`), `F3`, `F5`
 * - Clickable Hotbar (slots `1`–`9`)
 * - Quick Hide/Show toggle + live Customization Settings modal (opacity, button scale, sensitivity, movement style, renderer)
 */
@Composable
fun TouchControlsOverlay(
    config: TouchControlsConfig,
    onConfigChange: (TouchControlsConfig) -> Unit,
    onToggleLogs: () -> Unit,
    onExitSession: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var viewportSize by remember { mutableStateOf(IntSize(1280, 720)) }
    var cursorX by remember { mutableFloatStateOf(640f) }
    var cursorY by remember { mutableFloatStateOf(360f) }
    var sprintActive by remember { mutableStateOf(false) }
    var sneakActive by remember { mutableStateOf(false) }
    var activeHotbarSlot by remember { mutableIntStateOf(0) }
    var showSettingsModal by remember { mutableStateOf(false) }

    // Ensure toggled modifier keys are cleanly released when overlay leaves composition
    DisposableEffect(Unit) {
        onDispose {
            if (sprintActive) NativeGameBridge.sendKeyEvent(GlfwKeyCodes.KEY_LEFT_CONTROL, false)
            if (sneakActive) NativeGameBridge.sendKeyEvent(GlfwKeyCodes.KEY_LEFT_SHIFT, false)
        }
    }

    val scale = config.buttonScale.factor
    val hudAlpha = config.opacity.coerceIn(0.20f, 1.0f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                viewportSize = size
                cursorX = cursorX.coerceIn(0f, size.width.toFloat().coerceAtLeast(1f))
                cursorY = cursorY.coerceIn(0f, size.height.toFloat().coerceAtLeast(1f))
            },
    ) {
        // 1. Full-screen Background Touch Surface (Camera Look OR Virtual Mouse Cursor)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(config.virtualMouseMode, config.cameraSensitivity) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val dx = dragAmount.x * config.cameraSensitivity
                        val dy = dragAmount.y * config.cameraSensitivity
                        if (config.virtualMouseMode) {
                            cursorX = (cursorX + dx).coerceIn(0f, viewportSize.width.toFloat().coerceAtLeast(1f))
                            cursorY = (cursorY + dy).coerceIn(0f, viewportSize.height.toFloat().coerceAtLeast(1f))
                            NativeGameBridge.sendCursorPos(cursorX.toDouble(), cursorY.toDouble())
                        } else {
                            NativeGameBridge.sendCursorDelta(dx.toDouble(), dy.toDouble())
                        }
                    }
                }
                .pointerInput(config.virtualMouseMode) {
                    detectTapGestures(
                        onTap = { tapOffset ->
                            if (config.virtualMouseMode) {
                                cursorX = tapOffset.x.coerceIn(0f, viewportSize.width.toFloat().coerceAtLeast(1f))
                                cursorY = tapOffset.y.coerceIn(0f, viewportSize.height.toFloat().coerceAtLeast(1f))
                                NativeGameBridge.sendCursorPos(cursorX.toDouble(), cursorY.toDouble())
                                NativeGameBridge.sendMouseButton(GlfwKeyCodes.MOUSE_BUTTON_LEFT, true)
                                NativeGameBridge.sendMouseButton(GlfwKeyCodes.MOUSE_BUTTON_LEFT, false)
                            }
                        },
                    )
                },
        )

        // 2. Virtual Mouse Cursor Visual Reticle (when enabled for GUIs / inventories / menus)
        if (config.virtualMouseMode) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val pos = Offset(cursorX, cursorY)
                drawCircle(
                    color = Color.Black.copy(alpha = 0.65f),
                    radius = 11.dp.toPx(),
                    center = pos,
                    style = Stroke(width = 3.dp.toPx()),
                )
                drawCircle(
                    color = Color.White,
                    radius = 9.dp.toPx(),
                    center = pos,
                    style = Stroke(width = 1.8.dp.toPx()),
                )
                drawCircle(
                    color = HudAccentActive,
                    radius = 3.dp.toPx(),
                    center = pos,
                )
            }
        }

        // 3. Minimal Quick-Show Pill when Controls are Hidden
        if (!config.controlsVisible) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .alpha(0.75f),
            ) {
                TopUtilityChip(
                    label = "SHOW HUD",
                    highlighted = true,
                    onClick = { onConfigChange(config.copy(controlsVisible = true)) },
                )
                TopUtilityChip(
                    label = "EXIT",
                    danger = true,
                    onClick = onExitSession,
                )
            }
        }

        // 4. Full On-Screen Controls Layer
        AnimatedVisibility(
            visible = config.controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                // Top Bar: Utility Keys (Esc, T, F3, F5) + Mode Toggles + Settings/Logs/Exit
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .alpha(hudAlpha),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MomentaryKeyChip(label = "ESC", glfwKey = GlfwKeyCodes.KEY_ESCAPE)
                        MomentaryKeyChip(label = "CHAT (T)", glfwKey = GlfwKeyCodes.KEY_T)
                        MomentaryKeyChip(label = "F3", glfwKey = GlfwKeyCodes.KEY_F3)
                        MomentaryKeyChip(label = "F5", glfwKey = GlfwKeyCodes.KEY_F5)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TopUtilityChip(
                            label = if (config.virtualMouseMode) "MOUSE: ON" else "LOOK",
                            highlighted = config.virtualMouseMode,
                            onClick = { onConfigChange(config.copy(virtualMouseMode = !config.virtualMouseMode)) },
                        )
                        TopUtilityChip(
                            label = "LOGS",
                            onClick = onToggleLogs,
                        )
                        TopUtilityChip(
                            label = "HUD",
                            onClick = { showSettingsModal = true },
                        )
                        TopUtilityChip(
                            label = "HIDE",
                            onClick = { onConfigChange(config.copy(controlsVisible = false)) },
                        )
                        TopUtilityChip(
                            label = "EXIT",
                            danger = true,
                            onClick = onExitSession,
                        )
                    }
                }

                // Bottom-Left Cluster: Movement (D-Pad or Thumbstick) + Sprint & Sneak
                Column(
                    verticalArrangement = Arrangement.spacedBy((8 * scale).dp),
                    horizontalAlignment = Alignment.Start,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(bottom = 12.dp, start = 6.dp)
                        .alpha(hudAlpha),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy((8 * scale).dp)) {
                        ToggleKeyButton(
                            label = "SPRINT",
                            active = sprintActive,
                            width = (68 * scale).dp,
                            height = (36 * scale).dp,
                            onToggle = { next ->
                                sprintActive = next
                                NativeGameBridge.sendKeyEvent(GlfwKeyCodes.KEY_LEFT_CONTROL, next)
                            },
                        )

                        if (config.sneakToggleMode) {
                            ToggleKeyButton(
                                label = "SNEAK",
                                active = sneakActive,
                                width = (68 * scale).dp,
                                height = (36 * scale).dp,
                                onToggle = { next ->
                                    sneakActive = next
                                    NativeGameBridge.sendKeyEvent(GlfwKeyCodes.KEY_LEFT_SHIFT, next)
                                },
                            )
                        } else {
                            HoldActionButton(
                                label = "SNEAK",
                                width = (68 * scale).dp,
                                height = (36 * scale).dp,
                                onPressChanged = { pressed ->
                                    sneakActive = pressed
                                    NativeGameBridge.sendKeyEvent(GlfwKeyCodes.KEY_LEFT_SHIFT, pressed)
                                },
                            )
                        }
                    }

                    when (config.movementStyle) {
                        MovementControlStyle.DPAD -> VirtualDPad(scale = scale)
                        MovementControlStyle.THUMBSTICK -> VirtualThumbstick(scale = scale)
                    }
                }

                // Bottom-Center: Interactive Hotbar (Slots 1-9)
                if (config.showHotbar) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 8.dp)
                            .alpha(hudAlpha)
                            .clip(RoundedCornerShape(8.dp))
                            .background(HudSurface.copy(alpha = 0.85f))
                            .border(1.dp, HudBorder, RoundedCornerShape(8.dp))
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                    ) {
                        for (slot in 0 until 9) {
                            val selected = slot == activeHotbarSlot
                            val slotSize = (32 * scale).coerceIn(26f, 42f).dp
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(slotSize)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(if (selected) HudAccent.copy(alpha = 0.35f) else Color.Transparent)
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) HudAccentActive else HudBorder.copy(alpha = 0.7f),
                                        shape = RoundedCornerShape(5.dp),
                                    )
                                    .clickable {
                                        activeHotbarSlot = slot
                                        val key = GlfwKeyCodes.hotbarKey(slot)
                                        NativeGameBridge.sendKeyEvent(key, true)
                                        NativeGameBridge.sendKeyEvent(key, false)
                                    },
                            ) {
                                Text(
                                    text = "${slot + 1}",
                                    color = if (selected) Color.White else HudTextMuted,
                                    fontSize = (11 * scale).coerceIn(9f, 14f).sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }

                // Bottom-Right Cluster: Primary Actions (Attack/Use, Jump, Drop Q, Inventory E)
                Column(
                    verticalArrangement = Arrangement.spacedBy((8 * scale).dp),
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 12.dp, end = 6.dp)
                        .alpha(hudAlpha),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy((8 * scale).dp)) {
                        HoldActionButton(
                            label = "DROP (Q)",
                            width = (68 * scale).dp,
                            height = (36 * scale).dp,
                            onPressChanged = { pressed ->
                                NativeGameBridge.sendKeyEvent(GlfwKeyCodes.KEY_Q, pressed)
                            },
                        )
                        HoldActionButton(
                            label = "INV (E)",
                            width = (68 * scale).dp,
                            height = (36 * scale).dp,
                            onPressChanged = { pressed ->
                                NativeGameBridge.sendKeyEvent(GlfwKeyCodes.KEY_E, pressed)
                            },
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy((10 * scale).dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HoldActionButton(
                            label = "USE\nRMB",
                            width = (64 * scale).dp,
                            height = (64 * scale).dp,
                            isCircular = true,
                            accentHighlight = false,
                            onPressChanged = { pressed ->
                                NativeGameBridge.sendMouseButton(GlfwKeyCodes.MOUSE_BUTTON_RIGHT, pressed)
                            },
                        )
                        HoldActionButton(
                            label = "ATK\nLMB",
                            width = (72 * scale).dp,
                            height = (72 * scale).dp,
                            isCircular = true,
                            accentHighlight = true,
                            onPressChanged = { pressed ->
                                NativeGameBridge.sendMouseButton(GlfwKeyCodes.MOUSE_BUTTON_LEFT, pressed)
                            },
                        )
                    }

                    HoldActionButton(
                        label = "JUMP (SPACE)",
                        width = (146 * scale).dp,
                        height = (44 * scale).dp,
                        accentHighlight = true,
                        onPressChanged = { pressed ->
                            NativeGameBridge.sendKeyEvent(GlfwKeyCodes.KEY_SPACE, pressed)
                        },
                    )
                }
            }
        }
    }

    if (showSettingsModal) {
        TouchControlsSettingsDialog(
            config = config,
            onConfigChange = onConfigChange,
            onDismiss = { showSettingsModal = false },
        )
    }
}

@Composable
private fun VirtualDPad(scale: Float) {
    val cell = (50 * scale).dp
    val gap = (5 * scale).dp
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        HoldActionButton(
            label = "W",
            width = cell,
            height = cell,
            onPressChanged = { NativeGameBridge.sendKeyEvent(GlfwKeyCodes.KEY_W, it) },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            HoldActionButton(
                label = "A",
                width = cell,
                height = cell,
                onPressChanged = { NativeGameBridge.sendKeyEvent(GlfwKeyCodes.KEY_A, it) },
            )
            HoldActionButton(
                label = "S",
                width = cell,
                height = cell,
                onPressChanged = { NativeGameBridge.sendKeyEvent(GlfwKeyCodes.KEY_S, it) },
            )
            HoldActionButton(
                label = "D",
                width = cell,
                height = cell,
                onPressChanged = { NativeGameBridge.sendKeyEvent(GlfwKeyCodes.KEY_D, it) },
            )
        }
    }
}

@Composable
private fun VirtualThumbstick(scale: Float) {
    val padSize = (140 * scale).dp
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var activeDirs by remember { mutableStateOf(emptySet<Int>()) }

    fun updateDirections(next: Set<Int>) {
        val released = activeDirs - next
        val pressed = next - activeDirs
        released.forEach { NativeGameBridge.sendKeyEvent(it, false) }
        pressed.forEach { NativeGameBridge.sendKeyEvent(it, true) }
        activeDirs = next
    }

    DisposableEffect(Unit) {
        onDispose {
            activeDirs.forEach { NativeGameBridge.sendKeyEvent(it, false) }
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(padSize)
            .clip(CircleShape)
            .background(HudSurface.copy(alpha = 0.72f))
            .border(1.5.dp, HudBorder, CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val radius = (size.width / 2f).coerceAtLeast(1f)
                    val maxKnobTravel = radius * 0.62f

                    fun applyPosition(pos: Offset) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val dx = pos.x - cx
                        val dy = pos.y - cy
                        val dist = hypot(dx, dy)
                        val clamped = if (dist > maxKnobTravel && dist > 0f) {
                            Offset(dx / dist * maxKnobTravel, dy / dist * maxKnobTravel)
                        } else {
                            Offset(dx, dy)
                        }
                        knobOffset = clamped

                        val nx = clamped.x / maxKnobTravel
                        val ny = clamped.y / maxKnobTravel
                        val deadzone = 0.25f
                        val dirs = mutableSetOf<Int>()
                        if (ny < -deadzone) dirs += GlfwKeyCodes.KEY_W
                        if (ny > deadzone) dirs += GlfwKeyCodes.KEY_S
                        if (nx < -deadzone) dirs += GlfwKeyCodes.KEY_A
                        if (nx > deadzone) dirs += GlfwKeyCodes.KEY_D
                        updateDirections(dirs)
                    }

                    applyPosition(down.position)
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            break
                        }
                        change.consume()
                        applyPosition(change.position)
                    } while (true)

                    knobOffset = Offset.Zero
                    updateDirections(emptySet())
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val knobCenter = center + knobOffset
            drawCircle(
                color = HudBorder.copy(alpha = 0.45f),
                radius = size.minDimension * 0.28f,
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )
            drawCircle(
                color = if (activeDirs.isNotEmpty()) HudAccent.copy(alpha = 0.78f) else HudTextMuted.copy(alpha = 0.55f),
                radius = size.minDimension * 0.22f,
                center = knobCenter,
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = size.minDimension * 0.22f,
                center = knobCenter,
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }
    }
}

@Composable
private fun HoldActionButton(
    label: String,
    width: Dp,
    height: Dp,
    isCircular: Boolean = false,
    accentHighlight: Boolean = false,
    onPressChanged: (Boolean) -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val shape = if (isCircular) CircleShape else RoundedCornerShape(10.dp)
    val bg = when {
        pressed -> HudAccent.copy(alpha = 0.85f)
        accentHighlight -> HudAccent.copy(alpha = 0.34f)
        else -> HudSurface.copy(alpha = 0.82f)
    }
    val borderColor = when {
        pressed -> Color.White
        accentHighlight -> HudAccentActive
        else -> HudBorder
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = width, height = height)
            .clip(shape)
            .background(bg)
            .border(1.2.dp, borderColor, shape)
            .pointerInput(label) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    pressed = true
                    onPressChanged(true)
                    try {
                        do {
                            val event = awaitPointerEvent()
                            val pointer = event.changes.firstOrNull { it.id == down.id }
                            if (pointer == null || !pointer.pressed) break
                            pointer.consume()
                        } while (true)
                    } finally {
                        pressed = false
                        onPressChanged(false)
                    }
                }
            },
    ) {
        Text(
            text = label,
            color = if (pressed) Color.White else HudText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            textAlign = TextAlign.Center,
            lineHeight = 13.sp,
        )
    }
}

@Composable
private fun ToggleKeyButton(
    label: String,
    active: Boolean,
    width: Dp,
    height: Dp,
    onToggle: (Boolean) -> Unit,
) {
    val shape = RoundedCornerShape(9.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = width, height = height)
            .clip(shape)
            .background(if (active) HudAccent.copy(alpha = 0.78f) else HudSurface.copy(alpha = 0.80f))
            .border(1.2.dp, if (active) Color.White else HudBorder, shape)
            .clickable { onToggle(!active) },
    ) {
        Text(
            text = label,
            color = if (active) Color.White else HudTextMuted,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
        )
    }
}

@Composable
private fun MomentaryKeyChip(
    label: String,
    glfwKey: Int,
) {
    HoldActionButton(
        label = label,
        width = if (label.length > 4) 74.dp else 46.dp,
        height = 34.dp,
        onPressChanged = { pressed ->
            NativeGameBridge.sendKeyEvent(glfwKey, pressed)
        },
    )
}

@Composable
private fun TopUtilityChip(
    label: String,
    highlighted: Boolean = false,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    val bg = when {
        danger -> HudDanger.copy(alpha = 0.24f)
        highlighted -> HudAccent.copy(alpha = 0.36f)
        else -> HudSurface.copy(alpha = 0.85f)
    }
    val border = when {
        danger -> HudDanger.copy(alpha = 0.7f)
        highlighted -> HudAccentActive
        else -> HudBorder
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(34.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
    ) {
        Text(
            text = label,
            color = if (danger) Color(0xFFFFB4B4) else HudText,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
        )
    }
}

@Composable
private fun TouchControlsSettingsDialog(
    config: TouchControlsConfig,
    onConfigChange: (TouchControlsConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .widthIn(min = 320.dp, max = 520.dp)
                .fillMaxWidth(0.88f)
                .clip(shape)
                .background(HudSurface)
                .border(1.dp, HudBorder, shape)
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Text(
                        text = "Touch Controls & Renderer",
                        color = HudText,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Changes save automatically for future sessions",
                        color = HudTextMuted,
                        fontSize = 11.sp,
                    )
                }
                TopUtilityChip(label = "DONE", highlighted = true, onClick = onDismiss)
            }

            HorizontalDivider(color = HudBorder)

            // Opacity Slider
            Column {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Controls Opacity", color = HudText, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    Text("${(config.opacity * 100).toInt()}%", color = HudAccentActive, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                }
                Slider(
                    value = config.opacity,
                    onValueChange = { onConfigChange(config.copy(opacity = it)) },
                    valueRange = 0.20f..1.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = HudAccentActive,
                        activeTrackColor = HudAccent,
                        inactiveTrackColor = HudBorder,
                    ),
                )
            }

            // Camera Sensitivity Slider
            Column {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Camera / Cursor Sensitivity", color = HudText, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    Text("${String.format("%.2f", config.cameraSensitivity)}x", color = HudAccentActive, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                }
                Slider(
                    value = config.cameraSensitivity,
                    onValueChange = { onConfigChange(config.copy(cameraSensitivity = it)) },
                    valueRange = 0.30f..2.50f,
                    colors = SliderDefaults.colors(
                        thumbColor = HudAccentActive,
                        activeTrackColor = HudAccent,
                        inactiveTrackColor = HudBorder,
                    ),
                )
            }

            // Button Size / Scale Selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Button Scale", color = HudText, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ButtonSizeScale.entries.forEach { preset ->
                        val active = preset == config.buttonScale
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) HudAccent.copy(alpha = 0.32f) else Color(0xFF181D27))
                                .border(1.dp, if (active) HudAccentActive else HudBorder, RoundedCornerShape(8.dp))
                                .clickable { onConfigChange(config.copy(buttonScale = preset)) },
                        ) {
                            Text(
                                text = preset.label,
                                color = if (active) Color.White else HudTextMuted,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            // Movement Style Selector (D-Pad vs Thumbstick)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Movement Control", color = HudText, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        MovementControlStyle.DPAD to "D-Pad (WASD)",
                        MovementControlStyle.THUMBSTICK to "Thumbstick",
                    ).forEach { (style, label) ->
                        val active = style == config.movementStyle
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) HudAccent.copy(alpha = 0.32f) else Color(0xFF181D27))
                                .border(1.dp, if (active) HudAccentActive else HudBorder, RoundedCornerShape(8.dp))
                                .clickable { onConfigChange(config.copy(movementStyle = style)) },
                        ) {
                            Text(
                                text = label,
                                color = if (active) Color.White else HudTextMuted,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            // Switches: Sneak Toggle vs Hold, Hotbar visibility
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Sneak Toggle Mode", color = HudText, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (config.sneakToggleMode) "Tap to toggle Shift" else "Hold to sneak",
                        color = HudTextMuted,
                        fontSize = 11.sp,
                    )
                }
                Switch(
                    checked = config.sneakToggleMode,
                    onCheckedChange = { onConfigChange(config.copy(sneakToggleMode = it)) },
                    colors = SwitchDefaults.colors(checkedTrackColor = HudAccent),
                )
            }

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Show On-Screen Hotbar (1–9)", color = HudText, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                Switch(
                    checked = config.showHotbar,
                    onCheckedChange = { onConfigChange(config.copy(showHotbar = it)) },
                    colors = SwitchDefaults.colors(checkedTrackColor = HudAccent),
                )
            }

            // OpenGL ES Renderer Profile (applied on next launch)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("OpenGL ES Renderer Profile (Next Launch)", color = HudText, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                AndroidRendererProfile.entries.forEach { profile ->
                    val active = profile == config.rendererProfile
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) HudAccent.copy(alpha = 0.26f) else Color(0xFF181D27))
                            .border(1.dp, if (active) HudAccentActive else HudBorder, RoundedCornerShape(8.dp))
                            .clickable { onConfigChange(config.copy(rendererProfile = profile)) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = profile.displayName,
                            color = if (active) Color.White else HudTextMuted,
                            fontSize = 11.5.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        )
                        Text(
                            text = profile.libraryFileName,
                            color = HudAccentActive,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }

            // Diagnostic JVM Interpreter Fallback (-Xint, applied on next launch)
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Diagnostic Interpreter Mode (-Xint)",
                        color = HudText,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (config.interpreterFallbackMode) {
                            "JIT disabled (slow, diagnostic fallback for AArch64 crashes)"
                        } else {
                            "Off (default: C1 JIT via -XX:TieredStopAtLevel=1)"
                        },
                        color = HudTextMuted,
                        fontSize = 11.sp,
                    )
                }
                Switch(
                    checked = config.interpreterFallbackMode,
                    onCheckedChange = { onConfigChange(config.copy(interpreterFallbackMode = it)) },
                    colors = SwitchDefaults.colors(checkedTrackColor = HudAccent),
                )
            }

            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth(),
            ) {
                TopUtilityChip(
                    label = "RESET DEFAULTS",
                    onClick = { onConfigChange(TouchControlsConfig()) },
                )
            }
        }
    }
}
