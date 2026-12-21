package com.moddy.moddylauncher

import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.di.initKoin
import com.moddy.moddylauncher.presentation.components.epic.WindowFrameController
import java.awt.Dimension
import javax.imageio.ImageIO

private fun loadWindowIcon(): Painter? = runCatching {
    val stream = Thread.currentThread().contextClassLoader?.getResourceAsStream("icon.png")
        ?: ClassLoader.getSystemResourceAsStream("icon.png")
        ?: return null
    stream.use { ImageIO.read(it)?.toComposeImageBitmap()?.let(::BitmapPainter) }
}.getOrNull()

fun main() = application {
    LauncherPaths.initBaseStructure()
    com.moddy.moddylauncher.core.logging.LauncherActivityLogger.info(
        "STARTUP",
        "ModdyLauncher v${AppConfig.APP_VERSION} started on ${System.getProperty("os.name")} (Java ${System.getProperty("java.version")})",
    )
    initKoin()

    val windowState = rememberWindowState(
        width = 1260.dp,
        height = 780.dp,
    )

    Window(
        onCloseRequest = ::exitApplication,
        title = AppConfig.APP_NAME,
        state = windowState,
        undecorated = true,
        resizable = true,
        icon = loadWindowIcon(),
    ) {
        window.minimumSize = Dimension(980, 620)
        val chrome = WindowFrameController(
            isCustomChrome = true,
            isMaximized = windowState.placement == WindowPlacement.Maximized,
            onMinimize = { windowState.isMinimized = true },
            onToggleMaximize = {
                windowState.placement = if (windowState.placement == WindowPlacement.Maximized) {
                    WindowPlacement.Floating
                } else {
                    WindowPlacement.Maximized
                }
            },
            onClose = ::exitApplication,
            draggableArea = { content ->
                WindowDraggableArea {
                    content()
                }
            },
        )
        App(
            windowFrameController = chrome,
            onExitApp = ::exitApplication,
        )
    }
}