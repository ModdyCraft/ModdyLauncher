package com.moddy.moddylauncher.data.download

import com.moddy.moddylauncher.domain.model.DownloadNotificationState
import com.moddy.moddylauncher.domain.model.DownloadTask
import com.moddy.moddylauncher.domain.model.DownloadTaskKind
import com.moddy.moddylauncher.domain.model.DownloadTaskStatus
import com.moddy.moddylauncher.domain.repository.DownloadStateTracker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

class DownloadStateTrackerImpl : DownloadStateTracker {

    private val idGenerator = AtomicLong(1L)
    private val cancelHandlers = ConcurrentHashMap<String, () -> Unit>()
    private val retryHandlers = ConcurrentHashMap<String, () -> Unit>()

    @Volatile
    private var activeLegacyTaskId: String? = null

    private val _state = MutableStateFlow(DownloadNotificationState())
    override val state: StateFlow<DownloadNotificationState> = _state.asStateFlow()

    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    override val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    override fun enqueueTask(
        title: String,
        kind: DownloadTaskKind,
        stage: String,
        instanceId: Int?,
        onCancel: (() -> Unit)?,
        onRetry: (() -> Unit)?,
    ): String {
        val now = System.currentTimeMillis()
        val id = "dl-${idGenerator.getAndIncrement()}"
        if (onCancel != null) cancelHandlers[id] = onCancel
        if (onRetry != null) retryHandlers[id] = onRetry

        val task = DownloadTask(
            id = id,
            kind = kind,
            instanceId = instanceId,
            title = title,
            stage = stage.ifBlank { "Starting..." },
            detail = "",
            progress = 0.02f,
            status = DownloadTaskStatus.RUNNING,
            canCancel = onCancel != null,
            canRetry = onRetry != null,
            createdAtMillis = now,
            updatedAtMillis = now,
        )
        _tasks.update { listOf(task) + it.take(MAX_HISTORY - 1) }
        activeLegacyTaskId = id
        com.moddy.moddylauncher.core.logging.LauncherActivityLogger.info("DOWNLOAD", "Started [${kind.name}] '$title': $stage")
        syncNotification(preferredTaskId = id)
        return id
    }

    override fun registerTaskControls(
        taskId: String,
        onCancel: (() -> Unit)?,
        onRetry: (() -> Unit)?,
    ) {
        if (onCancel != null) cancelHandlers[taskId] = onCancel
        if (onRetry != null) retryHandlers[taskId] = onRetry
        _tasks.update { list ->
            list.map { t ->
                if (t.id == taskId) {
                    t.copy(
                        canCancel = t.isActive && cancelHandlers.containsKey(taskId),
                        canRetry = retryHandlers.containsKey(taskId),
                    )
                } else {
                    t
                }
            }
        }
    }

    override fun updateTaskProgress(
        taskId: String,
        stage: String,
        detail: String,
        progress: Float,
        downloadedBytes: Long,
        totalBytes: Long,
        speedBytesPerSec: Long,
    ) {
        val now = System.currentTimeMillis()
        _tasks.update { list ->
            list.map { task ->
                if (task.id != taskId) return@map task
                if (task.status == DownloadTaskStatus.CANCELLED) return@map task

                val resolvedDownloaded = if (downloadedBytes >= 0L) downloadedBytes else task.downloadedBytes
                val resolvedTotal = if (totalBytes >= 0L) totalBytes else task.totalBytes
                val resolvedSpeed = when {
                    speedBytesPerSec >= 0L -> speedBytesPerSec
                    downloadedBytes > task.downloadedBytes -> {
                        val elapsedMs = (now - task.updatedAtMillis).coerceAtLeast(100L)
                        val instantSpeed = ((downloadedBytes - task.downloadedBytes) * 1000L) / elapsedMs
                        // Exponentially weighted moving average for smooth speed & ETA display
                        if (task.speedBytesPerSec > 0L) {
                            ((task.speedBytesPerSec * 7L) + (instantSpeed * 3L)) / 10L
                        } else {
                            instantSpeed
                        }
                    }
                    else -> task.speedBytesPerSec
                }
                val resolvedEta = if (resolvedTotal > 0L && resolvedDownloaded in 0L until resolvedTotal && resolvedSpeed > 0L) {
                    ((resolvedTotal - resolvedDownloaded) / resolvedSpeed).coerceAtLeast(1L)
                } else {
                    null
                }

                task.copy(
                    stage = stage,
                    detail = detail,
                    progress = progress.coerceIn(0f, 1f),
                    downloadedBytes = resolvedDownloaded,
                    totalBytes = resolvedTotal,
                    speedBytesPerSec = resolvedSpeed,
                    etaSeconds = resolvedEta,
                    status = DownloadTaskStatus.RUNNING,
                    error = null,
                    canCancel = cancelHandlers.containsKey(taskId),
                    updatedAtMillis = now,
                )
            }
        }
        syncNotification(preferredTaskId = taskId)
    }

