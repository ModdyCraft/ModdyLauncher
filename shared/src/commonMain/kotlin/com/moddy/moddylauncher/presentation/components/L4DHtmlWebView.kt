package com.moddy.moddylauncher.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import com.moddy.moddylauncher.core.platform.platformOpenUrl

/**
 * Multiplatform embedded HTML viewer:
 * - Desktop (`jvmMain`): Swing `JEditorPane` inside `SwingPanel` with responsive image scaling
 * - Android (`androidMain`): Android `WebView` hosted via `AndroidView`
 */
@Composable
expect fun L4DHtmlWebView(
    bodyHtml: String,
    modifier: Modifier = Modifier,
)

/**
 * Multiplatform host for the Mod Detail view:
 * - Desktop (`jvmMain`): resizable `DialogWindow` (880x640)
 * - Android (`androidMain`): responsive near-fullscreen `Dialog`
 */
@Composable
expect fun PlatformModDetailWindow(
    title: String,
    onCloseRequest: () -> Unit,
    content: @Composable () -> Unit,
)

/**
 * Desktop pointer hover tracking modifiers (no-op on touch-first Android).
 */
expect fun Modifier.onDesktopPointerMove(onMove: (Offset) -> Unit): Modifier

expect fun Modifier.onDesktopPointerExit(onExit: () -> Unit): Modifier

/**
 * Multiplatform back gesture / hardware back button handler:
 * - Android (`androidMain`): delegates to `androidx.activity.compose.BackHandler`
 * - Desktop (`jvmMain`): no-op
 */
@Composable
expect fun PlatformBackHandler(
    enabled: Boolean = true,
    onBack: () -> Unit,
)

fun openUrlInSystemBrowser(url: String) {
    platformOpenUrl(url)
}
