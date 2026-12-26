package com.moddy.moddylauncher.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.rememberDialogState
import com.moddy.moddylauncher.core.util.MarkdownToHtmlConverter
import com.moddy.moddylauncher.presentation.theme.L4DTheme
import java.awt.Dimension
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.Rectangle
import java.awt.RenderingHints
import java.awt.Shape
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import javax.swing.BorderFactory
import javax.swing.JButton
import javax.swing.JEditorPane
import javax.swing.JScrollPane
import javax.swing.ScrollPaneConstants
import javax.swing.event.HyperlinkEvent
import javax.swing.plaf.basic.BasicScrollBarUI
import javax.swing.text.Element
import javax.swing.text.View
import javax.swing.text.ViewFactory
import javax.swing.text.html.HTML
import javax.swing.text.html.HTMLEditorKit
import javax.swing.text.html.ImageView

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

    val bgAwt = remember(palette) { java.awt.Color(palette.inputBg.toArgb(), true) }
    val trackAwt = remember(palette) { java.awt.Color(palette.panelBg.toArgb(), true) }
    val thumbAwt = remember(palette) { java.awt.Color(palette.borderStrong.toArgb(), true) }

    SwingPanel(
        background = palette.inputBg,
        modifier = modifier,
        factory = {
            val editorPane = ResponsiveHtmlEditorPane().apply {
                editorKit = ResponsiveHtmlEditorKit {
                    val parentWidth = parent?.width ?: width
                    (parentWidth - 48).coerceAtLeast(240)
                }
                isEditable = false
                background = bgAwt
                border = BorderFactory.createEmptyBorder(6, 6, 6, 6)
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
                horizontalScrollBarPolicy = ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
                verticalScrollBarPolicy = ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED
                verticalScrollBar.unitIncrement = 20
                verticalScrollBar.ui = DarkL4DScrollBarUI(trackAwt, thumbAwt)
                viewport.addComponentListener(
                    object : ComponentAdapter() {
                        override fun componentResized(e: ComponentEvent?) {
                            javax.swing.SwingUtilities.invokeLater {
                                editorPane.ui?.getRootView(editorPane)?.preferenceChanged(null, true, true)
                                editorPane.revalidate()
                                editorPane.repaint()
                            }
                        }
                    },
                )
            }
        },
        update = { scrollPane ->
            val editorPane = scrollPane.viewport.view as? JEditorPane ?: return@SwingPanel
            scrollPane.background = bgAwt
            scrollPane.viewport.background = bgAwt
            editorPane.background = bgAwt

            val hash = styledHtml.hashCode()
            if (editorPane.getClientProperty("l4d_html_hash") == hash) return@SwingPanel
            editorPane.putClientProperty("l4d_html_hash", hash)
            editorPane.text = styledHtml
            editorPane.caretPosition = 0
        },
    )
}

@Composable
actual fun PlatformModDetailWindow(
    title: String,
    onCloseRequest: () -> Unit,
    content: @Composable () -> Unit,
) {
    DialogWindow(
        onCloseRequest = onCloseRequest,
        title = title,
        state = rememberDialogState(
            size = DpSize(width = 880.dp, height = 640.dp),
        ),
    ) {
        content()
    }
}

@OptIn(ExperimentalComposeUiApi::class)
actual fun Modifier.onDesktopPointerMove(onMove: (Offset) -> Unit): Modifier =
    this.onPointerEvent(PointerEventType.Move) { event ->
        event.changes.firstOrNull()?.position?.let(onMove)
    }

@OptIn(ExperimentalComposeUiApi::class)
actual fun Modifier.onDesktopPointerExit(onExit: () -> Unit): Modifier =
    this.onPointerEvent(PointerEventType.Exit) {
        onExit()
    }

private class ResponsiveHtmlEditorPane : JEditorPane() {
    override fun getScrollableTracksViewportWidth(): Boolean = true
}

private class ResponsiveHtmlEditorKit(
    private val maxWidthProvider: () -> Int,
) : HTMLEditorKit() {
    private val responsiveFactory = object : HTMLFactory() {
        override fun create(elem: Element): View {
            val kind = elem.attributes.getAttribute(javax.swing.text.StyleConstants.NameAttribute)
            if (kind == HTML.Tag.IMG) {
                return ScaledImageView(elem, maxWidthProvider)
            }
            return super.create(elem)
        }
    }

    override fun getViewFactory(): ViewFactory = responsiveFactory
}

private class ScaledImageView(
    elem: Element,
    private val maxWidthProvider: () -> Int,
) : ImageView(elem) {

    init {
        loadsSynchronously = false
    }

    private fun scaledDimensions(): Pair<Float, Float> {
        val img = image
        val naturalW = img?.getWidth(null)?.takeIf { it > 0 }?.toFloat()
        val naturalH = img?.getHeight(null)?.takeIf { it > 0 }?.toFloat()
        val rawW = (naturalW ?: super.getPreferredSpan(X_AXIS)).coerceAtLeast(1f)
        val rawH = (naturalH ?: super.getPreferredSpan(Y_AXIS)).coerceAtLeast(1f)
        val maxW = maxWidthProvider().toFloat().coerceAtLeast(160f)

        return if (rawW > maxW) {
            val scale = maxW / rawW
            (rawW * scale) to (rawH * scale)
        } else {
            rawW to rawH
        }
    }

    override fun getPreferredSpan(axis: Int): Float {
        val (w, h) = scaledDimensions()
        return if (axis == X_AXIS) w else h
    }

    override fun getMaximumSpan(axis: Int): Float = getPreferredSpan(axis)

    override fun getMinimumSpan(axis: Int): Float = getPreferredSpan(axis)

    override fun paint(g: Graphics, a: Shape) {
        val img = image
        if (img == null) {
            super.paint(g, a)
            return
        }
        val bounds = a as? Rectangle ?: a.bounds
        val (scaledW, scaledH) = scaledDimensions()
        val fitScale = minOf(
            1f,
            bounds.width.coerceAtLeast(1) / scaledW,
            bounds.height.coerceAtLeast(1) / scaledH,
        )
        val targetW = (scaledW * fitScale).toInt().coerceAtLeast(1)
        val targetH = (scaledH * fitScale).toInt().coerceAtLeast(1)

        val g2 = g.create() as Graphics2D
        try {
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            g2.drawImage(img, bounds.x, bounds.y, targetW, targetH, container)
        } finally {
            g2.dispose()
        }
    }
}

@Composable
actual fun PlatformBackHandler(
    enabled: Boolean,
    onBack: () -> Unit,
) {
    // No-op on Desktop JVM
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
