package com.moddy.moddylauncher

import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.di.initKoin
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
    initKoin()

    Window(
        onCloseRequest = ::exitApplication,
        title = AppConfig.APP_NAME,
        state = rememberWindowState(
            width = 1040.dp,
            height = 660.dp,
        ),
        icon = loadWindowIcon(),
    ) {
        window.minimumSize = Dimension(900, 580)
        App(onExitApp = ::exitApplication)
    }
}