    override fun completeTask(taskId: String, detail: String) {
        cancelHandlers.remove(taskId)
        retryHandlers.remove(taskId)
        val finished = _tasks.value.firstOrNull { it.id == taskId }
        // Automatically remove completed tasks from the Downloads queue so finished entries do not pile up
        _tasks.update { list -> list.filterNot { it.id == taskId } }
        if (activeLegacyTaskId == taskId) {
            activeLegacyTaskId = _tasks.value.firstOrNull { it.isActive }?.id
        }
        if (finished != null) {
            com.moddy.moddylauncher.core.logging.LauncherActivityLogger.info(
                "DOWNLOAD",
                "Completed [${finished.kind.name}] '${finished.title}'${if (detail.isNotBlank()) ": $detail" else ""}",
            )
        }
        val nextActive = _tasks.value.firstOrNull { it.isActive }
        if (nextActive != null) {
            syncNotification(preferredTaskId = nextActive.id)
        } else if (finished != null) {
            // Emit brief completion event (auto-dismissed by HUD / observer)
            _state.value = DownloadNotificationState(
                isActive = false,
                taskId = finished.id,
                instanceId = finished.instanceId,
                title = finished.title,
                stage = "Completed",
                detail = detail,
                progress = 1f,
                downloadedBytes = if (finished.totalBytes > 0L) finished.totalBytes else finished.downloadedBytes,
                totalBytes = finished.totalBytes,
                speedBytesPerSec = 0L,
                activeCount = 0,
                completed = true,
                error = null,
            )
        } else {
            _state.value = DownloadNotificationState()
        }
    }

    override fun failTask(taskId: String, message: String) {
        cancelHandlers.remove(taskId)
        val now = System.currentTimeMillis()
        var failedTitle = taskId
        _tasks.update { list ->
            list.map { task ->
                if (task.id != taskId) return@map task
                if (task.status == DownloadTaskStatus.CANCELLED) return@map task
                failedTitle = task.title
                task.copy(
                    stage = "Download failed",
                    detail = message,
                    speedBytesPerSec = 0L,
                    status = DownloadTaskStatus.FAILED,
                    error = message,
                    canCancel = false,
                    canRetry = retryHandlers.containsKey(taskId),
                    updatedAtMillis = now,
                )
            }
        }
        com.moddy.moddylauncher.core.logging.LauncherActivityLogger.error("DOWNLOAD", "Failed '$failedTitle': $message")
        if (activeLegacyTaskId == taskId) {
            activeLegacyTaskId = _tasks.value.firstOrNull { it.isActive }?.id
        }
        syncNotification(preferredTaskId = taskId)
    }

    override fun cancelTask(taskId: String) {
        val handler = cancelHandlers.remove(taskId)
        val now = System.currentTimeMillis()
        var cancelledTitle = taskId
        _tasks.update { list ->
            list.map { task ->
                if (task.id != taskId) return@map task
                cancelledTitle = task.title
                task.copy(
                    stage = "Cancelled",
                    detail = "Cancelled by user",
                    speedBytesPerSec = 0L,
                    status = DownloadTaskStatus.CANCELLED,
                    error = null,
                    canCancel = false,
                    canRetry = retryHandlers.containsKey(taskId),
                    updatedAtMillis = now,
                )
            }
        }
        com.moddy.moddylauncher.core.logging.LauncherActivityLogger.warn("DOWNLOAD", "Cancelled '$cancelledTitle'")
        runCatching { handler?.invoke() }
        if (activeLegacyTaskId == taskId) {
            activeLegacyTaskId = _tasks.value.firstOrNull { it.isActive }?.id
        }
        syncNotification(preferredTaskId = null)
    }

    override fun retryTask(taskId: String) {
        val handler = retryHandlers.remove(taskId) ?: return
        _tasks.update { list -> list.filterNot { it.id == taskId } }
        syncNotification(preferredTaskId = null)
        runCatching { handler.invoke() }
    }

