package com.moddy.moddylauncher.presentation.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.unit.DpOffset

@OptIn(ExperimentalComposeUiApi::class)
actual fun Modifier.onPlatformPointerEvent(
    eventType: PointerEventType,
    pass: PointerEventPass,
    onEvent: (PointerEvent) -> Unit,
): Modifier = this.onPointerEvent(eventType = eventType, pass = pass) { event -> onEvent(event) }

@OptIn(ExperimentalFoundationApi::class)
@Composable
actual fun PlatformTooltipArea(
    tooltip: @Composable () -> Unit,
    delayMillis: Int,
    offset: DpOffset,
    content: @Composable () -> Unit,
) {
    TooltipArea(
        tooltip = tooltip,
        delayMillis = delayMillis,
        tooltipPlacement = TooltipPlacement.ComponentRect(
            anchor = Alignment.CenterEnd,
            alignment = Alignment.CenterEnd,
            offset = offset,
        ),
        content = content,
    )
}
