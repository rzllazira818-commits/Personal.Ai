package com.example.ui.memory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.CharacterEntity
import com.example.data.local.CharacterMemoryItemEntity
import com.example.data.local.CharacterMemoryProfileEntity
import com.example.data.local.MemoryCategory
import com.example.data.local.MemoryScope
import com.example.data.memory.MemoryExtractor
import com.example.data.preferences.DiamondEconomy
import com.example.data.repository.PersonaRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CharacterMemoryUiState(
    val character: CharacterEntity? = null,
    val characterProfile: CharacterMemoryProfileEntity? = null,
    val meProfile: CharacterMemoryProfileEntity? = null,
    val memoryItems: List<CharacterMemoryItemEntity> = emptyList(),
    val isOwnerAccount: Boolean = false,
    val diamondBalance: Int = 0,
    val isSyncing: Boolean = false,
    val showInsufficientDiamondDialog: Boolean = false
)

class CharacterMemoryViewModel(
    private val repository: PersonaRepository,
    private val characterId: String
) : ViewModel() {

    private val isSyncingFlow = MutableStateFlow(false)
    private val showInsufficientDiamondFlow = MutableStateFlow(false)

    private val _snackbarEvents = MutableSharedFlow<String>()
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureDefaultMemoryProfiles(characterId)
            repository.syncMemoryFromChatHistory(characterId)
        }
    }

    val uiState: StateFlow<CharacterMemoryUiState> = combine(
        repository.observeCharacter(characterId),
        repository.observeMemoryProfiles(characterId),
        repository.observeMemoryItems(characterId),
        repository.settingsFlow,
        combine(isSyncingFlow, showInsufficientDiamondFlow) { syncing, noDiamond ->
            syncing to noDiamond
        }
    ) { character, profiles, items, settings, flags ->
        val charProf = profiles.firstOrNull { it.scope == MemoryScope.CHARACTER.name }
            ?: character?.let {
                MemoryExtractor.defaultEmptyProfile(
                    characterId = characterId,
                    scope = MemoryScope.CHARACTER,
                    character = it,
                    userName = settings.userName
                )
            }
        val meProf = profiles.firstOrNull { it.scope == MemoryScope.ME.name }
            ?: MemoryExtractor.defaultEmptyProfile(
                characterId = characterId,
                scope = MemoryScope.ME,
                character = null,
                userName = settings.userName
            )
        CharacterMemoryUiState(
            character = character,
            characterProfile = charProf,
            meProfile = meProf,
            memoryItems = items,
            isOwnerAccount = settings.isOwnerAccount,
            diamondBalance = settings.diamondBalance,
            isSyncing = flags.first,
            showInsufficientDiamondDialog = flags.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CharacterMemoryUiState()
    )

    fun saveProfile(profile: CharacterMemoryProfileEntity) {
        viewModelScope.launch {
            repository.saveMemoryProfile(profile)
            val label = if (profile.scope == MemoryScope.CHARACTER.name) "Karakter" else "Me"
            _snackbarEvents.emit("Profil memori $label berhasil disimpan.")
        }
    }

    fun addArchiveItem(category: MemoryCategory, content: String, pinAsCore: Boolean) {
        viewModelScope.launch {
            repository.addMemoryItem(
                characterId = characterId,
                category = category,
                content = content,
                pinAsCore = pinAsCore
            ).fold(
                onSuccess = {
                    val msg = if (pinAsCore) {
                        "Catatan disimpan & disematkan sebagai Ingatan Inti!"
                    } else {
                        "Catatan ditambahkan ke Arsip Memori."
                    }
                    _snackbarEvents.emit(msg)
                },
                onFailure = { err ->
                    val text = err.message ?: "Gagal menyimpan catatan memori."
                    if (pinAsCore && text.contains("Diamond", ignoreCase = true)) {
                        showInsufficientDiamondFlow.value = true
                    } else {
                        _snackbarEvents.emit(text)
                    }
                }
            )
        }
    }

    fun toggleCorePin(item: CharacterMemoryItemEntity) {
        val makeCore = !item.isCore
        viewModelScope.launch {
            repository.toggleCoreMemoryPin(item.id, makeCore).fold(
                onSuccess = {
                    val msg = if (makeCore) {
                        if (uiState.value.isOwnerAccount) {
                            "Ingatan Inti diaktifkan (Gratis Owner)."
                        } else {
                            "Ingatan Inti diaktifkan (-${DiamondEconomy.COST_CORE_MEMORY} 💎)."
                        }
                    } else {
                        "Status Ingatan Inti dilepas."
                    }
                    _snackbarEvents.emit(msg)
                },
                onFailure = { err ->
                    val text = err.message ?: "Gagal memperbarui Ingatan Inti."
                    if (makeCore && text.contains("Diamond", ignoreCase = true)) {
                        showInsufficientDiamondFlow.value = true
                    } else {
                        _snackbarEvents.emit(text)
                    }
                }
            )
        }
    }

    fun deleteItem(itemId: String) {
        viewModelScope.launch {
            repository.deleteMemoryItem(itemId)
            _snackbarEvents.emit("Catatan memori dihapus.")
        }
    }

    fun syncFromChat() {
        if (isSyncingFlow.value) return
        viewModelScope.launch {
            isSyncingFlow.value = true
            repository.syncMemoryFromChatHistory(characterId)
            isSyncingFlow.value = false
            _snackbarEvents.emit("Memori berhasil disinkronkan dari riwayat obrolan.")
        }
    }

    fun dismissInsufficientDiamondDialog() {
        showInsufficientDiamondFlow.value = false
    }

    class Factory(
        private val repository: PersonaRepository,
        private val characterId: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CharacterMemoryViewModel(repository, characterId) as T
        }
    }
}
