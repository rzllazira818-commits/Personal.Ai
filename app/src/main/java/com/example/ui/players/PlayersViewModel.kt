package com.example.ui.players

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.remote.BackendApiException
import com.example.data.remote.SupabaseCharacterRecord
import com.example.data.remote.SupabasePlayerProfile
import com.example.data.repository.PersonaRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FindPlayersUiState(
    val searchQuery: String = "",
    val players: List<SupabasePlayerProfile> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val requiresSignIn: Boolean = false
)

class FindPlayersViewModel(
    private val repository: PersonaRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(FindPlayersUiState(isLoading = true))
    val uiState: StateFlow<FindPlayersUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    init {
        searchPlayers("")
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(300)
            executeSearch(query)
        }
    }

    fun searchPlayers(query: String = _uiState.value.searchQuery) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            executeSearch(query)
        }
    }

    private suspend fun executeSearch(query: String) {
        _uiState.update { it.copy(isLoading = true, errorMessage = null, requiresSignIn = false) }
        val res = repository.searchPlayers(query)
        res.fold(
            onSuccess = { list ->
                _uiState.update {
                    it.copy(
                        players = list,
                        isLoading = false,
                        errorMessage = null,
                        requiresSignIn = false
                    )
                }
            },
            onFailure = { err ->
                val needsAuth = err is BackendApiException && (err.statusCode == 401 || err.statusCode == 403 || err.code == "42501")
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        requiresSignIn = needsAuth,
                        errorMessage = err.message ?: "Gagal memuat daftar pemain dari Supabase."
                    )
                }
            }
        )
    }

    class Factory(private val repository: PersonaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FindPlayersViewModel(repository) as T
        }
    }
}

data class PlayerDetailUiState(
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val publicCharacters: List<SupabaseCharacterRecord> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val requiresSignIn: Boolean = false,
    val importingCharacterId: String? = null
)

class PlayerDetailViewModel(
    private val repository: PersonaRepository,
    private val initialUserId: String,
    private val initialUsername: String,
    private val initialDisplayName: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        PlayerDetailUiState(
            userId = initialUserId,
            username = initialUsername.removePrefix("@"),
            displayName = initialDisplayName.ifBlank { initialUsername.removePrefix("@").ifBlank { initialUserId } },
            isLoading = true
        )
    )
    val uiState: StateFlow<PlayerDetailUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<String>()
    val events = _events.asSharedFlow()

    init {
        loadPlayerDetail()
    }

    fun loadPlayerDetail() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, requiresSignIn = false) }

            val profileRes = repository.fetchPlayerPublicProfile(
                userId = initialUserId,
                usernameHint = initialUsername
            )
            val profile = profileRes.getOrNull()
            val resolvedUserId = profile?.userId?.takeIf { it.isNotBlank() } ?: initialUserId
            val resolvedUsername = profile?.username?.takeIf { it.isNotBlank() }
                ?: initialUsername.removePrefix("@")
            val resolvedDisplay = profile?.namaTampilan?.takeIf { it.isNotBlank() }
                ?: initialDisplayName.ifBlank { resolvedUsername.ifBlank { resolvedUserId } }

            val charsRes = repository.fetchPlayerPublicCharacters(
                creatorId = resolvedUserId,
                creatorUsername = resolvedUsername
            )

            charsRes.fold(
                onSuccess = { chars ->
                    _uiState.update {
                        it.copy(
                            userId = resolvedUserId,
                            username = resolvedUsername,
                            displayName = resolvedDisplay,
                            publicCharacters = chars,
                            isLoading = false,
                            errorMessage = null,
                            requiresSignIn = false
                        )
                    }
                },
                onFailure = { err ->
                    val needsAuth = err is BackendApiException && (err.statusCode == 401 || err.statusCode == 403 || err.code == "42501")
                    _uiState.update {
                        it.copy(
                            userId = resolvedUserId,
                            username = resolvedUsername,
                            displayName = resolvedDisplay,
                            isLoading = false,
                            requiresSignIn = needsAuth,
                            errorMessage = err.message ?: "Gagal memuat karakter kreator dari Supabase."
                        )
                    }
                }
            )
        }
    }

    fun importAndChat(
        record: SupabaseCharacterRecord,
        onOpenChat: (String) -> Unit
    ) {
        if (_uiState.value.importingCharacterId != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(importingCharacterId = record.id) }
            val fallbackName = _uiState.value.username.ifBlank { _uiState.value.displayName }
            val res = repository.importCommunityCharacterAndChat(
                remote = record,
                fallbackCreatorName = fallbackName
            )
            _uiState.update { it.copy(importingCharacterId = null) }
            res.fold(
                onSuccess = { charId ->
                    onOpenChat(charId)
                },
                onFailure = { err ->
                    _events.emit(err.message ?: "Gagal mengimpor karakter.")
                }
            )
        }
    }

    fun notifyCopiedId(userId: String) {
        viewModelScope.launch {
            _events.emit("ID Akun $userId disalin.")
        }
    }

    class Factory(
        private val repository: PersonaRepository,
        private val userId: String,
        private val username: String,
        private val displayName: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PlayerDetailViewModel(repository, userId, username, displayName) as T
        }
    }
}
