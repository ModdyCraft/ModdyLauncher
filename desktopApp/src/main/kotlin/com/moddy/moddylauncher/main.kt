package com.moddy.moddylauncher

import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.di.initKoin
import java.awt.Dimension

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
        icon = painterResource("icon.png"),
    ) {
        window.minimumSize = Dimension(900, 580)
        App(onExitApp = ::exitApplication)
    }
}