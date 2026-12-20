package com.moddy.moddylauncher.presentation.console

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moddy.moddylauncher.domain.repository.InstanceStatsRepository
import com.moddy.moddylauncher.domain.usecase.GetInstanceByIdUseCase
import com.moddy.moddylauncher.domain.usecase.LaunchMinecraftUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class LogSeverity {
    Normal,
    System,
    Download,
    Success,
    Error,
}

data class ConsoleLine(
    val id: Long,
    val text: String,
    val severity: LogSeverity,
)

data class ConsoleUiState(
    val instanceName: String = "",
    val version: String = "",
    val isRunning: Boolean = false,
    val lines: List<ConsoleLine> = emptyList(),
)

class ConsoleViewModel(
    private val launchMinecraft: LaunchMinecraftUseCase,
    private val getInstanceById: GetInstanceByIdUseCase,
    private val instanceStatsRepository: InstanceStatsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ConsoleUiState())
    val uiState: StateFlow<ConsoleUiState> = _uiState.asStateFlow()

    private var process: Process? = null
    private var launchJob: Job? = null
    private var nextLineId = 0L

    fun launchGame(instanceId: Int) {
        stopGame()
        nextLineId = 0L
        _uiState.value = ConsoleUiState(isRunning = true)

        launchJob = viewModelScope.launch {
            appendLine("[CONSOLE] ModdyLauncher Developer Console")
            appendLine("[INSTANCE] Loading instance #$instanceId...")

            val instance = withContext(Dispatchers.IO) { getInstanceById(instanceId) }
            if (instance == null) {
                appendLine("[ERROR] Instancia #$instanceId no encontrada.")
                _uiState.update { it.copy(isRunning = false) }
                return@launch
            }

            _uiState.update {
                it.copy(
                    instanceName = instance.instanceName,
                    version = instance.version,
                )
            }

            appendLine("[INSTANCE] ${instance.instanceName} (Minecraft ${instance.version})")
            val startedAtMillis = System.currentTimeMillis()
            var launched = false

            try {
                val startedProcess = withContext(Dispatchers.IO) {
                    launchMinecraft(instance) { line ->
                        appendLine(line)
                    }
                }
                launched = true
                process = startedProcess

                withContext(Dispatchers.IO) {
                    startedProcess.waitFor()
                }
            } catch (e: Exception) {
                appendLine("[ERROR] Error al iniciar Minecraft: ${e.message ?: e::class.simpleName}")
            } finally {
                if (launched) {
                    val elapsedSeconds = ((System.currentTimeMillis() - startedAtMillis) / 1000L).coerceAtLeast(1L)
                    runCatching { instanceStatsRepository.recordPlaySession(instanceId, elapsedSeconds) }
                }
                process = null
                _uiState.update { it.copy(isRunning = false) }
            }
        }
    }

    fun stopGame() {
        launchJob?.cancel()
        launchJob = null
        process?.let { proc ->
            if (proc.isAlive) {
                proc.destroy()
                appendLine("[PROCESS] Stop signal sent to Minecraft.")
            }
        }
        process = null
        _uiState.update { it.copy(isRunning = false) }
    }

    private fun appendLine(rawText: String) {
        val clean = rawText.trimStart('\r', '\n').trimEnd()
        if (clean.isEmpty()) return

        val severity = when {
            clean.startsWith("[STDERR]") || clean.startsWith("[ERROR]") -> LogSeverity.Error
            clean.startsWith("[DOWNLOAD]") -> LogSeverity.Download
            clean.startsWith("[PROCESS]") -> LogSeverity.Success
            clean.startsWith("[") -> LogSeverity.System
            else -> LogSeverity.Normal
        }

        _uiState.update { state ->
            val updated = state.lines + ConsoleLine(
                id = ++nextLineId,
                text = clean,
                severity = severity,
            )
            state.copy(
                lines = if (updated.size > MAX_LOG_LINES) updated.takeLast(MAX_LOG_LINES) else updated,
            )
        }
    }

    override fun onCleared() {
        stopGame()
        super.onCleared()
    }

    companion object {
        private const val MAX_LOG_LINES = 2_000
    }
}
