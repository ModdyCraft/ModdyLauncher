package com.moddy.moddylauncher.data.remote

import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.core.logging.LauncherActivityLogger
import com.moddy.moddylauncher.core.util.ByteFormatter
import com.moddy.moddylauncher.domain.model.GitHubRelease
import com.moddy.moddylauncher.domain.model.GitHubReleaseAsset
import com.moddy.moddylauncher.domain.model.UpdateCheckResult
import com.moddy.moddylauncher.domain.model.UpdateInfo
import com.moddy.moddylauncher.domain.repository.AppUpdaterRepository
import com.moddy.moddylauncher.domain.repository.DownloadRepository
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import java.awt.Desktop
import java.io.File

class GitHubUpdaterRepositoryImpl(
    private val httpClient: HttpClient,
    private val downloader: DownloadRepository,
) : AppUpdaterRepository {

    override suspend fun checkForUpdates(): UpdateCheckResult {
        return try {
            val latestUrl = "https://api.github.com/repos/${AppConfig.GITHUB_OWNER}/${AppConfig.GITHUB_REPO}/releases/latest"
            val response = httpClient.get(latestUrl) {
                header(HttpHeaders.Accept, "application/vnd.github+json")
                header(HttpHeaders.UserAgent, "${AppConfig.APP_NAME}/${AppConfig.APP_VERSION}")
            }

            val release: GitHubRelease? = when (response.status) {
                HttpStatusCode.OK -> response.body()
                HttpStatusCode.NotFound -> fetchLatestFromAllReleases()
                else -> return UpdateCheckResult.Error("GitHub devolvio HTTP ${response.status.value}")
            }

            if (release == null) {
                return UpdateCheckResult.UpToDate(AppConfig.APP_VERSION)
            }

            val latestClean = normalizeVersion(release.tagName)
            val currentClean = normalizeVersion(AppConfig.APP_VERSION)

            if (!isNewerVersion(latestClean, currentClean)) {
                return UpdateCheckResult.UpToDate(AppConfig.APP_VERSION)
            }

            val asset = selectPortableAsset(release.assets) ?: selectPlatformAsset(release.assets)
            if (asset == null || asset.downloadUrl.isBlank()) {
                LauncherActivityLogger.info(
                    "UPDATER",
                    "Release ${release.tagName} has no compatible asset for current OS/arch; skipping update.",
                )
                return UpdateCheckResult.UpToDate(AppConfig.APP_VERSION)
            }

            UpdateCheckResult.UpdateAvailable(
                UpdateInfo(
                    currentVersion = AppConfig.APP_VERSION,
                    latestVersion = release.tagName.removePrefix("v").removePrefix("V"),
                    releaseName = release.name.ifBlank { "Version ${release.tagName}" },
                    releaseNotes = release.body.trim().ifBlank { "Nueva actualizacion disponible en GitHub." },
                    htmlUrl = release.htmlUrl,
                    assetName = asset.name,
                    downloadUrl = asset.downloadUrl,
                    assetSizeBytes = asset.size,
                ),
            )
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.message ?: "No se pudo consultar GitHub Releases.")
        }
    }

    private suspend fun fetchLatestFromAllReleases(): GitHubRelease? {
        val listUrl = "https://api.github.com/repos/${AppConfig.GITHUB_OWNER}/${AppConfig.GITHUB_REPO}/releases"
        val response = httpClient.get(listUrl) {
            header(HttpHeaders.Accept, "application/vnd.github+json")
            header(HttpHeaders.UserAgent, "${AppConfig.APP_NAME}/${AppConfig.APP_VERSION}")
        }
        if (response.status != HttpStatusCode.OK) return null
        return response.body<List<GitHubRelease>>().firstOrNull()
    }

    override suspend fun downloadAndLaunchUpdate(
        info: UpdateInfo,
        onProgress: (progress: Float, detail: String) -> Unit,
    ): File {
        val url = info.downloadUrl
        val name = info.assetName

        if (url.isNullOrBlank() || name.isNullOrBlank()) {
            LauncherActivityLogger.info(
                "UPDATER",
                "No compatible update asset for ${info.latestVersion}; skipping update without opening browser.",
            )
            error("No compatible update asset available for current OS/architecture.")
        }

        LauncherPaths.updatesDir.mkdirs()
        val destination = File(LauncherPaths.updatesDir, name)
        if (destination.exists()) {
            destination.delete()
        }

        onProgress(0.02f, "Conectando con GitHub...")

        downloader.downloadFile(
            url = url,
            destination = destination,
            onProgress = { downloaded, total ->
                val expectedTotal = if (total > 0) total else info.assetSizeBytes
                val ratio = if (expectedTotal > 0) downloaded.toFloat() / expectedTotal else 0.5f
                val pct = (ratio.coerceIn(0f, 1f) * 100).toInt()
                val detail = if (expectedTotal > 0) {
                    "${ByteFormatter.format(downloaded)} / ${ByteFormatter.format(expectedTotal)} ($pct%)"
                } else {
                    ByteFormatter.format(downloaded)
                }
                onProgress(ratio.coerceIn(0.02f, 0.96f), detail)
            },
        )

        require(destination.exists() && destination.isFile && destination.length() > 0L) {
            "Downloaded update file is missing or empty."
        }

        onProgress(0.98f, "Verifying & handing off to autoupdater...")
        if (com.moddy.moddylauncher.core.updater.AutoUpdaterManager.isPortableArchive(destination)) {
            com.moddy.moddylauncher.core.updater.AutoUpdaterManager.launchDetachedUpdater(destination)
        } else {
            launchInstaller(destination)
        }
        onProgress(1f, "Updater launched")
        return destination
    }

    private fun launchInstaller(file: File) {
        runCatching {
            when {
                LauncherPaths.isWindows && file.name.endsWith(".msi", ignoreCase = true) -> {
                    ProcessBuilder("msiexec", "/i", file.absolutePath).start()
                }

                LauncherPaths.isWindows && file.name.endsWith(".exe", ignoreCase = true) -> {
                    ProcessBuilder(file.absolutePath).start()
                }

                LauncherPaths.isMac && file.name.endsWith(".dmg", ignoreCase = true) -> {
                    ProcessBuilder("open", file.absolutePath).start()
                }

                LauncherPaths.isLinux && file.name.endsWith(".AppImage", ignoreCase = true) -> {
                    file.setExecutable(true)
                    ProcessBuilder(file.absolutePath).start()
                }

                Desktop.isDesktopSupported() -> {
                    Desktop.getDesktop().open(file)
                }
            }
        }
    }

    companion object {
        /**
         * Prefers portable archives (`.zip` on Windows, `.tar.gz`/`.tgz`/`.zip` on Linux/macOS)
         * matching the current OS and CPU architecture for the two-step `autoupdater` flow.
         */
        fun selectPortableAsset(
            assets: List<GitHubReleaseAsset>,
            isWindows: Boolean = LauncherPaths.isWindows,
            isMac: Boolean = LauncherPaths.isMac,
            osArch: String = System.getProperty("os.arch").orEmpty().lowercase(),
        ): GitHubReleaseAsset? {
            if (assets.isEmpty()) return null
            val portableExts = if (isWindows) listOf(".zip") else listOf(".tar.gz", ".tgz", ".zip")
            val osHints = when {
                isWindows -> listOf("windows", "win")
                isMac -> listOf("macos", "mac", "osx", "darwin")
                else -> listOf("linux")
            }
            val oppositeHints = when {
                isWindows -> listOf("linux", "mac", "osx", "darwin")
                isMac -> listOf("win", "windows", "linux")
                else -> listOf("win", "windows", "mac", "osx", "darwin")
            }
            val isArm64 = osArch.contains("aarch64") || osArch.contains("arm64")
            val preferredArchHints = if (isArm64) listOf("arm64", "aarch64") else listOf("x64", "amd64", "x86_64")
            val oppositeArchHints = if (isArm64) listOf("x64", "amd64", "x86_64") else listOf("arm64", "aarch64")

            fun String.hasAny(tokens: List<String>): Boolean {
                val lower = lowercase()
                return tokens.any { lower.contains(it) }
            }

            for (ext in portableExts) {
                val matches = assets.filter { it.name.endsWith(ext, ignoreCase = true) }
                if (matches.isEmpty()) continue
                val osMatches = matches.filter { it.name.hasAny(osHints) }
                val archMatch = osMatches.firstOrNull { it.name.hasAny(preferredArchHints) }
                if (archMatch != null) return archMatch
                val archNeutralOsMatch = osMatches.firstOrNull { !it.name.hasAny(oppositeArchHints) }
                if (archNeutralOsMatch != null) return archNeutralOsMatch
                val neutral = matches.firstOrNull { !it.name.hasAny(oppositeHints) && !it.name.hasAny(oppositeArchHints) }
                if (neutral != null) return neutral
            }
            return null
        }

        fun selectPlatformAsset(
            assets: List<GitHubReleaseAsset>,
            isWindows: Boolean = LauncherPaths.isWindows,
            isMac: Boolean = LauncherPaths.isMac,
            osArch: String = System.getProperty("os.arch").orEmpty().lowercase(),
        ): GitHubReleaseAsset? {
            if (assets.isEmpty()) return null
            val preferredExtensions = when {
                isWindows -> listOf(".msi", ".exe", ".zip")
                isMac -> listOf(".dmg", ".pkg", ".zip")
                else -> listOf(".deb", ".appimage", ".tar.gz", ".zip")
            }
            val currentHints = when {
                isWindows -> listOf("win", "windows")
                isMac -> listOf("mac", "osx", "darwin")
                else -> listOf("linux", "ubuntu", "debian")
            }
            val oppositeHints = when {
                isWindows -> listOf("linux", "mac", "osx", "darwin")
                isMac -> listOf("win", "windows", "linux")
                else -> listOf("win", "windows", "mac", "osx", "darwin")
            }
            val isArm64 = osArch.contains("aarch64") || osArch.contains("arm64")
            val preferredArchHints = if (isArm64) listOf("arm64", "aarch64") else listOf("x64", "amd64", "x86_64")
            val oppositeArchHints = if (isArm64) listOf("x64", "amd64", "x86_64") else listOf("arm64", "aarch64")

            fun String.hasAny(tokens: List<String>): Boolean {
                val lower = lowercase()
                return tokens.any { lower.contains(it) }
            }

            for (ext in preferredExtensions) {
                val extMatches = assets.filter { it.name.endsWith(ext, ignoreCase = true) }
                if (extMatches.isEmpty()) continue
                val osMatches = extMatches.filter { it.name.hasAny(currentHints) }
                val archMatch = osMatches.firstOrNull { it.name.hasAny(preferredArchHints) }
                if (archMatch != null) return archMatch
                val archNeutralOsMatch = osMatches.firstOrNull { !it.name.hasAny(oppositeArchHints) }
                if (archNeutralOsMatch != null) return archNeutralOsMatch
                val neutral = extMatches.firstOrNull { !it.name.hasAny(oppositeHints) && !it.name.hasAny(oppositeArchHints) }
                if (neutral != null) return neutral
            }
            return null
        }

        fun normalizeVersion(raw: String): String =
            raw.trim().removePrefix("v").removePrefix("V")

        /**
         * Compares two semantic versions (e.g. "1.0.2" vs "1.0.1-beta").
         * Stable release beats prerelease of the same numeric tuple (1.0.2 > 1.0.2-beta).
         */
        fun isNewerVersion(candidate: String, current: String): Boolean {
            val (candCore, candPre) = splitCoreAndPre(normalizeVersion(candidate))
            val (currCore, currPre) = splitCoreAndPre(normalizeVersion(current))

            val maxLen = maxOf(candCore.size, currCore.size)
            for (i in 0 until maxLen) {
                val c1 = candCore.getOrElse(i) { 0 }
                val c2 = currCore.getOrElse(i) { 0 }
                if (c1 != c2) return c1 > c2
            }

            // Same numeric version: stable > prerelease
            if (candPre == null && currPre != null) return true
            if (candPre != null && currPre == null) return false
            if (candPre != null && currPre != null) return candPre > currPre
            return false
        }

        private fun splitCoreAndPre(version: String): Pair<List<Int>, String?> {
            val parts = version.split("-", limit = 2)
            val numbers = parts[0].split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
            val pre = parts.getOrNull(1)?.lowercase()?.takeIf { it.isNotBlank() }
            return numbers to pre
        }
    }
}
