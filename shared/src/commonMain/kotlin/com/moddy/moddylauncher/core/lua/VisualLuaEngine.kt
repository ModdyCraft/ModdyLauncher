package com.moddy.moddylauncher.core.lua

import com.moddy.moddylauncher.core.util.ColorHexUtil
import com.moddy.moddylauncher.domain.model.ButtonStyleVariant
import com.moddy.moddylauncher.domain.model.LuaVisualPatch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Sandboxed pure-Kotlin Lua 5.x subset interpreter strictly limited to
 * visual customization of ModdyLauncher (colors, button style, corner radius,
 * background effects, decorative banner text).
 *
 * Security guarantees:
 * - No access to OS, files, network, Java reflection, `io`, `os`, `package`, or `debug`.
 * - Bounded execution budget (default 25,000 steps) to prevent infinite loops.
 */
object VisualLuaEngine {

    private const val MAX_STEPS = 25_000
    private const val MAX_CALL_DEPTH = 48

    private val ALLOWED_COLOR_TOKENS = setOf(
        "background", "backgroundTop", "backgroundMid", "backgroundBottom",
        "mistPrimary", "mistSecondary", "panelBg", "surfaceElevated", "surfaceHover",
        "inputBg", "border", "borderStrong", "textPrimary", "textMenuIdle",
        "textSecondary", "textDim", "accent", "accentBright", "accentMuted",
        "statusReady", "danger", "dangerBright", "info",
    )

    fun evaluate(
        script: String,
        currentColors: Map<String, String> = emptyMap(),
    ): LuaVisualPatch {
        if (script.isBlank()) return LuaVisualPatch()

        val colorOverrides = linkedMapOf<String, String>()
        val colorSnapshot = currentColors.toMutableMap()
        val logs = mutableListOf<String>()

        var layoutMode: com.moddy.moddylauncher.domain.model.LauncherLayoutMode? = null
        var buttonStyle: ButtonStyleVariant? = null
        var buttonCornerRadiusDp: Float? = null
        var panelCornerRadiusDp: Float? = null
        var inputCornerRadiusDp: Float? = null
        var badgeCornerRadiusDp: Float? = null
        var buttonBorderWidthDp: Float? = null
        var buttonUppercase: Boolean? = null
        var showScanlines: Boolean? = null
        var showMascotSilhouette: Boolean? = null
        var bannerText: String? = null

        return try {
            val tokens = Lexer(script).tokenize()
            val program = Parser(tokens).parseBlock(stopAt = setOf(TokType.EOF))
            val runtime = Runtime(MAX_STEPS)

            val uiTable = LuaTable()
            uiTable.set("setLayoutMode", LuaNativeFn { args ->
                val raw = args.getOrNull(0)?.asString() ?: return@LuaNativeFn LuaNil
                layoutMode = com.moddy.moddylauncher.domain.model.LauncherLayoutMode.fromName(raw)
                LuaNil
            })
            uiTable.set("setColor", LuaNativeFn { args ->
                val token = args.getOrNull(0)?.asString() ?: return@LuaNativeFn LuaNil
                val hex = args.getOrNull(1)?.asString() ?: return@LuaNativeFn LuaNil
                val matched = ALLOWED_COLOR_TOKENS.firstOrNull { it.equals(token, ignoreCase = true) }
                    ?: throw LuaRuntimeError("Unknown color token '$token'")
                val parsed = ColorHexUtil.parseHexColor(hex)
                    ?: throw LuaRuntimeError("Invalid hex color '$hex' for '$matched'")
                val normalized = ColorHexUtil.toHex(parsed)
                colorOverrides[matched] = normalized
                colorSnapshot[matched] = normalized
                LuaNil
            })
            uiTable.set("getColor", LuaNativeFn { args ->
                val token = args.getOrNull(0)?.asString() ?: return@LuaNativeFn LuaNil
                val matched = ALLOWED_COLOR_TOKENS.firstOrNull { it.equals(token, ignoreCase = true) }
                val value = matched?.let { colorSnapshot[it] }
                if (value != null) LuaStr(value) else LuaNil
            })
            uiTable.set("setPalette", LuaNativeFn { args ->
                val tbl = args.getOrNull(0) as? LuaTable
                    ?: throw LuaRuntimeError("ui.setPalette expects a table")
                tbl.entries.forEach { (k, v) ->
                    val token = k.asString()
                    val hex = v.asString()
                    val matched = ALLOWED_COLOR_TOKENS.firstOrNull { it.equals(token, ignoreCase = true) }
                    val parsed = ColorHexUtil.parseHexColor(hex)
                    if (matched != null && parsed != null) {
                        val normalized = ColorHexUtil.toHex(parsed)
                        colorOverrides[matched] = normalized
                        colorSnapshot[matched] = normalized
                    }
                }
                LuaNil
            })
            uiTable.set("setButtonStyle", LuaNativeFn { args ->
                val raw = args.getOrNull(0)?.asString() ?: return@LuaNativeFn LuaNil
                buttonStyle = ButtonStyleVariant.fromName(raw)
                LuaNil
            })
            uiTable.set("setButtonRadius", LuaNativeFn { args ->
                val v = args.getOrNull(0)?.asNumber()?.toFloat() ?: return@LuaNativeFn LuaNil
                buttonCornerRadiusDp = v.coerceIn(0f, 24f)
                LuaNil
            })
            uiTable.set("setPanelRadius", LuaNativeFn { args ->
                val v = args.getOrNull(0)?.asNumber()?.toFloat() ?: return@LuaNativeFn LuaNil
                panelCornerRadiusDp = v.coerceIn(0f, 24f)
                LuaNil
            })
            uiTable.set("setInputRadius", LuaNativeFn { args ->
                val v = args.getOrNull(0)?.asNumber()?.toFloat() ?: return@LuaNativeFn LuaNil
                inputCornerRadiusDp = v.coerceIn(0f, 20f)
                LuaNil
            })
            uiTable.set("setBadgeRadius", LuaNativeFn { args ->
                val v = args.getOrNull(0)?.asNumber()?.toFloat() ?: return@LuaNativeFn LuaNil
                badgeCornerRadiusDp = v.coerceIn(0f, 16f)
                LuaNil
            })
            uiTable.set("setButtonBorderWidth", LuaNativeFn { args ->
                val v = args.getOrNull(0)?.asNumber()?.toFloat() ?: return@LuaNativeFn LuaNil
                buttonBorderWidthDp = v.coerceIn(0.5f, 3f)
                LuaNil
            })
            uiTable.set("setButtonUppercase", LuaNativeFn { args ->
                val v = args.getOrNull(0)?.isTruthy() ?: true
                buttonUppercase = v
                LuaNil
            })
            uiTable.set("setShowScanlines", LuaNativeFn { args ->
                val v = args.getOrNull(0)?.isTruthy() ?: true
                showScanlines = v
                LuaNil
            })
            uiTable.set("setShowMascot", LuaNativeFn { args ->
                val v = args.getOrNull(0)?.isTruthy() ?: true
                showMascotSilhouette = v
                LuaNil
            })
            uiTable.set("setBannerText", LuaNativeFn { args ->
                val v = args.getOrNull(0)?.asString().orEmpty()
                bannerText = v.take(64)
                LuaNil
            })
            uiTable.set("mixColor", LuaNativeFn { args ->
                val a = args.getOrNull(0)?.asString() ?: return@LuaNativeFn LuaNil
                val b = args.getOrNull(1)?.asString() ?: return@LuaNativeFn LuaNil
                val f = args.getOrNull(2)?.asNumber()?.toFloat() ?: 0.5f
                LuaStr(ColorHexUtil.mix(a, b, f))
            })
            uiTable.set("lighten", LuaNativeFn { args ->
                val hex = args.getOrNull(0)?.asString() ?: return@LuaNativeFn LuaNil
                val f = args.getOrNull(1)?.asNumber()?.toFloat() ?: 0.2f
                LuaStr(ColorHexUtil.lighten(hex, f))
            })
            uiTable.set("darken", LuaNativeFn { args ->
                val hex = args.getOrNull(0)?.asString() ?: return@LuaNativeFn LuaNil
                val f = args.getOrNull(1)?.asNumber()?.toFloat() ?: 0.2f
                LuaStr(ColorHexUtil.darken(hex, f))
            })

            val env = Env(parent = null)
            env.define("ui", uiTable)
            env.define("theme", uiTable)
            env.define("launcher", uiTable)

            installStandardSafeLibs(env, logs)
            runtime.execBlock(program, env)

            LuaVisualPatch(
                colorOverrides = colorOverrides,
                layoutMode = layoutMode,
                buttonStyle = buttonStyle,
                buttonCornerRadiusDp = buttonCornerRadiusDp,
                panelCornerRadiusDp = panelCornerRadiusDp,
                inputCornerRadiusDp = inputCornerRadiusDp,
                badgeCornerRadiusDp = badgeCornerRadiusDp,
                buttonBorderWidthDp = buttonBorderWidthDp,
                buttonUppercase = buttonUppercase,
                showScanlines = showScanlines,
                showMascotSilhouette = showMascotSilhouette,
                bannerText = bannerText,
                logs = logs.toList(),
                error = null,
            )
        } catch (e: LuaRuntimeError) {
            LuaVisualPatch(
                colorOverrides = colorOverrides,
                layoutMode = layoutMode,
                buttonStyle = buttonStyle,
                buttonCornerRadiusDp = buttonCornerRadiusDp,
                panelCornerRadiusDp = panelCornerRadiusDp,
                inputCornerRadiusDp = inputCornerRadiusDp,
                badgeCornerRadiusDp = badgeCornerRadiusDp,
                buttonBorderWidthDp = buttonBorderWidthDp,
                buttonUppercase = buttonUppercase,
                showScanlines = showScanlines,
                showMascotSilhouette = showMascotSilhouette,
                bannerText = bannerText,
                logs = logs.toList(),
                error = e.message ?: "Lua error",
            )
        } catch (e: Exception) {
            LuaVisualPatch(
                logs = logs.toList(),
                error = e.message ?: "Unexpected Lua error",
            )
        }
    }

