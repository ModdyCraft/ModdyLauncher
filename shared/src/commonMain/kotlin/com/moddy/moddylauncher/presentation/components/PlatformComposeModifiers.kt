package com.moddy.moddylauncher.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

/**
 * Multiplatform wrapper for Compose Desktop's `Modifier.onPointerEvent`.
 * On Desktop (JVM), delegates to `androidx.compose.ui.input.pointer.onPointerEvent`.
 * On Android, acts as a no-op since hover/pointer events are desktop-specific.
 */
expect fun Modifier.onPlatformPointerEvent(
    eventType: PointerEventType,
    pass: PointerEventPass = PointerEventPass.Main,
    onEvent: (PointerEvent) -> Unit,
): Modifier

/**
 * Multiplatform wrapper for Compose Desktop's `TooltipArea`.
 * On Desktop (JVM), renders the hover tooltip. On Android, renders [content] directly.
 */
@Composable
expect fun PlatformTooltipArea(
    tooltip: @Composable () -> Unit,
    delayMillis: Int = 200,
    offset: DpOffset = DpOffset(10.dp, 0.dp),
    content: @Composable () -> Unit,
)
