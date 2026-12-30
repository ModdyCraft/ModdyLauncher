package com.moddy.moddylauncher.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.core.system.SystemHardware
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import kotlin.math.roundToInt

/**
 * Shared system-aware RAM allocation slider used by both Global Launcher Settings
 * and Per-Instance Settings for consistent style, steps, and MB/GB readout across themes.
 */
@Composable
fun RamAllocationSlider(
    selectedRamGb: Int,
    onSelectRamGb: (Int) -> Unit,
    modifier: Modifier = Modifier,
    showSystemHint: Boolean = true,
) {
    val memProfile = remember { SystemHardware.memoryProfile }
    val minGb = memProfile.minAllocatableGb
    val maxGb = memProfile.maxAllocatableGb
    val clampedRam = SystemHardware.clampRamGb(selectedRamGb, memProfile)
    val isHighAllocation = clampedRam > memProfile.warningThresholdGb

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        if (showSystemHint) {
            Text(
                text = "Safe max: $maxGb GB of ${memProfile.totalPhysicalGb} GB total (${memProfile.reservedForOsGb} GB reserved for OS \u2022 Recommended: ${memProfile.recommendedGb} GB)",
                color = ModdyColors.TextSecondary,
                fontSize = 12.sp,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Slider(
                value = clampedRam.toFloat(),
                onValueChange = { onSelectRamGb(SystemHardware.clampRamGb(it.roundToInt(), memProfile)) },
                valueRange = minGb.toFloat()..maxGb.toFloat(),
                steps = (maxGb - minGb - 1).coerceAtLeast(0),
                colors = SliderDefaults.colors(
                    thumbColor = if (isHighAllocation) ModdyColors.DangerBright else ModdyColors.Accent,
                    activeTrackColor = if (isHighAllocation) ModdyColors.DangerBright else ModdyColors.Accent,
                    inactiveTrackColor = ModdyColors.SurfaceElevated,
                ),
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(ModdyColors.SurfaceElevated)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "${clampedRam * 1024} MB",
                    color = if (isHighAllocation) ModdyColors.DangerBright else ModdyColors.TextPrimary,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        if (isHighAllocation) {
            Text(
                text = "Allocating more than ${memProfile.warningThresholdGb} GB on a ${memProfile.totalPhysicalGb} GB system may cause OS stuttering.",
                color = ModdyColors.AccentBright,
                fontSize = 11.sp,
            )
        }
    }
}
