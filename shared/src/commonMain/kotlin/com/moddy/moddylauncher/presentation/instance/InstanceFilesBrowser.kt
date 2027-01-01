package com.moddy.moddylauncher.presentation.instance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.files.FilePickerController
import com.moddy.moddylauncher.core.files.FilePickerMode
import com.moddy.moddylauncher.core.util.ByteFormatter
import com.moddy.moddylauncher.presentation.components.ModdyButton
import com.moddy.moddylauncher.presentation.components.ModdyButtonVariant
import com.moddy.moddylauncher.presentation.components.ModdyIcons
import com.moddy.moddylauncher.presentation.components.ModdyTextField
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

private data class InstanceFileRow(
    val file: File,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val modifiedMillis: Long,
)

/**
 * Modrinth-style built-in File Browser rooted safely inside the instance profile directory.
 */
@Composable
fun InstanceFilesBrowser(
    instanceId: Int,
    instanceFolderPath: String = "",
    modifier: Modifier = Modifier,
) {
    val style = ModdyTheme.style
    val cardShape = RoundedCornerShape(style.inputCornerRadiusDp.dp)
    val scope = rememberCoroutineScope()
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }

    val profileRoot = remember(instanceId, instanceFolderPath) {
        val raw = if (instanceFolderPath.isNotBlank()) {
            File(instanceFolderPath)
        } else {
            LauncherPaths.newProfile(instanceId.toString()).root
        }
        raw.canonicalFile.apply { mkdirs() }
    }
    var currentDir by remember(instanceId) { mutableStateOf(profileRoot) }
    var searchQuery by remember(instanceId) { mutableStateOf("") }
    var refreshTrigger by remember { mutableStateOf(0) }
    var entries by remember { mutableStateOf<List<InstanceFileRow>>(emptyList()) }
    var pendingDeletePath by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(currentDir, searchQuery, refreshTrigger) {
        val q = searchQuery.trim().lowercase()
        entries = withContext(Dispatchers.IO) {
            runCatching {
                currentDir.listFiles()
                    .orEmpty()
                    .filter { f -> q.isBlank() || f.name.lowercase().contains(q) }
                    .map { f ->
                        InstanceFileRow(
                            file = f,
                            isDirectory = f.isDirectory,
                            sizeBytes = if (f.isFile) f.length() else 0L,
                            modifiedMillis = f.lastModified(),
                        )
                    }
                    .sortedWith(compareByDescending<InstanceFileRow> { it.isDirectory }.thenBy { it.file.name.lowercase() })
            }.getOrDefault(emptyList())
        }
    }

    val relativePath = remember(currentDir, profileRoot) {
        val rel = runCatching { currentDir.canonicalFile.relativeTo(profileRoot).path.replace('\\', '/') }.getOrDefault("")
        if (rel.isBlank() || rel == ".") "/" else "/$rel"
    }
    val canGoUp = currentDir.canonicalFile != profileRoot

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        // Toolbar: Path breadcrumb, search, refresh, upload, open OS folder
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (canGoUp) {
                ModdyButton(
                    text = tr("filepicker.up"),
                    icon = ModdyIcons.ArrowBack,
                    variant = ModdyButtonVariant.Secondary,
                    onClick = {
                        val parent = currentDir.parentFile?.canonicalFile
                        if (parent != null && parent.path.startsWith(profileRoot.path)) {
                            currentDir = parent
                            pendingDeletePath = null
                        }
                    },
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(cardShape)
                    .background(ModdyColors.InputBg)
                    .border(1.dp, ModdyColors.Border, cardShape)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                Text(
                    text = relativePath,
                    color = ModdyColors.TextPrimary,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            ModdyButton(
                text = tr("common.refresh"),
                icon = ModdyIcons.Refresh,
                variant = ModdyButtonVariant.Secondary,
                onClick = { refreshTrigger++ },
            )
            val uploadTitle = tr("files.upload")
            ModdyButton(
                text = uploadTitle,
                icon = ModdyIcons.Upload,
                variant = ModdyButtonVariant.Primary,
                onClick = {
                    scope.launch {
                        val picked = FilePickerController.pick(
                            mode = FilePickerMode.OPEN_FILE,
                            title = uploadTitle,
                        ) ?: return@launch
                        withContext(Dispatchers.IO) {
                            runCatching {
                                picked.copyTo(File(currentDir, picked.name), overwrite = true)
                            }
                        }
                        refreshTrigger++
                    }
                },
            )
            ModdyButton(
                text = tr("common.open_folder"),
                icon = ModdyIcons.Folder,
                variant = ModdyButtonVariant.Ghost,
                onClick = {
                    scope.launch(Dispatchers.IO) {
                        runCatching {
                            if (Desktop.isDesktopSupported()) {
                                Desktop.getDesktop().open(currentDir)
                            }
                        }
                    }
                },
            )
        }

        ModdyTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = "",
            placeholder = tr("files.search_placeholder"),
            modifier = Modifier.fillMaxWidth(),
        )

        // File Table Container
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(cardShape)
                .background(ModdyColors.PanelBg)
                .border(1.dp, ModdyColors.Border, cardShape),
        ) {
            // Table Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ModdyColors.SurfaceElevated)
                    .padding(horizontal = 14.dp, vertical = 9.dp),
            ) {
                Text(
                    text = tr("files.col_name").uppercase(),
                    color = ModdyColors.TextSecondary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = tr("files.col_size").uppercase(),
                    color = ModdyColors.TextSecondary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(90.dp),
                )
                Text(
                    text = tr("files.col_modified").uppercase(),
                    color = ModdyColors.TextSecondary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(140.dp),
                )
                Text(
                    text = tr("files.col_actions").uppercase(),
                    color = ModdyColors.TextSecondary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(96.dp),
                )
            }

            HorizontalDivider(color = ModdyColors.Border)

            if (entries.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    Text(
                        text = tr("filepicker.empty_folder"),
                        color = ModdyColors.TextDim,
                        fontSize = 12.5.sp,
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 8.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds(),
                ) {
                    items(entries, key = { it.file.absolutePath }) { row ->
                        val isPendingDelete = pendingDeletePath == row.file.absolutePath
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (row.isDirectory) {
                                        currentDir = row.file.canonicalFile
                                        pendingDeletePath = null
                                    } else {
                                        scope.launch(Dispatchers.IO) {
                                            runCatching {
                                                if (Desktop.isDesktopSupported()) {
                                                    Desktop.getDesktop().open(row.file)
                                                }
                                            }
                                        }
                                    }
                                }
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                            ) {
                                Icon(
                                    imageVector = if (row.isDirectory) ModdyIcons.Folder else ModdyIcons.Terminal,
                                    contentDescription = null,
                                    tint = if (row.isDirectory) ModdyColors.AccentBright else ModdyColors.TextSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = row.file.name,
                                    color = ModdyColors.TextPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (row.isDirectory) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = if (row.isDirectory) "\u2014" else ByteFormatter.format(row.sizeBytes),
                                color = ModdyColors.TextSecondary,
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.width(90.dp),
                            )
                            Text(
                                text = dateFormat.format(Date(row.modifiedMillis)),
                                color = ModdyColors.TextDim,
                                fontSize = 11.sp,
                                modifier = Modifier.width(140.dp),
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.width(96.dp),
                            ) {
                                if (isPendingDelete) {
                                    ModdyButton(
                                        text = tr("common.confirm"),
                                        variant = ModdyButtonVariant.Danger,
                                        onClick = {
                                            scope.launch(Dispatchers.IO) {
                                                runCatching {
                                                    if (row.isDirectory) row.file.deleteRecursively() else row.file.delete()
                                                }
                                                withContext(Dispatchers.Main) {
                                                    pendingDeletePath = null
                                                    refreshTrigger++
                                                }
                                            }
                                        },
                                    )
                                } else {
                                    ModdyButton(
                                        text = "",
                                        icon = ModdyIcons.Delete,
                                        variant = ModdyButtonVariant.Ghost,
                                        onClick = { pendingDeletePath = row.file.absolutePath },
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = ModdyColors.Border.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}
