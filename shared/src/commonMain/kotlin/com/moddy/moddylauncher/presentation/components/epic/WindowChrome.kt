package com.moddy.moddylauncher.presentation.components.epic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

enum class WindowDisplayMode {
    WINDOWED,
    MAXIMIZED,
}

/**
 * Window frame integration allowing custom slim Epic-style top bar controls
 * (minimize, windowed/maximized toggle, close, and draggable window title area)
 * while staying cleanly decoupled from desktopApp's WindowScope.
 */
data class WindowFrameController(
    val isCustomChrome: Boolean = false,
    val displayMode: WindowDisplayMode = WindowDisplayMode.WINDOWED,
    val onMinimize: () -> Unit = {},
    val onCycleDisplayMode: () -> Unit = {},
    val onClose: () -> Unit = {},
    val draggableArea: @Composable (content: @Composable () -> Unit) -> Unit = { it() },
) {
    val isMaximized: Boolean get() = displayMode == WindowDisplayMode.MAXIMIZED
}

val LocalWindowFrameController = staticCompositionLocalOf { WindowFrameController() }
