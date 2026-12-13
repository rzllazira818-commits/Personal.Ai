package com.example.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.CharacterEntity
import com.example.data.local.GachaCardEntity
import com.example.data.repository.PersonaRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CharacterProfileUiState(
    val character: CharacterEntity? = null,
    val messageCount: Int = 0,
    val gachaCards: List<GachaCardEntity> = emptyList(),
    val gachaPoolCount: Int = 0,
    val diamondBalance: Int = 0,
    val claimableDailyCount: Int = 0,
    val currentUserAccountId: String = "",
    val currentUserCreatorLabel: String = "",
    val isLoading: Boolean = true
)

class CharacterProfileViewModel(
    private val repository: PersonaRepository,
    private val characterId: String
) : ViewModel() {

    private val _messages = MutableSharedFlow<String>()
    val messages = _messages.asSharedFlow()

    val uiState: StateFlow<CharacterProfileUiState> = combine(
        repository.observeCharacter(characterId),
        repository.observeMessages(characterId),
        repository.observeGachaCards(characterId),
        repository.observeGachaPool(characterId),
        repository.settingsFlow
    ) { character, chatMessages, cards, poolCards, settings ->
        CharacterProfileUiState(
            character = character,
            messageCount = chatMessages.size,
            gachaCards = cards,
            gachaPoolCount = poolCards.size,
            diamondBalance = settings.diamondBalance,
            claimableDailyCount = settings.claimableDailyRewardsCount,
            currentUserAccountId = settings.userAccountId,
            currentUserCreatorLabel = (settings.accountUsername ?: settings.userName).removePrefix("@"),
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CharacterProfileUiState()
    )

    fun setCardAsWallpaper(card: GachaCardEntity) {
        val path = card.imagePath ?: return
        viewModelScope.launch {
            repository.updateCharacterWallpaper(characterId, path)
            _messages.emit("Kartu \"${card.title}\" dipasang sebagai wallpaper obrolan.")
        }
    }

    class Factory(
        private val repository: PersonaRepository,
        private val characterId: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CharacterProfileViewModel(repository, characterId) as T
        }
    }
}
