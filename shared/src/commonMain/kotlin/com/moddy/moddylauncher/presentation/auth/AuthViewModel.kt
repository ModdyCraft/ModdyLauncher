package com.moddy.moddylauncher.presentation.auth

import androidx.lifecycle.ViewModel
import com.moddy.moddylauncher.domain.usecase.CreateUserUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AuthUiState(
    val username: String = "",
    val error: String? = null,
    val loading: Boolean = false,
)

class AuthViewModel(
    private val createUser: CreateUserUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun onUsernameChange(value: String) {
        _uiState.update {
            it.copy(
                username = value,
                error = null,
            )
        }
    }

    fun submit(onSuccess: () -> Unit) {
        val sanitized = CreateUserUseCase.sanitizeUsername(_uiState.value.username)
        if (sanitized.length < 3) {
            _uiState.update {
                it.copy(error = "Usa al menos 3 caracteres (letras, numeros o _).")
            }
            return
        }

        _uiState.update { it.copy(loading = true, error = null) }
        createUser(sanitized)
        onSuccess()
    }
}
