package com.moddy.moddylauncher.domain.version

import kotlinx.serialization.Serializable

@Serializable
data class DownloadsX(
    val artifact: Artifact? = null,
    val classifiers: Map<String, Artifact>? = null,
)