    private fun installStandardSafeLibs(env: Env, logs: MutableList<String>) {
        env.define("print", LuaNativeFn { args ->
            if (logs.size < 50) {
                logs.add(args.joinToString("\t") { it.displayString() })
            }
            LuaNil
        })
        env.define("tostring", LuaNativeFn { args ->
            LuaStr((args.firstOrNull() ?: LuaNil).displayString())
        })
        env.define("tonumber", LuaNativeFn { args ->
            val v = args.firstOrNull() ?: return@LuaNativeFn LuaNil
            when (v) {
                is LuaNum -> v
                is LuaStr -> v.value.trim().toDoubleOrNull()?.let { LuaNum(it) } ?: LuaNil
                else -> LuaNil
            }
        })
        env.define("type", LuaNativeFn { args ->
            val name = when (args.firstOrNull() ?: LuaNil) {
                LuaNil -> "nil"
                is LuaBool -> "boolean"
                is LuaNum -> "number"
                is LuaStr -> "string"
                is LuaTable -> "table"
                is LuaFn, is LuaNativeFn -> "function"
            }
            LuaStr(name)
        })

        val mathTbl = LuaTable().apply {
            set("pi", LuaNum(kotlin.math.PI))
            set("abs", LuaNativeFn { a -> LuaNum(abs(a.getOrNull(0)?.asNumber() ?: 0.0)) })
            set("floor", LuaNativeFn { a -> LuaNum(floor(a.getOrNull(0)?.asNumber() ?: 0.0)) })
            set("ceil", LuaNativeFn { a -> LuaNum(ceil(a.getOrNull(0)?.asNumber() ?: 0.0)) })
            set("sqrt", LuaNativeFn { a -> LuaNum(sqrt(a.getOrNull(0)?.asNumber() ?: 0.0)) })
            set("sin", LuaNativeFn { a -> LuaNum(sin(a.getOrNull(0)?.asNumber() ?: 0.0)) })
            set("cos", LuaNativeFn { a -> LuaNum(cos(a.getOrNull(0)?.asNumber() ?: 0.0)) })
            set("min", LuaNativeFn { a ->
                val nums = a.mapNotNull { it.asNumberOrNull() }
                if (nums.isEmpty()) LuaNil else LuaNum(nums.reduce(::min))
            })
            set("max", LuaNativeFn { a ->
                val nums = a.mapNotNull { it.asNumberOrNull() }
                if (nums.isEmpty()) LuaNil else LuaNum(nums.reduce(::max))
            })
            set("clamp", LuaNativeFn { a ->
                val x = a.getOrNull(0)?.asNumber() ?: 0.0
                val lo = a.getOrNull(1)?.asNumber() ?: 0.0
                val hi = a.getOrNull(2)?.asNumber() ?: 1.0
                LuaNum(x.coerceIn(lo, hi))
            })
        }
        env.define("math", mathTbl)

        val strTbl = LuaTable().apply {
            set("upper", LuaNativeFn { a -> LuaStr(a.getOrNull(0)?.asString()?.uppercase().orEmpty()) })
            set("lower", LuaNativeFn { a -> LuaStr(a.getOrNull(0)?.asString()?.lowercase().orEmpty()) })
            set("len", LuaNativeFn { a -> LuaNum((a.getOrNull(0)?.asString()?.length ?: 0).toDouble()) })
            set("sub", LuaNativeFn { a ->
                val s = a.getOrNull(0)?.asString().orEmpty()
                val rawStart = (a.getOrNull(1)?.asNumber()?.toInt() ?: 1)
                val rawEnd = (a.getOrNull(2)?.asNumber()?.toInt() ?: s.length)
                val start = (if (rawStart < 0) s.length + rawStart + 1 else rawStart).coerceIn(1, s.length + 1)
                val end = (if (rawEnd < 0) s.length + rawEnd + 1 else rawEnd).coerceIn(0, s.length)
                if (start > end || s.isEmpty()) LuaStr("") else LuaStr(s.substring(start - 1, end))
            })
        }
        env.define("string", strTbl)

        val tableTbl = LuaTable().apply {
            set("insert", LuaNativeFn { a ->
                val tbl = a.getOrNull(0) as? LuaTable ?: return@LuaNativeFn LuaNil
                if (a.size >= 3) {
                    val pos = a[1].asNumber().toInt()
                    val v = a[2]
                    tbl.insertAt(pos, v)
                } else if (a.size == 2) {
                    tbl.set(LuaNum((tbl.arrayLength() + 1).toDouble()), a[1])
                }
                LuaNil
            })
            set("concat", LuaNativeFn { a ->
                val tbl = a.getOrNull(0) as? LuaTable ?: return@LuaNativeFn LuaStr("")
                val sep = a.getOrNull(1)?.asString().orEmpty()
                val len = tbl.arrayLength()
                val joined = (1..len).joinToString(sep) { i -> tbl.get(LuaNum(i.toDouble())).displayString() }
                LuaStr(joined)
            })
        }
        env.define("table", tableTbl)
    }

