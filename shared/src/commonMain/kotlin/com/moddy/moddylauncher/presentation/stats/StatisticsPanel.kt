package com.moddy.moddylauncher.presentation.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.InstancePlayStats
import com.moddy.moddylauncher.domain.model.LauncherStatsCalculator
import com.moddy.moddylauncher.domain.usecase.PlaytimeFormatter
import com.moddy.moddylauncher.presentation.components.InstanceIconImage
import com.moddy.moddylauncher.presentation.components.ModdyBadge
import com.moddy.moddylauncher.presentation.components.ModdyIcons
import com.moddy.moddylauncher.presentation.components.loaderAccentColor
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
import com.moddy.moddylauncher.presentation.theme.tr
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Clean Statistics view displaying total hours played, active days & daily streak,
 * total launch/session count, average session length, and a scannable per-instance breakdown.
 */
@Composable
fun StatisticsPanel(
    instances: List<InstanceData>,
    playStats: Map<Int, InstancePlayStats>,
    onOpenInstance: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = ModdyTheme.style
    val scroll = rememberScrollState()
    val summary = remember(instances, playStats) {
        LauncherStatsCalculator.compute(instances, playStats)
    }
    val panelShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
    val rowShape = RoundedCornerShape(style.inputCornerRadiusDp.dp)
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }

    Column(
        verticalArrangement = Arrangement.spacedBy((18f * style.spacingScale).dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = (28f * style.spacingScale).dp, vertical = (20f * style.spacingScale).dp),
    ) {
        // Header
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = tr("stats.title"),
                color = ModdyColors.TextPrimary,
                fontSize = (26f * style.fontScale).sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = tr("stats.subtitle"),
                color = ModdyColors.TextSecondary,
                fontSize = (12.5f * style.fontScale).sp,
            )
        }

        // Top Metric Cards Row
        val hoursFormatted = String.format(Locale.US, "%.1fh", summary.totalHoursDecimal)
        val exactPlaytime = PlaytimeFormatter.format(summary.totalPlayTimeSeconds)

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val useTwoByTwo = maxWidth < 780.dp
            if (useTwoByTwo) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricCard(
                            title = tr("stats.total_hours"),
                            value = hoursFormatted,
                            sublabel = exactPlaytime,
                            accentColor = ModdyColors.AccentBright,
                            modifier = Modifier.weight(1f),
                        )
                        MetricCard(
                            title = tr("stats.days_played"),
                            value = summary.totalActiveDays.toString(),
                            sublabel = if (summary.currentDayStreak > 0) {
                                tr("stats.streak_active", summary.currentDayStreak, summary.bestDayStreak)
                            } else {
                                tr("stats.streak_best", summary.bestDayStreak)
                            },
                            accentColor = ModdyColors.StatusReady,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricCard(
                            title = tr("stats.total_sessions"),
                            value = summary.totalSessions.toString(),
                            sublabel = if (summary.averageSessionSeconds > 0L) {
                                tr("stats.avg_session", PlaytimeFormatter.format(summary.averageSessionSeconds))
                            } else {
                                tr("stats.no_sessions_yet")
                            },
                            accentColor = ModdyColors.Info,
                            modifier = Modifier.weight(1f),
                        )
                        MetricCard(
                            title = tr("stats.most_played"),
                            value = summary.mostPlayedInstance?.instance?.instanceName ?: "\u2014",
                            sublabel = summary.mostPlayedInstance?.let {
                                PlaytimeFormatter.format(it.playTimeSeconds)
                            } ?: tr("stats.no_sessions_yet"),
                            accentColor = ModdyColors.Accent,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    MetricCard(
                        title = tr("stats.total_hours"),
                        value = hoursFormatted,
                        sublabel = exactPlaytime,
                        accentColor = ModdyColors.AccentBright,
                        modifier = Modifier.weight(1f),
                    )
                    MetricCard(
                        title = tr("stats.days_played"),
                        value = summary.totalActiveDays.toString(),
                        sublabel = if (summary.currentDayStreak > 0) {
                            tr("stats.streak_active", summary.currentDayStreak, summary.bestDayStreak)
                        } else {
                            tr("stats.streak_best", summary.bestDayStreak)
                        },
                        accentColor = ModdyColors.StatusReady,
                        modifier = Modifier.weight(1f),
                    )
                    MetricCard(
                        title = tr("stats.total_sessions"),
                        value = summary.totalSessions.toString(),
                        sublabel = if (summary.averageSessionSeconds > 0L) {
                            tr("stats.avg_session", PlaytimeFormatter.format(summary.averageSessionSeconds))
                        } else {
                            tr("stats.no_sessions_yet")
                        },
                        accentColor = ModdyColors.Info,
                        modifier = Modifier.weight(1f),
                    )
                    MetricCard(
                        title = tr("stats.most_played"),
                        value = summary.mostPlayedInstance?.instance?.instanceName ?: "\u2014",
                        sublabel = summary.mostPlayedInstance?.let {
                            PlaytimeFormatter.format(it.playTimeSeconds)
                        } ?: tr("stats.no_sessions_yet"),
                        accentColor = ModdyColors.Accent,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Per-Instance Breakdown
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(panelShape)
                .background(ModdyColors.PanelBg)
                .then(
                    if (style.showBorders) {
                        Modifier.border(style.borderWidthDp.dp, ModdyColors.Border, panelShape)
                    } else {
                        Modifier
                    },
                )
                .padding(20.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = tr("stats.per_instance_title"),
                    color = ModdyColors.TextPrimary,
                    fontSize = (16f * style.fontScale).sp,
                    fontWeight = FontWeight.Bold,
                )
                ModdyBadge(
                    text = tr("stats.instance_count", summary.perInstance.size),
                    accentColor = ModdyColors.TextSecondary,
                )
            }

            HorizontalDivider(color = ModdyColors.Border)

            if (summary.perInstance.isEmpty()) {
                Text(
                    text = tr("stats.empty_instances"),
                    color = ModdyColors.TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    summary.perInstance.forEach { row ->
                        val inst = row.instance
                        val loader = ClientType.fromName(inst.clientFilter)
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(rowShape)
                                .background(ModdyColors.SurfaceElevated)
                                .border(1.dp, ModdyColors.Border, rowShape)
                                .clickable { onOpenInstance(inst.id) }
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(14.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                InstanceIconImage(
                                    iconKey = inst.iconKey,
                                    contentDescription = inst.instanceName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .border(1.dp, ModdyColors.BorderStrong, RoundedCornerShape(6.dp)),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = inst.instanceName,
                                            color = ModdyColors.TextPrimary,
                                            fontSize = (14f * style.fontScale).sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        ModdyBadge(text = "MC ${inst.version}", accentColor = ModdyColors.Info)
                                        ModdyBadge(text = loader.displayName, accentColor = loaderAccentColor(loader))
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    val lastPlayedText = if (row.lastPlayedEpochMillis > 0L) {
                                        tr("stats.last_played_at", dateFormat.format(Date(row.lastPlayedEpochMillis)))
                                    } else {
                                        tr("stats.never_played")
                                    }
                                    Text(
                                        text = lastPlayedText,
                                        color = ModdyColors.TextSecondary,
                                        fontSize = 11.5.sp,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = PlaytimeFormatter.format(row.playTimeSeconds),
                                        color = ModdyColors.AccentBright,
                                        fontSize = 14.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = tr("stats.sessions_and_days", row.sessionCount, row.activeDaysCount),
                                        color = ModdyColors.TextSecondary,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                }
                            }

                            // Proportional playtime progress bar
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(ModdyColors.InputBg),
                            ) {
                                if (row.shareRatio > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(row.shareRatio.coerceAtLeast(0.02f))
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(ModdyColors.Accent),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCard(
    title: String,
    value: String,
    sublabel: String,
    accentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    val style = ModdyTheme.style
    val shape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .clip(shape)
            .background(ModdyColors.PanelBg)
            .then(
                if (style.showBorders) {
                    Modifier.border(style.borderWidthDp.dp, ModdyColors.Border, shape)
                } else {
                    Modifier
                },
            )
            .padding(16.dp),
    ) {
        Text(
            text = title.uppercase(),
            color = ModdyColors.TextSecondary,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            color = accentColor,
            fontSize = (22f * style.fontScale).sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = sublabel,
            color = ModdyColors.TextDim,
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
