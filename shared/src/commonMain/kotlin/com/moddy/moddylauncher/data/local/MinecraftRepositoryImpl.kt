package com.moddy.moddylauncher.data.local

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.domain.model.InstanceData
import com.moddy.moddylauncher.domain.repository.AdoptiumRepository
import com.moddy.moddylauncher.domain.repository.DownloadRepository
import com.moddy.moddylauncher.domain.repository.MinecraftApi
import com.moddy.moddylauncher.domain.repository.MinecraftLauncher
import com.moddy.moddylauncher.domain.repository.MinecraftRepository
import com.moddy.moddylauncher.domain.version.Library
import com.moddy.moddylauncher.domain.version.VersionManifest
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

class MinecraftRepositoryImpl(
    private val api: MinecraftApi,
    private val downloader: DownloadRepository,
    private val client: HttpClient,
    private val launcher: MinecraftLauncher,
    private val jreRepository: AdoptiumRepository,
    private val json: Json,
) : MinecraftRepository {

    override suspend fun playVersion(instance: InstanceData, output: (String) -> Unit): Process {
        output("[MANIFEST] Fetching Minecraft ${instance.version}...")
        val version = api.getVersion(instance.version)
        output("[MANIFEST] Loaded version ${version.id} (${version.type})")

        output("[CLIENT] Checking Minecraft client JAR...")
        downloader.downloadFile(
            url = version.downloads.client.url,
            destination = File(LauncherPaths.versions, "${version.id}.jar"),
            output = output,
        )

        output("[LIBRARIES] Resolving platform libraries...")
        val libraries = version.libraries.mapNotNull { library ->
            if (!isLibraryAllowed(library)) return@mapNotNull null
            library.downloads.artifact?.let { artifact ->
                artifact.url to File(LauncherPaths.libraries, artifact.path)
            }
        }
        output("[LIBRARIES] Resolved ${libraries.size} libraries.")

        val targetJavaVersion = if (instance.javaExec.equals("Default", ignoreCase = true) || instance.javaExec.isBlank()) {
            version.javaVersion.majorVersion.toString()
        } else {
            instance.javaExec
        }
        output("[JRE] Preparing Java $targetJavaVersion runtime...")
        val jre = jreRepository.downloadAdoptium(targetJavaVersion, output = output)

        output("[LIBRARIES] Downloading libraries...")
        downloader.downloadFilesInParallel(libraries, maxParallelDownloads = 6, output = output)

        output("[ASSETS] Checking game assets...")
        downloadAssets(version, output)

        output("[MANIFEST] Saving local version manifest...")
        LauncherPaths.versions.mkdirs()
        File(LauncherPaths.versions, "${version.id}.json").writeText(json.encodeToString(version))

        return launcher.launch(
            version = version,
            instance = instance,
            jre = jre,
            libraries = libraries,
            output = output,
        )
    }

    private suspend fun downloadAssets(version: VersionManifest, output: (String) -> Unit) {
        LauncherPaths.index.mkdirs()
        val manifestFile = LauncherPaths.index.resolve("${version.assetIndex.id}.json")

        val manifest = if (manifestFile.exists()) {
            json.parseToJsonElement(manifestFile.readText())
        } else {
            client.get(version.assetIndex.url).body<JsonElement>().also { element ->
                manifestFile.writeText(json.encodeToString(element))
            }
        }

        val objects = manifest.jsonObject["objects"]?.jsonObject
            ?: error("Asset index does not contain 'objects'")

        val assets = objects.values.map { value ->
            val hash = value.jsonObject["hash"]?.jsonPrimitive?.content
                ?: error("Asset manifest entry does not contain a hash")
            val folder = hash.take(2)
            val url = "https://resources.download.minecraft.net/$folder/$hash"
            val destination = LauncherPaths.objects.resolve(folder).resolve(hash)
            url to destination
        }

        downloader.downloadFilesInParallel(assets, maxParallelDownloads = 12, output = output)
    }

    private fun isLibraryAllowed(library: Library): Boolean {
        val rules = library.rules ?: return true
        val currentOs = LauncherPaths.currentMojangOs()
        var allowed = false

        for ((action, os) in rules) {
            if (os == null) {
                allowed = action == "allow"
                continue
            }
            if (os.name == currentOs) {
                allowed = action == "allow"
            }
        }

        return allowed
    }
}
