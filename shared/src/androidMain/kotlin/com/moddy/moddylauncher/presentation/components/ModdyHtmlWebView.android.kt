package com.moddy.moddylauncher.presentation.components

import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import com.moddy.moddylauncher.core.util.MarkdownToHtmlConverter
import com.moddy.moddylauncher.presentation.theme.ModdyTheme

@Composable
actual fun ModdyHtmlWebView(
    bodyHtml: String,
    modifier: Modifier,
) {
    val palette = ModdyTheme.colors
    val bgArgb = remember(palette) { palette.inputBg.toArgb() }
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

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(bgArgb)
                settings.apply {
                    javaScriptEnabled = false
                    loadWithOverviewMode = true
                    useWideViewPort = false
                    domStorageEnabled = false
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): Boolean {
                        val url = request?.url?.toString()
                        if (!url.isNullOrBlank()) {
                            openUrlInSystemBrowser(url)
                        }
                        return true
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

private fun Color.toHexRgb(): String {
    val rgb = toArgb() and 0xFFFFFF
    return String.format("#%06X", rgb)
}
