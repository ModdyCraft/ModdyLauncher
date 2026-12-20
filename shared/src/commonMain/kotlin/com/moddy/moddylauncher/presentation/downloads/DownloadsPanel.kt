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
import com.moddy.moddylauncher.presentation.components.L4DBadge
import com.moddy.moddylauncher.presentation.components.L4DButton
import com.moddy.moddylauncher.presentation.components.L4DButtonVariant
import com.moddy.moddylauncher.presentation.components.L4DIcons
import com.moddy.moddylauncher.presentation.components.L4DPanel
import com.moddy.moddylauncher.presentation.theme.L4DColors
import com.moddy.moddylauncher.presentation.theme.L4DTheme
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
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (L4DTheme.isModern) {
        EpicDownloadsManagerScreen(
            tasks = tasks,
            onCancelTask = onCancelTask,
            onRetryTask = onRetryTask,
            onClearCompleted = onClearCompleted,
            modifier = modifier,
        )
        return
    }

    var filter by remember { mutableStateOf(DownloadsFilter.ALL) }
    val activeCount = tasks.count { it.isActive }
    val failedCount = tasks.count { it.status == DownloadTaskStatus.FAILED }
    val finishedCount = tasks.count {
        it.status == DownloadTaskStatus.COMPLETED || it.status == DownloadTaskStatus.CANCELLED
    }

    val filteredTasks = remember(tasks, filter) {
        when (filter) {
            DownloadsFilter.ALL -> tasks
            DownloadsFilter.ACTIVE -> tasks.filter { it.isActive }
            DownloadsFilter.FAILED -> tasks.filter { it.status == DownloadTaskStatus.FAILED }
            DownloadsFilter.COMPLETED -> tasks.filter {
                it.status == DownloadTaskStatus.COMPLETED || it.status == DownloadTaskStatus.CANCELLED
            }
        }
    }

    L4DPanel(
        title = tr("downloads.title"),
        subtitle = tr("downloads.subtitle"),
        headerAction = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (finishedCount > 0) {
                    L4DButton(
                        text = tr("downloads.clear_completed"),
                        onClick = onClearCompleted,
                        variant = L4DButtonVariant.Secondary,
                    )
                }
                L4DButton(
                    text = tr("common.close"),
                    onClick = onClose,
                    variant = L4DButtonVariant.Ghost,
                    icon = L4DIcons.Close,
                )
            }
        },
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            DownloadsFilterChip(
                label = "${tr("downloads.filter.all")} (${tasks.size})",
                selected = filter == DownloadsFilter.ALL,
                accentColor = L4DColors.AccentBright,
                onClick = { filter = DownloadsFilter.ALL },
            )
            DownloadsFilterChip(
                label = "${tr("downloads.filter.active")} ($activeCount)",
                selected = filter == DownloadsFilter.ACTIVE,
                accentColor = L4DColors.Accent,
                onClick = { filter = DownloadsFilter.ACTIVE },
            )
            DownloadsFilterChip(
                label = "${tr("downloads.filter.failed")} ($failedCount)",
                selected = filter == DownloadsFilter.FAILED,
                accentColor = L4DColors.DangerBright,
                onClick = { filter = DownloadsFilter.FAILED },
            )
            DownloadsFilterChip(
                label = "${tr("downloads.filter.completed")} ($finishedCount)",
                selected = filter == DownloadsFilter.COMPLETED,
                accentColor = L4DColors.StatusReady,
                onClick = { filter = DownloadsFilter.COMPLETED },
            )
        }

        Spacer(Modifier.height(14.dp))

        if (filteredTasks.isEmpty()) {
            EmptyDownloadsCard(modifier = Modifier.fillMaxWidth().weight(1f))
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(filteredTasks, key = { it.id }) { task ->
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

/**
 * Epic Games Launcher-style Downloads Manager:
 * - Active Download Hero Card at top (thumbnail, large blue progress bar, speed, bytes, ETA, Cancel)
 * - Queued section below
 * - Completed / Failed History section with Retry and Clear History actions
 */
@Composable
private fun EpicDownloadsManagerScreen(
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
            Column {
                Text(
                    text = tr("downloads.title"),
                    color = L4DColors.TextPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = tr("downloads.subtitle"),
                    color = L4DColors.TextSecondary,
                    fontSize = 12.5.sp,
                )
            }
            if (clearableCount > 0) {
                L4DButton(
                    text = tr("downloads.clear_completed"),
                    variant = L4DButtonVariant.Secondary,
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
                        color = L4DColors.TextSecondary,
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
                        color = L4DColors.TextSecondary,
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
                        color = L4DColors.TextSecondary,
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
                        L4DColors.SurfaceElevated,
                        L4DColors.PanelBg,
                    ),
                ),
            )
            .border(1.dp, L4DColors.Accent.copy(alpha = 0.55f), shape)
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
                    .background(L4DColors.Accent.copy(alpha = 0.16f))
                    .border(1.dp, L4DColors.Accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
            ) {
                Icon(
                    imageVector = L4DIcons.Download,
                    contentDescription = null,
                    tint = L4DColors.AccentBright,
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
                        color = L4DColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    L4DBadge(text = kindLabel(task.kind), accentColor = L4DColors.AccentBright)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = listOf(task.stage, task.detail).filter { it.isNotBlank() }.joinToString("  •  "),
                    color = L4DColors.TextSecondary,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (task.canCancel) {
                L4DButton(
                    text = tr("common.cancel"),
                    icon = L4DIcons.Close,
                    variant = L4DButtonVariant.Secondary,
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
                .background(L4DColors.InputBg),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animatedProgress.coerceAtLeast(0.02f))
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(L4DColors.Accent, L4DColors.AccentBright),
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
                color = L4DColors.AccentBright,
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if (bytesText.isNotBlank()) {
                    Text(
                        text = bytesText,
                        color = L4DColors.TextSecondary,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                if (speedText.isNotBlank()) {
                    Text(
                        text = speedText,
                        color = L4DColors.TextPrimary,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (etaText.isNotBlank()) {
                    Text(
                        text = "${tr("epic.downloads_eta")}: $etaText",
                        color = L4DColors.TextSecondary,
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
    val emptyShape = RoundedCornerShape(L4DTheme.style.panelCornerRadiusDp.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(emptyShape)
            .background(L4DColors.PanelBg)
            .border(1.dp, L4DColors.Border, emptyShape)
            .padding(28.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = L4DIcons.Download,
                contentDescription = null,
                tint = L4DColors.TextDim,
                modifier = Modifier.size(36.dp),
            )
            Text(
                text = tr("downloads.empty_title"),
                color = L4DColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = tr("downloads.empty_desc"),
                color = L4DColors.TextSecondary,
                fontSize = 12.5.sp,
            )
        }
    }
}

@Composable
private fun DownloadsFilterChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
) {
    val isModern = L4DTheme.isModern
    val shape = RoundedCornerShape(L4DTheme.style.buttonCornerRadiusDp.coerceAtMost(12f).dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) accentColor.copy(alpha = 0.18f) else L4DColors.InputBg)
            .border(1.dp, if (selected) accentColor else L4DColors.Border, shape)
            .clickable(onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = if (isModern) label else label.uppercase(),
            color = if (selected) accentColor else L4DColors.TextMenuIdle,
            fontSize = if (isModern) 12.sp else 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

@Composable
fun DownloadQueueItem(
    task: DownloadTask,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isModern = L4DTheme.isModern
    val cardShape = RoundedCornerShape(L4DTheme.style.panelCornerRadiusDp.coerceAtMost(10f).dp)
    val animatedProgress by animateFloatAsState(
        targetValue = task.progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 160),
        label = "task_progress_${task.id}",
    )

    val statusColor = when (task.status) {
        DownloadTaskStatus.RUNNING -> L4DColors.AccentBright
        DownloadTaskStatus.QUEUED -> L4DColors.Info
        DownloadTaskStatus.COMPLETED -> L4DColors.StatusReady
        DownloadTaskStatus.FAILED -> L4DColors.DangerBright
        DownloadTaskStatus.CANCELLED -> L4DColors.TextSecondary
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
            .background(L4DColors.PanelBg)
            .border(
                width = 1.dp,
                color = if (task.status == DownloadTaskStatus.FAILED) {
                    L4DColors.Danger.copy(alpha = 0.65f)
                } else {
                    L4DColors.Border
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
                        DownloadTaskStatus.COMPLETED -> L4DIcons.Check
                        DownloadTaskStatus.FAILED -> L4DIcons.Warning
                        else -> L4DIcons.Download
                    },
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = task.title,
                    color = L4DColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                L4DBadge(text = kindLabel(task.kind), accentColor = L4DColors.TextSecondary)
                L4DBadge(text = statusLabel, accentColor = statusColor)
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
                    L4DButton(
                        text = tr("common.cancel"),
                        onClick = onCancel,
                        variant = L4DButtonVariant.Secondary,
                        icon = L4DIcons.Close,
                    )
                }
                if ((task.status == DownloadTaskStatus.FAILED || task.status == DownloadTaskStatus.CANCELLED) && task.canRetry) {
                    L4DButton(
                        text = tr("downloads.retry"),
                        onClick = onRetry,
                        variant = L4DButtonVariant.Primary,
                        icon = L4DIcons.Refresh,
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
                color = L4DColors.TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            val metrics = listOf(bytesText, speedText).filter { it.isNotBlank() }.joinToString("  •  ")
            if (metrics.isNotBlank()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = metrics,
                    color = L4DColors.TextDim,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }

        if (task.detail.isNotBlank() && task.status != DownloadTaskStatus.FAILED) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = task.detail,
                color = L4DColors.TextDim,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (task.isActive || task.status == DownloadTaskStatus.COMPLETED) {
            Spacer(Modifier.height(10.dp))
            val barShape = RoundedCornerShape(if (isModern) 4.dp else 1.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isModern) 5.dp else 4.dp)
                    .clip(barShape)
                    .background(L4DColors.InputBg),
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
                    .background(L4DColors.Danger.copy(alpha = 0.14f))
                    .border(1.dp, L4DColors.Danger.copy(alpha = 0.45f), errShape)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = L4DIcons.Warning,
                    contentDescription = null,
                    tint = L4DColors.DangerBright,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = task.error,
                    color = L4DColors.DangerBright,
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
