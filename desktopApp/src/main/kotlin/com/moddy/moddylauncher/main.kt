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
import com.moddy.moddylauncher.core.system.PendingFileImportBus
import com.moddy.moddylauncher.core.system.SingleInstanceBridge
import com.moddy.moddylauncher.di.clearSessionCache
import com.moddy.moddylauncher.di.getLauncherSettingsRepository
import com.moddy.moddylauncher.di.initKoin
import com.moddy.moddylauncher.di.shutdownDiscordRpc
import com.moddy.moddylauncher.di.startDiscordRpc
import com.moddy.moddylauncher.presentation.shell.WindowDisplayMode
import com.moddy.moddylauncher.presentation.shell.WindowFrameController
import java.awt.Desktop
import java.awt.Dimension
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import javax.imageio.ImageIO
import javax.swing.SwingUtilities

private fun isPositionVisibleOnAnyScreen(x: Int, y: Int, width: Int, height: Int): Boolean =
    runCatching {
        val screens = GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices
        val rect = Rectangle(x, y, width, height)
        screens.any { device ->
            val bounds = device.defaultConfiguration.bounds
            bounds.intersects(rect) && x >= bounds.x - width + 120 && y >= bounds.y - 40
        }
    }.getOrDefault(false)

private fun loadWindowIcon(): Painter? = runCatching {
    val stream = Thread.currentThread().contextClassLoader?.getResourceAsStream("icon.png")
        ?: ClassLoader.getSystemResourceAsStream("icon.png")
        ?: return null
    stream.use { ImageIO.read(it)?.toComposeImageBitmap()?.let(::BitmapPainter) }
}.getOrNull()

fun main(args: Array<String>) {
    LauncherPaths.initBaseStructure()

    val initialArchive = SingleInstanceBridge.extractArchiveArg(args)
    val singleInstanceBridge = SingleInstanceBridge()
    if (!singleInstanceBridge.tryAcquireOrForward(initialArchive)) {
        com.moddy.moddylauncher.core.logging.LauncherActivityLogger.info(
            "IPC",
            "Forwarded startup request to already-running ModdyLauncher instance (archive=${initialArchive?.name ?: "none"}).",
        )
        return
    }

    if (initialArchive != null) {
        PendingFileImportBus.submit(initialArchive)
    }

    // macOS Finder double-click / "Open With" native handler
    runCatching {
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.APP_OPEN_FILE)) {
            Desktop.getDesktop().setOpenFileHandler { event ->
                event.files
                    ?.firstOrNull { SingleInstanceBridge.isModdyInstanceArchive(it) }
                    ?.let { PendingFileImportBus.submit(it) }
            }
        }
    }

    com.moddy.moddylauncher.core.logging.LauncherActivityLogger.info(
        "STARTUP",
        "ModdyLauncher v${AppConfig.APP_VERSION} started on ${System.getProperty("os.name")} (Java ${System.getProperty("java.version")})",
    )
    // Self-update the bundled autoupdater.jar on disk (safe at startup when autoupdater is not running)
    Thread(
        { com.moddy.moddylauncher.core.updater.AutoUpdaterManager.syncBundledUpdater() },
        "ModdyLauncher-SyncAutoUpdater",
    ).apply {
        isDaemon = true
        start()
    }
    initKoin()
    startDiscordRpc()
    Runtime.getRuntime().addShutdownHook(
        Thread(
            {
                singleInstanceBridge.close()
                shutdownDiscordRpc()
                clearSessionCache()
            },
            "ModdyLauncher-ShutdownHook",
        ),
    )

    val settingsRepository = getLauncherSettingsRepository()
    val savedSettings = settingsRepository?.getSettings()

    application {
        val defaultWidth = (savedSettings?.windowWidth ?: 1260).coerceIn(980, 3840)
        val defaultHeight = (savedSettings?.windowHeight ?: 780).coerceIn(620, 2160)
        val defaultSize = DpSize(defaultWidth.dp, defaultHeight.dp)

        val savedX = savedSettings?.windowX
        val savedY = savedSettings?.windowY
        val hasValidSavedPosition = savedX != null && savedY != null &&
            isPositionVisibleOnAnyScreen(savedX, savedY, defaultWidth, defaultHeight)

        val initialPosition = if (hasValidSavedPosition) {
            WindowPosition.Absolute(savedX.dp, savedY.dp)
        } else {
            WindowPosition.Aligned(Alignment.Center)
        }

        val windowState = rememberWindowState(
            size = defaultSize,
            position = initialPosition,
        )

        var isMaximized by remember { mutableStateOf(savedSettings?.windowMaximized == true) }
        var savedWindowedBounds by remember {
            mutableStateOf(
                if (hasValidSavedPosition) {
                    Rectangle(savedX, savedY, defaultWidth, defaultHeight)
                } else {
                    null
                },
            )
        }

        val persistWindowGeometry: (java.awt.Window?) -> Unit = { awtWindow ->
            val bounds = if (!isMaximized && awtWindow != null && awtWindow.width >= 980 && awtWindow.height >= 620) {
                Rectangle(awtWindow.x, awtWindow.y, awtWindow.width, awtWindow.height)
            } else {
                savedWindowedBounds
            }
            settingsRepository?.updateSettings { current ->
                current.copy(
                    windowX = bounds?.x ?: current.windowX,
                    windowY = bounds?.y ?: current.windowY,
                    windowWidth = bounds?.width?.coerceAtLeast(980) ?: current.windowWidth,
                    windowHeight = bounds?.height?.coerceAtLeast(620) ?: current.windowHeight,
                    windowMaximized = isMaximized,
                )
            }
        }

        var currentAwtWindow: java.awt.Window? = null

        val shutdownAndExit: () -> Unit = {
            persistWindowGeometry(currentAwtWindow)
            singleInstanceBridge.close()
            shutdownDiscordRpc()
            clearSessionCache()
            exitApplication()
        }

        Window(
            onCloseRequest = shutdownAndExit,
            title = AppConfig.APP_NAME,
            state = windowState,
            undecorated = true,
            resizable = true,
            icon = loadWindowIcon(),
        ) {
        currentAwtWindow = window
        window.minimumSize = Dimension(980, 620)

        // Wire single-instance IPC callbacks to focus this window and open forwarded .moddyinst files
        LaunchedEffect(window) {
            singleInstanceBridge.setHandlers(
                onBringToFront = {
                    SwingUtilities.invokeLater {
                        windowState.isMinimized = false
                        if (window.extendedState and Frame.ICONIFIED != 0) {
                            window.extendedState = window.extendedState and Frame.ICONIFIED.inv()
                        }
                        window.isAlwaysOnTop = true
                        window.toFront()
                        window.requestFocus()
                        window.isAlwaysOnTop = false
                    }
                },
                onOpenArchive = { file ->
                    PendingFileImportBus.submit(file)
                },
            )
        }

        // Apply saved maximized state or center on first launch
        LaunchedEffect(Unit) {
            SwingUtilities.invokeLater {
                if (isMaximized) {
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
                    windowState.position = WindowPosition.Absolute(maxBounds.x.dp, maxBounds.y.dp)
                    windowState.size = DpSize(maxBounds.width.dp, maxBounds.height.dp)
                } else if (!hasValidSavedPosition) {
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