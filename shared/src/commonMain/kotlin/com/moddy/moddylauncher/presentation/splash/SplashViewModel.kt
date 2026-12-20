package com.moddy.moddylauncher.presentation.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moddy.moddylauncher.domain.model.UpdateCheckResult
import com.moddy.moddylauncher.domain.model.UpdateInfo
import com.moddy.moddylauncher.domain.usecase.CheckForUpdatesUseCase
import com.moddy.moddylauncher.domain.usecase.DownloadManifestUseCase
import com.moddy.moddylauncher.domain.usecase.GetUserUseCase
import com.moddy.moddylauncher.domain.usecase.InstallAppUpdateUseCase
import com.moddy.moddylauncher.domain.usecase.ObserveSettingsUseCase
import com.moddy.moddylauncher.presentation.navigation.Route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SplashUiState(
    val status: String = "Iniciando ModdyLauncher...",
    val detail: String = "",
    val progress: Float = 0.10f,
    val availableUpdate: UpdateInfo? = null,
    val isDownloadingUpdate: Boolean = false,
    val updateError: String? = null,
    val destination: Route? = null,
)

class SplashViewModel(
    private val getUser: GetUserUseCase,
    private val downloadManifest: DownloadManifestUseCase,
    private val observeSettings: ObserveSettingsUseCase,
    private val checkForUpdates: CheckForUpdatesUseCase,
    private val installAppUpdate: InstallAppUpdateUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SplashUiState())
    val uiState: StateFlow<SplashUiState> = _uiState.asStateFlow()

    init {
        startBootSequence()
    }

    private fun startBootSequence() {
        viewModelScope.launch {
            val autoUpdateEnabled = observeSettings().value.autoCheckUpdates
            if (autoUpdateEnabled) {
                _uiState.update {
                    it.copy(
                        status = "Buscando actualizaciones...",
                        detail = "Consultando GitHub Releases",
                        progress = 0.22f,
                    )
                }

                val updateResult = runCatching {
                    withContext(Dispatchers.IO) { checkForUpdates() }
                }.getOrNull()

                if (updateResult is UpdateCheckResult.UpdateAvailable) {
                    _uiState.update {
                        it.copy(
                            status = "Actualizacion disponible: v${updateResult.info.latestVersion}",
                            detail = updateResult.info.releaseName,
                            progress = 0.35f,
                            availableUpdate = updateResult.info,
                        )
                    }
                    return@launch
                }
            }

            continueToLauncher()
        }
    }

    fun installUpdateNow() {
        val info = _uiState.value.availableUpdate ?: return
        if (_uiState.value.isDownloadingUpdate) return

        _uiState.update {
            it.copy(
                isDownloadingUpdate = true,
                updateError = null,
                status = "Descargando actualizacion v${info.latestVersion}...",
                detail = "Preparando descarga...",
                progress = 0.05f,
            )
        }

        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    installAppUpdate(info) { progress, detail ->
                        _uiState.update {
                            it.copy(
                                progress = progress,
                                detail = detail,
                            )
                        }
                    }
                }
            }

            if (result.isSuccess) {
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        status = "Instalador iniciado",
                        detail = "Completa el asistente de instalacion o continua al launcher.",
                        progress = 1f,
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        updateError = result.exceptionOrNull()?.message ?: "Error al descargar la actualizacion.",
                        status = "No se pudo completar la actualizacion",
                    )
                }
            }
        }
    }

    fun skipUpdate() {
        _uiState.update {
            it.copy(
                availableUpdate = null,
                isDownloadingUpdate = false,
                updateError = null,
            )
        }
        viewModelScope.launch {
            continueToLauncher()
        }
    }

    private suspend fun continueToLauncher() {
        _uiState.update {
            it.copy(
                status = "Sincronizando versiones de Minecraft...",
                detail = "Mojang Piston Meta",
                progress = 0.55f,
            )
        }

        val manifestResult = runCatching {
            withContext(Dispatchers.IO) { downloadManifest() }
        }

        if (manifestResult.isFailure) {
            _uiState.update {
                it.copy(
                    status = "Sin conexion — iniciando en modo local...",
                    detail = "Usando cache de versiones",
                    progress = 0.78f,
                )
            }
            delay(320)
        } else {
            _uiState.update {
                it.copy(
                    status = "Verificando perfil de jugador...",
                    detail = "",
                    progress = 0.85f,
                )
            }
            delay(160)
        }

        val existingUser = withContext(Dispatchers.IO) { getUser() }
        val nextRoute = if (existingUser != null) Route.Home else Route.Auth

        _uiState.update {
            it.copy(
                status = if (existingUser != null) "Bienvenido, ${existingUser.username}" else "Preparando acceso...",
                detail = "",
                progress = 1f,
                destination = nextRoute,
            )
        }
    }
}
