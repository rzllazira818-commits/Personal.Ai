package com.example.ui.gacha

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.CharacterEntity
import com.example.data.local.GachaCardEntity
import com.example.data.repository.PersonaRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GachaUiState(
    val character: CharacterEntity? = null,
    val cards: List<GachaCardEntity> = emptyList(),
    val poolCardCount: Int = 0,
    val diamondBalance: Int = 0,
    val claimableDailyCount: Int = 0,
    val isPulling: Boolean = false,
    val newlyPulledCard: GachaCardEntity? = null,
    val errorMessage: String? = null
)

class GachaViewModel(
    private val repository: PersonaRepository,
    private val characterId: String
) : ViewModel() {

    private val isPullingFlow = MutableStateFlow(false)
    private val newlyPulledCardFlow = MutableStateFlow<GachaCardEntity?>(null)
    private val errorFlow = MutableStateFlow<String?>(null)

    private val _events = MutableSharedFlow<String>()
    val events = _events.asSharedFlow()

    private val characterDataFlow = combine(
        repository.observeCharacter(characterId),
        repository.observeGachaCards(characterId),
        repository.observeGachaPool(characterId),
        repository.settingsFlow
    ) { character, cards, poolCards, settings ->
        GachaBundle(character, cards, poolCards.size, settings.diamondBalance, settings.claimableDailyRewardsCount)
    }

    private val pullStageFlow = combine(
        isPullingFlow,
        newlyPulledCardFlow,
        errorFlow
    ) { isPulling, pulledCard, error ->
        Triple(isPulling, pulledCard, error)
    }

    val uiState: StateFlow<GachaUiState> = combine(
        characterDataFlow,
        pullStageFlow
    ) { bundle, (isPulling, pulledCard, error) ->
        GachaUiState(
            character = bundle.character,
            cards = bundle.cards,
            poolCardCount = bundle.poolCount,
            diamondBalance = bundle.diamondBalance,
            claimableDailyCount = bundle.claimableCount,
            isPulling = isPulling,
            newlyPulledCard = pulledCard,
            errorMessage = error
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = GachaUiState()
    )

    private data class GachaBundle(
        val character: CharacterEntity?,
        val cards: List<GachaCardEntity>,
        val poolCount: Int,
        val diamondBalance: Int,
        val claimableCount: Int
    )

    fun pullCard() {
        if (isPullingFlow.value) return
        errorFlow.value = null
        newlyPulledCardFlow.value = null
        isPullingFlow.value = true

        viewModelScope.launch {
            val result = repository.rollGachaCard(characterId)
            isPullingFlow.value = false
            result.fold(
                onSuccess = { card ->
                    newlyPulledCardFlow.value = card
                },
                onFailure = { err ->
                    errorFlow.value = err.message ?: "Gagal menarik kartu gacha."
                }
            )
        }
    }

    fun dismissReveal() {
        newlyPulledCardFlow.value = null
    }

    fun equipCardAsWallpaper(card: GachaCardEntity) {
        val path = card.imagePath ?: return
        viewModelScope.launch {
            repository.updateCharacterWallpaper(characterId, path)
            _events.emit("Kartu \"${card.title}\" dipasang sebagai wallpaper ruang chat!")
        }
    }

    class Factory(
        private val repository: PersonaRepository,
        private val characterId: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GachaViewModel(repository, characterId) as T
        }
    }
}
