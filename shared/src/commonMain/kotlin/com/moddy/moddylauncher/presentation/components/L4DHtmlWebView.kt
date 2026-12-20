package com.moddy.moddylauncher.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.moddy.moddylauncher.core.util.MarkdownToHtmlConverter
import com.moddy.moddylauncher.presentation.theme.L4DTheme
import java.awt.Desktop
import java.awt.Dimension
import java.net.URI
import java.net.URL
import javax.swing.BorderFactory
import javax.swing.JButton
import javax.swing.JEditorPane
import javax.swing.JScrollPane
import javax.swing.ScrollPaneConstants
import javax.swing.SwingUtilities
import javax.swing.event.HyperlinkEvent
import javax.swing.plaf.basic.BasicScrollBarUI

/**
 * Simple lightweight embedded HTML WebView powered by Swing's JEditorPane inside Compose SwingPanel.
 * Renders themed HTML descriptions or direct URLs with clickable external links and zero native binary overhead.
 */
@Composable
fun L4DHtmlWebView(
    bodyHtml: String,
    directUrl: String? = null,
    useDirectWebMode: Boolean = false,
    reloadNonce: Int = 0,
    modifier: Modifier = Modifier,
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

    val bgAwt = remember(palette) { java.awt.Color(palette.inputBg.toArgb(), true) }
    val trackAwt = remember(palette) { java.awt.Color(palette.panelBg.toArgb(), true) }
    val thumbAwt = remember(palette) { java.awt.Color(palette.borderStrong.toArgb(), true) }

    SwingPanel(
        background = palette.inputBg,
        modifier = modifier,
        factory = {
            val editorPane = JEditorPane().apply {
                contentType = "text/html"
                isEditable = false
                background = bgAwt
                border = BorderFactory.createEmptyBorder(4, 4, 4, 4)
                putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, true)
                addHyperlinkListener { event ->
                    if (event.eventType == HyperlinkEvent.EventType.ACTIVATED) {
                        val targetUrl = event.url?.toString() ?: event.description
                        if (!targetUrl.isNullOrBlank()) {
                            openUrlInSystemBrowser(targetUrl)
                        }
                    }
                }
            }

            JScrollPane(editorPane).apply {
                border = BorderFactory.createEmptyBorder()
                viewport.background = bgAwt
                background = bgAwt
                horizontalScrollBarPolicy = ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED
                verticalScrollBarPolicy = ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED
                verticalScrollBar.unitIncrement = 18
                verticalScrollBar.ui = DarkL4DScrollBarUI(trackAwt, thumbAwt)
                horizontalScrollBar.ui = DarkL4DScrollBarUI(trackAwt, thumbAwt)
            }
        },
        update = { scrollPane ->
            val editorPane = scrollPane.viewport.view as? JEditorPane ?: return@SwingPanel
            scrollPane.background = bgAwt
            scrollPane.viewport.background = bgAwt
            editorPane.background = bgAwt

            val key = "$useDirectWebMode|$directUrl|$reloadNonce|${styledHtml.hashCode()}"
            if (editorPane.getClientProperty("l4d_last_key") == key) return@SwingPanel
            editorPane.putClientProperty("l4d_last_key", key)

            if (useDirectWebMode && !directUrl.isNullOrBlank()) {
                editorPane.text = MarkdownToHtmlConverter.wrapThemedDocument(
                    bodyHtml = "<p>Cargando pagina web: <code>$directUrl</code>...</p>",
                    backgroundHex = palette.inputBg.toHexRgb(),
                    surfaceHex = palette.surfaceElevated.toHexRgb(),
                    borderHex = palette.border.toHexRgb(),
                    textHex = palette.textPrimary.toHexRgb(),
                    mutedHex = palette.textSecondary.toHexRgb(),
                    accentHex = palette.accentBright.toHexRgb(),
                )
                Thread {
                    val loadResult = runCatching {
                        val url = URI(directUrl).toURL()
                        SwingUtilities.invokeLater {
                            runCatching { editorPane.page = url }
                        }
                    }
                    if (loadResult.isFailure) {
                        SwingUtilities.invokeLater {
                            editorPane.text = styledHtml
                            editorPane.caretPosition = 0
                        }
                    }
                }.apply { isDaemon = true }.start()
            } else {
                editorPane.text = styledHtml
                editorPane.caretPosition = 0
            }
        },
    )
}

fun openUrlInSystemBrowser(url: String) {
    if (url.isBlank()) return
    runCatching {
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            Desktop.getDesktop().browse(URI(url))
        }
    }
}

private fun Color.toHexRgb(): String {
    val rgb = toArgb() and 0xFFFFFF
    return String.format("#%06X", rgb)
}

private class DarkL4DScrollBarUI(
    private val track: java.awt.Color,
    private val thumb: java.awt.Color,
) : BasicScrollBarUI() {
    override fun configureScrollBarColors() {
        trackColor = track
        thumbColor = thumb
    }

    override fun createDecreaseButton(orientation: Int): JButton = zeroButton()
    override fun createIncreaseButton(orientation: Int): JButton = zeroButton()

    private fun zeroButton() = JButton().apply {
        preferredSize = Dimension(0, 0)
        minimumSize = Dimension(0, 0)
        maximumSize = Dimension(0, 0)
    }
}