    // ---- Runtime Values ----

    private class LuaRuntimeError(message: String) : RuntimeException(message)
    private class ReturnSignal(val values: List<LuaVal>) : RuntimeException()
    private class BreakSignal : RuntimeException()

    private sealed interface LuaVal {
        fun isTruthy(): Boolean = true
        fun asNumber(): Double = throw LuaRuntimeError("Expected number, got ${displayString()}")
        fun asNumberOrNull(): Double? = null
        fun asString(): String = displayString()
        fun displayString(): String
    }

    private data object LuaNil : LuaVal {
        override fun isTruthy(): Boolean = false
        override fun displayString(): String = "nil"
    }

    private data class LuaBool(val value: Boolean) : LuaVal {
        override fun isTruthy(): Boolean = value
        override fun displayString(): String = value.toString()
    }

    private data class LuaNum(val value: Double) : LuaVal {
        override fun asNumber(): Double = value
        override fun asNumberOrNull(): Double = value
        override fun displayString(): String =
            if (value == floor(value) && abs(value) < 1e15) value.toLong().toString() else value.toString()
    }

    private data class LuaStr(val value: String) : LuaVal {
        override fun asNumber(): Double =
            value.trim().toDoubleOrNull() ?: throw LuaRuntimeError("Cannot convert '$value' to number")
        override fun asNumberOrNull(): Double? = value.trim().toDoubleOrNull()
        override fun asString(): String = value
        override fun displayString(): String = value
    }

    private class LuaTable : LuaVal {
        val entries: LinkedHashMap<LuaVal, LuaVal> = linkedMapOf()

        fun get(key: LuaVal): LuaVal = entries[key] ?: LuaNil
        fun get(key: String): LuaVal = get(LuaStr(key))

        fun set(key: LuaVal, value: LuaVal) {
            if (key === LuaNil) throw LuaRuntimeError("Table key cannot be nil")
            if (value === LuaNil) entries.remove(key) else entries[key] = value
        }

        fun set(key: String, value: LuaVal) = set(LuaStr(key), value)

        fun arrayLength(): Int {
            var n = 0
            while (entries.containsKey(LuaNum((n + 1).toDouble()))) {
                n++
            }
            return n
        }

        fun insertAt(pos: Int, value: LuaVal) {
            val len = arrayLength()
            for (i in len downTo pos) {
                val moved = get(LuaNum(i.toDouble()))
                set(LuaNum((i + 1).toDouble()), moved)
            }
            set(LuaNum(pos.toDouble()), value)
        }

        override fun displayString(): String = "table"
    }

    private class LuaFn(
        val params: List<String>,
        val body: List<Stmt>,
        val closure: Env,
    ) : LuaVal {
        override fun displayString(): String = "function"
    }

