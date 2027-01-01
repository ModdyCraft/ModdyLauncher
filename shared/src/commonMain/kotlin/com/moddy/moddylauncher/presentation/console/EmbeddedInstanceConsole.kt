package com.moddy.moddylauncher.presentation.console

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.core.process.ConsoleLogLevel
import com.moddy.moddylauncher.core.process.InstanceConsoleSession
import com.moddy.moddylauncher.presentation.components.ModdyButton
import com.moddy.moddylauncher.presentation.components.ModdyButtonVariant
import com.moddy.moddylauncher.presentation.components.ModdyIcons
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File

private enum class ConsoleLevelFilter {
    ALL,
    ERROR,
    WARN,
    INFO,
}

/**
 * Clean Modrinth-style Logs view:
 * - Row 1: Search input + compact Copy / Clear / Expand icon buttons (zero truncation)
 * - Row 2: Subtle filter pills (All / Error / Warn / Info) + subtle crash hint chip if crashed
 * - Borderless monospace log area directly on #111316 with generous padding
 */
@Composable
fun EmbeddedInstanceConsole(
    session: InstanceConsoleSession?,
    @Suppress("UNUSED_PARAMETER") onStopGame: () -> Unit,
    onClearConsole: () -> Unit,
    isFullWindow: Boolean = false,
    onToggleFullWindow: (() -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") onExitConsole: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val inputShape = RoundedCornerShape(10.dp)
    val pillShape = RoundedCornerShape(8.dp)

    var levelFilter by remember { mutableStateOf(ConsoleLevelFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var copiedFeedback by remember { mutableStateOf(false) }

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
        if (trimmedQuery.isBlank()) byLevel else byLevel.filter { it.text.contains(trimmedQuery, ignoreCase = true) }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(filteredLines.size) {
        if (filteredLines.isNotEmpty()) {
            listState.scrollToItem(filteredLines.lastIndex)
        }
    }

    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback) {
            delay(1_800L)
            copiedFeedback = false
        }
    }

    val errorColor = ModdyColors.DangerBright
    val warnColor = Color(0xFFFBBF24)
    val downloadColor = ModdyColors.Info
    val successColor = ModdyColors.Accent
    val systemColor = ModdyColors.TextSecondary
    val infoColor = ModdyColors.TextPrimary.copy(alpha = 0.88f)

    val errorCount = remember(lines) { lines.count { it.level == ConsoleLogLevel.ERROR } }
    val warnCount = remember(lines) { lines.count { it.level == ConsoleLogLevel.WARN } }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        // Row 1: Sleek search bar + compact Copy / Clear / Expand buttons
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(inputShape)
                    .background(ModdyColors.PanelBg)
                    .padding(horizontal = 12.dp),
            ) {
                Icon(
                    imageVector = ModdyIcons.Search,
                    contentDescription = null,
                    tint = ModdyColors.TextDim,
                    modifier = Modifier.size(15.dp),
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = tr("console.search_placeholder"),
                            color = ModdyColors.TextDim,
                            fontSize = 12.5.sp,
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = ModdyColors.TextPrimary,
                            fontSize = 12.5.sp,
                        ),
                        cursorBrush = SolidColor(ModdyColors.Accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Icon(
                        imageVector = ModdyIcons.Close,
                        contentDescription = null,
                        tint = ModdyColors.TextSecondary,
                        modifier = Modifier
                            .size(14.dp)
                            .clickable { searchQuery = "" }
                            .pointerHoverIcon(PointerIcon.Hand),
                    )
                }
            }

            ModdyButton(
                text = if (copiedFeedback) tr("console.copied") else tr("console.copy_all"),
                icon = if (copiedFeedback) ModdyIcons.Check else ModdyIcons.Copy,
                variant = ModdyButtonVariant.Secondary,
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

            ModdyButton(
                text = "",
                icon = ModdyIcons.Delete,
                variant = ModdyButtonVariant.Ghost,
                enabled = lines.isNotEmpty(),
                onClick = onClearConsole,
            )

            if (onToggleFullWindow != null) {
                ModdyButton(
                    text = "",
                    icon = if (isFullWindow) ModdyIcons.RestoreWindow else ModdyIcons.Fullscreen,
                    variant = ModdyButtonVariant.Secondary,
                    onClick = onToggleFullWindow,
                )
            }
        }

        // Row 2: Subtle filter pills (All, Error, Warn, Info) + optional subtle crash hint chip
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
                    ConsoleLevelFilter.ERROR to if (errorCount > 0) "Error ($errorCount)" else "Error",
                    ConsoleLevelFilter.WARN to if (warnCount > 0) "Warn ($warnCount)" else "Warn",
                    ConsoleLevelFilter.INFO to "Info",
                ).forEach { (filter, label) ->
                    val active = levelFilter == filter
                    Box(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(if (active) ModdyColors.SurfaceElevated else ModdyColors.PanelBg.copy(alpha = 0.6f))
                            .clickable { levelFilter = filter }
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = label,
                            color = when {
                                active && filter == ConsoleLevelFilter.ERROR -> errorColor
                                active && filter == ConsoleLevelFilter.WARN -> warnColor
                                active -> ModdyColors.Accent
                                else -> ModdyColors.TextSecondary
                            },
                            fontSize = 11.5.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            // Subtle compact status / crash hint (no massive red banner)
            val diagnosis = session?.lastCrashDiagnosis
            if (diagnosis != null && session.isRunning.not()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(pillShape)
                        .background(ModdyColors.PanelBg)
                        .clickable {
                            diagnosis.crashReportPath?.let { path ->
                                scope.launch(Dispatchers.IO) {
                                    val file = File(path)
                                    if (file.exists() && Desktop.isDesktopSupported()) {
                                        runCatching { Desktop.getDesktop().open(file) }
                                    }
                                }
                            }
                        }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(errorColor),
                    )
                    Text(
                        text = "${diagnosis.title} (code ${diagnosis.exitCode})",
                        color = ModdyColors.TextSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Borderless Monospace Log Area directly on #111316
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ModdyColors.InputBg)
                .padding(16.dp),
        ) {
            if (filteredLines.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Icon(
                        imageVector = ModdyIcons.Terminal,
                        contentDescription = null,
                        tint = ModdyColors.TextDim,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (lines.isEmpty()) tr("console.empty_title") else tr("console.filter_empty"),
                        color = ModdyColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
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
                                lineHeight = 18.sp,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}
