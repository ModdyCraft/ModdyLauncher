package com.moddy.moddylauncher.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class UserData(
    @SerialName("username")
    val username: String,
    @SerialName("uuid")
    val uuid: String = UUID.randomUUID().toString(),
)
