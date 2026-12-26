package com.moddy.moddylauncher.presentation.console

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.core.process.ConsoleLogLevel
import com.moddy.moddylauncher.core.process.EmbeddedConsoleLine
import com.moddy.moddylauncher.core.process.InstanceConsoleSession
import com.moddy.moddylauncher.presentation.components.L4DBadge
import com.moddy.moddylauncher.presentation.components.L4DButton
import com.moddy.moddylauncher.presentation.components.L4DButtonVariant
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.L4DTheme
import com.moddy.moddylauncher.presentation.theme.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.moddy.moddylauncher.core.platform.platformCopyToClipboard

private enum class ConsoleLevelFilter {
    ALL,
    INFO,
    WARN,
    ERROR,
}

/**
 * Fully embedded, multi-line selectable console panel rendered directly inside
 * each instance's Detail View. Replaces the old pop-out ConsoleDialog window.
 *
 * Supports mouse text selection & Ctrl+C copy across lines (`SelectionContainer`),
 * color-coded log levels (INFO, WARN, ERROR, SYSTEM, DOWNLOAD, SUCCESS),
 * auto-scroll toggle, level filter, Clear Console, Stop Game, and Copy All.
 */
@Composable
fun EmbeddedInstanceConsole(
    session: InstanceConsoleSession?,
    onStopGame: () -> Unit,
    onClearConsole: () -> Unit,
    isFullWindow: Boolean = false,
    onToggleFullWindow: (() -> Unit)? = null,
    onExitConsole: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val style = L4DTheme.style
    val cardShape = RoundedCornerShape(style.inputCornerRadiusDp.dp)
    val pillShape = RoundedCornerShape(style.badgeCornerRadiusDp.dp)
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    var autoScroll by remember { mutableStateOf(true) }
    var levelFilter by remember { mutableStateOf(ConsoleLevelFilter.ALL) }
    var copiedFeedback by remember { mutableStateOf(false) }
    var exportedFeedback by remember { mutableStateOf(false) }

    val lines = session?.lines.orEmpty()
    val filteredLines = remember(lines, levelFilter) {
        when (levelFilter) {
            ConsoleLevelFilter.ALL -> lines
            ConsoleLevelFilter.INFO -> lines.filter {
                it.level == ConsoleLogLevel.INFO ||
                    it.level == ConsoleLogLevel.SYSTEM ||
                    it.level == ConsoleLogLevel.DOWNLOAD ||
                    it.level == ConsoleLogLevel.SUCCESS
            }

            ConsoleLevelFilter.WARN -> lines.filter { it.level == ConsoleLogLevel.WARN }
            ConsoleLevelFilter.ERROR -> lines.filter { it.level == ConsoleLogLevel.ERROR }
        }
    }

    val scrollState = rememberScrollState()
    LaunchedEffect(filteredLines.size, autoScroll) {
        if (autoScroll && filteredLines.isNotEmpty()) {
            scrollState.scrollTo(scrollState.maxValue)
        }
    }

    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback) {
            delay(2_000L)
            copiedFeedback = false
        }
    }

    LaunchedEffect(exportedFeedback) {
        if (exportedFeedback) {
            delay(2_500L)
            exportedFeedback = false
        }
    }

    val errorColor = L4DColors.DangerBright
    val warnColor = L4DColors.AccentBright
    val downloadColor = L4DColors.Info
    val successColor = L4DColors.StatusReady
    val systemColor = L4DColors.Accent
    val infoColor = L4DColors.TextPrimary.copy(alpha = 0.9f)

    val annotatedText = remember(filteredLines, errorColor, warnColor, downloadColor, successColor, systemColor, infoColor) {
        buildAnnotatedString {
            filteredLines.forEachIndexed { idx, line ->
                val color = when (line.level) {
                    ConsoleLogLevel.ERROR -> errorColor
                    ConsoleLogLevel.WARN -> warnColor
                    ConsoleLogLevel.DOWNLOAD -> downloadColor
                    ConsoleLogLevel.SUCCESS -> successColor
                    ConsoleLogLevel.SYSTEM -> systemColor
                    ConsoleLogLevel.INFO -> infoColor
                }
                withStyle(SpanStyle(color = color)) {
                    append(line.text)
                }
                if (idx < filteredLines.lastIndex) {
                    append('\n')
                }
            }
        }
    }

    val errorCount = remember(lines) { lines.count { it.level == ConsoleLogLevel.ERROR } }
    val warnCount = remember(lines) { lines.count { it.level == ConsoleLogLevel.WARN } }

    val windowLayout = com.moddy.moddylauncher.presentation.theme.LocalWindowLayout.current
    val isCompact = windowLayout.isCompact

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        val statusDotColor by androidx.compose.animation.animateColorAsState(
            targetValue = when {
                session?.isRunning == true -> L4DColors.StatusReady
                session?.lastExitCode != null && session.lastExitCode != 0 -> L4DColors.DangerBright
                else -> L4DColors.TextDim
            },
            animationSpec = androidx.compose.animation.core.tween(style.animMs(180)),
            label = "console_status_dot",
        )
        val statusLabel = when {
            session?.isRunning == true -> {
                val pidSuffix = session.pid?.let { " • PID $it" }.orEmpty()
                "${tr("console.status_running")}$pidSuffix"
            }
            session?.lastExitCode != null && session.lastExitCode != 0 ->
                tr("console.status_crashed", session.lastExitCode)
            else -> tr("console.status_stopped")
        }

        val consoleActions: @Composable () -> Unit = {
            L4DButton(
                text = if (copiedFeedback) tr("console.copied") else tr("console.copy_all"),
                icon = if (copiedFeedback) L4DIcons.Check else L4DIcons.Copy,
                variant = L4DButtonVariant.Secondary,
                enabled = filteredLines.isNotEmpty(),
                onClick = {
                    val fullText = filteredLines.joinToString("\n") { it.text }
                    if (platformCopyToClipboard(fullText)) {
                        copiedFeedback = true
                    }
                },
            )

            L4DButton(
                text = if (exportedFeedback) "Exported" else "Export",
                icon = if (exportedFeedback) L4DIcons.Check else L4DIcons.Upload,
                variant = L4DButtonVariant.Secondary,
                enabled = filteredLines.isNotEmpty(),
                onClick = {
                    val snapshot = filteredLines.joinToString("\n") { it.text }
                    val safeName = (session?.instanceName?.ifBlank { "console" } ?: "console")
                        .replace(Regex("[^A-Za-z0-9._-]"), "_")
                    scope.launch {
                        val filters = listOf(
                            com.moddy.moddylauncher.core.files.FilePickerFilter("Log File (*.log)", listOf("log", "txt")),
                        )
                        val target = com.moddy.moddylauncher.core.files.FilePickerController.pick(
                            mode = com.moddy.moddylauncher.core.files.FilePickerMode.SAVE_FILE,
                            title = "Export Console Log",
                            defaultFileName = "${safeName}_console.log",
                            filters = filters,
                        ) ?: return@launch
                        val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            runCatching {
                                target.parentFile?.mkdirs()
                                target.writeText(snapshot, Charsets.UTF_8)
                                true
                            }.getOrDefault(false)
                        }
                        if (ok) exportedFeedback = true
                    }
                },
            )

            L4DButton(
                text = tr("console.clear"),
                icon = L4DIcons.Delete,
                variant = L4DButtonVariant.Ghost,
                enabled = lines.isNotEmpty(),
                onClick = onClearConsole,
            )

            if (session?.isRunning == true) {
                L4DButton(
                    text = tr("console.stop_game"),
                    icon = L4DIcons.Stop,
                    variant = L4DButtonVariant.Danger,
                    onClick = onStopGame,
                )
            }

            if (onToggleFullWindow != null) {
                L4DButton(
                    text = if (isFullWindow) "Restore" else "Full Window",
                    icon = if (isFullWindow) L4DIcons.RestoreWindow else L4DIcons.Fullscreen,
                    variant = L4DButtonVariant.Secondary,
                    onClick = onToggleFullWindow,
                )
            }

            if (onExitConsole != null) {
                L4DButton(
                    text = "Exit Console",
                    icon = L4DIcons.Close,
                    variant = L4DButtonVariant.Primary,
                    onClick = onExitConsole,
                )
            }
        }

        val filterPillsRow: @Composable () -> Unit = {
            listOf(
                ConsoleLevelFilter.ALL to tr("downloads.filter.all"),
                ConsoleLevelFilter.INFO to "INFO",
                ConsoleLevelFilter.WARN to if (warnCount > 0) "WARN ($warnCount)" else "WARN",
                ConsoleLevelFilter.ERROR to if (errorCount > 0) "ERROR ($errorCount)" else "ERROR",
            ).forEach { (filter, label) ->
                val active = levelFilter == filter
                val pillColor = when (filter) {
                    ConsoleLevelFilter.ERROR -> L4DColors.DangerBright
                    ConsoleLevelFilter.WARN -> L4DColors.AccentBright
                    else -> L4DColors.Accent
                }
                val bgColor by androidx.compose.animation.animateColorAsState(
                    targetValue = if (active) pillColor.copy(alpha = 0.2f) else L4DColors.PanelBg,
                    animationSpec = androidx.compose.animation.core.tween(style.animMs(130)),
                    label = "console_filter_bg",
                )
                val borderColor by androidx.compose.animation.animateColorAsState(
                    targetValue = if (active) pillColor else L4DColors.Border,
                    animationSpec = androidx.compose.animation.core.tween(style.animMs(130)),
                    label = "console_filter_border",
                )
                Box(
                    modifier = Modifier
                        .clip(pillShape)
                        .background(bgColor)
                        .border(1.dp, borderColor, pillShape)
                        .clickable { levelFilter = filter }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = label,
                        color = if (active) L4DColors.TextPrimary else L4DColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        softWrap = false,
                        maxLines = 1,
                    )
                }
            }
        }

        val autoScrollPill: @Composable () -> Unit = {
            val autoBg by androidx.compose.animation.animateColorAsState(
                targetValue = if (autoScroll) L4DColors.Accent.copy(alpha = 0.18f) else L4DColors.PanelBg,
                animationSpec = androidx.compose.animation.core.tween(style.animMs(130)),
                label = "console_autoscroll_bg",
            )
            val autoBorder by androidx.compose.animation.animateColorAsState(
                targetValue = if (autoScroll) L4DColors.Accent else L4DColors.Border,
                animationSpec = androidx.compose.animation.core.tween(style.animMs(130)),
                label = "console_autoscroll_border",
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(pillShape)
                    .background(autoBg)
                    .border(1.dp, autoBorder, pillShape)
                    .clickable { autoScroll = !autoScroll }
                    .pointerHoverIcon(PointerIcon.Hand)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (autoScroll) L4DColors.StatusReady else L4DColors.TextDim),
                )
                Text(
                    text = tr("console.auto_scroll"),
                    color = if (autoScroll) L4DColors.TextPrimary else L4DColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    softWrap = false,
                    maxLines = 1,
                )
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(L4DColors.SurfaceElevated)
                .border(1.dp, L4DColors.Border, cardShape)
                .padding(horizontal = if (isCompact) 10.dp else 14.dp, vertical = 10.dp),
        ) {
            if (isCompact) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(statusDotColor))
                    Text(
                        text = statusLabel,
                        color = L4DColors.TextPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                    L4DBadge(text = "${filteredLines.size}/${lines.size}", accentColor = L4DColors.TextSecondary)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    consoleActions()
                }
                androidx.compose.material3.HorizontalDivider(color = L4DColors.Border.copy(alpha = 0.7f))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    filterPillsRow()
                    autoScrollPill()
                }
            } else {
                // Row 1: Live status + instance title + primary actions (Desktop unchanged)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(statusDotColor),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = statusLabel,
                                color = L4DColors.TextPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            if (isFullWindow && !session?.instanceName.isNullOrBlank()) {
                                Text(
                                    text = "${session.instanceName} (${session.version})",
                                    color = L4DColors.TextSecondary,
                                    fontSize = 11.sp,
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        consoleActions()
                    }
                }

                androidx.compose.material3.HorizontalDivider(color = L4DColors.Border.copy(alpha = 0.7f))

                // Row 2: Log level filter pills + Auto-scroll toggle + line counter
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        filterPillsRow()
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        autoScrollPill()
                        L4DBadge(
                            text = "${filteredLines.size} / ${lines.size}",
                            accentColor = L4DColors.TextSecondary,
                        )
                    }
                }
            }
        }

        // Selectable, copyable console viewport (Ctrl+C supported natively via SelectionContainer)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(cardShape)
                .background(L4DColors.InputBg)
                .border(1.dp, L4DColors.Border, cardShape)
                .padding(14.dp),
        ) {
            if (filteredLines.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Icon(
                        imageVector = L4DIcons.Terminal,
                        contentDescription = null,
                        tint = L4DColors.TextDim,
                        modifier = Modifier.size(30.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (lines.isEmpty()) tr("console.empty_title") else tr("console.filter_empty"),
                        color = L4DColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = tr("console.select_hint"),
                        color = L4DColors.TextDim,
                        fontSize = 11.5.sp,
                    )
                }
            } else {
                SelectionContainer(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState),
                ) {
                    Text(
                        text = annotatedText,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Subtle footer hint for keyboard copy
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = tr("console.select_hint"),
                color = L4DColors.TextDim,
                fontSize = 11.sp,
            )
            L4DBadge(
                text = "${filteredLines.size} / ${lines.size}",
                accentColor = L4DColors.TextSecondary,
            )
        }
    }
}
