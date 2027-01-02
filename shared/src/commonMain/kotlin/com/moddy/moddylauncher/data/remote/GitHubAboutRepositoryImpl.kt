package com.moddy.moddylauncher.data.remote

import com.moddy.moddylauncher.core.config.AppConfig
import com.moddy.moddylauncher.domain.model.*
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.http.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Fetches latest release summary and author/repository metadata strictly from GitHub APIs,
 * with a clean offline fallback when GitHub is unreachable.
 */
class GitHubAboutRepositoryImpl(
    private val httpClient: HttpClient,
) : AboutRepository {

    override suspend fun fetchAboutInfo(): AboutAppInfo {
        val owner = AppConfig.GITHUB_OWNER
        val repo = AppConfig.GITHUB_REPO

        var fetchError: String? = null
        val release = runCatching { fetchLatestRelease(owner, repo) }.onFailure {
            if (it is CancellationException) {
                currentCoroutineContext().ensureActive()
            }
        }
            .onFailure { fetchError = it.message }
            .getOrNull()

        val repoMeta = runCatching { fetchRepoMetadata(owner, repo) }.onFailure {
            if (it is CancellationException) {
                currentCoroutineContext().ensureActive()
            }
        }
            .onFailure { if (fetchError == null) fetchError = it.message }
            .getOrNull()

        val profileLogin = repoMeta?.owner?.login?.takeIf { it.isNotBlank() } ?: owner
        val userProfile = runCatching { fetchAuthorProfile(profileLogin) }.onFailure {
            if (it is CancellationException) {
                currentCoroutineContext().ensureActive()
            }
        }
            .onFailure { if (fetchError == null) fetchError = it.message }
            .getOrNull()

        val authorInfo = if (userProfile != null || repoMeta != null) {
            GitHubAuthorInfo(
                login = userProfile?.login?.takeIf { it.isNotBlank() } ?: profileLogin,
                displayName = userProfile?.name?.takeIf { it.isNotBlank() },
                avatarUrl = userProfile?.avatarUrl?.takeIf { it.isNotBlank() }
                    ?: repoMeta?.owner?.avatarUrl.orEmpty(),
                profileUrl = userProfile?.htmlUrl?.takeIf { it.isNotBlank() }
                    ?: repoMeta?.owner?.htmlUrl?.takeIf { it.isNotBlank() }
                    ?: "https://github.com/$owner",
                bio = userProfile?.bio?.trim()?.takeIf { it.isNotBlank() },
                blog = userProfile?.blog?.trim()?.takeIf { it.isNotBlank() },
                location = userProfile?.location?.trim()?.takeIf { it.isNotBlank() },
                publicRepos = userProfile?.publicRepos ?: 0,
                followers = userProfile?.followers ?: 0,
                repoUrl = repoMeta?.htmlUrl?.takeIf { it.isNotBlank() }
                    ?: "https://github.com/$owner/$repo",
                repoDescription = repoMeta?.description?.trim()?.takeIf { it.isNotBlank() },
                repoStars = repoMeta?.stargazersCount ?: 0,
                repoForks = repoMeta?.forksCount ?: 0,
            )
        } else {
            null
        }

        val isOffline = release == null && authorInfo == null
        return AboutAppInfo(
            release = release,
            author = authorInfo,
            offlineFallback = isOffline,
            errorMessage = if (isOffline) fetchError else null,
        )
    }

    private suspend fun fetchLatestRelease(owner: String, repo: String): LatestReleaseSummary? {
        val latestResp = httpClient.get("https://api.github.com/repos/$owner/$repo/releases/latest") {
            header(HttpHeaders.Accept, "application/vnd.github+json")
            header(HttpHeaders.UserAgent, "${AppConfig.APP_NAME}/${AppConfig.APP_VERSION}")
        }
        val dto: GitHubRelease? = when (latestResp.status) {
            HttpStatusCode.OK -> latestResp.body()
            HttpStatusCode.NotFound -> {
                val listResp = httpClient.get("https://api.github.com/repos/$owner/$repo/releases") {
                    header(HttpHeaders.Accept, "application/vnd.github+json")
                    header(HttpHeaders.UserAgent, "${AppConfig.APP_NAME}/${AppConfig.APP_VERSION}")
                }
                if (listResp.status == HttpStatusCode.OK) {
                    listResp.body<List<GitHubRelease>>().firstOrNull()
                } else {
                    null
                }
            }
            else -> null
        }
        return dto?.let {
            LatestReleaseSummary(
                tagName = it.tagName,
                releaseName = it.name.ifBlank { it.tagName },
                body = it.body.trim(),
                htmlUrl = it.htmlUrl.ifBlank { "https://github.com/$owner/$repo/releases" },
                isPrerelease = it.prerelease,
            )
        }
    }

    private suspend fun fetchRepoMetadata(owner: String, repo: String): GitHubRepoMetadataDto? {
        val resp = httpClient.get("https://api.github.com/repos/$owner/$repo") {
            header(HttpHeaders.Accept, "application/vnd.github+json")
            header(HttpHeaders.UserAgent, "${AppConfig.APP_NAME}/${AppConfig.APP_VERSION}")
        }
        return if (resp.status == HttpStatusCode.OK) resp.body() else null
    }

    private suspend fun fetchAuthorProfile(login: String): GitHubAuthorProfileDto? {
        val resp = httpClient.get("https://api.github.com/users/$login") {
            header(HttpHeaders.Accept, "application/vnd.github+json")
            header(HttpHeaders.UserAgent, "${AppConfig.APP_NAME}/${AppConfig.APP_VERSION}")
        }
        return if (resp.status == HttpStatusCode.OK) resp.body() else null
    }
}
