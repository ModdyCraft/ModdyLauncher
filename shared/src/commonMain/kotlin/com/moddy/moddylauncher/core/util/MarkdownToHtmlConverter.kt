package com.moddy.moddylauncher.core.util

object MarkdownToHtmlConverter {

    /**
     * Converts common Modrinth Markdown (with optional embedded HTML) into clean HTML
     * suitable for Swing HTMLEditorKit rendering.
     */
    fun toHtml(markdown: String): String {
        val sanitized = stripUnsafeTags(markdown).replace("\r\n", "\n")
        val lines = sanitized.split("\n")
        val out = StringBuilder()
        var inCodeBlock = false
        var inList = false

        fun closeListIfOpen() {
            if (inList) {
                out.append("</ul>\n")
                inList = false
            }
        }

        for (rawLine in lines) {
            val trimmed = rawLine.trim()

            if (trimmed.startsWith("```")) {
                closeListIfOpen()
                if (!inCodeBlock) {
                    out.append("<pre><code>")
                    inCodeBlock = true
                } else {
                    out.append("</code></pre>\n")
                    inCodeBlock = false
                }
                continue
            }

            if (inCodeBlock) {
                out.append(escapeHtml(rawLine)).append("\n")
                continue
            }

            if (trimmed.isEmpty()) {
                closeListIfOpen()
                continue
            }

            // Preserve already-structured block HTML tags (e.g., <p>, <div>, <img>, <h1>, <table>)
            if (trimmed.startsWith("<") && !trimmed.startsWith("<http")) {
                closeListIfOpen()
                out.append(rawLine).append("\n")
                continue
            }

            when {
                trimmed == "---" || trimmed == "***" || trimmed == "___" -> {
                    closeListIfOpen()
                    out.append("<hr/>\n")
                }

                trimmed.startsWith("#### ") -> {
                    closeListIfOpen()
                    out.append("<h4>").append(formatInline(trimmed.drop(5))).append("</h4>\n")
                }

                trimmed.startsWith("### ") -> {
                    closeListIfOpen()
                    out.append("<h3>").append(formatInline(trimmed.drop(4))).append("</h3>\n")
                }

                trimmed.startsWith("## ") -> {
                    closeListIfOpen()
                    out.append("<h2>").append(formatInline(trimmed.drop(3))).append("</h2>\n")
                }

                trimmed.startsWith("# ") -> {
                    closeListIfOpen()
                    out.append("<h1>").append(formatInline(trimmed.drop(2))).append("</h1>\n")
                }

                trimmed.startsWith("> ") -> {
                    closeListIfOpen()
                    out.append("<blockquote>").append(formatInline(trimmed.drop(2))).append("</blockquote>\n")
                }

                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    if (!inList) {
                        out.append("<ul>\n")
                        inList = true
                    }
                    out.append("<li>").append(formatInline(trimmed.drop(2))).append("</li>\n")
                }

                else -> {
                    closeListIfOpen()
                    out.append("<p>").append(formatInline(trimmed)).append("</p>\n")
                }
            }
        }

        closeListIfOpen()
        if (inCodeBlock) out.append("</code></pre>\n")
        return out.toString()
    }

    fun stripUnsafeTags(html: String): String {
        return html
            .replace(Regex("(?is)<script[^>]*>.*?</script>"), "")
            .replace(Regex("(?is)<style[^>]*>.*?</style>"), "")
            .replace(Regex("(?is)<iframe[^>]*>.*?</iframe>"), "")
    }

    /**
     * Wraps body HTML in a cohesive dark L4D-styled HTML document.
     */
    fun wrapThemedDocument(
        bodyHtml: String,
        backgroundHex: String,
        surfaceHex: String,
        borderHex: String,
        textHex: String,
        mutedHex: String,
        accentHex: String,
    ): String {
        val cleanBody = stripUnsafeTags(bodyHtml)
        return """
            <html>
            <head>
                <style>
                    body {
                        background-color: $backgroundHex;
                        color: $textHex;
                        font-family: SansSerif;
                        font-size: 13px;
                        margin: 14px 18px;
                        line-height: 1.5;
                    }
                    h1 {
                        color: $textHex;
                        font-size: 19px;
                        margin-top: 14px;
                        margin-bottom: 8px;
                        border-bottom: 1px solid $borderHex;
                        padding-bottom: 4px;
                    }
                    h2 {
                        color: $accentHex;
                        font-size: 16px;
                        margin-top: 14px;
                        margin-bottom: 6px;
                    }
                    h3, h4 {
                        color: $textHex;
                        font-size: 14px;
                        margin-top: 10px;
                        margin-bottom: 4px;
                    }
                    p {
                        margin-top: 6px;
                        margin-bottom: 8px;
                    }
                    a {
                        color: $accentHex;
                        text-decoration: underline;
                    }
                    code {
                        background-color: $surfaceHex;
                        color: $accentHex;
                        font-family: Monospaced;
                        font-size: 12px;
                    }
                    pre {
                        background-color: $surfaceHex;
                        border: 1px solid $borderHex;
                        padding: 8px;
                        font-family: Monospaced;
                        font-size: 12px;
                    }
                    blockquote {
                        background-color: $surfaceHex;
                        color: $mutedHex;
                        border-left: 3px solid $accentHex;
                        padding: 6px 10px;
                        margin: 8px 0;
                    }
                    ul, ol {
                        margin-left: 18px;
                        margin-top: 4px;
                        margin-bottom: 8px;
                    }
                    li {
                        margin-bottom: 4px;
                    }
                    hr {
                        border: 0;
                        border-top: 1px solid $borderHex;
                        margin: 12px 0;
                    }
                    img {
                        margin: 6px 0;
                    }
                </style>
            </head>
            <body>
                $cleanBody
            </body>
            </html>
        """.trimIndent()
    }

    private fun formatInline(text: String): String {
        var result = text
        // Images ![alt](url)
        result = Regex("!\\[([^\\]]*)]\\(([^)\\s]+)(?:\\s+\"[^\"]*\")?\\)").replace(result) { m ->
            val alt = escapeHtml(m.groupValues[1])
            val url = m.groupValues[2]
            """<img src="$url" alt="$alt" />"""
        }
        // Links [label](url)
        result = Regex("\\[([^\\]]+)]\\(([^)\\s]+)(?:\\s+\"[^\"]*\")?\\)").replace(result) { m ->
            val label = m.groupValues[1]
            val url = m.groupValues[2]
            """<a href="$url">$label</a>"""
        }
        // Inline code `code`
        result = Regex("`([^`]+)`").replace(result) { m ->
            "<code>${escapeHtml(m.groupValues[1])}</code>"
        }
        // Bold **text**
        result = Regex("\\*\\*([^*]+)\\*\\*").replace(result) { m ->
            "<b>${m.groupValues[1]}</b>"
        }
        // Italic *text*
        result = Regex("(?<!\\*)\\*([^*]+)\\*(?!\\*)").replace(result) { m ->
            "<i>${m.groupValues[1]}</i>"
        }
        return result
    }

    private fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
}
