package com.moddy.moddylauncher.presentation.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moddy.moddylauncher.domain.model.MicrosoftAuthStep
import com.moddy.moddylauncher.domain.repository.AccountRepository
import com.moddy.moddylauncher.domain.repository.MicrosoftAuthRepository
import com.moddy.moddylauncher.domain.usecase.CreateUserUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection

enum class AuthMode(val title: String) {
    MICROSOFT("Cuenta oficial"),
    OFFLINE("Sin conexion"),
}

data class AuthUiState(
    val mode: AuthMode = AuthMode.MICROSOFT,
    val username: String = "",
    val error: String? = null,
    val loading: Boolean = false,
    val msStep: MicrosoftAuthStep = MicrosoftAuthStep.Idle,
    val codeCopied: Boolean = false,
    val offlineUnlocked: Boolean = false,
)

class AuthViewModel(
    private val accountRepository: AccountRepository,
    private val microsoftAuthRepository: MicrosoftAuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AuthUiState(
            offlineUnlocked = com.moddy.moddylauncher.core.auth.OfflineBypassConfig.isOfflineAccountUnlocked(
                accountRepository.observeAccounts().value,
            ),
        ),
    )
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private var msLoginJob: Job? = null

    init {
        viewModelScope.launch {
            accountRepository.observeAccounts().collect { accounts ->
                _uiState.update {
                    it.copy(
                        offlineUnlocked = com.moddy.moddylauncher.core.auth.OfflineBypassConfig.isOfflineAccountUnlocked(accounts),
                    )
                }
            }
        }
    }

    fun selectMode(mode: AuthMode) {
        if (mode == _uiState.value.mode) return
        cancelMicrosoftLogin()
        val unlocked = com.moddy.moddylauncher.core.auth.OfflineBypassConfig.isOfflineAccountUnlocked(
            accountRepository.observeAccounts().value,
        )
        _uiState.update { it.copy(mode = mode, error = null, offlineUnlocked = unlocked) }
    }

    fun onUsernameChange(value: String) {
        _uiState.update {
            it.copy(
                username = value,
                error = null,
            )
        }
    }

    fun submitOffline(onSuccess: () -> Unit) {
        val unlocked = com.moddy.moddylauncher.core.auth.OfflineBypassConfig.isOfflineAccountUnlocked(
            accountRepository.observeAccounts().value,
        )
        if (!unlocked) {
            _uiState.update {
                it.copy(
                    offlineUnlocked = false,
                    error = "Sign in with an official Microsoft/Minecraft account first to unlock offline accounts.",
                )
            }
            return
        }
        val sanitized = CreateUserUseCase.sanitizeUsername(_uiState.value.username)
        if (sanitized.length < 3) {
            _uiState.update {
                it.copy(error = "Usa al menos 3 caracteres (letras, numeros o _).")
            }
            return
        }

        _uiState.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                accountRepository.addOfflineAccount(sanitized)
            }
            _uiState.update { it.copy(loading = false) }
            onSuccess()
        }
    }

    fun startMicrosoftLogin(onSuccess: () -> Unit) {
        cancelMicrosoftLogin()
        _uiState.update {
            it.copy(
                loading = true,
                error = null,
                codeCopied = false,
                msStep = MicrosoftAuthStep.RequestingCode,
            )
        }

        msLoginJob = viewModelScope.launch {
            try {
                val codeInfo = withContext(Dispatchers.IO) {
                    microsoftAuthRepository.requestDeviceCode()
                }
                _uiState.update {
                    it.copy(msStep = MicrosoftAuthStep.WaitingForUser(codeInfo))
                }

                val account = withContext(Dispatchers.IO) {
                    microsoftAuthRepository.completeDeviceCodeLogin(codeInfo) { step ->
                        _uiState.update { it.copy(msStep = step) }
                    }
                }

                withContext(Dispatchers.IO) {
                    accountRepository.saveAccount(account, makeActive = true)
                }

                _uiState.update {
                    it.copy(
                        loading = false,
                        msStep = MicrosoftAuthStep.Success(account),
                    )
                }
                onSuccess()
            } catch (e: Exception) {
                val msg = e.message ?: "No se pudo completar el inicio de sesion con Microsoft."
                _uiState.update {
                    it.copy(
                        loading = false,
                        msStep = MicrosoftAuthStep.Error(msg),
                        error = msg,
                    )
                }
            }
        }
    }

    fun copyDeviceCode(code: String) {
        runCatching {
            Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(code), null)
            _uiState.update { it.copy(codeCopied = true) }
        }
    }

    fun cancelMicrosoftLogin() {
        msLoginJob?.cancel()
        msLoginJob = null
        _uiState.update {
            it.copy(
                loading = false,
                msStep = MicrosoftAuthStep.Idle,
                codeCopied = false,
            )
        }
    }

    override fun onCleared() {
        cancelMicrosoftLogin()
        super.onCleared()
    }
}