    private class LuaNativeFn(
        val invoke: (List<LuaVal>) -> LuaVal,
    ) : LuaVal {
        override fun displayString(): String = "native_function"
    }

    private class Env(val parent: Env?) {
        private val vars = hashMapOf<String, LuaVal>()

        fun define(name: String, value: LuaVal) {
            vars[name] = value
        }

        fun get(name: String): LuaVal {
            var cur: Env? = this
            while (cur != null) {
                if (cur.vars.containsKey(name)) return cur.vars[name] ?: LuaNil
                cur = cur.parent
            }
            return LuaNil
        }

        fun set(name: String, value: LuaVal) {
            var cur: Env? = this
            while (cur != null) {
                if (cur.vars.containsKey(name)) {
                    cur.vars[name] = value
                    return
                }
                if (cur.parent == null) {
                    cur.vars[name] = value
                    return
                }
                cur = cur.parent
            }
        }
    }

    // ---- Lexer ----

    private enum class TokType {
        IDENT, NUMBER, STRING,
        LOCAL, FUNCTION, RETURN, END, IF, THEN, ELSEIF, ELSE,
        WHILE, DO, REPEAT, UNTIL, FOR, IN, BREAK,
        AND, OR, NOT, TRUE, FALSE, NIL,
        PLUS, MINUS, STAR, SLASH, IDIV, PERCENT, CARET, HASH, CONCAT,
        EQ, NEQ, LT, LTE, GT, GTE, ASSIGN,
        LPAREN, RPAREN, LBRACE, RBRACE, LBRACKET, RBRACKET,
        COMMA, DOT, COLON, SEMI, EOF,
    }

    private data class Token(val type: TokType, val text: String, val line: Int)

    private class Lexer(private val src: String) {
        private var pos = 0
        private var line = 1

        fun tokenize(): List<Token> {
            val out = mutableListOf<Token>()
            while (true) {
                skipWhitespaceAndComments()
                if (pos >= src.length) {
                    out.add(Token(TokType.EOF, "", line))
                    return out
                }
                val ch = src[pos]
                when {
                    ch.isLetter() || ch == '_' -> out.add(readIdent())
                    ch.isDigit() -> out.add(readNumber())
                    ch == '"' || ch == '\'' -> out.add(readString(ch))
                    ch == '[' && peek(1) == '[' -> out.add(readLongString())
                    else -> out.add(readSymbol())
                }
            }
        }

        private fun peek(offset: Int = 0): Char =
            if (pos + offset < src.length) src[pos + offset] else '\u0000'

        private fun skipWhitespaceAndComments() {
            while (pos < src.length) {
                val c = src[pos]
                when {
                    c == '\n' -> { line++; pos++ }
                    c.isWhitespace() -> pos++
                    c == '-' && peek(1) == '-' -> {
                        pos += 2
                        if (peek() == '[' && peek(1) == '[') {
                            pos += 2
                            while (pos < src.length && !(peek() == ']' && peek(1) == ']')) {
                                if (src[pos] == '\n') line++
                                pos++
                            }
                            if (pos < src.length) pos += 2
                        } else {
                            while (pos < src.length && src[pos] != '\n') pos++
                        }
                    }
                    else -> return
                }
            }
        }

        private fun readIdent(): Token {
            val start = pos
            val startLine = line
            while (pos < src.length && (src[pos].isLetterOrDigit() || src[pos] == '_')) pos++
            val word = src.substring(start, pos)
            val type = when (word) {
                "local" -> TokType.LOCAL
                "function" -> TokType.FUNCTION
                "return" -> TokType.RETURN
                "end" -> TokType.END
                "if" -> TokType.IF
                "then" -> TokType.THEN
                "elseif" -> TokType.ELSEIF
                "else" -> TokType.ELSE
                "while" -> TokType.WHILE
                "do" -> TokType.DO
                "repeat" -> TokType.REPEAT
                "until" -> TokType.UNTIL
                "for" -> TokType.FOR
                "in" -> TokType.IN
                "break" -> TokType.BREAK
                "and" -> TokType.AND
                "or" -> TokType.OR
                "not" -> TokType.NOT
                "true" -> TokType.TRUE
                "false" -> TokType.FALSE
                "nil" -> TokType.NIL
                else -> TokType.IDENT
            }
            return Token(type, word, startLine)
        }

