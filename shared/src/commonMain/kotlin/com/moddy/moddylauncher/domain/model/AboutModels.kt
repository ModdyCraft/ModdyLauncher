package com.moddy.moddylauncher.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

@Serializable
data class GitHubAuthorProfileDto(
    val login: String = "",
    val name: String? = null,
    @SerialName("avatar_url")
    val avatarUrl: String = "",
    @SerialName("html_url")
    val htmlUrl: String = "",
    val bio: String? = null,
    val blog: String? = null,
    val location: String? = null,
    @SerialName("public_repos")
    val publicRepos: Int = 0,
    val followers: Int = 0,
)

@Serializable
data class GitHubRepoMetadataDto(
    val name: String = "",
    @SerialName("full_name")
    val fullName: String = "",
    val description: String? = null,
    @SerialName("html_url")
    val htmlUrl: String = "",
    @SerialName("stargazers_count")
    val stargazersCount: Int = 0,
    @SerialName("forks_count")
    val forksCount: Int = 0,
    @SerialName("open_issues_count")
    val openIssuesCount: Int = 0,
    val language: String? = null,
    val owner: GitHubRepoOwnerDto? = null,
)

@Serializable
data class GitHubRepoOwnerDto(
    val login: String = "",
    @SerialName("avatar_url")
    val avatarUrl: String = "",
    @SerialName("html_url")
    val htmlUrl: String = "",
)

data class LatestReleaseSummary(
    val tagName: String,
    val releaseName: String,
    val body: String,
    val htmlUrl: String,
    val isPrerelease: Boolean = false,
)

data class GitHubAuthorInfo(
    val login: String,
    val displayName: String?,
    val avatarUrl: String,
    val profileUrl: String,
    val bio: String?,
    val blog: String?,
    val location: String?,
    val publicRepos: Int,
    val followers: Int,
    val repoUrl: String,
    val repoDescription: String?,
    val repoStars: Int,
    val repoForks: Int,
)

data class AboutAppInfo(
    val release: LatestReleaseSummary? = null,
    val author: GitHubAuthorInfo? = null,
    val offlineFallback: Boolean = false,
    val errorMessage: String? = null,
)

interface AboutRepository {
    suspend fun fetchAboutInfo(): AboutAppInfo
}

// ==============================
// Launcher Statistics Models & Calculator
// ==============================

data class InstanceStatRow(
    val instance: InstanceData,
    val playTimeSeconds: Long,
    val sessionCount: Int,
    val activeDaysCount: Int,
    val lastPlayedEpochMillis: Long,
    val shareRatio: Float,
)

data class LauncherStatsSummary(
    val totalPlayTimeSeconds: Long,
    val totalHoursDecimal: Double,
    val totalActiveDays: Int,
    val currentDayStreak: Int,
    val bestDayStreak: Int,
    val totalSessions: Int,
    val averageSessionSeconds: Long,
    val mostPlayedInstance: InstanceStatRow?,
    val perInstance: List<InstanceStatRow>,
)

object LauncherStatsCalculator {

    fun compute(
        instances: List<InstanceData>,
        statsMap: Map<Int, InstancePlayStats>,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): LauncherStatsSummary {
        var totalSeconds = 0L
        var totalSessions = 0
        val allDates = mutableSetOf<LocalDate>()

        val rawRows = instances.map { inst ->
            val st = statsMap[inst.id] ?: InstancePlayStats()
            val seconds = st.playTimeSeconds.coerceAtLeast(0L)
            val resolvedSessions = when {
                st.sessionCount > 0 -> st.sessionCount
                seconds > 0L || st.lastPlayedEpochMillis > 0L -> 1
                else -> 0
            }
            val parsedDates = st.activeDays.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toMutableSet()
            if (parsedDates.isEmpty() && st.lastPlayedEpochMillis > 0L) {
                parsedDates += Instant.ofEpochMilli(st.lastPlayedEpochMillis).atZone(zoneId).toLocalDate()
            }
            totalSeconds += seconds
            totalSessions += resolvedSessions
            allDates.addAll(parsedDates)

            InstanceStatRow(
                instance = inst,
                playTimeSeconds = seconds,
                sessionCount = resolvedSessions,
                activeDaysCount = parsedDates.size,
                lastPlayedEpochMillis = st.lastPlayedEpochMillis,
                shareRatio = 0f,
            )
        }

        val sortedRows = rawRows
            .sortedWith(
                compareByDescending<InstanceStatRow> { it.playTimeSeconds }
                    .thenByDescending { it.lastPlayedEpochMillis }
                    .thenBy { it.instance.instanceName.lowercase() },
            )
            .map { row ->
                row.copy(
                    shareRatio = if (totalSeconds > 0L) {
                        (row.playTimeSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    },
                )
            }

        val (currentStreak, bestStreak) = computeStreaks(allDates, today)
        val avgSession = if (totalSessions > 0) totalSeconds / totalSessions else 0L

        return LauncherStatsSummary(
            totalPlayTimeSeconds = totalSeconds,
            totalHoursDecimal = totalSeconds / 3600.0,
            totalActiveDays = allDates.size,
            currentDayStreak = currentStreak,
            bestDayStreak = bestStreak,
            totalSessions = totalSessions,
            averageSessionSeconds = avgSession,
            mostPlayedInstance = sortedRows.firstOrNull { it.playTimeSeconds > 0L || it.sessionCount > 0 },
            perInstance = sortedRows,
        )
    }

    internal fun computeStreaks(dates: Set<LocalDate>, today: LocalDate = LocalDate.now()): Pair<Int, Int> {
        if (dates.isEmpty()) return 0 to 0
        val sorted = dates.sorted()

        var best = 1
        var run = 1
        for (i in 1 until sorted.size) {
            if (ChronoUnit.DAYS.between(sorted[i - 1], sorted[i]) == 1L) {
                run++
                if (run > best) best = run
            } else {
                run = 1
            }
        }

        val anchor = when {
            today in dates -> today
            today.minusDays(1) in dates -> today.minusDays(1)
            else -> null
        }
        var current = 0
        if (anchor != null) {
            var cursor: LocalDate = anchor
            while (cursor in dates) {
                current++
                cursor = cursor.minusDays(1)
            }
        }
        return current to best
    }
}
