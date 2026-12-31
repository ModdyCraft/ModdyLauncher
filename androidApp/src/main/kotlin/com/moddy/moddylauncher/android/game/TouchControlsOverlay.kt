package com.moddy.moddylauncher.android.game

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Interactive Compose touch-controls overlay rendered above the Minecraft `SurfaceView`
 * inside `GameActivity` (`:game` process). Sends real GLFW keycodes and pointer events
 * directly to [NativeMinecraftBridge].
 */
@Composable
fun TouchControlsOverlay(
    statusLabel: String,
    rendererLabel: String,
    onExitRequested: () -> Unit,
) {
    var controlsVisible by remember { mutableStateOf(true) }
    var crouchToggled by remember { mutableStateOf(false) }
    var sprintToggled by remember { mutableStateOf(false) }
    var selectedHotbarSlot by remember { mutableIntStateOf(1) }
    var cursorX by remember { mutableDoubleStateOf(640.0) }
    var cursorY by remember { mutableDoubleStateOf(360.0) }

    Box(modifier = Modifier.fillMaxSize()) {
        // Fullscreen touch-look gesture layer behind the HUD buttons
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        cursorX += dragAmount.x.toDouble()
                        cursorY += dragAmount.y.toDouble()
                        NativeMinecraftBridge.nativeSendCursorPos(cursorX, cursorY)
                    }
                },
        )

        // Top Bar: Pause/Esc, Chat, F3, HUD toggle, Status pill, Force Exit
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp, start = 12.dp, end = 12.dp),
        ) {
            TapKeyChip("ESC", NativeMinecraftBridge.GLFW_KEY_ESCAPE)
            TapKeyChip("CHAT", NativeMinecraftBridge.GLFW_KEY_T)
            TapKeyChip("F3", NativeMinecraftBridge.GLFW_KEY_F3)
            TapKeyChip("F5", NativeMinecraftBridge.GLFW_KEY_F5)
            TogglePill(
                label = if (controlsVisible) "HUD ON" else "HUD OFF",
                active = controlsVisible,
                onClick = { controlsVisible = !controlsVisible },
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x880D1117))
                    .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = "$statusLabel • $rendererLabel",
                    color = Color(0xFFE6EDF3),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            TogglePill(
                label = "EXIT",
                active = false,
                activeColor = Color(0xCCF85149),
                onClick = onExitRequested,
            )
        }

        if (controlsVisible) {
            // Left: Virtual D-Pad (W / A / S / D) + Sprint/Sneak toggles
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 20.dp, bottom = 22.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TogglePill(
                        label = "SPRINT",
                        active = sprintToggled,
                        onClick = {
                            sprintToggled = !sprintToggled
                            NativeMinecraftBridge.nativeSendKey(
                                NativeMinecraftBridge.GLFW_KEY_LEFT_CONTROL,
                                0,
                                if (sprintToggled) NativeMinecraftBridge.GLFW_PRESS else NativeMinecraftBridge.GLFW_RELEASE,
                                0,
                            )
                        },
                    )
                    TogglePill(
                        label = "SNEAK",
                        active = crouchToggled,
                        onClick = {
                            crouchToggled = !crouchToggled
                            NativeMinecraftBridge.nativeSendKey(
                                NativeMinecraftBridge.GLFW_KEY_LEFT_SHIFT,
                                0,
                                if (crouchToggled) NativeMinecraftBridge.GLFW_PRESS else NativeMinecraftBridge.GLFW_RELEASE,
                                0,
                            )
                        },
                    )
                }

                HoldKeyPadButton("W", NativeMinecraftBridge.GLFW_KEY_W, size = 54.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HoldKeyPadButton("A", NativeMinecraftBridge.GLFW_KEY_A, size = 54.dp)
                    HoldKeyPadButton("S", NativeMinecraftBridge.GLFW_KEY_S, size = 54.dp)
                    HoldKeyPadButton("D", NativeMinecraftBridge.GLFW_KEY_D, size = 54.dp)
                }
            }

            // Bottom Center: Hotbar quick slots (1..9) + Inventory (E)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x770D1117))
                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(10.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            ) {
                for (slot in 1..9) {
                    val key = NativeMinecraftBridge.GLFW_KEY_1 + (slot - 1)
                    val isSelected = selectedHotbarSlot == slot
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isSelected) Color(0xAA2F81F7) else Color(0x5521262D))
                            .border(
                                width = 1.dp,
                                color = if (isSelected) Color(0xFF79C0FF) else Color(0x44FFFFFF),
                                shape = RoundedCornerShape(6.dp),
                            )
                            .pointerInput(slot) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    selectedHotbarSlot = slot
                                    NativeMinecraftBridge.nativeSendKey(key, 0, NativeMinecraftBridge.GLFW_PRESS, 0)
                                    waitForUpOrCancellation()
                                    NativeMinecraftBridge.nativeSendKey(key, 0, NativeMinecraftBridge.GLFW_RELEASE, 0)
                                }
                            },
                    ) {
                        Text(
                            text = slot.toString(),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                TapKeyChip("INV", NativeMinecraftBridge.GLFW_KEY_E)
            }

            // Right: Attack (LMB), Use (RMB), Drop (Q), Jump (Space)
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 22.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HoldMouseButton(
                        label = "ATK",
                        mouseButton = NativeMinecraftBridge.GLFW_MOUSE_BUTTON_LEFT,
                        accent = Color(0xBBF85149),
                        size = 62.dp,
                    )
                    HoldMouseButton(
                        label = "USE",
                        mouseButton = NativeMinecraftBridge.GLFW_MOUSE_BUTTON_RIGHT,
                        accent = Color(0xBB2EA043),
                        size = 62.dp,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TapKeyChip("DROP", NativeMinecraftBridge.GLFW_KEY_Q)
                    HoldKeyPadButton(
                        label = "JUMP",
                        glfwKey = NativeMinecraftBridge.GLFW_KEY_SPACE,
                        size = 68.dp,
                        isCircle = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun HoldKeyPadButton(
    label: String,
    glfwKey: Int,
    size: Dp,
    isCircle: Boolean = false,
) {
    var pressed by remember { mutableStateOf(false) }
    val shape = if (isCircle) CircleShape else RoundedCornerShape(12.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(if (pressed) Color(0xCC2F81F7) else Color(0x77161B22))
            .border(1.5.dp, if (pressed) Color(0xFF79C0FF) else Color(0x66FFFFFF), shape)
            .pointerInput(glfwKey) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    NativeMinecraftBridge.nativeSendKey(glfwKey, 0, NativeMinecraftBridge.GLFW_PRESS, 0)
                    waitForUpOrCancellation()
                    pressed = false
                    NativeMinecraftBridge.nativeSendKey(glfwKey, 0, NativeMinecraftBridge.GLFW_RELEASE, 0)
                }
            },
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun HoldMouseButton(
    label: String,
    mouseButton: Int,
    accent: Color,
    size: Dp,
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (pressed) accent else Color(0x77161B22))
            .border(1.5.dp, if (pressed) Color.White else accent, CircleShape)
            .pointerInput(mouseButton) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    NativeMinecraftBridge.nativeSendMouseButton(mouseButton, NativeMinecraftBridge.GLFW_PRESS, 0)
                    waitForUpOrCancellation()
                    pressed = false
                    NativeMinecraftBridge.nativeSendMouseButton(mouseButton, NativeMinecraftBridge.GLFW_RELEASE, 0)
                }
            },
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

@Composable
private fun TapKeyChip(
    label: String,
    glfwKey: Int,
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (pressed) Color(0xCC2F81F7) else Color(0x88161B22))
            .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(8.dp))
            .pointerInput(glfwKey) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    NativeMinecraftBridge.nativeSendKey(glfwKey, 0, NativeMinecraftBridge.GLFW_PRESS, 0)
                    waitForUpOrCancellation()
                    pressed = false
                    NativeMinecraftBridge.nativeSendKey(glfwKey, 0, NativeMinecraftBridge.GLFW_RELEASE, 0)
                }
            }
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun TogglePill(
    label: String,
    active: Boolean,
    activeColor: Color = Color(0xCC2F81F7),
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) activeColor else Color(0x88161B22))
            .border(1.dp, if (active) Color.White else Color(0x55FFFFFF), RoundedCornerShape(8.dp))
            .pointerInput(onClick) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    val up = waitForUpOrCancellation()
                    if (up != null) onClick()
                }
            }
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
