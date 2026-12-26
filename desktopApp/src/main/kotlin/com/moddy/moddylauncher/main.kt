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
import com.moddy.moddylauncher.di.shutdownDiscordRpc
import com.moddy.moddylauncher.di.startDiscordRpc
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

fun main() {
    LauncherPaths.initBaseStructure()
    com.moddy.moddylauncher.core.logging.LauncherActivityLogger.info(
        "STARTUP",
        "ModdyLauncher v${AppConfig.APP_VERSION} started on ${System.getProperty("os.name")} (Java ${System.getProperty("java.version")})",
    )
    initKoin()
    startDiscordRpc()
    Runtime.getRuntime().addShutdownHook(
        Thread(
            {
                shutdownDiscordRpc()
            },
            "ModdyLauncher-ShutdownHook",
        ),
    )

    application {
        val shutdownAndExit: () -> Unit = {
            shutdownDiscordRpc()
            exitApplication()
        }

        val defaultSize = DpSize(1260.dp, 780.dp)
        val windowState = rememberWindowState(
            size = defaultSize,
            position = WindowPosition.Aligned(Alignment.Center),
        )

        Window(
            onCloseRequest = shutdownAndExit,
            title = AppConfig.APP_NAME,
            state = windowState,
            undecorated = true,
            resizable = true,
            icon = loadWindowIcon(),
        ) {
        window.minimumSize = Dimension(980, 620)

        var isMaximized by remember { mutableStateOf(false) }
        var savedWindowedBounds by remember { mutableStateOf<Rectangle?>(null) }

        // Ensure initial launch opens centered and record initial windowed bounds
        LaunchedEffect(Unit) {
            SwingUtilities.invokeLater {
                if (!isMaximized) {
                    window.setLocationRelativeTo(null)
                    savedWindowedBounds = Rectangle(window.x, window.y, window.width, window.height)
                }
            }
        }

        // Prevent OS-level WindowPlacement.Maximized / Fullscreen from creating a third state
        LaunchedEffect(windowState.placement) {
            if (windowState.placement != WindowPlacement.Floating) {
                windowState.placement = WindowPlacement.Floating
            }
        }

        val currentDisplayMode = if (isMaximized) {
            WindowDisplayMode.MAXIMIZED
        } else {
            WindowDisplayMode.WINDOWED
        }

        val chrome = WindowFrameController(
            isCustomChrome = true,
            displayMode = currentDisplayMode,
            onMinimize = { windowState.isMinimized = true },
            onCycleDisplayMode = {
                if (!isMaximized) {
                    // Save exact current windowed geometry (x, y, width, height) before maximizing
                    savedWindowedBounds = Rectangle(window.x, window.y, window.width, window.height)

                    // Compute usable screen bounds (respecting OS taskbar/dock)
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

                    isMaximized = true
                    windowState.placement = WindowPlacement.Floating
                    windowState.position = WindowPosition.Absolute(maxBounds.x.dp, maxBounds.y.dp)
                    windowState.size = DpSize(maxBounds.width.dp, maxBounds.height.dp)
                } else {
                    // Restore exact saved windowed width, height, and (x, y) position
                    isMaximized = false
                    windowState.placement = WindowPlacement.Floating
                    val target = savedWindowedBounds
                    if (target != null && target.width >= 980 && target.height >= 620) {
                        windowState.position = WindowPosition.Absolute(target.x.dp, target.y.dp)
                        windowState.size = DpSize(target.width.dp, target.height.dp)
                    } else {
                        windowState.size = defaultSize
                        windowState.position = WindowPosition.Aligned(Alignment.Center)
                    }
                }
            },
            onClose = shutdownAndExit,
            draggableArea = { content ->
                WindowDraggableArea {
                    content()
                }
            },
        )
        App(
            windowFrameController = chrome,
            onExitApp = shutdownAndExit,
        )
        }
    }
}