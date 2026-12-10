package com.example.ui.phone

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.CharacterEntity
import com.example.data.repository.PersonaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CharacterPhoneUiState(
    val character: CharacterEntity? = null,
    val phoneData: CharacterPhoneData? = null,
    val activeApp: PhoneAppId? = null,
    val selectedMessageIndex: Int? = null,
    val selectedPhotoPath: String? = null,
    val isSyncing: Boolean = false,
    val syncError: String? = null,
    val isLoading: Boolean = true
)

class CharacterPhoneViewModel(
    private val repository: PersonaRepository,
    private val characterId: String
) : ViewModel() {

    private val activeAppFlow = MutableStateFlow<PhoneAppId?>(null)
    private val selectedMessageIndexFlow = MutableStateFlow<Int?>(null)
    private val selectedPhotoPathFlow = MutableStateFlow<String?>(null)
    private val isSyncingFlow = MutableStateFlow(false)
    private val syncErrorFlow = MutableStateFlow<String?>(null)

    private val repoDataFlow = combine(
        repository.observeCharacter(characterId),
        repository.observeMessages(characterId),
        repository.observeGachaCards(characterId),
        repository.observeGachaPool(characterId)
    ) { character, messages, unlockedCards, poolCards ->
        val phoneData = character?.let {
            CharacterPhoneGenerator.fromStoredOrFallback(
                character = it,
                messages = messages,
                unlockedCards = unlockedCards,
                poolCards = poolCards
            )
        }
        character to phoneData
    }

    private val navStateFlow = combine(
        activeAppFlow,
        selectedMessageIndexFlow,
        selectedPhotoPathFlow,
        isSyncingFlow,
        syncErrorFlow
    ) { app, msgIdx, photoPath, isSyncing, syncError ->
        PhoneUiControls(app, msgIdx, photoPath, isSyncing, syncError)
    }

    val uiState: StateFlow<CharacterPhoneUiState> = combine(
        repoDataFlow,
        navStateFlow
    ) { (character, phoneData), controls ->
        CharacterPhoneUiState(
            character = character,
            phoneData = phoneData,
            activeApp = controls.activeApp,
            selectedMessageIndex = controls.selectedMessageIndex,
            selectedPhotoPath = controls.selectedPhotoPath,
            isSyncing = controls.isSyncing,
            syncError = controls.syncError,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CharacterPhoneUiState()
    )

    private data class PhoneUiControls(
        val activeApp: PhoneAppId?,
        val selectedMessageIndex: Int?,
        val selectedPhotoPath: String?,
        val isSyncing: Boolean,
        val syncError: String?
    )

    init {
        refreshPhoneWithAi()
    }

    fun refreshPhoneWithAi() {
        if (isSyncingFlow.value) return
        isSyncingFlow.value = true
        syncErrorFlow.value = null

        viewModelScope.launch {
            val result = repository.syncCharacterPhoneWithAi(characterId)
            isSyncingFlow.value = false
            result.onFailure { err ->
                syncErrorFlow.value = err.message ?: "Gagal menyinkronkan isi HP karakter."
            }
        }
    }

    fun dismissSyncError() {
        syncErrorFlow.value = null
    }

    fun openApp(appId: PhoneAppId) {
        activeAppFlow.value = appId
        selectedMessageIndexFlow.value = null
        selectedPhotoPathFlow.value = null
    }

    fun openMessageThread(index: Int) {
        selectedMessageIndexFlow.value = index
    }

    fun openPhotoPreview(path: String) {
        selectedPhotoPathFlow.value = path
    }

    fun navigateBackInPhone(): Boolean {
        if (selectedPhotoPathFlow.value != null) {
            selectedPhotoPathFlow.value = null
            return true
        }
        if (selectedMessageIndexFlow.value != null) {
            selectedMessageIndexFlow.value = null
            return true
        }
        if (activeAppFlow.value != null) {
            activeAppFlow.value = null
            return true
        }
        return false
    }

    class Factory(
        private val repository: PersonaRepository,
        private val characterId: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CharacterPhoneViewModel(repository, characterId) as T
        }
    }
}
