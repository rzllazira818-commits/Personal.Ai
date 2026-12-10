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

data class CharacterPhoneUiState(
    val character: CharacterEntity? = null,
    val phoneData: CharacterPhoneData? = null,
    val activeApp: PhoneAppId? = null,
    val selectedMessageIndex: Int? = null,
    val selectedPhotoPath: String? = null,
    val isLoading: Boolean = true
)

class CharacterPhoneViewModel(
    repository: PersonaRepository,
    characterId: String
) : ViewModel() {

    private val activeAppFlow = MutableStateFlow<PhoneAppId?>(null)
    private val selectedMessageIndexFlow = MutableStateFlow<Int?>(null)
    private val selectedPhotoPathFlow = MutableStateFlow<String?>(null)

    private val repoDataFlow = combine(
        repository.observeCharacter(characterId),
        repository.observeMessages(characterId),
        repository.observeGachaCards(characterId),
        repository.observeGachaPool(characterId)
    ) { character, messages, unlockedCards, poolCards ->
        val phoneData = character?.let {
            CharacterPhoneGenerator.generate(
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
        selectedPhotoPathFlow
    ) { app, msgIdx, photoPath ->
        Triple(app, msgIdx, photoPath)
    }

    val uiState: StateFlow<CharacterPhoneUiState> = combine(
        repoDataFlow,
        navStateFlow
    ) { (character, phoneData), (app, msgIdx, photoPath) ->
        CharacterPhoneUiState(
            character = character,
            phoneData = phoneData,
            activeApp = app,
            selectedMessageIndex = msgIdx,
            selectedPhotoPath = photoPath,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CharacterPhoneUiState()
    )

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
