package com.moddy.moddylauncher.data.remote

import com.moddy.moddylauncher.core.config.LauncherPaths
import com.moddy.moddylauncher.domain.manifest.Latest
import com.moddy.moddylauncher.domain.manifest.ManifestV2
import com.moddy.moddylauncher.domain.manifest.Version
import com.moddy.moddylauncher.domain.model.VersionType
import com.moddy.moddylauncher.domain.repository.MinecraftApi
import com.moddy.moddylauncher.domain.version.VersionManifest
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import kotlinx.serialization.json.Json
import java.io.File

class MinecraftApiImpl(
    private val client: HttpClient,
    private val json: Json,
) : MinecraftApi {

    private var cachedManifest: ManifestV2? = null

    override suspend fun getManifest(): ManifestV2 {
        cachedManifest?.let { return it }

        return try {
            val remote = client
                .get("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json")
                .body<ManifestV2>()

            cachedManifest = remote
            runCatching {
                LauncherPaths.manifestCache.parentFile?.mkdirs()
                LauncherPaths.manifestCache.writeText(json.encodeToString(remote))
            }
            remote
        } catch (e: Exception) {
            val cacheFile = LauncherPaths.manifestCache
            if (cacheFile.exists()) {
                json.decodeFromString<ManifestV2>(cacheFile.readText()).also {
                    cachedManifest = it
                }
            } else {
                throw e
            }
        }
    }

    override suspend fun getLatest(): Latest = getManifest().latest

    override suspend fun getVersions(vararg filter: VersionType): List<Version> {
        return getManifest().versions.filter { version ->
            filter.any { type -> type.name == version.type }
        }
    }

    override suspend fun getVersion(versionId: String): VersionManifest {
        val manifestFile = File(LauncherPaths.versions, "$versionId.json")
        if (manifestFile.exists()) {
            return json.decodeFromString<VersionManifest>(manifestFile.readText())
        }

        val entry = getManifest().versions.find { it.id == versionId }
            ?: error("Version '$versionId' no encontrada en el manifest de Mojang.")

        return client.get(entry.url).body()
    }
}