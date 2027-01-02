package com.moddy.moddylauncher.domain.version

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class Arguments(
    @SerialName("default-user-jvm")
    val defaultUserJvm: List<DefaultUserJvm> = emptyList(),
    val game: List<JsonElement> = emptyList(),
    val jvm: List<JsonElement> = emptyList(),
)