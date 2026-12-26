package com.moddy.moddylauncher

import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.di.initKoin
import com.moddy.moddylauncher.presentation.components.epic.WindowDisplayMode
import com.moddy.moddylauncher.presentation.components.epic.WindowFrameController
import java.awt.Dimension
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import javax.imageio.ImageIO
import javax.swing.SwingUtilities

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

    val defaultSize = DpSize(1260.dp, 780.dp)
    val windowState = rememberWindowState(
        size = defaultSize,
        position = WindowPosition.Aligned(Alignment.Center),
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

        var isMaximizedCustom by remember { mutableStateOf(false) }
        var savedBounds by remember { mutableStateOf<Rectangle?>(null) }
        var savedSize by remember { mutableStateOf(defaultSize) }
        var savedPosition by remember { mutableStateOf<WindowPosition>(WindowPosition.Aligned(Alignment.Center)) }

        // Ensure the initial undecorated window opens centered on the primary screen
        LaunchedEffect(Unit) {
            SwingUtilities.invokeLater {
                if (!isMaximizedCustom) {
                    window.setLocationRelativeTo(null)
                    savedBounds = Rectangle(window.bounds)
                }
            }
        }

        val currentDisplayMode = if (isMaximizedCustom || windowState.placement == WindowPlacement.Maximized) {
            WindowDisplayMode.MAXIMIZED
        } else {
            WindowDisplayMode.WINDOWED
        }

        val chrome = WindowFrameController(
            isCustomChrome = true,
            displayMode = currentDisplayMode,
            onMinimize = { windowState.isMinimized = true },
            onCycleDisplayMode = {
                if (currentDisplayMode == WindowDisplayMode.WINDOWED) {
                    // Save current floating bounds before maximizing so restore never jumps or clips
                    savedBounds = Rectangle(window.bounds)
                    savedSize = windowState.size
                    savedPosition = windowState.position

                    // Maximize to OS usable screen bounds (respects taskbar/dock even when undecorated)
                    val maxBounds = runCatching {
                        val gc = window.graphicsConfiguration
                        val screenBounds = gc.bounds
                        val insets = java.awt.Toolkit.getDefaultToolkit().getScreenInsets(gc)
                        Rectangle(
                            screenBounds.x + insets.left,
                            screenBounds.y + insets.top,
                            (screenBounds.width - insets.left - insets.right).coerceAtLeast(980),
                            (screenBounds.height - insets.top - insets.bottom).coerceAtLeast(620),
                        )
                    }.getOrElse {
                        GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
                    }

                    isMaximizedCustom = true
                    windowState.placement = WindowPlacement.Floating
                    SwingUtilities.invokeLater {
                        window.bounds = maxBounds
                    }
                } else {
                    isMaximizedCustom = false
                    windowState.placement = WindowPlacement.Floating
                    val targetBounds = savedBounds
                    if (targetBounds != null && targetBounds.width >= 980 && targetBounds.height >= 620) {
                        windowState.size = savedSize
                        windowState.position = savedPosition
                        SwingUtilities.invokeLater {
                            window.bounds = targetBounds
                        }
                    } else {
                        windowState.size = defaultSize
                        windowState.position = WindowPosition.Aligned(Alignment.Center)
                        SwingUtilities.invokeLater {
                            window.setSize(1260, 780)
                            window.setLocationRelativeTo(null)
                        }
                    }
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