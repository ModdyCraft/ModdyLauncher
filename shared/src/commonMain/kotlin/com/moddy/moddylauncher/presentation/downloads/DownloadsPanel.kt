package com.moddy.moddylauncher.presentation.downloads

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.core.util.ByteFormatter
import com.moddy.moddylauncher.domain.model.DownloadTask
import com.moddy.moddylauncher.domain.model.DownloadTaskKind
import com.moddy.moddylauncher.domain.model.DownloadTaskStatus
import com.moddy.moddylauncher.presentation.components.ModdyBadge
import com.moddy.moddylauncher.presentation.components.ModdyButton
import com.moddy.moddylauncher.presentation.components.ModdyButtonVariant
import com.moddy.moddylauncher.presentation.components.ModdyIcons
import com.moddy.moddylauncher.presentation.components.ModdyPanel
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
import com.moddy.moddylauncher.presentation.theme.tr

private enum class DownloadsFilter {
    ALL,
    ACTIVE,
    FAILED,
    COMPLETED,
}

@Composable
fun DownloadsPanel(
    tasks: List<DownloadTask>,
    onCancelTask: (String) -> Unit,
    onRetryTask: (String) -> Unit,
    onClearCompleted: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onClose: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    DownloadsManagerScreen(
        tasks = tasks,
        onCancelTask = onCancelTask,
        onRetryTask = onRetryTask,
        onClearCompleted = onClearCompleted,
        modifier = modifier,
    )
}

/**
 * Epic Games Launcher-style Downloads Manager:
 * - Active Download Hero Card at top (thumbnail, large blue progress bar, speed, bytes, ETA, Cancel)
 * - Queued section below
 * - Completed / Failed History section with Retry and Clear History actions
 */
