package com.moddy.moddylauncher.domain.repository

import com.moddy.moddylauncher.domain.adoptium.Adoptium
import com.moddy.moddylauncher.domain.adoptium.AssetItem
import com.moddy.moddylauncher.domain.manifest.Latest
import com.moddy.moddylauncher.domain.manifest.ManifestV2
import com.moddy.moddylauncher.domain.manifest.Version
import com.moddy.moddylauncher.domain.model.DownloadNotificationState
import com.moddy.moddylauncher.domain.model.DownloadTask
import com.moddy.moddylauncher.domain.model.DownloadTaskKind
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.InstanceRepairReport
import com.moddy.moddylauncher.domain.model.LauncherSettings
import com.moddy.moddylauncher.domain.model.MemoryRam
import com.moddy.moddylauncher.domain.model.UpdateCheckResult
import com.moddy.moddylauncher.domain.model.UpdateInfo
import com.moddy.moddylauncher.domain.model.VersionType
import com.moddy.moddylauncher.domain.version.DefaultUserJvm
import com.moddy.moddylauncher.domain.version.VersionManifest
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonElement
import java.io.File

interface MinecraftApi {
    suspend fun getManifest(): ManifestV2
    suspend fun getLatest(): Latest
    suspend fun getVersions(vararg filter: VersionType): List<Version>
    suspend fun getVersion(versionId: String): VersionManifest
}

interface AdoptiumApi {
    suspend fun getAdoptiumReleases(): Adoptium?
    suspend fun getAssetsById(id: String, arch: String, os: String): AssetItem?
}

interface AdoptiumRepository {
    suspend fun downloadAdoptium(version: String, output: (String) -> Unit): File
}

interface DownloadRepository {
    suspend fun downloadFile(
        url: String,
        destination: File,
        output: (String) -> Unit = {},
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
        forceRedownload: Boolean = false,
        expectedSha1: String? = null,
        expectedSha256: String? = null,
    )

    suspend fun downloadFilesInParallel(
        files: List<Pair<String, File>>,
        maxParallelDownloads: Int = 3,
        output: (String) -> Unit = {},
        onBatchProgress: (completedFiles: Int, totalFiles: Int) -> Unit = { _, _ -> },
    )
}

interface MinecraftRepository {
    fun isInstanceReady(instance: InstanceData): Boolean
    suspend fun prepareInstance(instance: InstanceData, output: (String) -> Unit = {})
    suspend fun repairInstance(instance: InstanceData, output: (String) -> Unit = {}): InstanceRepairReport
    suspend fun playVersion(
        instance: InstanceData,
        output: (String) -> Unit,
        sandboxOverride: Boolean? = null,
    ): Process
}

interface MinecraftLauncher {
    suspend fun launch(
        version: VersionManifest,
        instance: InstanceData,
        jre: File,
        libraries: List<Pair<String, File>>,
        output: (String) -> Unit,
        excludeVanillaClientJar: Boolean = false,
        profileVersionName: String = version.id,
        sandboxConfig: com.moddy.moddylauncher.core.process.SandboxLaunchConfig = com.moddy.moddylauncher.core.process.SandboxLaunchConfig.DISABLED,
    ): Process

    fun buildDefaultJvmArgs(
        args: List<DefaultUserJvm>,
        minMem: MemoryRam = MemoryRam.G2,
        maxMem: MemoryRam = MemoryRam.G4,
    ): List<String>

    fun buildGameArgs(
        args: List<JsonElement>,
        assetIndex: String,
        versionId: String,
        directory: String,
        versionType: String,
        width: String,
        height: String,
    ): List<String>

    fun buildLegacyGameArgs(
        minecraftArguments: String,
        assetIndex: String,
        versionId: String,
        directory: String,
        versionType: String,
        width: String,
        height: String,
    ): List<String>

    fun buildJvmArgs(
        args: List<JsonElement>,
        launcherName: String,
        launcherVersion: String,
        versionId: String = "",
    ): List<String>

    fun buildClasspath(libraries: List<Pair<String, File>>, versionId: String): String
}

interface SettingsRepository {
    val settings: StateFlow<LauncherSettings>
    fun getSettings(): LauncherSettings
    fun updateSettings(transform: (LauncherSettings) -> LauncherSettings): LauncherSettings
}

interface DownloadStateTracker {
    val state: StateFlow<DownloadNotificationState>
    val tasks: StateFlow<List<DownloadTask>>

    fun start(instanceId: Int?, title: String, stage: String)
    fun updateProgress(stage: String, detail: String, progress: Float)
    fun complete(detail: String)
    fun fail(message: String)
    fun dismiss()

    fun enqueueTask(
        title: String,
        kind: DownloadTaskKind = DownloadTaskKind.INSTANCE_PREP,
        stage: String = "",
        instanceId: Int? = null,
        onCancel: (() -> Unit)? = null,
        onRetry: (() -> Unit)? = null,
    ): String

    fun registerTaskControls(
        taskId: String,
        onCancel: (() -> Unit)? = null,
        onRetry: (() -> Unit)? = null,
    )

    fun updateTaskProgress(
        taskId: String,
        stage: String,
        detail: String,
        progress: Float,
        downloadedBytes: Long = -1L,
        totalBytes: Long = -1L,
        speedBytesPerSec: Long = -1L,
    )

    fun completeTask(taskId: String, detail: String)
    fun failTask(taskId: String, message: String)
    fun cancelTask(taskId: String)
    fun retryTask(taskId: String)
    fun clearCompleted()
}

interface AppUpdaterRepository {
    suspend fun checkForUpdates(): UpdateCheckResult
    suspend fun downloadAndLaunchUpdate(
        info: UpdateInfo,
        onProgress: (progress: Float, detail: String) -> Unit,
    ): File
}
