package com.moddy.moddylauncher.core.process

import com.moddy.moddylauncher.core.process.InstanceProcessManager.Companion.MAX_LINE_LENGTH
import com.moddy.moddylauncher.core.process.InstanceProcessManager.Companion.MAX_LOG_LINES
import com.moddy.moddylauncher.core.process.InstanceProcessManager.Companion.MAX_STOPPED_LOG_LINES
import com.moddy.moddylauncher.domain.repository.InstanceStatsRepository
import com.moddy.moddylauncher.domain.usecase.GetInstanceByIdUseCase
import com.moddy.moddylauncher.domain.usecase.LaunchMinecraftUseCase
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.time.Duration.Companion.milliseconds

enum class ConsoleLogLevel {
    INFO,
    WARN,
    ERROR,
    SYSTEM,
    DOWNLOAD,
    SUCCESS,
}

data class EmbeddedConsoleLine(
    val id: Long,
    val text: String,
    val level: ConsoleLogLevel,
)

data class PlayingInstanceInfo(
    val instanceId: Int,
    val instanceName: String,
    val version: String,
    val clientFilter: String,
    val startedAtEpochSeconds: Long,
)

data class InstanceConsoleSession(
    val instanceId: Int,
    val instanceName: String = "",
    val version: String = "",
    val isRunning: Boolean = false,
    val pid: Long? = null,
    val lastExitCode: Int? = null,
    val lines: List<EmbeddedConsoleLine> = emptyList(),
    val lastCrashDiagnosis: CrashDiagnosis? = null,
)

/**
 * Process & live log supervisor owned by the launcher application so instances continue
 * running seamlessly across navigation without any pop-out console window, while streaming
 * live selectable stdout/stderr into each instance's embedded Console tab.
 */
