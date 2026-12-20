package com.moddy.moddylauncher.data.download

import com.moddy.moddylauncher.domain.model.DownloadNotificationState
import com.moddy.moddylauncher.domain.repository.DownloadStateTracker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class DownloadStateTrackerImpl : DownloadStateTracker {

    private val _state = MutableStateFlow(DownloadNotificationState())
    override val state: StateFlow<DownloadNotificationState> = _state.asStateFlow()

    override fun start(instanceId: Int?, title: String, stage: String) {
        _state.value = DownloadNotificationState(
            isActive = true,
            instanceId = instanceId,
            title = title,
            stage = stage,
            detail = "Preparando...",
            progress = 0.02f,
            completed = false,
            error = null,
        )
    }

    override fun updateProgress(stage: String, detail: String, progress: Float) {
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

    override fun complete(detail: String) {
        _state.update { current ->
            current.copy(
                isActive = false,
                stage = "Descarga completada",
                detail = detail,
                progress = 1f,
                completed = true,
                error = null,
            )
        }
    }

    override fun fail(message: String) {
        _state.update { current ->
            current.copy(
                isActive = false,
                stage = "Error en la descarga",
                detail = message,
                completed = false,
                error = message,
            )
        }
    }

    override fun dismiss() {
        _state.value = DownloadNotificationState()
    }
}
