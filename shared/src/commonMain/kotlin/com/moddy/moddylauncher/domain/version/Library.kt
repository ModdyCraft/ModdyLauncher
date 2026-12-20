package com.moddy.moddylauncher.domain.version

import kotlinx.serialization.Serializable

@Serializable
data class Library(
    val downloads: DownloadsX? = null,
    val name: String,
    val rules: List<RuleX>? = null,
    val natives: Map<String, String>? = null,
)