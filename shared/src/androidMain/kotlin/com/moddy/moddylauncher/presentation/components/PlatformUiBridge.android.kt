package com.moddy.moddylauncher.presentation.components

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moddy.moddylauncher.core.util.MarkdownToHtmlConverter
import com.moddy.moddylauncher.presentation.theme.L4DTheme

@SuppressLint("SetJavaScriptEnabled")
@Composable
actual fun L4DHtmlWebView(
    bodyHtml: String,
    modifier: Modifier,
) {
    val palette = L4DTheme.colors
    val styledHtml = remember(bodyHtml, palette) {
        MarkdownToHtmlConverter.wrapThemedDocument(
            bodyHtml = bodyHtml,
            backgroundHex = palette.inputBg.toHexRgb(),
            surfaceHex = palette.surfaceElevated.toHexRgb(),
            borderHex = palette.border.toHexRgb(),
            textHex = palette.textPrimary.toHexRgb(),
            mutedHex = palette.textSecondary.toHexRgb(),
            accentHex = palette.accentBright.toHexRgb(),
        )
    }
    val bgArgb = palette.inputBg.toArgb()

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(bgArgb)
                settings.apply {
                    javaScriptEnabled = false
                    loadWithOverviewMode = true
                    useWideViewPort = false
                    builtInZoomControls = false
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        val url = request?.url?.toString()
                        if (!url.isNullOrBlank()) {
                            openUrlInSystemBrowser(url)
                            return true
                        }
                        return false
                    }
                }
            }
        },
        update = { webView ->
            webView.setBackgroundColor(bgArgb)
            val hash = styledHtml.hashCode()
            if (webView.tag != hash) {
                webView.tag = hash
                webView.loadDataWithBaseURL(null, styledHtml, "text/html", "UTF-8", null)
            }
        },
    )
}

@Composable
actual fun PlatformModDetailWindow(
    title: String,
    onCloseRequest: () -> Unit,
    content: @Composable () -> Unit,
) {
    Dialog(
        onDismissRequest = onCloseRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.90f)
                .clip(RoundedCornerShape(12.dp)),
        ) {
            content()
        }
    }
}

actual fun Modifier.onDesktopPointerMove(onMove: (Offset) -> Unit): Modifier = this

actual fun Modifier.onDesktopPointerExit(onExit: () -> Unit): Modifier = this

@Composable
actual fun PlatformBackHandler(
    enabled: Boolean,
    onBack: () -> Unit,
) {
    androidx.activity.compose.BackHandler(enabled = enabled, onBack = onBack)
}

private fun Color.toHexRgb(): String {
    val rgb = toArgb() and 0xFFFFFF
    return String.format("#%06X", rgb)
}
