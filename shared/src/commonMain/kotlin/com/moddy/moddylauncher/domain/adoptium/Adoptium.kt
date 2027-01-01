package com.moddy.moddylauncher.domain.adoptium

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Adoptium(
    @SerialName("available_lts_releases") val availableLtsReleases: List<Int>,
    @SerialName("available_releases") val availableReleases: List<Int>,
    @SerialName("most_recent_feature_release") val mostRecentFeatureRelease: Int,
    @SerialName("most_recent_feature_version") val mostRecentFeatureVersion: Int,
    @SerialName("most_recent_lts") val mostRecentLts: Int,
    @SerialName("tip_version") val tipVersion: Int
)