package com.moddy.moddylauncher.android

import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import com.moddy.moddylauncher.App
import com.moddy.moddylauncher.core.files.FilePickerFilter
import com.moddy.moddylauncher.core.files.FilePickerMode
import com.moddy.moddylauncher.core.logging.LauncherActivityLogger
import com.moddy.moddylauncher.core.platform.AndroidPlatformHost
import com.moddy.moddylauncher.core.platform.PlatformFilePickResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Main launcher entrypoint on Android.
 *
 * Configures dark edge-to-edge system bars, registers Storage Access Framework (SAF)
 * pickers for importing `.mrpack`, skins, custom icons, and JRE archives, wires
 * lifecycle hooks, and renders the shared Compose Multiplatform [App] UI.
 */
class MainActivity : ComponentActivity() {

    private var pendingOpenDeferred: CompletableDeferred<Uri?>? = null
    private lateinit var openDocumentLauncher: ActivityResultLauncher<Array<String>>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        openDocumentLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            pendingOpenDeferred?.complete(uri)
            pendingOpenDeferred = null
        }

        AndroidPlatformHost.safFilePickerDelegate = { mode, _, _, filters ->
            handleSafPick(mode, filters)
        }

        setContent {
            App(onExitApp = { finish() })
        }
    }

    override fun onResume() {
        super.onResume()
        AndroidPlatformHost.safFilePickerDelegate = { mode, _, _, filters ->
            handleSafPick(mode, filters)
        }
    }

    override fun onPause() {
        super.onPause()
        LauncherActivityLogger.info("LIFECYCLE", "MainActivity paused")
    }

    override fun onDestroy() {
        super.onDestroy()
        pendingOpenDeferred?.complete(null)
        pendingOpenDeferred = null
        if (isFinishing) {
            AndroidPlatformHost.safFilePickerDelegate = null
        }
    }

    private suspend fun handleSafPick(
        mode: FilePickerMode,
        filters: List<FilePickerFilter>,
    ): PlatformFilePickResult {
        if (mode != FilePickerMode.OPEN_FILE) {
            // Use ModdyLauncher's themed in-app browser inside app storage for save/folder selection;
            // exported files can then be opened/shared via FileProvider.
            return PlatformFilePickResult.Unavailable
        }

        val deferred = CompletableDeferred<Uri?>()
        pendingOpenDeferred?.complete(null)
        pendingOpenDeferred = deferred
        val mimeTypes = resolveMimeTypes(filters)
        withContext(Dispatchers.Main) {
            openDocumentLauncher.launch(mimeTypes)
        }

        val uri = deferred.await() ?: return PlatformFilePickResult.Cancelled
        val copied = withContext(Dispatchers.IO) { copySafUriToTempFile(uri) }
        return if (copied != null) {
            PlatformFilePickResult.Selected(copied)
        } else {
            PlatformFilePickResult.Unavailable
        }
    }

    private fun resolveMimeTypes(filters: List<FilePickerFilter>): Array<String> {
        val exts = filters.flatMap { it.extensions }.map { it.lowercase().trimStart('.') }.toSet()
        return when {
            exts.isEmpty() -> arrayOf("*/*")
            exts.all { it in setOf("png", "jpg", "jpeg", "webp") } -> arrayOf("image/*")
            else -> arrayOf("*/*")
        }
    }

    private fun copySafUriToTempFile(uri: Uri): File? = runCatching {
        val displayName = queryDisplayName(uri) ?: "imported_${System.currentTimeMillis()}"
        val safeName = displayName.replace(Regex("""[^a-zA-Z0-9._-]"""), "_")
        val importDir = File(cacheDir, "saf_imports").apply { mkdirs() }
        val target = File(importDir, safeName)
        contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().buffered().use { output ->
                input.copyTo(output)
            }
        } ?: return null
        target
    }.getOrNull()

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
}