        private fun readNumber(): Token {
            val start = pos
            val startLine = line
            if (peek() == '0' && (peek(1) == 'x' || peek(1) == 'X')) {
                pos += 2
                while (pos < src.length && src[pos].isHexDigit()) pos++
                val hex = src.substring(start + 2, pos)
                val dec = hex.toLongOrNull(16)?.toDouble() ?: 0.0
                return Token(TokType.NUMBER, dec.toString(), startLine)
            }
            while (pos < src.length && src[pos].isDigit()) pos++
            if (peek() == '.' && peek(1).isDigit()) {
                pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            if (peek() == 'e' || peek() == 'E') {
                pos++
                if (peek() == '+' || peek() == '-') pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            return Token(TokType.NUMBER, src.substring(start, pos), startLine)
        }

        private fun Char.isHexDigit(): Boolean =
            isDigit() || this in 'a'..'f' || this in 'A'..'F'

        private fun readString(quote: Char): Token {
            val startLine = line
            pos++
            val sb = StringBuilder()
            while (pos < src.length && src[pos] != quote) {
                val c = src[pos++]
                if (c == '\\' && pos < src.length) {
                    when (val esc = src[pos++]) {
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        '\\' -> sb.append('\\')
                        '"' -> sb.append('"')
                        '\'' -> sb.append('\'')
                        else -> sb.append(esc)
                    }
                } else {
                    if (c == '\n') line++
                    sb.append(c)
                }
            }
            if (pos >= src.length) throw LuaRuntimeError("Unterminated string on line $startLine")
            pos++
            return Token(TokType.STRING, sb.toString(), startLine)
        }

        private fun readLongString(): Token {
            val startLine = line
            pos += 2
            if (peek() == '\n') { line++; pos++ }
            val start = pos
            while (pos < src.length && !(peek() == ']' && peek(1) == ']')) {
                if (src[pos] == '\n') line++
                pos++
            }
            if (pos >= src.length) throw LuaRuntimeError("Unterminated [[string]] on line $startLine")
            val content = src.substring(start, pos)
            pos += 2
            return Token(TokType.STRING, content, startLine)
        }

        private fun readSymbol(): Token {
            val startLine = line
            val c = src[pos++]
            val next = if (pos < src.length) src[pos] else '\u0000'
            return when (c) {
                '+' -> Token(TokType.PLUS, "+", startLine)
                '-' -> Token(TokType.MINUS, "-", startLine)
                '*' -> Token(TokType.STAR, "*", startLine)
                '/' -> if (next == '/') { pos++; Token(TokType.IDIV, "//", startLine) } else Token(TokType.SLASH, "/", startLine)
                '%' -> Token(TokType.PERCENT, "%", startLine)
                '^' -> Token(TokType.CARET, "^", startLine)
                '#' -> Token(TokType.HASH, "#", startLine)
                '.' -> if (next == '.') { pos++; Token(TokType.CONCAT, "..", startLine) } else Token(TokType.DOT, ".", startLine)
                '=' -> if (next == '=') { pos++; Token(TokType.EQ, "==", startLine) } else Token(TokType.ASSIGN, "=", startLine)
                '~' -> if (next == '=') { pos++; Token(TokType.NEQ, "~=", startLine) } else throw LuaRuntimeError("Unexpected '~' at line $startLine")
                '<' -> if (next == '=') { pos++; Token(TokType.LTE, "<=", startLine) } else Token(TokType.LT, "<", startLine)
                '>' -> if (next == '=') { pos++; Token(TokType.GTE, ">=", startLine) } else Token(TokType.GT, ">", startLine)
                '(' -> Token(TokType.LPAREN, "(", startLine)
                ')' -> Token(TokType.RPAREN, ")", startLine)
                '{' -> Token(TokType.LBRACE, "{", startLine)
                '}' -> Token(TokType.RBRACE, "}", startLine)
                '[' -> Token(TokType.LBRACKET, "[", startLine)
                ']' -> Token(TokType.RBRACKET, "]", startLine)
                ',' -> Token(TokType.COMMA, ",", startLine)
                ':' -> Token(TokType.COLON, ":", startLine)
                ';' -> Token(TokType.SEMI, ";", startLine)
                else -> throw LuaRuntimeError("Unexpected character '$c' at line $startLine")
            }
        }
    }

    // ---- AST ----

    private sealed interface Stmt
    private data class LocalDeclStmt(val names: List<String>, val values: List<Expr>) : Stmt
    private data class AssignStmt(val targets: List<Expr>, val values: List<Expr>) : Stmt
    private data class ExprStmt(val expr: Expr) : Stmt
    private data class IfStmt(val branches: List<Pair<Expr, List<Stmt>>>, val elseBody: List<Stmt>) : Stmt
    private data class WhileStmt(val cond: Expr, val body: List<Stmt>) : Stmt
    private data class RepeatStmt(val body: List<Stmt>, val cond: Expr) : Stmt
    private data class NumericForStmt(val varName: String, val start: Expr, val end: Expr, val step: Expr?, val body: List<Stmt>) : Stmt
    private data class GenericForStmt(val keyVar: String, val valVar: String?, val iterKind: String, val tableExpr: Expr, val body: List<Stmt>) : Stmt
    private data class ReturnStmt(val values: List<Expr>) : Stmt
    private data object BreakStmt : Stmt

    private sealed interface Expr
    private data class NumLit(val value: Double) : Expr
    private data class StrLit(val value: String) : Expr
    private data class BoolLit(val value: Boolean) : Expr
    private data object NilLit : Expr
    private data class VarExpr(val name: String) : Expr
    private data class UnaryExpr(val op: TokType, val expr: Expr) : Expr
    private data class BinaryExpr(val op: TokType, val left: Expr, val right: Expr) : Expr
    private data class TableLit(val fields: List<Pair<Expr?, Expr>>) : Expr
    private data class IndexExpr(val target: Expr, val index: Expr) : Expr
    private data class CallExpr(val callee: Expr, val args: List<Expr>) : Expr
    private data class FnLit(val params: List<String>, val body: List<Stmt>) : Expr

    // ---- Parser ----

    private class Parser(private val tokens: List<Token>) {
        private var idx = 0

        private fun cur(): Token = tokens[idx.coerceAtMost(tokens.lastIndex)]
        private fun advance(): Token = cur().also { if (idx < tokens.lastIndex) idx++ }
        private fun match(vararg types: TokType): Boolean {
            if (cur().type in types) {
                advance()
                return true
            }
            return false
        }

        private fun expect(type: TokType): Token {
            val t = cur()
            if (t.type != type) throw LuaRuntimeError("Expected $type but found '${t.text}' at line ${t.line}")
            return advance()
        }

        fun parseBlock(stopAt: Set<TokType>): List<Stmt> {
            val stmts = mutableListOf<Stmt>()
            while (cur().type !in stopAt && cur().type != TokType.EOF) {
                if (match(TokType.SEMI)) continue
                stmts.add(parseStmt())
            }
            return stmts
        }

        private fun parseStmt(): Stmt = when (cur().type) {
            TokType.LOCAL -> parseLocal()
            TokType.FUNCTION -> parseFunctionDecl(isLocal = false)
            TokType.IF -> parseIf()
            TokType.WHILE -> parseWhile()
            TokType.REPEAT -> parseRepeat()
            TokType.FOR -> parseFor()
            TokType.RETURN -> parseReturn()
            TokType.BREAK -> { advance(); BreakStmt }
            else -> parseAssignOrCall()
        }

        private fun parseLocal(): Stmt {
            expect(TokType.LOCAL)
            if (cur().type == TokType.FUNCTION) return parseFunctionDecl(isLocal = true)
            val names = mutableListOf(expect(TokType.IDENT).text)
            while (match(TokType.COMMA)) names.add(expect(TokType.IDENT).text)
            val values = if (match(TokType.ASSIGN)) parseExprList() else emptyList()
            return LocalDeclStmt(names, values)
        }

        private fun parseFunctionDecl(isLocal: Boolean): Stmt {
            expect(TokType.FUNCTION)
            val firstName = expect(TokType.IDENT).text
            var target: Expr = VarExpr(firstName)
            while (match(TokType.DOT)) {
                val field = expect(TokType.IDENT).text
                target = IndexExpr(target, StrLit(field))
            }
            val params = parseParamList()
            val body = parseBlock(setOf(TokType.END))
            expect(TokType.END)
            val fn = FnLit(params, body)
            return if (isLocal) {
                LocalDeclStmt(listOf(firstName), listOf(fn))
            } else {
                AssignStmt(listOf(target), listOf(fn))
            }
        }

        private fun parseParamList(): List<String> {
            expect(TokType.LPAREN)
            val params = mutableListOf<String>()
            if (cur().type != TokType.RPAREN) {
                params.add(expect(TokType.IDENT).text)
                while (match(TokType.COMMA)) params.add(expect(TokType.IDENT).text)
            }
            expect(TokType.RPAREN)
            return params
        }

        private fun parseIf(): Stmt {
            expect(TokType.IF)
            val branches = mutableListOf<Pair<Expr, List<Stmt>>>()
            val cond = parseExpr()
            expect(TokType.THEN)
            val thenBody = parseBlock(setOf(TokType.ELSEIF, TokType.ELSE, TokType.END))
            branches.add(cond to thenBody)

            while (match(TokType.ELSEIF)) {
                val eCond = parseExpr()
                expect(TokType.THEN)
                val eBody = parseBlock(setOf(TokType.ELSEIF, TokType.ELSE, TokType.END))
                branches.add(eCond to eBody)
            }

            val elseBody = if (match(TokType.ELSE)) parseBlock(setOf(TokType.END)) else emptyList()
            expect(TokType.END)
            return IfStmt(branches, elseBody)
        }

        private fun parseWhile(): Stmt {
            expect(TokType.WHILE)
            val cond = parseExpr()
            expect(TokType.DO)
            val body = parseBlock(setOf(TokType.END))
            expect(TokType.END)
            return WhileStmt(cond, body)
        }

        private fun parseRepeat(): Stmt {
            expect(TokType.REPEAT)
            val body = parseBlock(setOf(TokType.UNTIL))
            expect(TokType.UNTIL)
            val cond = parseExpr()
            return RepeatStmt(body, cond)
        }

        private fun parseFor(): Stmt {
            expect(TokType.FOR)
            val firstVar = expect(TokType.IDENT).text
            return if (match(TokType.ASSIGN)) {
                val start = parseExpr()
                expect(TokType.COMMA)
                val end = parseExpr()
                val step = if (match(TokType.COMMA)) parseExpr() else null
                expect(TokType.DO)
                val body = parseBlock(setOf(TokType.END))
                expect(TokType.END)
                NumericForStmt(firstVar, start, end, step, body)
            } else {
                val secondVar = if (match(TokType.COMMA)) expect(TokType.IDENT).text else null
                expect(TokType.IN)
                val iterName = expect(TokType.IDENT).text
                expect(TokType.LPAREN)
                val tableExpr = parseExpr()
                expect(TokType.RPAREN)
                expect(TokType.DO)
                val body = parseBlock(setOf(TokType.END))
                expect(TokType.END)
                GenericForStmt(firstVar, secondVar, iterName, tableExpr, body)
            }
        }

        private fun parseReturn(): Stmt {
            expect(TokType.RETURN)
            val stopTokens = setOf(TokType.END, TokType.ELSE, TokType.ELSEIF, TokType.UNTIL, TokType.SEMI, TokType.EOF)
            val values = if (cur().type in stopTokens) emptyList() else parseExprList()
            match(TokType.SEMI)
            return ReturnStmt(values)
        }

        private fun parseAssignOrCall(): Stmt {
            val first = parsePrimaryAndSuffixes()
            if (cur().type == TokType.ASSIGN || cur().type == TokType.COMMA) {
                val targets = mutableListOf(first)
                while (match(TokType.COMMA)) targets.add(parsePrimaryAndSuffixes())
                expect(TokType.ASSIGN)
                val values = parseExprList()
                return AssignStmt(targets, values)
            }
            return ExprStmt(first)
        }

        private fun parseExprList(): List<Expr> {
            val out = mutableListOf(parseExpr())
            while (match(TokType.COMMA)) out.add(parseExpr())
            return out
        }

        private fun parseExpr(): Expr = parseOr()

        private fun parseOr(): Expr {
            var left = parseAnd()
            while (match(TokType.OR)) left = BinaryExpr(TokType.OR, left, parseAnd())
            return left
        }

        private fun parseAnd(): Expr {
            var left = parseComparison()
            while (match(TokType.AND)) left = BinaryExpr(TokType.AND, left, parseComparison())
            return left
        }

        private fun parseComparison(): Expr {
            var left = parseConcat()
            while (cur().type in setOf(TokType.EQ, TokType.NEQ, TokType.LT, TokType.LTE, TokType.GT, TokType.GTE)) {
                val op = advance().type
                left = BinaryExpr(op, left, parseConcat())
            }
            return left
        }

        private fun parseConcat(): Expr {
            val left = parseAdditive()
            return if (match(TokType.CONCAT)) BinaryExpr(TokType.CONCAT, left, parseConcat()) else left
        }

        private fun parseAdditive(): Expr {
            var left = parseMultiplicative()
            while (cur().type == TokType.PLUS || cur().type == TokType.MINUS) {
                val op = advance().type
                left = BinaryExpr(op, left, parseMultiplicative())
            }
            return left
        }

        private fun parseMultiplicative(): Expr {
            var left = parseUnary()
            while (cur().type in setOf(TokType.STAR, TokType.SLASH, TokType.IDIV, TokType.PERCENT)) {
                val op = advance().type
                left = BinaryExpr(op, left, parseUnary())
            }
            return left
        }

        private fun parseUnary(): Expr {
            if (cur().type in setOf(TokType.NOT, TokType.MINUS, TokType.HASH)) {
                val op = advance().type
                return UnaryExpr(op, parseUnary())
            }
            return parsePower()
        }

        private fun parsePower(): Expr {
            val left = parsePrimaryAndSuffixes()
            return if (match(TokType.CARET)) BinaryExpr(TokType.CARET, left, parseUnary()) else left
        }

        private fun parsePrimaryAndSuffixes(): Expr {
            var expr: Expr = when (cur().type) {
                TokType.NUMBER -> NumLit(advance().text.toDouble())
                TokType.STRING -> StrLit(advance().text)
                TokType.TRUE -> { advance(); BoolLit(true) }
                TokType.FALSE -> { advance(); BoolLit(false) }
                TokType.NIL -> { advance(); NilLit }
                TokType.IDENT -> VarExpr(advance().text)
                TokType.LBRACE -> parseTableLit()
                TokType.FUNCTION -> {
                    advance()
                    val params = parseParamList()
                    val body = parseBlock(setOf(TokType.END))
                    expect(TokType.END)
                    FnLit(params, body)
                }
                TokType.LPAREN -> {
                    advance()
                    val inner = parseExpr()
                    expect(TokType.RPAREN)
                    inner
                }
                else -> throw LuaRuntimeError("Unexpected token '${cur().text}' at line ${cur().line}")
            }

            while (true) {
                expr = when (cur().type) {
                    TokType.DOT -> {
                        advance()
                        IndexExpr(expr, StrLit(expect(TokType.IDENT).text))
                    }
                    TokType.LBRACKET -> {
                        advance()
                        val idxExpr = parseExpr()
                        expect(TokType.RBRACKET)
                        IndexExpr(expr, idxExpr)
                    }
                    TokType.LPAREN -> {
                        advance()
                        val args = if (cur().type == TokType.RPAREN) emptyList() else parseExprList()
                        expect(TokType.RPAREN)
                        CallExpr(expr, args)
                    }
                    TokType.STRING -> CallExpr(expr, listOf(StrLit(advance().text)))
                    TokType.LBRACE -> CallExpr(expr, listOf(parseTableLit()))
                    else -> return expr
                }
            }
        }

        private fun parseTableLit(): TableLit {
            expect(TokType.LBRACE)
            val fields = mutableListOf<Pair<Expr?, Expr>>()
            while (cur().type != TokType.RBRACE && cur().type != TokType.EOF) {
                when {
                    cur().type == TokType.LBRACKET -> {
                        advance()
                        val key = parseExpr()
                        expect(TokType.RBRACKET)
                        expect(TokType.ASSIGN)
                        val value = parseExpr()
                        fields.add(key to value)
                    }
                    cur().type == TokType.IDENT && tokens.getOrNull(idx + 1)?.type == TokType.ASSIGN -> {
                        val key = StrLit(advance().text)
                        expect(TokType.ASSIGN)
                        val value = parseExpr()
                        fields.add(key to value)
                    }
                    else -> {
                        val value = parseExpr()
                        fields.add(null to value)
                    }
                }
                if (!match(TokType.COMMA, TokType.SEMI)) break
            }
            expect(TokType.RBRACE)
            return TableLit(fields)
        }
    }

    // ---- Evaluator ----

    private class Runtime(private val maxSteps: Int) {
        private var steps = 0
        private var callDepth = 0

        private fun tick() {
            steps++
            if (steps > maxSteps) {
                throw LuaRuntimeError("Lua execution limit exceeded ($maxSteps steps). Infinite loop blocked.")
            }
        }

        fun execBlock(stmts: List<Stmt>, env: Env) {
            for (stmt in stmts) {
                execStmt(stmt, env)
            }
        }

        private fun execStmt(stmt: Stmt, env: Env) {
            tick()
            when (stmt) {
                is LocalDeclStmt -> {
                    val vals = stmt.values.map { eval(it, env) }
                    stmt.names.forEachIndexed { i, name ->
                        env.define(name, vals.getOrNull(i) ?: LuaNil)
                    }
                }
                is AssignStmt -> {
                    val vals = stmt.values.map { eval(it, env) }
                    stmt.targets.forEachIndexed { i, target ->
                        val v = vals.getOrNull(i) ?: LuaNil
                        when (target) {
                            is VarExpr -> env.set(target.name, v)
                            is IndexExpr -> {
                                val tbl = eval(target.target, env) as? LuaTable
                                    ?: throw LuaRuntimeError("Attempt to index non-table")
                                tbl.set(eval(target.index, env), v)
                            }
                            else -> throw LuaRuntimeError("Invalid assignment target")
                        }
                    }
                }
                is ExprStmt -> eval(stmt.expr, env)
                is IfStmt -> {
                    for ((cond, body) in stmt.branches) {
                        if (eval(cond, env).isTruthy()) {
                            execBlock(body, Env(env))
                            return
                        }
                    }
                    if (stmt.elseBody.isNotEmpty()) execBlock(stmt.elseBody, Env(env))
                }
                is WhileStmt -> {
                    while (eval(stmt.cond, env).isTruthy()) {
                        tick()
                        try {
                            execBlock(stmt.body, Env(env))
                        } catch (_: BreakSignal) {
                            break
                        }
                    }
                }
                is RepeatStmt -> {
                    do {
                        tick()
                        val loopEnv = Env(env)
                        try {
                            execBlock(stmt.body, loopEnv)
                        } catch (_: BreakSignal) {
                            break
                        }
                    } while (!eval(stmt.cond, loopEnv).isTruthy())
                }
                is NumericForStmt -> {
                    val start = eval(stmt.start, env).asNumber()
                    val end = eval(stmt.end, env).asNumber()
                    val step = stmt.step?.let { eval(it, env).asNumber() } ?: 1.0
                    if (step == 0.0) throw LuaRuntimeError("for loop step cannot be 0")
                    var i = start
                    while (if (step > 0) i <= end else i >= end) {
                        tick()
                        val loopEnv = Env(env)
                        loopEnv.define(stmt.varName, LuaNum(i))
                        try {
                            execBlock(stmt.body, loopEnv)
                        } catch (_: BreakSignal) {
                            break
                        }
                        i += step
                    }
                }
                is GenericForStmt -> {
                    val tbl = eval(stmt.tableExpr, env) as? LuaTable
                        ?: throw LuaRuntimeError("for-in expects a table")
                    val pairsToIter: List<Pair<LuaVal, LuaVal>> = if (stmt.iterKind == "ipairs") {
                        val len = tbl.arrayLength()
                        (1..len).map { idx ->
                            val k = LuaNum(idx.toDouble())
                            k to tbl.get(k)
                        }
                    } else {
                        tbl.entries.entries.map { it.key to it.value }
                    }
                    for ((k, v) in pairsToIter) {
                        tick()
                        val loopEnv = Env(env)
                        loopEnv.define(stmt.keyVar, k)
                        if (stmt.valVar != null) loopEnv.define(stmt.valVar, v)
                        try {
                            execBlock(stmt.body, loopEnv)
                        } catch (_: BreakSignal) {
                            break
                        }
                    }
                }
                is ReturnStmt -> throw ReturnSignal(stmt.values.map { eval(it, env) })
                BreakStmt -> throw BreakSignal()
            }
        }

        private fun eval(expr: Expr, env: Env): LuaVal {
            tick()
            return when (expr) {
                is NumLit -> LuaNum(expr.value)
                is StrLit -> LuaStr(expr.value)
                is BoolLit -> LuaBool(expr.value)
                NilLit -> LuaNil
                is VarExpr -> env.get(expr.name)
                is UnaryExpr -> {
                    val v = eval(expr.expr, env)
                    when (expr.op) {
                        TokType.NOT -> LuaBool(!v.isTruthy())
                        TokType.MINUS -> LuaNum(-v.asNumber())
                        TokType.HASH -> when (v) {
                            is LuaStr -> LuaNum(v.value.length.toDouble())
                            is LuaTable -> LuaNum(v.arrayLength().toDouble())
                            else -> throw LuaRuntimeError("Attempt to get length of ${v.displayString()}")
                        }
                        else -> LuaNil
                    }
                }
                is BinaryExpr -> evalBinary(expr, env)
                is TableLit -> {
                    val tbl = LuaTable()
                    var nextIndex = 1
                    expr.fields.forEach { (kExpr, vExpr) ->
                        val v = eval(vExpr, env)
                        if (kExpr == null) {
                            tbl.set(LuaNum(nextIndex.toDouble()), v)
                            nextIndex++
                        } else {
                            tbl.set(eval(kExpr, env), v)
                        }
                    }
                    tbl
                }
                is IndexExpr -> {
                    val target = eval(expr.target, env) as? LuaTable
                        ?: throw LuaRuntimeError("Attempt to index non-table")
                    target.get(eval(expr.index, env))
                }
                is FnLit -> LuaFn(expr.params, expr.body, env)
                is CallExpr -> {
                    val callee = eval(expr.callee, env)
                    val args = expr.args.map { eval(it, env) }
                    call(callee, args)
                }
            }
        }

        private fun evalBinary(expr: BinaryExpr, env: Env): LuaVal {
            if (expr.op == TokType.AND) {
                val l = eval(expr.left, env)
                return if (!l.isTruthy()) l else eval(expr.right, env)
            }
            if (expr.op == TokType.OR) {
                val l = eval(expr.left, env)
                return if (l.isTruthy()) l else eval(expr.right, env)
            }
            val l = eval(expr.left, env)
            val r = eval(expr.right, env)
            return when (expr.op) {
                TokType.PLUS -> LuaNum(l.asNumber() + r.asNumber())
                TokType.MINUS -> LuaNum(l.asNumber() - r.asNumber())
                TokType.STAR -> LuaNum(l.asNumber() * r.asNumber())
                TokType.SLASH -> LuaNum(l.asNumber() / r.asNumber())
                TokType.IDIV -> LuaNum(floor(l.asNumber() / r.asNumber()))
                TokType.PERCENT -> LuaNum(l.asNumber() % r.asNumber())
                TokType.CARET -> LuaNum(l.asNumber().pow(r.asNumber()))
                TokType.CONCAT -> LuaStr(l.displayString() + r.displayString())
                TokType.EQ -> LuaBool(l == r)
                TokType.NEQ -> LuaBool(l != r)
                TokType.LT -> LuaBool(l.asNumber() < r.asNumber())
                TokType.LTE -> LuaBool(l.asNumber() <= r.asNumber())
                TokType.GT -> LuaBool(l.asNumber() > r.asNumber())
                TokType.GTE -> LuaBool(l.asNumber() >= r.asNumber())
                else -> LuaNil
            }
        }

        private fun call(callee: LuaVal, args: List<LuaVal>): LuaVal {
            if (callDepth >= MAX_CALL_DEPTH) throw LuaRuntimeError("Max Lua call depth exceeded")
            callDepth++
            try {
                return when (callee) {
                    is LuaNativeFn -> callee.invoke(args)
                    is LuaFn -> {
                        val fnEnv = Env(callee.closure)
                        callee.params.forEachIndexed { i, p ->
                            fnEnv.define(p, args.getOrNull(i) ?: LuaNil)
                        }
                        try {
                            execBlock(callee.body, fnEnv)
                            LuaNil
                        } catch (ret: ReturnSignal) {
                            ret.values.firstOrNull() ?: LuaNil
                        }
                    }
                    else -> throw LuaRuntimeError("Attempt to call non-function '${callee.displayString()}'")
                }
            } finally {
                callDepth--
            }
        }
    }
}
