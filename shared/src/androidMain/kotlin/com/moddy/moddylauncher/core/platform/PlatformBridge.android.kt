package com.moddy.moddylauncher.core.platform

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Process as AndroidProcess
import com.moddy.moddylauncher.core.files.FilePickerFilter
import com.moddy.moddylauncher.core.files.FilePickerMode
import java.io.File

/**
 * Holds Android application context and Activity-level hooks registered by `:androidApp`.
 * Must be initialized in `ModdyApplication.onCreate()` before Koin or `LauncherPaths` are used.
 */
object AndroidPlatformHost {
    @Volatile
    private var appContext: Context? = null

    @Volatile
    var safFilePickerDelegate: (
        suspend (
            mode: FilePickerMode,
            title: String,
            defaultFileName: String?,
            filters: List<FilePickerFilter>,
        ) -> PlatformFilePickResult
    )? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun getContextOrNull(): Context? = appContext

    fun requireContext(): Context =
        appContext ?: error("AndroidPlatformHost.init(context) must be called in Application.onCreate()")
}

actual fun platformIsAndroid(): Boolean = true

actual fun platformLauncherBaseDir(): String {
    val ctx = AndroidPlatformHost.getContextOrNull()
    val dir = ctx?.filesDir ?: File(System.getProperty("java.io.tmpdir") ?: "/data/local/tmp", "moddylauncher")
    if (!dir.exists()) dir.mkdirs()
    return dir.absolutePath
}

actual fun platformDefaultFilePickerDir(): File {
    val ctx = AndroidPlatformHost.getContextOrNull()
    return ctx?.getExternalFilesDir(null)
        ?: ctx?.filesDir
        ?: File(platformLauncherBaseDir())
}

actual fun platformCopyToClipboard(text: String): Boolean = runCatching {
    val ctx = AndroidPlatformHost.getContextOrNull() ?: return false
    val clipboard = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
    clipboard.setPrimaryClip(ClipData.newPlainText("ModdyLauncher", text))
    true
}.getOrDefault(false)

actual fun platformOpenUrl(url: String): Boolean {
    if (url.isBlank()) return false
    return runCatching {
        val ctx = AndroidPlatformHost.getContextOrNull() ?: return false
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(intent)
        true
    }.getOrDefault(false)
}

actual fun platformOpenFileOrDirectory(file: File): Boolean {
    // Android enforces scoped storage / FileProvider for external viewers;
    // copy the path to clipboard as a safe fallback and report false so callers can notify.
    platformCopyToClipboard(file.absolutePath)
    return false
}

actual fun platformCurrentProcessId(): Long = AndroidProcess.myPid().toLong()

actual fun platformProcessPid(process: Process): Long? = runCatching {
    // Process.pid() was added in Android API 34; reflect safely on older API levels.
    val method = process.javaClass.getMethod("pid")
    (method.invoke(process) as? Number)?.toLong()
}.getOrNull()

actual suspend fun platformPickFile(
    mode: FilePickerMode,
    title: String,
    initialDirectory: File,
    defaultFileName: String?,
    filters: List<FilePickerFilter>,
): PlatformFilePickResult {
    val delegate = AndroidPlatformHost.safFilePickerDelegate ?: return PlatformFilePickResult.Unavailable
    return runCatching {
        delegate(mode, title, defaultFileName, filters)
    }.getOrDefault(PlatformFilePickResult.Unavailable)
}
