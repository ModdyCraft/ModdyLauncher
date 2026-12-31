package com.moddy.moddylauncher.core.platform

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

actual object PlatformSystemActions {
    actual fun copyToClipboard(text: String): Boolean {
        val ctx = AndroidContextHolder.getOrNull() ?: return false
        return runCatching {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
            cm.setPrimaryClip(ClipData.newPlainText("ModdyLauncher", text))
            true
        }.getOrDefault(false)
    }

    actual fun openUrl(url: String): Boolean {
        if (url.isBlank()) return false
        val ctx = AndroidContextHolder.getOrNull() ?: return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    actual fun openFileOrDirectory(file: File): Boolean {
        val ctx = AndroidContextHolder.getOrNull() ?: return false
        if (!file.exists()) return false
        return runCatching {
            val authority = "${ctx.packageName}.fileprovider"
            val uri = if (file.isFile) {
                FileProvider.getUriForFile(ctx, authority, file)
            } else {
                Uri.fromFile(file)
            }
            val mime = if (file.isDirectory) "resource/folder" else "*/*"
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    actual fun launchInstallerFile(file: File): Boolean {
        val ctx = AndroidContextHolder.getOrNull() ?: return false
        if (!file.exists() || !file.isFile) return false
        return runCatching {
            val authority = "${ctx.packageName}.fileprovider"
            val uri = FileProvider.getUriForFile(ctx, authority, file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
