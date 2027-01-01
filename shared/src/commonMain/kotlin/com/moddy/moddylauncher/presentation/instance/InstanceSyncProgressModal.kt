package com.moddy.moddylauncher.presentation.instance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moddy.moddylauncher.presentation.components.*
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
import com.moddy.moddylauncher.presentation.theme.tr

/**
 * Dedicated progress modal shown for both:
 * 1. Saving a Minecraft version / mod loader change ("Save, Update & Sync")
 * 2. Running an instance Repair
 *
 * Prevents accidental backdrop dismissal while in progress and transitions cleanly
 * to [PostLoaderUpdateModal] if compatible mod/resource updates were found.
 */
@Composable
internal fun InstanceSyncProgressModal(
    state: InstanceSyncModalState,
    onOpenPostUpdates: () -> Unit,
    onDismiss: () -> Unit,
) {
    RegisterModalBlur()
    val style = ModdyTheme.style
    val modalShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
    val rowShape = RoundedCornerShape(style.inputCornerRadiusDp.dp)
    val bodyScrollState = rememberScrollState()
    val logScrollState = rememberScrollState()

    LaunchedEffect(state.recentLogs.size) {
        logScrollState.scrollTo(logScrollState.maxValue)
    }

    val titleText = when (state.mode) {
        InstanceSyncOperationMode.VERSION_SYNC -> tr("sync_modal.title_sync")
        InstanceSyncOperationMode.REPAIR -> tr("sync_modal.title_repair")
    }

    Dialog(
        onDismissRequest = { if (!state.inProgress) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = !state.inProgress,
            dismissOnBackPress = !state.inProgress,
        ),
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 500.dp, max = 640.dp)
                .heightIn(max = 640.dp)
                .clip(modalShape)
                .background(ModdyColors.PanelBg)
                .border(1.dp, ModdyColors.BorderStrong, modalShape)
                .padding(20.dp),
        ) {
            // Header (always keeps natural height)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = titleText,
                        color = ModdyColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "${state.instanceName}  \u2022  ${state.subtitle}",
                        color = if (state.completed && state.error.isNullOrBlank()) {
                            ModdyColors.StatusReady
                        } else {
                            ModdyColors.TextSecondary
                        },
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(ModdyColors.SurfaceElevated)
                        .clickable(enabled = !state.inProgress, onClick = onDismiss)
                        .pointerHoverIcon(if (state.inProgress) PointerIcon.Default else PointerIcon.Hand),
                ) {
                    Icon(
                        imageVector = ModdyIcons.Close,
                        contentDescription = tr("common.close"),
                        tint = if (state.inProgress) ModdyColors.TextDim else ModdyColors.TextSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(thickness = 1.dp, color = ModdyColors.Border)
            Spacer(Modifier.height(14.dp))

            // Scrollable middle body (measured after header & footer so footer is never squashed)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(bodyScrollState),
            ) {
                // Progress bar while running
                if (state.inProgress) {
                    LinearProgressIndicator(
                        color = ModdyColors.Accent,
                        trackColor = ModdyColors.SurfaceElevated,
                        modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                    )
                    Spacer(Modifier.height(12.dp))
                }

                // Step-by-step checklist
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    state.steps.forEach { step ->
                        SyncStepRow(step = step, shape = rowShape)
                    }
                }

                // Live log output box
                if (state.recentLogs.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp, max = 128.dp)
                            .clip(rowShape)
                            .background(ModdyColors.InputBg)
                            .border(1.dp, ModdyColors.Border, rowShape)
                            .padding(10.dp)
                            .verticalScroll(logScrollState),
                    ) {
                        state.recentLogs.forEach { line ->
                            Text(
                                text = line,
                                color = ModdyColors.TextSecondary,
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace,
                                lineHeight = 15.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Completion / Error Summary Banner
                if (state.completed) {
                    Spacer(Modifier.height(12.dp))
                    val hasError = !state.error.isNullOrBlank()
                    val bannerColor = if (hasError) ModdyColors.DangerBright else ModdyColors.StatusReady
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(rowShape)
                            .background(bannerColor.copy(alpha = 0.14f))
                            .border(1.dp, bannerColor.copy(alpha = 0.45f), rowShape)
                            .padding(12.dp),
                    ) {
                        Icon(
                            imageVector = if (hasError) ModdyIcons.Warning else ModdyIcons.Check,
                            contentDescription = null,
                            tint = bannerColor,
                            modifier = Modifier.size(18.dp),
                        )
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = if (hasError) {
                                    state.error.orEmpty()
                                } else if (state.mode == InstanceSyncOperationMode.VERSION_SYNC) {
                                    tr("sync_modal.complete_sync")
                                } else {
                                    tr("sync_modal.complete_repair")
                                },
                                color = ModdyColors.TextPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (state.checkedFiles > 0 || state.repairedFiles > 0 || state.loaderVerified || state.pendingUpdateCount > 0) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (state.checkedFiles > 0) {
                                        ModdyBadge(
                                            text = tr("repair.checked_badge", state.checkedFiles),
                                            accentColor = ModdyColors.Info,
                                        )
                                    }
                                    if (state.repairedFiles > 0) {
                                        ModdyBadge(
                                            text = tr("repair.repaired_badge", state.repairedFiles),
                                            accentColor = ModdyColors.AccentBright,
                                        )
                                    }
                                    if (state.loaderVerified) {
                                        ModdyBadge(
                                            text = tr("repair.loader_ok"),
                                            accentColor = ModdyColors.StatusReady,
                                        )
                                    }
                                    if (state.pendingUpdateCount > 0) {
                                        ModdyBadge(
                                            text = tr("sync_modal.updates_badge", state.pendingUpdateCount),
                                            accentColor = ModdyColors.Accent,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(thickness = 1.dp, color = ModdyColors.Border)
            Spacer(Modifier.height(12.dp))

            // Footer (always keeps natural height with explicit min button height)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth().heightIn(min = 38.dp),
            ) {
                if (state.inProgress) {
                    Text(
                        text = tr("sync_modal.in_progress_hint"),
                        color = ModdyColors.TextDim,
                        fontSize = 11.5.sp,
                    )
                    ModdyButton(
                        text = tr("common.close"),
                        variant = ModdyButtonVariant.Secondary,
                        enabled = false,
                        onClick = {},
                        modifier = Modifier.heightIn(min = 38.dp),
                    )
                } else {
                    Spacer(Modifier.width(1.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (state.deferredPostLoaderUpdate != null) {
                            ModdyButton(
                                text = tr("common.close"),
                                variant = ModdyButtonVariant.Secondary,
                                onClick = onDismiss,
                                modifier = Modifier.heightIn(min = 38.dp),
                            )
                            ModdyButton(
                                text = tr("sync_modal.review_updates", state.pendingUpdateCount),
                                icon = ModdyIcons.Refresh,
                                variant = ModdyButtonVariant.Primary,
                                onClick = onOpenPostUpdates,
                                modifier = Modifier.heightIn(min = 38.dp),
                            )
                        } else {
                            ModdyButton(
                                text = tr("common.close"),
                                icon = ModdyIcons.Check,
                                variant = ModdyButtonVariant.Primary,
                                onClick = onDismiss,
                                modifier = Modifier.heightIn(min = 38.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncStepRow(
    step: InstanceSyncStep,
    shape: RoundedCornerShape,
) {
    val accent = when (step.status) {
        SyncStepStatus.PENDING -> ModdyColors.TextDim
        SyncStepStatus.IN_PROGRESS -> ModdyColors.Accent
        SyncStepStatus.DONE -> ModdyColors.StatusReady
        SyncStepStatus.WARNING -> ModdyColors.AccentBright
        SyncStepStatus.FAILED -> ModdyColors.DangerBright
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (step.status == SyncStepStatus.IN_PROGRESS) {
                    ModdyColors.SurfaceElevated
                } else {
                    ModdyColors.InputBg
                },
            )
            .border(
                width = 1.dp,
                color = if (step.status == SyncStepStatus.IN_PROGRESS) {
                    ModdyColors.Accent.copy(alpha = 0.55f)
                } else {
                    ModdyColors.Border
                },
                shape = shape,
            )
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(18.dp),
        ) {
            when (step.status) {
                SyncStepStatus.IN_PROGRESS -> CircularProgressIndicator(
                    color = ModdyColors.Accent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(15.dp),
                )
                SyncStepStatus.DONE -> Icon(
                    imageVector = ModdyIcons.Check,
                    contentDescription = null,
                    tint = ModdyColors.StatusReady,
                    modifier = Modifier.size(16.dp),
                )
                SyncStepStatus.WARNING, SyncStepStatus.FAILED -> Icon(
                    imageVector = ModdyIcons.Warning,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
                SyncStepStatus.PENDING -> Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(ModdyColors.TextDim.copy(alpha = 0.6f)),
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tr(step.labelKey),
                color = if (step.status == SyncStepStatus.PENDING) ModdyColors.TextSecondary else ModdyColors.TextPrimary,
                fontSize = 12.5.sp,
                fontWeight = if (step.status == SyncStepStatus.IN_PROGRESS) FontWeight.SemiBold else FontWeight.Medium,
            )
            if (step.detail.isNotBlank()) {
                Text(
                    text = step.detail,
                    color = accent,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
