package com.moddy.moddylauncher.presentation.mods

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moddy.moddylauncher.domain.model.ModDetailInfo
import com.moddy.moddylauncher.domain.model.ModPlatform
import com.moddy.moddylauncher.domain.model.ModSearchItem
import com.moddy.moddylauncher.domain.usecase.GetModDetailsUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ModDetailUiState(
    val mod: ModSearchItem? = null,
    val detail: ModDetailInfo? = null,
    val loading: Boolean = false,
    val useDirectWebMode: Boolean = false,
    val reloadNonce: Int = 0,
    val error: String? = null,
) {
    val effectiveUrl: String
        get() = detail?.webUrl?.takeIf { it.isNotBlank() } ?: mod?.let { item ->
            when (item.platform) {
                ModPlatform.MODRINTH -> "https://modrinth.com/mod/${item.slug.ifBlank { item.id }}"
                ModPlatform.CURSEFORGE -> "https://www.curseforge.com/minecraft/mc-mods/${item.slug}"
            }
        }.orEmpty()
}

class ModDetailViewModel(
    private val getModDetails: GetModDetailsUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ModDetailUiState())
    val uiState: StateFlow<ModDetailUiState> = _uiState.asStateFlow()

    fun load(mod: ModSearchItem) {
        _uiState.value = ModDetailUiState(
            mod = mod,
            loading = true,
            useDirectWebMode = false,
            reloadNonce = 0,
        )

        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) { getModDetails(mod) }
            }

            _uiState.update { state ->
                if (result.isSuccess) {
                    state.copy(
                        detail = result.getOrNull(),
                        loading = false,
                        error = null,
                    )
                } else {
                    state.copy(
                        loading = false,
                        error = result.exceptionOrNull()?.message ?: "No se pudieron cargar los detalles del mod.",
                    )
                }
            }
        }
    }

    fun setDirectWebMode(enabled: Boolean) {
        _uiState.update { it.copy(useDirectWebMode = enabled) }
    }

    fun reload() {
        val currentMod = _uiState.value.mod ?: return
        if (_uiState.value.useDirectWebMode) {
            _uiState.update { it.copy(reloadNonce = it.reloadNonce + 1) }
        } else {
            load(currentMod)
        }
    }
}
