package com.moddy.moddylauncher.presentation.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.presentation.components.ModdyBadge
import com.moddy.moddylauncher.presentation.components.ModdyButton
import com.moddy.moddylauncher.presentation.components.ModdyButtonVariant
import com.moddy.moddylauncher.presentation.components.ModdyIcons
import com.moddy.moddylauncher.presentation.components.LocalFileBitmap
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
import com.moddy.moddylauncher.presentation.theme.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class GlobalScreenshotEntry(
    val file: File,
    val instanceId: Int,
    val instanceName: String,
    val lastModified: Long,
)

/**
 * Modrinth-style global Screenshots Gallery aggregating screenshots from all instances.
 */
@Composable
fun ScreenshotsPanel(
    instances: List<InstanceData>,
    onOpenInstance: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = ModdyTheme.style
    val cardShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
    val scope = rememberCoroutineScope()
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }

    var screenshots by remember { mutableStateOf<List<GlobalScreenshotEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var refreshTrigger by remember { mutableStateOf(0) }
    var previewItem by remember { mutableStateOf<GlobalScreenshotEntry?>(null) }

    LaunchedEffect(instances, refreshTrigger) {
        loading = true
        screenshots = withContext(Dispatchers.IO) {
            instances.flatMap { inst ->
                val dir = File(com.moddy.moddylauncher.core.config.InstancePaths.resolveProfileDir(inst), "screenshots")
                if (!dir.isDirectory) return@flatMap emptyList()
                dir.listFiles { f ->
                    f.isFile && (f.name.endsWith(".png", ignoreCase = true) || f.name.endsWith(".jpg", ignoreCase = true))
                }.orEmpty().map { file ->
                    GlobalScreenshotEntry(
                        file = file,
                        instanceId = inst.id,
                        instanceName = inst.instanceName,
                        lastModified = file.lastModified(),
                    )
                }
            }.sortedByDescending { it.lastModified }
        }
        loading = false
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 18.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = tr("screenshots.title"),
                    color = ModdyColors.TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = tr("screenshots.subtitle"),
                    color = ModdyColors.TextSecondary,
                    fontSize = 12.sp,
                )
            }
            ModdyButton(
                text = tr("common.refresh"),
                icon = ModdyIcons.Refresh,
                variant = ModdyButtonVariant.Secondary,
                onClick = { refreshTrigger++ },
            )
        }

        Spacer(Modifier.height(16.dp))

        if (!loading && screenshots.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(ModdyColors.PanelBg)
                    .border(1.dp, ModdyColors.Border, cardShape),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(32.dp),
                ) {
                    Icon(
                        imageVector = ModdyIcons.Screenshot,
                        contentDescription = null,
                        tint = ModdyColors.TextDim,
                        modifier = Modifier.size(40.dp),
                    )
                    Text(
                        text = tr("screenshots.empty_title"),
                        color = ModdyColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = tr("screenshots.empty_subtitle"),
                        color = ModdyColors.TextSecondary,
                        fontSize = 12.5.sp,
                    )
                }
            }
        } else {
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val columns = when {
                    maxWidth >= 1100.dp -> 4
                    maxWidth >= 760.dp -> 3
                    else -> 2
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(screenshots, key = { it.file.absolutePath }) { entry ->
                        Column(
                            modifier = Modifier
                                .clip(cardShape)
                                .background(ModdyColors.PanelBg)
                                .border(1.dp, ModdyColors.Border, cardShape)
                                .clickable { previewItem = entry }
                                .pointerHoverIcon(PointerIcon.Hand),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .background(ModdyColors.InputBg),
                            ) {
                                LocalFileBitmap(
                                    filePath = entry.file.absolutePath,
                                    modifier = Modifier.fillMaxSize(),
                                    fallback = {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.fillMaxSize().background(ModdyColors.InputBg),
                                        ) {
                                            Icon(
                                                imageVector = ModdyIcons.Screenshot,
                                                contentDescription = null,
                                                tint = ModdyColors.TextDim,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    },
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(8.dp),
                                ) {
                                    ModdyBadge(
                                        text = entry.instanceName,
                                        accentColor = ModdyColors.AccentBright,
                                    )
                                }
                            }
                            Column(
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.padding(10.dp),
                            ) {
                                Text(
                                    text = entry.file.name,
                                    color = ModdyColors.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = dateFormat.format(Date(entry.lastModified)),
                                    color = ModdyColors.TextDim,
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    previewItem?.let { item ->
        Dialog(onDismissRequest = { previewItem = null }) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(ModdyColors.PanelBg)
                    .border(1.dp, ModdyColors.BorderStrong, cardShape)
                    .padding(16.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = item.file.name,
                            color = ModdyColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${item.instanceName} \u2022 ${dateFormat.format(Date(item.lastModified))}",
                            color = ModdyColors.TextSecondary,
                            fontSize = 11.5.sp,
                        )
                    }
                    ModdyButton(
                        text = tr("common.close"),
                        icon = ModdyIcons.Close,
                        variant = ModdyButtonVariant.Ghost,
                        onClick = { previewItem = null },
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black),
                ) {
                    LocalFileBitmap(
                        filePath = item.file.absolutePath,
                        maxDimensionPx = 1280,
                        modifier = Modifier.fillMaxSize(),
                        fallback = {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                Icon(
                                    imageVector = ModdyIcons.Screenshot,
                                    contentDescription = null,
                                    tint = ModdyColors.TextDim,
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                        },
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ModdyButton(
                        text = tr("common.open_folder"),
                        icon = ModdyIcons.Folder,
                        variant = ModdyButtonVariant.Secondary,
                        onClick = {
                            scope.launch(Dispatchers.IO) {
                                runCatching {
                                    if (Desktop.isDesktopSupported()) {
                                        Desktop.getDesktop().open(item.file.parentFile)
                                    }
                                }
                            }
                        },
                    )
                    ModdyButton(
                        text = item.instanceName,
                        icon = ModdyIcons.Library,
                        variant = ModdyButtonVariant.Primary,
                        onClick = {
                            previewItem = null
                            onOpenInstance(item.instanceId)
                        },
                    )
                }
            }
        }
    }
}
