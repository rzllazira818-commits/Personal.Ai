package com.example.ui.home

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.repository.CharacterSummary
import com.example.data.repository.PersonaRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val characters: List<CharacterSummary> = emptyList(),
    val searchQuery: String = "",
    val isApiKeyConfigured: Boolean = false,
    val modelName: String = com.example.data.preferences.AppSettings.DEFAULT_MODEL,
    val isLoading: Boolean = true
)

sealed interface HomeEvent {
    data class ShowMessage(val message: String) : HomeEvent
    data class LaunchShareJson(val uri: Uri, val characterName: String) : HomeEvent
    data class OpenCharacterChat(val characterId: String) : HomeEvent
}

class HomeViewModel(
    private val repository: PersonaRepository
) : ViewModel() {

    private val searchQueryFlow = MutableStateFlow("")
    private val _events = MutableSharedFlow<HomeEvent>()
    val events = _events.asSharedFlow()

    val uiState: StateFlow<HomeUiState> = combine(
        repository.characterSummariesFlow,
        searchQueryFlow,
        repository.settingsFlow
    ) { summaries, query, settings ->
        val filtered = if (query.isBlank()) {
            summaries
        } else {
            val q = query.trim().lowercase()
            summaries.filter {
                it.character.name.lowercase().contains(q) ||
                    it.character.systemPrompt.lowercase().contains(q)
            }
        }
        HomeUiState(
            characters = filtered,
            searchQuery = query,
            isApiKeyConfigured = settings.apiKey.isNotBlank(),
            modelName = settings.modelName,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState()
    )

    fun onSearchQueryChange(query: String) {
        searchQueryFlow.value = query
    }

    fun deleteCharacter(characterId: String, characterName: String) {
        viewModelScope.launch {
            repository.deleteCharacter(characterId)
            _events.emit(HomeEvent.ShowMessage("Karakter \"$characterName\" dihapus."))
        }
    }

    fun importCharacter(uri: Uri) {
        viewModelScope.launch {
            repository.importCharacterFromUri(uri).fold(
                onSuccess = { newId ->
                    _events.emit(HomeEvent.ShowMessage("Karakter berhasil diimpor."))
                    _events.emit(HomeEvent.OpenCharacterChat(newId))
                },
                onFailure = { err ->
                    _events.emit(
                        HomeEvent.ShowMessage(
                            err.message ?: "Gagal mengimpor file JSON karakter."
                        )
                    )
                }
            )
        }
    }

    fun exportCharacterToUri(characterId: String, uri: Uri) {
        viewModelScope.launch {
            repository.exportCharacterToUri(characterId, uri).fold(
                onSuccess = {
                    _events.emit(HomeEvent.ShowMessage("Profil karakter berhasil diekspor ke JSON."))
                },
                onFailure = { err ->
                    _events.emit(HomeEvent.ShowMessage(err.message ?: "Gagal mengekspor JSON."))
                }
            )
        }
    }

    fun shareCharacterJson(characterId: String) {
        viewModelScope.launch {
            repository.createShareableJsonUri(characterId).fold(
                onSuccess = { (uri, name) ->
                    _events.emit(HomeEvent.LaunchShareJson(uri, name))
                },
                onFailure = { err ->
                    _events.emit(HomeEvent.ShowMessage(err.message ?: "Gagal menyiapkan file bagikan."))
                }
            )
        }
    }

    class Factory(private val repository: PersonaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(repository) as T
        }
    }
}