class InstanceProcessManager(
    private val launchMinecraft: LaunchMinecraftUseCase,
    private val getInstanceById: GetInstanceByIdUseCase,
    private val instanceStatsRepository: InstanceStatsRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val processes = ConcurrentHashMap<Int, Process>()
    private val launchJobs = ConcurrentHashMap<Int, Job>()
    private val playingInstances = ConcurrentHashMap<Int, PlayingInstanceInfo>()
    private val nextLineId = AtomicLong(0L)

    private val _sessions = MutableStateFlow<Map<Int, InstanceConsoleSession>>(emptyMap())
    val sessions: StateFlow<Map<Int, InstanceConsoleSession>> = _sessions.asStateFlow()

    private val _runningInstanceId = MutableStateFlow<Int?>(null)
    val runningInstanceId: StateFlow<Int?> = _runningInstanceId.asStateFlow()

    private val _activePlayingInstance = MutableStateFlow<PlayingInstanceInfo?>(null)
    val activePlayingInstance: StateFlow<PlayingInstanceInfo?> = _activePlayingInstance.asStateFlow()

    fun isRunning(instanceId: Int): Boolean =
        _sessions.value[instanceId]?.isRunning == true

    fun launchInstance(instanceId: Int, sandboxOverride: Boolean? = null) {
        if (isRunning(instanceId)) return

        launchJobs[instanceId]?.cancel()
        _sessions.update { map ->
            map + (
                instanceId to InstanceConsoleSession(
                    instanceId = instanceId,
                    isRunning = true,
                    lastExitCode = null,
                    lines = emptyList(),
                )
                )
        }
        _runningInstanceId.value = instanceId

        val job = scope.launch {
            appendLine(instanceId, "[CONSOLE] ModdyLauncher Embedded Console")
            appendLine(instanceId, "[INSTANCE] Loading instance #$instanceId...")

            val instance = runCatching { getInstanceById(instanceId) }.getOrNull()
            if (instance == null) {
                appendLine(instanceId, "[ERROR] Instance #$instanceId not found.")
                markStopped(instanceId, exitCode = -1)
                return@launch
            }

            _sessions.update { map ->
                val cur = map[instanceId] ?: InstanceConsoleSession(instanceId)
                map + (
                    instanceId to cur.copy(
                        instanceName = instance.instanceName,
                        version = instance.version,
                    )
                    )
            }

            appendLine(
                instanceId,
                "[INSTANCE] ${instance.instanceName} (Minecraft ${instance.version} • ${instance.clientFilter}${if (instance.loaderVersion.isNotBlank()) " ${instance.loaderVersion}" else ""})",
            )
            com.moddy.moddylauncher.core.logging.LauncherActivityLogger.info(
                "LAUNCH",
                "Starting instance #${instance.id} '${instance.instanceName}' (MC ${instance.version}, loader=${instance.clientFilter} ${instance.loaderVersion}, sandboxOverride=$sandboxOverride, instanceSandbox=${instance.sandboxEnabled})",
            )

            val startedAtMillis = System.currentTimeMillis()
            var launched = false
            var exitCode: Int? = null

            try {
                val proc = launchMinecraft(instance, sandboxOverride = sandboxOverride) { line ->
                    appendLine(instanceId, line)
                }
                launched = true
                processes[instanceId] = proc
                val pid = runCatching { proc.pid() }.getOrNull()
                val playingInfo = PlayingInstanceInfo(
                    instanceId = instance.id,
                    instanceName = instance.instanceName,
                    version = instance.version,
                    clientFilter = instance.clientFilter,
                    startedAtEpochSeconds = System.currentTimeMillis() / 1000L,
                )
                playingInstances[instanceId] = playingInfo
                _activePlayingInstance.value = playingInfo
                _sessions.update { map ->
                    val cur = map[instanceId] ?: InstanceConsoleSession(instanceId)
                    map + (instanceId to cur.copy(pid = pid))
                }
                com.moddy.moddylauncher.core.logging.LauncherActivityLogger.info(
                    "LAUNCH",
                    "Minecraft process started for '${instance.instanceName}' (pid=${pid ?: "unknown"})",
                )
                exitCode = withContext(Dispatchers.IO) { proc.waitFor() }
                // Give stdout/stderr reader threads a brief moment to flush trailing crash stack traces
                delay(200L.milliseconds)
                com.moddy.moddylauncher.core.logging.LauncherActivityLogger.info(
                    "LAUNCH",
                    "Minecraft process exited for '${instance.instanceName}' (exitCode=$exitCode)",
                )
            } catch (e: Exception) {
                if (e is CancellationException) {
                    ensureActive()
                }
                exitCode = -1
                appendLine(instanceId, "[ERROR] Failed to launch Minecraft: ${e.message ?: e::class.simpleName}")
                e.stackTrace.take(6).forEach { frame ->
                    appendLine(instanceId, "[ERROR]   at $frame")
                }
                com.moddy.moddylauncher.core.logging.LauncherActivityLogger.error(
                    "LAUNCH",
                    "Failed to launch '${instance.instanceName}'",
                    e,
                )
            } finally {
                if (launched) {
                    val elapsedSeconds = ((System.currentTimeMillis() - startedAtMillis) / 1000L).coerceAtLeast(1L)
                    runCatching { instanceStatsRepository.recordPlaySession(instanceId, elapsedSeconds) }
                    com.moddy.moddylauncher.core.logging.LauncherActivityLogger.info(
                        "SESSION",
                        "Recorded play session for '${instance.instanceName}' (${elapsedSeconds}s)",
                    )
                }
                val diagnosis = exitCode?.takeIf { it != 0 }?.let { code ->
                    val currentLines = _sessions.value[instanceId]?.lines?.map { it.text }.orEmpty()
                    val profileDir = com.moddy.moddylauncher.core.config.InstancePaths.resolveProfileDir(instance)
                    CrashReportAnalyzer.analyze(
                        exitCode = code,
                        consoleLines = currentLines,
                        profileDir = profileDir,
                        sessionStartedAtMillis = startedAtMillis,
                    )
                }
                if (diagnosis != null) {
                    appendLine(instanceId, "[ERROR] Crash hint: ${diagnosis.title} — ${diagnosis.summary}")
                }
                processes.remove(instanceId)
                launchJobs.remove(instanceId)
                markStopped(instanceId, exitCode = exitCode, crashDiagnosis = diagnosis)
            }
        }
        launchJobs[instanceId] = job
    }

    fun stopInstance(instanceId: Int) {
        launchJobs.remove(instanceId)?.cancel()
        val proc = processes.remove(instanceId)
        if (proc != null && proc.isAlive) {
            runCatching { proc.destroy() }
            appendLine(instanceId, "[PROCESS] Stop signal sent to Minecraft.")
            com.moddy.moddylauncher.core.logging.LauncherActivityLogger.info(
                "LAUNCH",
                "Stop signal sent to instance #$instanceId",
            )
            // Escalate to force-kill if the JVM ignores SIGTERM / hangs during shutdown
            scope.launch {
                val exited = runCatching {
                    proc.waitFor(3L, java.util.concurrent.TimeUnit.SECONDS)
                }.getOrDefault(false)
                if (!exited && proc.isAlive) {
                    runCatching { proc.destroyForcibly() }
                    appendLine(instanceId, "[PROCESS] Force-terminated unresponsive Minecraft process.")
                    com.moddy.moddylauncher.core.logging.LauncherActivityLogger.warn(
                        "LAUNCH",
                        "Force-killed unresponsive process for instance #$instanceId",
                    )
                }
            }
        }
        markStopped(instanceId, exitCode = null, crashDiagnosis = null)
    }

    fun clearConsole(instanceId: Int) {
        _sessions.update { map ->
            val cur = map[instanceId] ?: return@update map
            map + (instanceId to cur.copy(lines = emptyList(), lastCrashDiagnosis = null))
        }
    }

    fun stopAll() {
        val ids = (processes.keys + launchJobs.keys).toSet()
        ids.forEach { stopInstance(it) }
        playingInstances.clear()
        _activePlayingInstance.value = null
        _sessions.value = emptyMap()
        _runningInstanceId.value = null
    }

    /**
     * Appends a single log line to the instance session buffer.
     * Truncates lines above [MAX_LINE_LENGTH] and bounds history to [MAX_LOG_LINES]
     * while running (or [MAX_STOPPED_LOG_LINES] when stopped) using a single-allocation copy.
     */
    fun appendLine(instanceId: Int, rawText: String) {
        val clean = rawText.trimStart('\r', '\n').trimEnd()
        if (clean.isEmpty()) return
        val capped = if (clean.length > MAX_LINE_LENGTH) {
            clean.take(MAX_LINE_LENGTH) + "... [truncated]"
        } else {
            clean
        }
        val level = classifyLogLevel(capped)
        val entry = EmbeddedConsoleLine(
            id = nextLineId.incrementAndGet(),
            text = capped,
            level = level,
        )
        _sessions.update { map ->
            val cur = map[instanceId] ?: InstanceConsoleSession(instanceId)
            val maxLines = if (cur.isRunning) MAX_LOG_LINES else MAX_STOPPED_LOG_LINES
            val updated = if (cur.lines.size >= maxLines) {
                val dropCount = cur.lines.size - maxLines + 1
                ArrayList<EmbeddedConsoleLine>(maxLines).apply {
                    addAll(cur.lines.subList(dropCount, cur.lines.size))
                    add(entry)
                }
            } else {
                ArrayList<EmbeddedConsoleLine>(cur.lines.size + 1).apply {
                    addAll(cur.lines)
                    add(entry)
                }
            }
            map + (instanceId to cur.copy(lines = updated))
        }
    }

    /** Marks a session stopped and trims retained log lines to [MAX_STOPPED_LOG_LINES]. */
    private fun markStopped(
        instanceId: Int,
        exitCode: Int?,
        crashDiagnosis: CrashDiagnosis? = null,
    ) {
        playingInstances.remove(instanceId)
        if (_activePlayingInstance.value?.instanceId == instanceId) {
            _activePlayingInstance.value = playingInstances.values.maxByOrNull { it.startedAtEpochSeconds }
        }
        _sessions.update { map ->
            val cur = map[instanceId] ?: return@update map
            val trimmed = if (cur.lines.size > MAX_STOPPED_LOG_LINES) {
                cur.lines.takeLast(MAX_STOPPED_LOG_LINES)
            } else {
                cur.lines
            }
            map + (
                instanceId to cur.copy(
                    isRunning = false,
                    pid = null,
                    lastExitCode = exitCode,
                    lines = trimmed,
                    lastCrashDiagnosis = crashDiagnosis,
                )
                )
        }
        if (_runningInstanceId.value == instanceId) {
            _runningInstanceId.value = _sessions.value.values.firstOrNull { it.isRunning }?.instanceId
        }
    }

    companion object {
        private const val MAX_LOG_LINES = 1_000
        private const val MAX_STOPPED_LOG_LINES = 250
        private const val MAX_LINE_LENGTH = 2_000

        fun classifyLogLevel(line: String): ConsoleLogLevel {
            val upper = line.uppercase()
            return when {
                line.startsWith("[STDERR]") ||
                    line.startsWith("[ERROR]") ||
                    upper.contains("/ERROR]") ||
                    upper.contains("/FATAL]") ||
                    upper.contains("EXCEPTION") ||
                    upper.startsWith("CAUSED BY:") ||
                    upper.startsWith("\tAT ") ||
                    upper.startsWith("    AT ") -> ConsoleLogLevel.ERROR

                line.startsWith("[WARN]") ||
                    upper.contains("/WARN]") ||
                    upper.contains("WARNING:") -> ConsoleLogLevel.WARN

                line.startsWith("[DOWNLOAD]") -> ConsoleLogLevel.DOWNLOAD

                line.startsWith("[PROCESS]") ||
                    line.startsWith("[REPAIR]") -> ConsoleLogLevel.SUCCESS

                line.startsWith("[") && !upper.contains("/INFO]") -> ConsoleLogLevel.SYSTEM

                else -> ConsoleLogLevel.INFO
            }
        }
    }
}
