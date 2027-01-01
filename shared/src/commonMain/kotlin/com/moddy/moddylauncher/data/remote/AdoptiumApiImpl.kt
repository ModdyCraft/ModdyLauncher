package com.moddy.moddylauncher.data.remote

import com.moddy.moddylauncher.domain.adoptium.Adoptium
import com.moddy.moddylauncher.domain.adoptium.AssetItem
import com.moddy.moddylauncher.domain.repository.AdoptiumApi
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

class AdoptiumApiImpl(
    private val httpClient: HttpClient,
) : AdoptiumApi {

    private var cachedReleases: Adoptium? = null

    override suspend fun getAdoptiumReleases(): Adoptium? {
        if (cachedReleases == null) {
            cachedReleases = httpClient
                .get("https://api.adoptium.net/v3/info/available_releases")
                .body()
        }
        return cachedReleases
    }

    override suspend fun getAssetsById(id: String, arch: String, os: String): AssetItem? {
        val jre = runCatching {
            httpClient
                .get("https://api.adoptium.net/v3/assets/latest/$id/hotspot") {
                    parameter("architecture", arch)
                    parameter("image_type", "jre")
                    parameter("os", os)
                    parameter("vendor", "eclipse")
                }
                .body<List<AssetItem>>()
                .firstOrNull()
        }.onFailure {
            if (it is CancellationException) {
                currentCoroutineContext().ensureActive()
            }
        }.getOrNull()
        if (jre != null) return jre

        // Newer LTS releases (e.g. Java 25 on certain OS/arch targets) may ship JDK before JRE
        return runCatching {
            httpClient
                .get("https://api.adoptium.net/v3/assets/latest/$id/hotspot") {
                    parameter("architecture", arch)
                    parameter("image_type", "jdk")
                    parameter("os", os)
                    parameter("vendor", "eclipse")
                }
                .body<List<AssetItem>>()
                .firstOrNull()
        }.onFailure {
            if (it is CancellationException) {
                currentCoroutineContext().ensureActive()
            }
        }.getOrNull()
    }
}