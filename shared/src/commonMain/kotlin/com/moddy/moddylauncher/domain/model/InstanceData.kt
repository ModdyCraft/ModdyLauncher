package com.moddy.moddylauncher.domain.model

data class InstanceData(
    val id: Int = 0,
    val instanceName: String,
    val versionFilter: String,
    val clientFilter: String,
    val version: String,
    val loaderVersion: String = "",
    val directory: String = "",
    val javaExec: String = "Default",
    val jvmArgs: String = "",
    val width: Long = 0L,
    val height: Long = 0L,
    val fullWindow: Boolean = false,
    val iconKey: String = InstanceIcon.DEFAULT.key,
    val sandboxEnabled: Boolean = false,
)
