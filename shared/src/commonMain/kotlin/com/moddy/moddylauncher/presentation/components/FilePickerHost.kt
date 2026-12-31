package com.moddy.moddylauncher.presentation.components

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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.files.FilePickerController
import com.moddy.moddylauncher.core.files.FilePickerMode
import com.moddy.moddylauncher.core.files.FilePickerRequest
import com.moddy.moddylauncher.core.util.ByteFormatter
import com.moddy.moddylauncher.presentation.theme.ModdyColors
import com.moddy.moddylauncher.presentation.theme.ModdyTheme
import com.moddy.moddylauncher.presentation.theme.tr
import java.io.File

/**
 * Root-level host composable that renders ModdyLauncher's sleek themed in-app
 * file/folder browser dialog whenever a native OS picker is unavailable.
 */
@Composable
fun FilePickerHost() {
    val request by FilePickerController.activeRequest.collectAsState()
    request?.let { active ->
        InAppFilePickerDialog(request = active)
    }
}

@Composable
private fun InAppFilePickerDialog(
    request: FilePickerRequest,
) {
    val style = ModdyTheme.style
    val modalShape = RoundedCornerShape(style.panelCornerRadiusDp.dp)
    val rowShape = RoundedCornerShape(style.inputCornerRadiusDp.dp)

    var currentDir by remember(request) { mutableStateOf(request.initialDirectory) }
    var pathInput by remember(request) { mutableStateOf(request.initialDirectory.absolutePath) }
    var searchQuery by remember(request) { mutableStateOf("") }
    var selectedFile by remember(request) { mutableStateOf<File?>(null) }
    var fileNameInput by remember(request) { mutableStateOf(request.defaultFileName.orEmpty()) }
    var showHidden by remember(request) { mutableStateOf(false) }
    var errorMessage by remember(request) { mutableStateOf<String?>(null) }

    val quickPlaces = remember {
        val home = com.moddy.moddylauncher.core.platform.PlatformPaths.defaultUserHomeDir()
        buildList {
            add("filepicker.place_home" to home)
            File(home, "Desktop").takeIf { it.exists() }?.let { add("filepicker.place_desktop" to it) }
            File(home, "Downloads").takeIf { it.exists() }?.let { add("filepicker.place_downloads" to it) }
            File(home, "Documents").takeIf { it.exists() }?.let { add("filepicker.place_documents" to it) }
            add("filepicker.place_launcher" to LauncherPaths.launcher)
        }
    }

    var entries by remember(request) { mutableStateOf<List<File>>(emptyList()) }
    androidx.compose.runtime.LaunchedEffect(currentDir, searchQuery, showHidden, request.mode, request.filters) {
        val q = searchQuery.trim().lowercase()
        entries = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                currentDir.listFiles()
                    .orEmpty()
                    .filter { f ->
                        if (!showHidden && f.name.startsWith(".")) return@filter false
                        if (q.isNotBlank() && !f.name.lowercase().contains(q)) return@filter false
                        when (request.mode) {
                            FilePickerMode.SELECT_DIRECTORY -> f.isDirectory
                            FilePickerMode.OPEN_FILE,
                            FilePickerMode.SAVE_FILE -> {
                                f.isDirectory || request.filters.isEmpty() || request.filters.any { it.matches(f) }
                            }
                        }
                    }
                    .sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() })
            }.getOrDefault(emptyList())
        }
    }

    fun navigateTo(dir: File) {
        if (dir.exists() && dir.isDirectory) {
            currentDir = dir
            pathInput = dir.absolutePath
            selectedFile = null
            errorMessage = null
        } else {
            errorMessage = dir.absolutePath
        }
    }

    Dialog(
        onDismissRequest = { request.onResult(null) },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .width(780.dp)
                .height(540.dp)
                .clip(modalShape)
                .background(ModdyColors.PanelBg)
                .border(1.dp, ModdyColors.BorderStrong, modalShape),
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ModdyColors.SurfaceElevated)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = ModdyIcons.Folder,
                        contentDescription = null,
                        tint = ModdyColors.AccentBright,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = request.title,
                        color = ModdyColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Icon(
                    imageVector = ModdyIcons.Close,
                    contentDescription = tr("common.close"),
                    tint = ModdyColors.TextSecondary,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { request.onResult(null) }
                        .pointerHoverIcon(PointerIcon.Hand),
                )
            }

            HorizontalDivider(color = ModdyColors.Border)

            // Navigation + Path Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                ModdyButton(
                    text = tr("filepicker.up"),
                    icon = ModdyIcons.ArrowBack,
                    variant = ModdyButtonVariant.Secondary,
                    enabled = currentDir.parentFile != null,
                    onClick = { currentDir.parentFile?.let(::navigateTo) },
                )
                ModdyTextField(
                    value = pathInput,
                    onValueChange = { pathInput = it },
                    label = "",
                    placeholder = currentDir.absolutePath,
                    modifier = Modifier.weight(1f),
                )
                ModdyButton(
                    text = tr("filepicker.go"),
                    variant = ModdyButtonVariant.Secondary,
                    onClick = { navigateTo(File(pathInput.trim())) },
                )
                ModdyTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = "",
                    placeholder = tr("common.search"),
                    modifier = Modifier.width(170.dp),
                )
            }

            HorizontalDivider(color = ModdyColors.Border)

            // Body: Quick Places sidebar + File list
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // Quick Places Sidebar
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .width(176.dp)
                        .fillMaxHeight()
                        .background(ModdyColors.Background)
                        .padding(10.dp),
                ) {
                    Text(
                        text = tr("filepicker.places").uppercase(),
                        color = ModdyColors.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                    quickPlaces.forEach { (labelKey, dir) ->
                        val active = currentDir.absolutePath == dir.absolutePath
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(rowShape)
                                .background(if (active) ModdyColors.SurfaceElevated else ModdyColors.Background)
                                .clickable { navigateTo(dir) }
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                        ) {
                            Icon(
                                imageVector = ModdyIcons.Folder,
                                contentDescription = null,
                                tint = if (active) ModdyColors.AccentBright else ModdyColors.TextSecondary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = tr(labelKey),
                                color = if (active) ModdyColors.TextPrimary else ModdyColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(rowShape)
                            .clickable { showHidden = !showHidden }
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (showHidden) ModdyColors.Accent else ModdyColors.InputBg)
                                .border(1.dp, ModdyColors.BorderStrong, RoundedCornerShape(3.dp)),
                        )
                        Text(
                            text = tr("filepicker.show_hidden"),
                            color = ModdyColors.TextSecondary,
                            fontSize = 11.sp,
                        )
                    }
                }

                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(ModdyColors.Border))

                // Directory Listing
                Column(modifier = Modifier.weight(1f).fillMaxHeight().padding(10.dp)) {
                    if (entries.isEmpty()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            Text(
                                text = tr("filepicker.empty_folder"),
                                color = ModdyColors.TextSecondary,
                                fontSize = 12.5.sp,
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(entries, key = { it.absolutePath }) { item ->
                                val isSelected = selectedFile?.absolutePath == item.absolutePath
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(rowShape)
                                        .background(if (isSelected) ModdyColors.Accent.copy(alpha = 0.22f) else ModdyColors.PanelBg)
                                        .border(
                                            width = 1.dp,
                                            color = if (isSelected) ModdyColors.Accent else ModdyColors.PanelBg,
                                            shape = rowShape,
                                        )
                                        .clickable {
                                            if (item.isDirectory) {
                                                if (request.mode == FilePickerMode.SELECT_DIRECTORY && isSelected) {
                                                    navigateTo(item)
                                                } else if (request.mode == FilePickerMode.SELECT_DIRECTORY) {
                                                    selectedFile = item
                                                } else {
                                                    navigateTo(item)
                                                }
                                            } else {
                                                selectedFile = item
                                                fileNameInput = item.name
                                            }
                                        }
                                        .pointerHoverIcon(PointerIcon.Hand)
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                ) {
                                    Icon(
                                        imageVector = if (item.isDirectory) ModdyIcons.Folder else ModdyIcons.Upload,
                                        contentDescription = null,
                                        tint = if (item.isDirectory) ModdyColors.AccentBright else ModdyColors.TextSecondary,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = item.name,
                                        color = ModdyColors.TextPrimary,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (item.isDirectory) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (item.isFile) {
                                        Text(
                                            text = ByteFormatter.format(item.length()),
                                            color = ModdyColors.TextDim,
                                            fontSize = 10.5.sp,
                                            fontFamily = FontFamily.Monospace,
                                        )
                                    } else if (request.mode == FilePickerMode.SELECT_DIRECTORY && isSelected) {
                                        Text(
                                            text = tr("filepicker.open_dir"),
                                            color = ModdyColors.AccentBright,
                                            fontSize = 10.5.sp,
                                            modifier = Modifier
                                                .clickable { navigateTo(item) }
                                                .pointerHoverIcon(PointerIcon.Hand),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = ModdyColors.Border)

            // Footer: Filename / Selection + Action Buttons
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ModdyColors.SurfaceElevated)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                if (request.mode == FilePickerMode.SAVE_FILE) {
                    ModdyTextField(
                        value = fileNameInput,
                        onValueChange = { fileNameInput = it },
                        label = tr("filepicker.file_name"),
                        placeholder = request.defaultFileName ?: "export.zip",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = tr("filepicker.invalid_path", errorMessage!!),
                        color = ModdyColors.DangerBright,
                        fontSize = 11.5.sp,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val filterSummary = request.filters.joinToString(", ") { it.description }
                    Text(
                        text = filterSummary.ifBlank { currentDir.absolutePath },
                        color = ModdyColors.TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModdyButton(
                            text = tr("common.cancel"),
                            variant = ModdyButtonVariant.Secondary,
                            onClick = { request.onResult(null) },
                        )
                        val canConfirm = when (request.mode) {
                            FilePickerMode.OPEN_FILE -> selectedFile != null && selectedFile!!.isFile
                            FilePickerMode.SAVE_FILE -> fileNameInput.trim().isNotBlank()
                            FilePickerMode.SELECT_DIRECTORY -> true
                        }
                        val confirmLabel = when (request.mode) {
                            FilePickerMode.OPEN_FILE -> tr("filepicker.open")
                            FilePickerMode.SAVE_FILE -> tr("filepicker.save")
                            FilePickerMode.SELECT_DIRECTORY -> tr("filepicker.select_folder")
                        }
                        ModdyButton(
                            text = confirmLabel,
                            variant = ModdyButtonVariant.Primary,
                            enabled = canConfirm,
                            onClick = {
                                val resolved = when (request.mode) {
                                    FilePickerMode.OPEN_FILE -> selectedFile
                                    FilePickerMode.SAVE_FILE -> File(currentDir, fileNameInput.trim())
                                    FilePickerMode.SELECT_DIRECTORY -> selectedFile?.takeIf { it.isDirectory } ?: currentDir
                                }
                                request.onResult(resolved)
                            },
                        )
                    }
                }
            }
        }
    }
}
