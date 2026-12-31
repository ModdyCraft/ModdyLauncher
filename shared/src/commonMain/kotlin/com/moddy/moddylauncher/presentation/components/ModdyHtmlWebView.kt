package com.moddy.moddylauncher.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.moddy.moddylauncher.core.platform.PlatformSystemActions

/**
 * Responsive embedded HTML WebView:
 * - Desktop (JVM): Swing JEditorPane inside SwingPanel.
 * - Android: android.webkit.WebView inside AndroidView.
 */
@Composable
expect fun ModdyHtmlWebView(
    bodyHtml: String,
    modifier: Modifier = Modifier,
)

fun openUrlInSystemBrowser(url: String) {
    PlatformSystemActions.openUrl(url)
}
