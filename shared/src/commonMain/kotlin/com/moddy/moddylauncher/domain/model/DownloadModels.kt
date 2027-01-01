package com.moddy.moddylauncher.domain.model

enum class DownloadTaskKind {
    INSTANCE_PREP,
    JAVA_RUNTIME,
    MOD,
    MODPACK,
    APP_UPDATE,
}

enum class DownloadTaskStatus {
    QUEUED,
    RUNNING,
    COMPLETED,
    FAILED,
    CANCELLED,
}

data class DownloadTask(
    val id: String,
    val kind: DownloadTaskKind = DownloadTaskKind.INSTANCE_PREP,
    val instanceId: Int? = null,
    val title: String,
    val stage: String = "",
    val detail: String = "",
    val progress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val speedBytesPerSec: Long = 0L,
    val etaSeconds: Long? = null,
    val status: DownloadTaskStatus = DownloadTaskStatus.QUEUED,
    val error: String? = null,
    val canCancel: Boolean = false,
    val canRetry: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = createdAtMillis,
) {
    val isActive: Boolean
        get() = status == DownloadTaskStatus.QUEUED || status == DownloadTaskStatus.RUNNING
}

data class DownloadNotificationState(
    val isActive: Boolean = false,
    val taskId: String? = null,
    val instanceId: Int? = null,
    val title: String = "",
    val stage: String = "",
    val detail: String = "",
    val progress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val speedBytesPerSec: Long = 0L,
    val etaSeconds: Long? = null,
    val activeCount: Int = 0,
    val completed: Boolean = false,
    val error: String? = null,
)
