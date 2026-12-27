package com.moddy.moddylauncher.presentation.console

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.process.ConsoleLogLevel
import com.moddy.moddylauncher.core.process.CrashDiagnosis
import com.moddy.moddylauncher.core.process.InstanceConsoleSession
import com.moddy.moddylauncher.presentation.components.L4DBadge
import com.moddy.moddylauncher.presentation.components.L4DButton
import com.moddy.moddylauncher.presentation.components.L4DButtonVariant
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.L4DTheme
import com.moddy.moddylauncher.presentation.theme.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File

private enum class ConsoleLevelFilter {
    ALL,
    INFO,
    WARN,
    ERROR,
}

/**
 * Embedded, virtualized, multi-line selectable console panel rendered directly inside
 * each instance's Detail View.
 *
 * Supports:
 * - Virtualized `LazyColumn` rendering for smooth performance on large logs
 * - Inline keyword search & log-level filtering (`ALL`, `INFO`, `WARN`, `ERROR`)
 * - Smart auto-scroll toggle
 * - Actionable crash diagnosis banner with Copy Crash Summary & Open Crash Report
 * - Copy All, Export Log, Open Logs Folder, Clear Console, Stop Game, Full Window & Exit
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
    val scope = rememberCoroutineScope()

    var autoScroll by remember { mutableStateOf(true) }
    var levelFilter by remember { mutableStateOf(ConsoleLevelFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var copiedFeedback by remember { mutableStateOf(false) }
    var exportedFeedback by remember { mutableStateOf(false) }

    val lines = session?.lines.orEmpty()
    val trimmedQuery = searchQuery.trim()
    val filteredLines = remember(lines, levelFilter, trimmedQuery) {
        val byLevel = when (levelFilter) {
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
        if (trimmedQuery.isBlank()) {
            byLevel
        } else {
            byLevel.filter { it.text.contains(trimmedQuery, ignoreCase = true) }
        }
    }

    val listState = rememberLazyListState()
    val isAtBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf true
            lastVisible >= (info.totalItemsCount - 2).coerceAtLeast(0)
        }
    }

    LaunchedEffect(filteredLines.size, autoScroll) {
        if (autoScroll && filteredLines.isNotEmpty()) {
            listState.scrollToItem(filteredLines.lastIndex)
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

    val errorCount = remember(lines) { lines.count { it.level == ConsoleLogLevel.ERROR } }
    val warnCount = remember(lines) { lines.count { it.level == ConsoleLogLevel.WARN } }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        // 2-row responsive control bar
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(L4DColors.SurfaceElevated)
                .border(1.dp, L4DColors.Border, cardShape)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            // Row 1: Live status + primary actions
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val statusDotColor = when {
                        session?.isRunning == true -> L4DColors.StatusReady
                        session?.lastExitCode != null && session.lastExitCode != 0 -> L4DColors.DangerBright
                        else -> L4DColors.TextDim
                    }
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(statusDotColor),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = when {
                                session?.isRunning == true -> {
                                    val pidSuffix = session.pid?.let { " • PID $it" }.orEmpty()
                                    "${tr("console.status_running")}$pidSuffix"
                                }

                                session?.lastExitCode != null && session.lastExitCode != 0 ->
                                    tr("console.status_crashed", session.lastExitCode)

                                else -> tr("console.status_stopped")
                            },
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
                    L4DButton(
                        text = if (copiedFeedback) tr("console.copied") else tr("console.copy_all"),
                        icon = if (copiedFeedback) L4DIcons.Check else L4DIcons.Copy,
                        variant = L4DButtonVariant.Secondary,
                        enabled = filteredLines.isNotEmpty(),
                        onClick = {
                            runCatching {
                                val fullText = filteredLines.joinToString("\n") { it.text }
                                Toolkit.getDefaultToolkit().systemClipboard
                                    .setContents(StringSelection(fullText), null)
                                copiedFeedback = true
                            }
                        },
                    )

                    if (session != null) {
                        L4DButton(
                            text = tr("console.open_logs"),
                            icon = L4DIcons.Folder,
                            variant = L4DButtonVariant.Secondary,
                            onClick = {
                                scope.launch(Dispatchers.IO) {
                                    val profileDir = LauncherPaths.newProfile(session.instanceId.toString()).root
                                    val logsDir = File(profileDir, "logs").apply { mkdirs() }
                                    runCatching {
                                        if (Desktop.isDesktopSupported()) {
                                            Desktop.getDesktop().open(logsDir)
                                        }
                                    }
                                }
                            },
                        )
                    }

                    val exportDialogTitle = tr("console.export_title")
                    L4DButton(
                        text = if (exportedFeedback) tr("console.exported") else tr("console.export"),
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
                                    title = exportDialogTitle,
                                    defaultFileName = "${safeName}_console.log",
                                    filters = filters,
                                ) ?: return@launch
                                val ok = withContext(Dispatchers.IO) {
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
                            text = if (isFullWindow) tr("console.restore_window") else tr("console.full_window"),
                            icon = if (isFullWindow) L4DIcons.RestoreWindow else L4DIcons.Fullscreen,
                            variant = L4DButtonVariant.Secondary,
                            onClick = onToggleFullWindow,
                        )
                    }

                    if (onExitConsole != null) {
                        L4DButton(
                            text = tr("console.exit_console"),
                            icon = L4DIcons.Close,
                            variant = L4DButtonVariant.Primary,
                            onClick = onExitConsole,
                        )
                    }
                }
            }

            HorizontalDivider(color = L4DColors.Border.copy(alpha = 0.7f))

            // Row 2: Log level filter pills + Inline search box + Auto-scroll toggle
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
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
                        Box(
                            modifier = Modifier
                                .clip(pillShape)
                                .background(if (active) pillColor.copy(alpha = 0.2f) else L4DColors.PanelBg)
                                .border(1.dp, if (active) pillColor else L4DColors.Border, pillShape)
                                .clickable { levelFilter = filter }
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = label,
                                color = if (active) L4DColors.TextPrimary else L4DColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }

                    // Inline keyword search inside console logs
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .widthIn(min = 170.dp, max = 260.dp)
                            .clip(pillShape)
                            .background(L4DColors.InputBg)
                            .border(
                                1.dp,
                                if (searchQuery.isNotBlank()) L4DColors.Accent else L4DColors.Border,
                                pillShape,
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = L4DIcons.Search,
                            contentDescription = null,
                            tint = L4DColors.TextDim,
                            modifier = Modifier.size(13.dp),
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = tr("console.search_placeholder"),
                                    color = L4DColors.TextDim,
                                    fontSize = 11.sp,
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = L4DColors.TextPrimary,
                                    fontSize = 11.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                ),
                                cursorBrush = SolidColor(L4DColors.Accent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            Icon(
                                imageVector = L4DIcons.Close,
                                contentDescription = "Clear search",
                                tint = L4DColors.TextSecondary,
                                modifier = Modifier
                                    .size(13.dp)
                                    .clickable { searchQuery = "" }
                                    .pointerHoverIcon(PointerIcon.Hand),
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!isAtBottom && filteredLines.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .clip(pillShape)
                                .background(L4DColors.PanelBg)
                                .border(1.dp, L4DColors.Border, pillShape)
                                .clickable {
                                    autoScroll = true
                                    scope.launch { listState.scrollToItem(filteredLines.lastIndex) }
                                }
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = tr("console.jump_bottom"),
                                color = L4DColors.Accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .clip(pillShape)
                            .background(if (autoScroll) L4DColors.Accent.copy(alpha = 0.18f) else L4DColors.PanelBg)
                            .border(1.dp, if (autoScroll) L4DColors.Accent else L4DColors.Border, pillShape)
                            .clickable { autoScroll = !autoScroll }
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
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
                        )
                    }
                }
            }
        }

        // Actionable Crash Diagnosis Banner when Minecraft exits abnormally
        val crashDiagnosis = session?.lastCrashDiagnosis
        if (crashDiagnosis != null && session.isRunning.not()) {
            CrashDiagnosisBanner(
                diagnosis = crashDiagnosis,
                onCopySummary = {
                    val summaryText = buildString {
                        appendLine("ModdyLauncher Crash Diagnosis")
                        appendLine("Cause: ${crashDiagnosis.title} (exit code ${crashDiagnosis.exitCode})")
                        appendLine("Summary: ${crashDiagnosis.summary}")
                        crashDiagnosis.suggestions.forEach { appendLine("- $it") }
                        crashDiagnosis.crashReportPath?.let { appendLine("Crash Report: $it") }
                    }
                    runCatching {
                        Toolkit.getDefaultToolkit().systemClipboard
                            .setContents(StringSelection(summaryText), null)
                        copiedFeedback = true
                    }
                },
                onOpenCrashReport = crashDiagnosis.crashReportPath?.let { path ->
                    {
                        scope.launch(Dispatchers.IO) {
                            val file = File(path)
                            if (file.exists() && Desktop.isDesktopSupported()) {
                                runCatching { Desktop.getDesktop().open(file) }
                            }
                        }
                    }
                },
            )
        }

        // Virtualized selectable console viewport (smooth scrolling even at 1,000+ lines)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(cardShape)
                .background(L4DColors.InputBg)
                .border(1.dp, L4DColors.Border, cardShape)
                .padding(horizontal = 14.dp, vertical = 10.dp),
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
                SelectionContainer(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(
                            items = filteredLines,
                            key = { it.id },
                        ) { line ->
                            val color = when (line.level) {
                                ConsoleLogLevel.ERROR -> errorColor
                                ConsoleLogLevel.WARN -> warnColor
                                ConsoleLogLevel.DOWNLOAD -> downloadColor
                                ConsoleLogLevel.SUCCESS -> successColor
                                ConsoleLogLevel.SYSTEM -> systemColor
                                ConsoleLogLevel.INFO -> infoColor
                            }
                            Text(
                                text = line.text,
                                color = color,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }

        // Footer hint + single line counter badge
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

@Composable
private fun CrashDiagnosisBanner(
    diagnosis: CrashDiagnosis,
    onCopySummary: () -> Unit,
    onOpenCrashReport: (() -> Unit)?,
) {
    val style = L4DTheme.style
    val shape = RoundedCornerShape(style.inputCornerRadiusDp.dp)

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(L4DColors.DangerBright.copy(alpha = 0.12f))
            .border(1.dp, L4DColors.DangerBright.copy(alpha = 0.55f), shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = L4DIcons.Warning,
                    contentDescription = null,
                    tint = L4DColors.DangerBright,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "${diagnosis.title} (exit code ${diagnosis.exitCode})",
                    color = L4DColors.TextPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                L4DButton(
                    text = tr("console.copy_crash"),
                    icon = L4DIcons.Copy,
                    variant = L4DButtonVariant.Secondary,
                    onClick = onCopySummary,
                )
                if (onOpenCrashReport != null) {
                    L4DButton(
                        text = tr("console.open_crash_report"),
                        icon = L4DIcons.Folder,
                        variant = L4DButtonVariant.Primary,
                        onClick = onOpenCrashReport,
                    )
                }
            }
        }
        Text(
            text = diagnosis.summary,
            color = L4DColors.TextSecondary,
            fontSize = 12.sp,
        )
        diagnosis.suggestions.forEach { hint ->
            Text(
                text = "• $hint",
                color = L4DColors.TextPrimary.copy(alpha = 0.9f),
                fontSize = 11.5.sp,
            )
        }
    }
}
