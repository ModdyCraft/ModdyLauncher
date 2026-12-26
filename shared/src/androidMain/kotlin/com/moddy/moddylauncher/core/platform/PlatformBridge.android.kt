package com.moddy.moddylauncher.core.platform

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Process as AndroidProcess
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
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

    /**
     * Optional in-process JVM runner registered by `:androidApp` so headless modloader
     * installers (Forge/NeoForge) can execute via `libjli.so` on Android 10+ where
     * SELinux blocks `execve()` from `filesDir`.
     */
    @Volatile
    var headlessJarRunner: (
        suspend (
            jre: File,
            installerJar: File,
            workDir: File,
            args: List<String>,
            output: (String) -> Unit,
        ) -> Unit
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
    val ctx = AndroidPlatformHost.getContextOrNull() ?: return false
    if (file.exists() && file.isFile) {
        val opened = runCatching {
            val authority = "${ctx.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(ctx, authority, file)
            val ext = file.extension.lowercase()
            val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                ?: when (ext) {
                    "log", "txt", "json", "xml", "properties" -> "text/plain"
                    "png" -> "image/png"
                    "jpg", "jpeg" -> "image/jpeg"
                    "zip", "mrpack", "moddyinst" -> "application/zip"
                    else -> "*/*"
                }
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(viewIntent, file.name).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(chooser)
            true
        }.getOrDefault(false)
        if (opened) return true
    }

    // For directories (or if no external viewer is installed), copy the path to clipboard safely.
    platformCopyToClipboard(file.absolutePath)
    return false
}

actual fun platformCurrentProcessId(): Long = AndroidProcess.myPid().toLong()

actual fun platformProcessPid(process: Process): Long? = runCatching {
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

actual suspend fun platformRunHeadlessJar(
    jre: File,
    installerJar: File,
    workDir: File,
    args: List<String>,
    output: (String) -> Unit,
): Boolean {
    val runner = AndroidPlatformHost.headlessJarRunner ?: return false
    runner(jre, installerJar, workDir, args, output)
    return true
}
