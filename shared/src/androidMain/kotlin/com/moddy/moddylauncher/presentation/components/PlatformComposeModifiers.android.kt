package com.moddy.moddylauncher.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.DpOffset

actual fun Modifier.onPlatformPointerEvent(
    eventType: PointerEventType,
    pass: PointerEventPass,
    onEvent: (PointerEvent) -> Unit,
): Modifier = this

@Composable
actual fun PlatformTooltipArea(
    tooltip: @Composable () -> Unit,
    delayMillis: Int,
    offset: DpOffset,
    content: @Composable () -> Unit,
) {
    content()
}
