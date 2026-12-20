package com.moddy.moddylauncher.domain.repository

import com.moddy.moddylauncher.domain.adoptium.Adoptium
import com.moddy.moddylauncher.domain.adoptium.AssetItem
import com.moddy.moddylauncher.domain.manifest.Latest
import com.moddy.moddylauncher.domain.manifest.ManifestV2
import com.moddy.moddylauncher.domain.manifest.Version
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.model.MemoryRam
import com.moddy.moddylauncher.domain.model.VersionType
import com.moddy.moddylauncher.domain.version.DefaultUserJvm
import com.moddy.moddylauncher.domain.version.VersionManifest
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
    suspend fun downloadFile(url: String, destination: File, output: (String) -> Unit)
    suspend fun downloadFilesInParallel(
        files: List<Pair<String, File>>,
        maxParallelDownloads: Int = 3,
        output: (String) -> Unit = {},
    )
}

interface MinecraftRepository {
    suspend fun playVersion(instance: InstanceData, output: (String) -> Unit): Process
}

interface MinecraftLauncher {
    suspend fun launch(
        version: VersionManifest,
        instance: InstanceData,
        jre: File,
        libraries: List<Pair<String, File>>,
        output: (String) -> Unit,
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

    fun buildJvmArgs(
        args: List<JsonElement>,
        launcherName: String,
        launcherVersion: String,
    ): List<String>

    fun buildClasspath(libraries: List<Pair<String, File>>, versionId: String): String
}
