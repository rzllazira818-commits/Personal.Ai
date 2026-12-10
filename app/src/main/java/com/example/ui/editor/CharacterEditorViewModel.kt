package com.example.ui.editor

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.repository.PersonaRepository
import com.example.ui.theme.CharacterAccentOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CharacterEditorUiState(
    val existingId: String? = null,
    val name: String = "",
    val avatarPath: String? = null,
    val accentColorHex: Long = CharacterAccentOptions.first(),
    val greeting: String = "",
    val systemPrompt: String = "",
    val nameError: String? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isPickingAvatar: Boolean = false
)

class CharacterEditorViewModel(
    private val repository: PersonaRepository,
    characterId: String?
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        CharacterEditorUiState(
            existingId = characterId,
            isLoading = characterId != null
        )
    )
    val uiState: StateFlow<CharacterEditorUiState> = _uiState.asStateFlow()

    init {
        if (characterId != null) {
            viewModelScope.launch {
                val char = repository.getCharacterOnce(characterId)
                if (char != null) {
                    _uiState.update {
                        it.copy(
                            existingId = char.id,
                            name = char.name,
                            avatarPath = char.avatarPath,
                            accentColorHex = char.accentColorHex,
                            greeting = char.greeting,
                            systemPrompt = char.systemPrompt,
                            isLoading = false
                        )
                    }
                } else {
                    _uiState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    fun onNameChange(value: String) {
        _uiState.update { it.copy(name = value, nameError = null) }
    }

    fun onGreetingChange(value: String) {
        _uiState.update { it.copy(greeting = value) }
    }

    fun onSystemPromptChange(value: String) {
        _uiState.update { it.copy(systemPrompt = value) }
    }

    fun onAccentColorSelected(colorHex: Long) {
        _uiState.update { it.copy(accentColorHex = colorHex) }
    }

    fun applyTemplate(greeting: String, systemPrompt: String) {
        _uiState.update { state ->
            state.copy(
                greeting = if (state.greeting.isBlank()) greeting else state.greeting,
                systemPrompt = systemPrompt
            )
        }
    }

    fun onAvatarPicked(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isPickingAvatar = true) }
            val savedPath = repository.savePickedAvatar(uri)
            _uiState.update {
                it.copy(
                    avatarPath = savedPath ?: it.avatarPath,
                    isPickingAvatar = false
                )
            }
        }
    }

    fun removeAvatar() {
        _uiState.update { it.copy(avatarPath = null) }
    }

    fun saveCharacter(onSaved: (String) -> Unit) {
        val current = _uiState.value
        val trimmedName = current.name.trim()
        if (trimmedName.isEmpty()) {
            _uiState.update { it.copy(nameError = "Nama karakter tidak boleh kosong.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val savedId = repository.saveCharacter(
                existingId = current.existingId,
                name = trimmedName,
                avatarPath = current.avatarPath,
                accentColorHex = current.accentColorHex,
                greeting = current.greeting,
                systemPrompt = current.systemPrompt
            )
            _uiState.update { it.copy(isSaving = false) }
            onSaved(savedId)
        }
    }

    class Factory(
        private val repository: PersonaRepository,
        private val characterId: String?
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CharacterEditorViewModel(repository, characterId) as T
        }
    }
}