    override fun clearCompleted() {
        val removedIds = _tasks.value
            .filter { it.status == DownloadTaskStatus.COMPLETED || it.status == DownloadTaskStatus.CANCELLED }
            .map { it.id }
            .toSet()
        removedIds.forEach {
            cancelHandlers.remove(it)
            retryHandlers.remove(it)
        }
        _tasks.update { list -> list.filterNot { it.id in removedIds } }
        if (_state.value.taskId in removedIds && !_state.value.isActive) {
            _state.value = DownloadNotificationState()
        }
    }

    override fun start(instanceId: Int?, title: String, stage: String) {
        // Reuse an already-registered active task for the same instance or title to avoid duplicate rows.
        val existing = _tasks.value.firstOrNull { task ->
            task.isActive && (
                (instanceId != null && task.instanceId == instanceId) ||
                    (instanceId == null && task.title.equals(title, ignoreCase = true))
                )
        }
        if (existing != null) {
            activeLegacyTaskId = existing.id
            updateTaskProgress(existing.id, stage = stage, detail = existing.detail.ifBlank { "Preparing..." }, progress = maxOf(existing.progress, 0.02f))
            return
        }

        val inferredKind = inferKind(title, stage, instanceId)
        enqueueTask(
            title = title,
            kind = inferredKind,
            stage = stage,
            instanceId = instanceId,
        )
    }

    override fun updateProgress(stage: String, detail: String, progress: Float) {
        val targetId = activeLegacyTaskId ?: _tasks.value.firstOrNull { it.isActive }?.id
        if (targetId != null) {
            updateTaskProgress(targetId, stage, detail, progress)
        } else {
            _state.update { current ->
                current.copy(
                    isActive = true,
                    stage = stage,
                    detail = detail,
                    progress = progress.coerceIn(0f, 1f),
                    completed = false,
                    error = null,
                )
            }
        }
    }

    override fun complete(detail: String) {
        val targetId = activeLegacyTaskId ?: _tasks.value.firstOrNull { it.isActive }?.id
        if (targetId != null) {
            completeTask(targetId, detail)
        } else {
            _state.update { current ->
                current.copy(
                    isActive = false,
                    stage = "Completed",
                    detail = detail,
                    progress = 1f,
                    completed = true,
                    error = null,
                )
            }
        }
    }

    override fun fail(message: String) {
        val targetId = activeLegacyTaskId ?: _tasks.value.firstOrNull { it.isActive }?.id
        if (targetId != null) {
            failTask(targetId, message)
        } else {
            _state.update { current ->
                current.copy(
                    isActive = false,
                    stage = "Download failed",
                    detail = message,
                    completed = false,
                    error = message,
                )
            }
        }
    }

    override fun dismiss() {
        _state.value = DownloadNotificationState()
    }

    private fun syncNotification(preferredTaskId: String?) {
        val all = _tasks.value
        val activeTasks = all.filter { it.isActive }
        val activeCount = activeTasks.size

        val featured = activeTasks.firstOrNull { it.id == preferredTaskId }
            ?: activeTasks.firstOrNull()
            ?: all.firstOrNull { it.id == preferredTaskId }
            ?: return

        if (featured.status == DownloadTaskStatus.CANCELLED && activeCount == 0) {
            _state.value = DownloadNotificationState()
            return
        }

        _state.value = DownloadNotificationState(
            isActive = featured.isActive,
            taskId = featured.id,
            instanceId = featured.instanceId,
            title = featured.title,
            stage = featured.stage,
            detail = featured.detail,
            progress = featured.progress,
            downloadedBytes = featured.downloadedBytes,
            totalBytes = featured.totalBytes,
            speedBytesPerSec = featured.speedBytesPerSec,
            etaSeconds = featured.etaSeconds,
            activeCount = activeCount,
            completed = featured.status == DownloadTaskStatus.COMPLETED,
            error = featured.error,
        )
    }

    private fun inferKind(title: String, stage: String, instanceId: Int?): DownloadTaskKind {
        val combined = "$title $stage".lowercase()
        return when {
            "update" in combined || "actualiz" in combined -> DownloadTaskKind.APP_UPDATE
            "java" in combined || "jre" in combined || "adoptium" in combined -> DownloadTaskKind.JAVA_RUNTIME
            "modpack" in combined || "mrpack" in combined -> DownloadTaskKind.MODPACK
            instanceId != null -> DownloadTaskKind.INSTANCE_PREP
            else -> DownloadTaskKind.MOD
        }
    }

    companion object {
        private const val MAX_HISTORY = 60
    }
}