@Composable
private fun DownloadsManagerScreen(
    tasks: List<DownloadTask>,
    onCancelTask: (String) -> Unit,
    onRetryTask: (String) -> Unit,
    onClearCompleted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeHero = remember(tasks) { tasks.firstOrNull { it.status == DownloadTaskStatus.RUNNING } }
    val queuedTasks = remember(tasks, activeHero) {
        tasks.filter { it.isActive && it.id != activeHero?.id }
    }
    val historyTasks = remember(tasks) { tasks.filter { !it.isActive } }
    val clearableCount = remember(historyTasks) {
        historyTasks.count { it.status == DownloadTaskStatus.COMPLETED || it.status == DownloadTaskStatus.CANCELLED }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp),
    ) {
        // Header Row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = tr("downloads.title"),
                    color = ModdyColors.TextPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = tr("downloads.subtitle"),
                    color = ModdyColors.TextSecondary,
                    fontSize = 12.5.sp,
                )
            }
            if (clearableCount > 0) {
                ModdyButton(
                    text = tr("downloads.clear_completed"),
                    variant = ModdyButtonVariant.Secondary,
                    onClick = onClearCompleted,
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        if (tasks.isEmpty()) {
            EmptyDownloadsCard(modifier = Modifier.fillMaxWidth().weight(1f))
            return
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            // 1. Active Download Hero Card
            if (activeHero != null) {
                item(key = "hero_${activeHero.id}") {
                    Text(
                        text = tr("epic.downloads_active_now").uppercase(),
                        color = ModdyColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    ActiveDownloadHeroCard(
                        task = activeHero,
                        onCancel = { onCancelTask(activeHero.id) },
                    )
                }
            }

            // 2. Queued Tasks
            if (queuedTasks.isNotEmpty()) {
                item(key = "queued_header") {
                    Text(
                        text = "${tr("epic.downloads_up_next").uppercase()} (${queuedTasks.size})",
                        color = ModdyColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                    )
                }
                items(queuedTasks, key = { it.id }) { task ->
                    DownloadQueueItem(
                        task = task,
                        onCancel = { onCancelTask(task.id) },
                        onRetry = { onRetryTask(task.id) },
                    )
                }
            }

            // 3. Completed & Failed History
            if (historyTasks.isNotEmpty()) {
                item(key = "history_header") {
                    Text(
                        text = "${tr("epic.downloads_history").uppercase()} (${historyTasks.size})",
                        color = ModdyColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                    )
                }
                items(historyTasks, key = { it.id }) { task ->
                    DownloadQueueItem(
                        task = task,
                        onCancel = { onCancelTask(task.id) },
                        onRetry = { onRetryTask(task.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveDownloadHeroCard(
    task: DownloadTask,
    onCancel: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    val animatedProgress by animateFloatAsState(
        targetValue = task.progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 160),
        label = "hero_dl_progress",
    )
    val percent = (animatedProgress * 100).toInt().coerceIn(0, 100)
    val bytesText = when {
        task.totalBytes > 0L -> "${ByteFormatter.format(task.downloadedBytes)} / ${ByteFormatter.format(task.totalBytes)}"
        task.downloadedBytes > 0L -> ByteFormatter.format(task.downloadedBytes)
        else -> ""
    }
    val speedText = ByteFormatter.formatSpeed(task.speedBytesPerSec)
    val etaText = formatEta(task.downloadedBytes, task.totalBytes, task.speedBytesPerSec)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        ModdyColors.SurfaceElevated,
                        ModdyColors.PanelBg,
                    ),
                ),
            )
            .border(1.dp, ModdyColors.Accent.copy(alpha = 0.55f), shape)
            .padding(20.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            // Thumbnail badge
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ModdyColors.Accent.copy(alpha = 0.16f))
                    .border(1.dp, ModdyColors.Accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
            ) {
                Icon(
                    imageVector = ModdyIcons.Download,
                    contentDescription = null,
                    tint = ModdyColors.AccentBright,
                    modifier = Modifier.size(26.dp),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = task.title,
                        color = ModdyColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    ModdyBadge(text = kindLabel(task.kind), accentColor = ModdyColors.AccentBright)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = listOf(task.stage, task.detail).filter { it.isNotBlank() }.joinToString("  \u2022  "),
                    color = ModdyColors.TextSecondary,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (task.canCancel) {
                ModdyButton(
                    text = tr("common.cancel"),
                    icon = ModdyIcons.Close,
                    variant = ModdyButtonVariant.Secondary,
                    onClick = onCancel,
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // Large Epic Vibrant Blue Progress Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(ModdyColors.InputBg),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animatedProgress.coerceAtLeast(0.02f))
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(ModdyColors.Accent, ModdyColors.AccentBright),
                        ),
                    ),
            )
        }

        Spacer(Modifier.height(10.dp))

        // Telemetry Strip: % | Downloaded / Total | Speed | ETA
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "$percent%",
                color = ModdyColors.AccentBright,
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if (bytesText.isNotBlank()) {
                    Text(
                        text = bytesText,
                        color = ModdyColors.TextSecondary,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                if (speedText.isNotBlank()) {
                    Text(
                        text = speedText,
                        color = ModdyColors.TextPrimary,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (etaText.isNotBlank()) {
                    Text(
                        text = "${tr("epic.downloads_eta")}: $etaText",
                        color = ModdyColors.TextSecondary,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyDownloadsCard(modifier: Modifier = Modifier) {
    val emptyShape = RoundedCornerShape(ModdyTheme.style.panelCornerRadiusDp.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(emptyShape)
            .background(ModdyColors.PanelBg)
            .border(1.dp, ModdyColors.Border, emptyShape)
            .padding(28.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = ModdyIcons.Download,
                contentDescription = null,
                tint = ModdyColors.TextDim,
                modifier = Modifier.size(36.dp),
            )
            Text(
                text = tr("downloads.empty_title"),
                color = ModdyColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = tr("downloads.empty_desc"),
                color = ModdyColors.TextSecondary,
                fontSize = 12.5.sp,
            )
        }
    }
}

@Composable
fun DownloadQueueItem(
    task: DownloadTask,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = ModdyTheme.style
    val cardShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
    val animatedProgress by animateFloatAsState(
        targetValue = task.progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = style.animMs(160)),
        label = "task_progress_${task.id}",
    )

    val statusColor = when (task.status) {
        DownloadTaskStatus.RUNNING -> ModdyColors.AccentBright
        DownloadTaskStatus.QUEUED -> ModdyColors.Info
        DownloadTaskStatus.COMPLETED -> ModdyColors.StatusReady
        DownloadTaskStatus.FAILED -> ModdyColors.DangerBright
        DownloadTaskStatus.CANCELLED -> ModdyColors.TextSecondary
    }

    val statusLabel = when (task.status) {
        DownloadTaskStatus.RUNNING -> tr("downloads.status.running")
        DownloadTaskStatus.QUEUED -> tr("downloads.status.queued")
        DownloadTaskStatus.COMPLETED -> tr("downloads.status.completed")
        DownloadTaskStatus.FAILED -> tr("downloads.status.failed")
        DownloadTaskStatus.CANCELLED -> tr("downloads.status.cancelled")
    }

    val percent = (animatedProgress * 100).toInt().coerceIn(0, 100)
    val bytesText = when {
        task.totalBytes > 0L -> "${ByteFormatter.format(task.downloadedBytes)} / ${ByteFormatter.format(task.totalBytes)}"
        task.downloadedBytes > 0L -> ByteFormatter.format(task.downloadedBytes)
        else -> ""
    }
    val speedText = ByteFormatter.formatSpeed(task.speedBytesPerSec)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(ModdyColors.PanelBg)
            .border(
                width = 1.dp,
                color = if (task.status == DownloadTaskStatus.FAILED) {
                    ModdyColors.Danger.copy(alpha = 0.65f)
                } else {
                    ModdyColors.Border
                },
                shape = cardShape,
            )
            .padding(14.dp),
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
                    imageVector = when (task.status) {
                        DownloadTaskStatus.COMPLETED -> ModdyIcons.Check
                        DownloadTaskStatus.FAILED -> ModdyIcons.Warning
                        else -> ModdyIcons.Download
                    },
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = task.title,
                    color = ModdyColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                ModdyBadge(text = kindLabel(task.kind), accentColor = ModdyColors.TextSecondary)
                ModdyBadge(text = statusLabel, accentColor = statusColor)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (task.isActive) {
                    Text(
                        text = "$percent%",
                        color = statusColor,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (task.isActive && task.canCancel) {
                    ModdyButton(
                        text = tr("common.cancel"),
                        onClick = onCancel,
                        variant = ModdyButtonVariant.Secondary,
                        icon = ModdyIcons.Close,
                    )
                }
                if ((task.status == DownloadTaskStatus.FAILED || task.status == DownloadTaskStatus.CANCELLED) && task.canRetry) {
                    ModdyButton(
                        text = tr("downloads.retry"),
                        onClick = onRetry,
                        variant = ModdyButtonVariant.Primary,
                        icon = ModdyIcons.Refresh,
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = task.stage,
                color = ModdyColors.TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            val metrics = listOf(bytesText, speedText).filter { it.isNotBlank() }.joinToString("  \u2022  ")
            if (metrics.isNotBlank()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = metrics,
                    color = ModdyColors.TextDim,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }

        if (task.detail.isNotBlank() && task.status != DownloadTaskStatus.FAILED) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = task.detail,
                color = ModdyColors.TextDim,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (task.isActive || task.status == DownloadTaskStatus.COMPLETED) {
            Spacer(Modifier.height(10.dp))
            val barShape = RoundedCornerShape(4.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(barShape)
                    .background(ModdyColors.InputBg),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(if (task.status == DownloadTaskStatus.COMPLETED) 1f else animatedProgress)
                        .clip(barShape)
                        .background(statusColor),
                )
            }
        }

        if (!task.error.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            val errShape = RoundedCornerShape(6.dp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(errShape)
                    .background(ModdyColors.Danger.copy(alpha = 0.14f))
                    .border(1.dp, ModdyColors.Danger.copy(alpha = 0.45f), errShape)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = ModdyIcons.Warning,
                    contentDescription = null,
                    tint = ModdyColors.DangerBright,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = task.error,
                    color = ModdyColors.DangerBright,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun kindLabel(kind: DownloadTaskKind): String = when (kind) {
    DownloadTaskKind.INSTANCE_PREP -> tr("downloads.kind.instance")
    DownloadTaskKind.JAVA_RUNTIME -> tr("downloads.kind.java")
    DownloadTaskKind.MOD -> tr("downloads.kind.mod")
    DownloadTaskKind.MODPACK -> tr("downloads.kind.modpack")
    DownloadTaskKind.APP_UPDATE -> tr("downloads.kind.update")
}

internal fun formatEta(downloadedBytes: Long, totalBytes: Long, speedBytesPerSec: Long): String {
    if (totalBytes <= 0L || speedBytesPerSec <= 0L || downloadedBytes >= totalBytes) return ""
    val remainingSeconds = ((totalBytes - downloadedBytes) / speedBytesPerSec).coerceAtLeast(1L)
    val hours = remainingSeconds / 3600L
    val minutes = (remainingSeconds % 3600L) / 60L
    val seconds = remainingSeconds % 60L
    return when {
        hours > 0L -> "${hours}h ${minutes}m"
        minutes > 0L -> "${minutes}m ${seconds}s"
        else -> "${seconds}s"
    }
}
