package com.moddy.moddylauncher.domain.version

import kotlinx.serialization.Serializable

@Serializable
data class VersionManifest(
    val arguments: Arguments? = null,
    val minecraftArguments: String? = null,
    val assetIndex: AssetIndex,
    val assets: String = "legacy",
    val complianceLevel: Int = 0,
    val downloads: Downloads,
    val id: String,
    val javaVersion: JavaVersion? = null,
    val libraries: List<Library> = emptyList(),
    val logging: Logging? = null,
    val mainClass: String,
    val minimumLauncherVersion: Int = 0,
    val releaseTime: String = "",
    val time: String = "",
    val type: String = "release",
)