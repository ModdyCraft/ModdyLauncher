package com.moddy.moddylauncher.presentation.mods

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moddy.moddylauncher.domain.model.ModDetailInfo
import com.moddy.moddylauncher.domain.model.ModPlatform
import com.moddy.moddylauncher.domain.model.ModSearchItem
import com.moddy.moddylauncher.domain.model.ResourceType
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
    val error: String? = null,
) {
    val effectiveUrl: String
        get() = detail?.webUrl?.takeIf { it.isNotBlank() } ?: mod?.let { item ->
            when (item.platform) {
                ModPlatform.MODRINTH -> {
                    val section = when (item.resourceType) {
                        ResourceType.MOD -> "mod"
                        ResourceType.MODPACK -> "modpack"
                        ResourceType.SHADER -> "shader"
                        ResourceType.RESOURCE_PACK -> "resourcepack"
                        ResourceType.DATAPACK -> "datapack"
                    }
                    "https://modrinth.com/$section/${item.slug.ifBlank { item.id }}"
                }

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
                        error = result.exceptionOrNull()?.message ?: "No se pudieron cargar los detalles.",
                    )
                }
            }
        }
    }

    /** Drops heavy README/changelog HTML and detail metadata when the dialog closes. */
    fun clear() {
        _uiState.value = ModDetailUiState()
    }
}
