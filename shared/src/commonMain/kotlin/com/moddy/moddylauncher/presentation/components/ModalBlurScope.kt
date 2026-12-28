package com.moddy.moddylauncher.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

@Stable
class ModalBlurState {
    private var activeCount by mutableIntStateOf(0)
    val hasActiveModal: Boolean get() = activeCount > 0

    fun acquire() {
        activeCount++
    }

    fun release() {
        if (activeCount > 0) activeCount--
    }
}

val LocalModalBlurState = staticCompositionLocalOf<ModalBlurState?> { null }

/**
 * Registers an active modal overlay so the root app shell automatically applies
 * backdrop blur (when enabled in Appearance settings) while this modal is open.
 */
@Composable
fun RegisterModalBlur() {
    val state = LocalModalBlurState.current
    DisposableEffect(state) {
        state?.acquire()
        onDispose { state?.release() }
    }
}
