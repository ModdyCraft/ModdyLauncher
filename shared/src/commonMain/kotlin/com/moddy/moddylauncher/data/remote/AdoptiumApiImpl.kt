package com.moddy.moddylauncher.data.remote

import com.moddy.moddylauncher.domain.adoptium.Adoptium
import com.moddy.moddylauncher.domain.adoptium.AssetItem
import com.moddy.moddylauncher.domain.repository.AdoptiumApi
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter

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
        return httpClient
            .get("https://api.adoptium.net/v3/assets/latest/$id/hotspot") {
                parameter("architecture", arch)
                parameter("image_type", "jre")
                parameter("os", os)
                parameter("vendor", "eclipse")
            }
            .body<List<AssetItem>>()
            .firstOrNull()
    }
}