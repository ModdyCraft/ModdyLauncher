package com.moddy.moddylauncher

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import com.moddy.moddylauncher.domain.repository.AddonRepository
import com.moddy.moddylauncher.domain.repository.TranslationRepository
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
    val addonRepository: AddonRepository = koinInject()
    val translationRepository: TranslationRepository = koinInject()

    val settings by observeSettings().collectAsState()
    val addons by addonRepository.observeAddons().collectAsState()
    val catalog by translationRepository.observeCatalog().collectAsState()

    val appearance = remember(settings, addons) {
        addonRepository.resolveAppearance(settings)
    }

    ModdyL4DTheme(
        appTheme = settings.theme,
        paletteOverride = appearance.palette,
        visualStyle = appearance.style,
        strings = catalog,
    ) {
        Surface(color = MaterialTheme.colorScheme.background) {
            NavGraph(onExitApp = onExitApp)
        }
    }
}