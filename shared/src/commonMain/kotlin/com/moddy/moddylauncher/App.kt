package com.moddy.moddylauncher

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.tooling.preview.Preview
import com.moddy.moddylauncher.presentation.components.FilePickerHost
import com.moddy.moddylauncher.presentation.navigation.NavGraph
import com.moddy.moddylauncher.presentation.shell.LocalWindowFrameController
import com.moddy.moddylauncher.presentation.shell.WindowFrameController
import com.moddy.moddylauncher.presentation.theme.ModdyActiveTheme

@Composable
@Preview
fun App(
    windowFrameController: WindowFrameController = WindowFrameController(),
    onExitApp: () -> Unit = {},
) {
    CompositionLocalProvider(LocalWindowFrameController provides windowFrameController) {
        ModdyActiveTheme {
            Surface(color = MaterialTheme.colorScheme.background) {
                NavGraph(onExitApp = onExitApp)
                FilePickerHost()
            }
        }
    }
}