package com.moddy.moddylauncher.presentation.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moddy.moddylauncher.domain.usecase.DownloadManifestUseCase
import com.moddy.moddylauncher.domain.usecase.GetUserUseCase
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
    val progress: Float = 0.15f,
    val destination: Route? = null,
)

class SplashViewModel(
    private val getUser: GetUserUseCase,
    private val downloadManifest: DownloadManifestUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SplashUiState())
    val uiState: StateFlow<SplashUiState> = _uiState.asStateFlow()

    init {
        initializeLauncher()
    }

    private fun initializeLauncher() {
        viewModelScope.launch {
            _uiState.update { it.copy(status = "Sincronizando versiones de Minecraft...", progress = 0.40f) }

            val manifestResult = runCatching {
                withContext(Dispatchers.IO) { downloadManifest() }
            }

            if (manifestResult.isFailure) {
                _uiState.update {
                    it.copy(
                        status = "Sin conexion — iniciando en modo local...",
                        progress = 0.70f,
                    )
                }
                delay(350)
            } else {
                _uiState.update { it.copy(status = "Verificando perfil de jugador...", progress = 0.80f) }
                delay(180)
            }

            val existingUser = withContext(Dispatchers.IO) { getUser() }
            val nextRoute = if (existingUser != null) Route.Home else Route.Auth

            _uiState.update {
                it.copy(
                    status = if (existingUser != null) "Bienvenido, ${existingUser.username}" else "Preparando acceso...",
                    progress = 1f,
                    destination = nextRoute,
                )
            }
        }
    }
}
