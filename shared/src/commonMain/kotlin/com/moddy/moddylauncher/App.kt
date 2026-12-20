package com.moddy.moddylauncher

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.tooling.preview.Preview
import com.moddy.moddylauncher.domain.usecase.ObserveSettingsUseCase
import com.moddy.moddylauncher.presentation.navigation.NavGraph
import com.moddy.moddylauncher.presentation.theme.ModdyL4DTheme
import org.koin.compose.koinInject

@Composable
@Preview
fun App(
    onExitApp: () -> Unit = {},
) {
    val observeSettings: ObserveSettingsUseCase = koinInject()
    val settings by observeSettings().collectAsState()

    ModdyL4DTheme(appTheme = settings.theme) {
        Surface(color = MaterialTheme.colorScheme.background) {
            NavGraph(onExitApp = onExitApp)
        }
    }
}