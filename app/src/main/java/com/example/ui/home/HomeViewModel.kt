package com.example.ui.home

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.AppSettings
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
    val modelName: String = AppSettings.DEFAULT_MODEL,
    val ageVerified18Plus: Boolean = false,
    val adultModeEnabled: Boolean = false,
    val adultModePurchased: Boolean = false,
    val adultModeExpiresAtMillis: Long = 0L,
    val isVipUnlocked: Boolean = false,
    val isOwnerBypass: Boolean = false,
    val diamondBalance: Int = 0,
    val claimableDailyCount: Int = 0,
    val isCheckingIdPhoto: Boolean = false,
    val adultVerifyError: String? = null,
    val currentUserAccountId: String = "",
    val currentUserCreatorLabel: String = "",
    val isLoading: Boolean = true
)

sealed interface HomeEvent {
    data class ShowMessage(val message: String) : HomeEvent
    data class LaunchShareJson(val uri: Uri, val characterName: String) : HomeEvent
    data class OpenCharacterChat(val characterId: String) : HomeEvent
    data object OwnerVipActivated : HomeEvent
}

class HomeViewModel(
    private val repository: PersonaRepository
) : ViewModel() {

    private val searchQueryFlow = MutableStateFlow("")
    private val isCheckingIdPhotoFlow = MutableStateFlow(false)
    private val adultVerifyErrorFlow = MutableStateFlow<String?>(null)
    private val _events = MutableSharedFlow<HomeEvent>()
    val events = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserAccountId()
            repository.syncOwnerByAccountIdIfMatched()
            repository.expireAdultModeIfNeeded()
        }
    }

    val uiState: StateFlow<HomeUiState> = combine(
        repository.characterSummariesFlow,
        searchQueryFlow,
        repository.settingsFlow,
        isCheckingIdPhotoFlow,
        adultVerifyErrorFlow
    ) { summaries, query, settings, checkingId, verifyError ->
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
            ageVerified18Plus = settings.ageVerified18Plus,
            adultModeEnabled = settings.adultModeEnabled,
            adultModePurchased = settings.adultModePurchased,
            adultModeExpiresAtMillis = settings.adultModeExpiresAtMillis,
            isVipUnlocked = settings.isVipUnlocked,
            isOwnerBypass = settings.isOwnerBypass,
            diamondBalance = settings.diamondBalance,
            claimableDailyCount = settings.claimableDailyRewardsCount,
            isCheckingIdPhoto = checkingId,
            adultVerifyError = verifyError,
            currentUserAccountId = settings.userAccountId,
            currentUserCreatorLabel = (settings.accountUsername ?: settings.userName).removePrefix("@"),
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

    fun confirmAge18Plus() {
        viewModelScope.launch {
            adultVerifyErrorFlow.value = null
            repository.setAgeVerified18Plus(true)
            _events.emit(HomeEvent.ShowMessage("Verifikasi usia 18+ berhasil disimpan."))
        }
    }

    fun verifyIdPhotoWithAi(uri: Uri) {
        if (isCheckingIdPhotoFlow.value) return
        isCheckingIdPhotoFlow.value = true
        adultVerifyErrorFlow.value = null
        viewModelScope.launch {
            val result = repository.verifyAdultIdPhotoWithVision(uri)
            isCheckingIdPhotoFlow.value = false
            result.fold(
                onSuccess = {
                    repository.setAgeVerified18Plus(true)
                    _events.emit(HomeEvent.ShowMessage("Foto ID terverifikasi berusia 18+."))
                },
                onFailure = { err ->
                    adultVerifyErrorFlow.value = err.message ?: "Gagal memverifikasi foto ID."
                }
            )
        }
    }

    fun purchaseAndEnableAdultMode(onSuccess: () -> Unit) {
        viewModelScope.launch {
            adultVerifyErrorFlow.value = null
            repository.unlockAdultMode30DaysWithDiamonds().fold(
                onSuccess = {
                    _events.emit(HomeEvent.ShowMessage("Mode Dewasa (18+) aktif selama 30 hari (1 bulan)."))
                    onSuccess()
                },
                onFailure = { err ->
                    adultVerifyErrorFlow.value = err.message ?: "Saldo Diamond tidak cukup."
                }
            )
        }
    }

    fun clearAdultVerifyError() {
        adultVerifyErrorFlow.value = null
    }

    fun verifyOwnerPin(pin: String): Boolean {
        val clean = pin.trim()
        return if (clean.isNotEmpty() && clean.equals(AppSettings.OWNER_SECRET_PIN, ignoreCase = true)) {
            viewModelScope.launch {
                adultVerifyErrorFlow.value = null
                repository.activateOwnerVipPermanent()
                _events.emit(HomeEvent.OwnerVipActivated)
                _events.emit(
                    HomeEvent.ShowMessage("Status VIP Penuh aktif! Mode 18+ terbuka & saldo Diamond diatur ke 999.999.")
                )
            }
            true
        } else {
            false
        }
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
                    _events.emit(HomeEvent.ShowMessage("Profil karakter berhasil diekspor ke file .velvet."))
                },
                onFailure = { err ->
                    _events.emit(HomeEvent.ShowMessage(err.message ?: "Gagal mengekspor file karakter."))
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
