package com.moddy.moddylauncher

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.moddy.moddylauncher.presentation.navigation.NavGraph
import com.moddy.moddylauncher.presentation.theme.ModdyActiveTheme

@Composable
@Preview
fun App(
    onExitApp: () -> Unit = {},
) {
    ModdyActiveTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            NavGraph(onExitApp = onExitApp)
        }
    }
}