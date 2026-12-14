package com.example.ui.phone

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.CharacterEntity
import com.example.data.repository.PersonaRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class CharacterPhoneUiState(
    val character: CharacterEntity? = null,
    val phoneData: CharacterPhoneData? = null,
    val economyState: CharacterPhoneEconomyState? = null,
    val activeApp: PhoneAppId? = null,
    val selectedMessageIndex: Int? = null,
    val selectedPhotoPath: String? = null,
    val isSyncing: Boolean = false,
    val syncError: String? = null,
    val economyNotice: String? = null,
    val economyNoticeIsError: Boolean = false,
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
    private val economyNoticeFlow = MutableStateFlow<Pair<String, Boolean>?>(null)

    private val repoDataFlow = combine(
        repository.observeCharacter(characterId),
        repository.observeMessages(characterId),
        repository.observeGachaCards(characterId),
        repository.observeGachaPool(characterId),
        repository.observeCharacterPhoneEconomy(characterId)
    ) { character, messages, unlockedCards, poolCards, economy ->
        val phoneData = character?.let {
            CharacterPhoneGenerator.fromStoredOrFallback(
                character = it,
                messages = messages,
                unlockedCards = unlockedCards,
                poolCards = poolCards,
                economyLoyaltyDelta = economy?.loyaltyModifier ?: 0
            )
        }
        Triple(character, phoneData, economy)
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
        navStateFlow,
        economyNoticeFlow
    ) { (character, phoneData, economy), controls, notice ->
        CharacterPhoneUiState(
            character = character,
            phoneData = phoneData,
            economyState = economy,
            activeApp = controls.activeApp,
            selectedMessageIndex = controls.selectedMessageIndex,
            selectedPhotoPath = controls.selectedPhotoPath,
            isSyncing = controls.isSyncing,
            syncError = controls.syncError,
            economyNotice = notice?.first,
            economyNoticeIsError = notice?.second ?: false,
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
        viewModelScope.launch {
            repository.settleCharacterPassiveIncome(characterId)
            while (isActive) {
                delay(15_000L)
                repository.settleCharacterPassiveIncome(characterId)
            }
        }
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

    fun dismissEconomyNotice() {
        economyNoticeFlow.value = null
    }

    fun openApp(appId: PhoneAppId) {
        activeAppFlow.value = appId
        selectedMessageIndexFlow.value = null
        selectedPhotoPathFlow.value = null
        economyNoticeFlow.value = null
    }

    fun openMessageThread(index: Int) {
        selectedMessageIndexFlow.value = index
    }

    fun openPhotoPreview(path: String) {
        selectedPhotoPathFlow.value = path
    }

    fun completeWorkMission(missionId: String, selectedOptionIndex: Int) {
        runEconomyAction {
            repository.completePhoneWorkMission(characterId, missionId, selectedOptionIndex)
        }
    }

    fun triggerCharacterWork() {
        runEconomyAction {
            repository.triggerCharacterWorkActivity(characterId)
        }
    }

    fun upgradeUserJobLevel() {
        runEconomyAction {
            repository.upgradeUserJobLevel(characterId)
        }
    }

    fun upgradeCharacterJobLevel(sponsorFromUser: Boolean) {
        runEconomyAction {
            repository.upgradeCharacterJobLevel(characterId, sponsorFromUser)
        }
    }

    fun buyShopItem(itemId: String) {
        runEconomyAction {
            repository.buyPhoneShopItem(characterId, itemId)
        }
    }

    fun giveGiftItem(itemId: String) {
        runEconomyAction {
            repository.giveInventoryItemAsGift(characterId, itemId)
        }
    }

    fun marryWithDowry() {
        runEconomyAction {
            repository.marryWithDowry(characterId)
        }
    }

    fun requestJointWallet() {
        runEconomyAction {
            repository.requestJointWallet(characterId)
        }
    }

    fun executeSharedTransfer(action: JointTransferAction, amountRp: Long) {
        runEconomyAction {
            repository.executeSharedTransfer(characterId, action, amountRp)
        }
    }

    fun applyForBankLoan(offerId: String) {
        runEconomyAction {
            repository.applyForBankLoan(characterId, offerId)
        }
    }

    fun payBankLoan(loanId: String, payFull: Boolean, useJointWallet: Boolean) {
        runEconomyAction {
            repository.payBankLoanInstallment(characterId, loanId, payFull, useJointWallet)
        }
    }

    fun triggerLoyaltyAction(action: PhoneLoyaltyAction) {
        runEconomyAction {
            repository.triggerPhoneLoyaltyAction(characterId, action)
        }
    }

    private fun runEconomyAction(block: suspend () -> Result<String>) {
        viewModelScope.launch {
            val result = block()
            result.onSuccess { msg ->
                economyNoticeFlow.value = msg to false
            }.onFailure { err ->
                economyNoticeFlow.value = (err.message ?: "Terjadi kesalahan.") to true
            }
        }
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
            economyNoticeFlow.value = null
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
