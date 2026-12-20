package com.moddy.moddylauncher.domain.model

data class DownloadNotificationState(
    val isActive: Boolean = false,
    val instanceId: Int? = null,
    val title: String = "",
    val stage: String = "",
    val detail: String = "",
    val progress: Float = 0f,
    val completed: Boolean = false,
    val error: String? = null,
)
