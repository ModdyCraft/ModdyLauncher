package com.moddy.moddylauncher.presentation.components.epic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Window frame integration allowing custom slim Epic-style top bar controls
 * (minimize, maximize/restore, close, and draggable window title area) while
 * staying cleanly decoupled from desktopApp's WindowScope.
 */
data class WindowFrameController(
    val isCustomChrome: Boolean = false,
    val isMaximized: Boolean = false,
    val onMinimize: () -> Unit = {},
    val onToggleMaximize: () -> Unit = {},
    val onClose: () -> Unit = {},
    val draggableArea: @Composable (content: @Composable () -> Unit) -> Unit = { it() },
)

val LocalWindowFrameController = staticCompositionLocalOf { WindowFrameController() }
