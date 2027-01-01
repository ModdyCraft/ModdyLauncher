package com.moddy.moddylauncher.presentation.instance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.core.util.ByteFormatter
import com.moddy.moddylauncher.domain.model.CatalogFilterPreset
import com.moddy.moddylauncher.domain.model.ClientType
import com.moddy.moddylauncher.domain.model.InstalledModFile
import com.moddy.moddylauncher.domain.model.InstanceWorldInfo
import com.moddy.moddylauncher.presentation.components.InstanceIconImage
import com.moddy.moddylauncher.presentation.components.InstanceIconPicker
import com.moddy.moddylauncher.presentation.components.ModdyBadge
import com.moddy.moddylauncher.presentation.components.ModdyButton
import com.moddy.moddylauncher.presentation.components.ModdyButtonVariant
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.window.Dialog
import com.moddy.moddylauncher.domain.model.PendingResourceUpdate
import com.moddy.moddylauncher.domain.model.ResourceType
import com.moddy.moddylauncher.presentation.components.ModdyDropdown
import com.moddy.moddylauncher.presentation.components.ModdyIcons
import com.moddy.moddylauncher.presentation.components.ModdySegmentedChoice
import com.moddy.moddylauncher.presentation.components.ModdyTextField
import com.moddy.moddylauncher.presentation.components.LocalFileBitmap
import com.moddy.moddylauncher.presentation.components.loaderAccentColor
import com.moddy.moddylauncher.presentation.console.EmbeddedInstanceConsole
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
import com.moddy.moddylauncher.presentation.theme.tr
import org.koin.compose.viewmodel.koinViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun PostLoaderUpdateModal(
    summary: PostLoaderUpdateSummary,
    onUpdateItem: (PendingResourceUpdate) -> Unit,
    onUpdateAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val modalShape = RoundedCornerShape(ModdyTheme.style.panelCornerRadiusDp.dp)
    val rowShape = RoundedCornerShape(ModdyTheme.style.inputCornerRadiusDp.dp)
    val remainingCount = summary.pendingUpdates.count { it.fileName !in summary.updatedFileNames }

    Dialog(onDismissRequest = { if (!summary.updatingAll) onDismiss() }) {
        Column(
            modifier = Modifier
                .widthIn(min = 480.dp, max = 600.dp)
                .heightIn(max = 580.dp)
                .clip(modalShape)
                .background(ModdyColors.PanelBg)
                .border(1.dp, ModdyColors.BorderStrong, modalShape)
                .padding(20.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("loader.post_update_title"),
                        color = ModdyColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "${summary.loaderName}: ${summary.previousVersion} \u2192 ${summary.newVersion}",
                        color = ModdyColors.StatusReady,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(ModdyColors.SurfaceElevated)
                        .clickable(enabled = !summary.updatingAll, onClick = onDismiss)
                        .pointerHoverIcon(if (summary.updatingAll) PointerIcon.Default else PointerIcon.Hand),
                ) {
                    Icon(
                        imageVector = ModdyIcons.Close,
                        contentDescription = tr("common.close"),
                        tint = ModdyColors.TextSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(thickness = 1.dp, color = ModdyColors.Border)
            Spacer(Modifier.height(14.dp))

            if (summary.checkingResources || summary.updatingAll) {
                LinearProgressIndicator(
                    color = ModdyColors.Accent,
                    trackColor = ModdyColors.SurfaceElevated,
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                )
                Spacer(Modifier.height(10.dp))
            }

            if (!summary.error.isNullOrBlank()) {
                EditorInlineErrorBanner(summary.error)
                Spacer(Modifier.height(10.dp))
            }

            when {
                summary.checkingResources -> {
                    Text(
                        text = tr("loader.post_update_checking"),
                        color = ModdyColors.TextSecondary,
                        fontSize = 12.5.sp,
                    )
                }

                summary.pendingUpdates.isEmpty() -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(rowShape)
                            .background(ModdyColors.StatusReady.copy(alpha = 0.14f))
                            .border(1.dp, ModdyColors.StatusReady.copy(alpha = 0.45f), rowShape)
                            .padding(14.dp),
                    ) {
                        Icon(
                            imageVector = ModdyIcons.Check,
                            contentDescription = null,
                            tint = ModdyColors.StatusReady,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = tr("loader.post_update_all_current"),
                            color = ModdyColors.TextPrimary,
                            fontSize = 12.5.sp,
                        )
                    }
                }

                else -> {
                    Text(
                        text = tr("loader.post_update_found", summary.pendingUpdates.size),
                        color = ModdyColors.TextSecondary,
                        fontSize = 12.sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth(),
                    ) {
                        items(summary.pendingUpdates, key = { "${it.resourceType.name}:${it.fileName}" }) { item ->
                            val isUpdated = item.fileName in summary.updatedFileNames
                            val isUpdating = item.fileName in summary.updatingFileNames
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(rowShape)
                                    .background(ModdyColors.SurfaceElevated)
                                    .border(1.dp, ModdyColors.Border, rowShape)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = item.displayName,
                                            color = ModdyColors.TextPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        ModdyBadge(
                                            text = if (item.resourceType == ResourceType.MOD) tr("detail.cat_mods") else tr("detail.cat_resourcepacks"),
                                            accentColor = ModdyColors.Info,
                                        )
                                    }
                                    Text(
                                        text = "\u2192 ${item.latestVersionNumber} (${item.latestFileName})",
                                        color = ModdyColors.AccentBright,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                if (isUpdated) {
                                    ModdyBadge(text = tr("loader.post_update_done_badge"), accentColor = ModdyColors.StatusReady)
                                } else {
                                    ModdyButton(
                                        text = if (isUpdating) tr("common.loading") else tr("common.update"),
                                        variant = ModdyButtonVariant.Secondary,
                                        enabled = !isUpdating && !summary.updatingAll,
                                        onClick = { onUpdateItem(item) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ModdyButton(
                    text = if (remainingCount > 0) tr("loader.post_update_skip") else tr("common.close"),
                    variant = ModdyButtonVariant.Secondary,
                    enabled = !summary.updatingAll,
                    onClick = onDismiss,
                )
                if (remainingCount > 0 && !summary.checkingResources) {
                    ModdyButton(
                        text = if (summary.updatingAll) {
                            tr("common.loading")
                        } else {
                            tr("loader.post_update_all_button", remainingCount)
                        },
                        icon = ModdyIcons.Download,
                        variant = ModdyButtonVariant.Primary,
                        enabled = !summary.updatingAll,
                        onClick = onUpdateAll,
                    )
                }
            }
        }
    }
}

