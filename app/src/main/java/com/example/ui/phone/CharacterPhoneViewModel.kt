package com.example.ui.phone

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.CharacterEntity
import com.example.data.preferences.DiamondEconomy
import com.example.data.repository.PersonaRepository
import com.example.data.repository.PhoneSyncRequiresDiamondsException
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
    val virtualNowMs: Long = System.currentTimeMillis(),
    val dailySyncCouponsRemaining: Int = DiamondEconomy.DAILY_FREE_PHONE_SYNC_COUPONS,
    val syncCooldownRemainingMs: Long = 0L,
    val diamondBalance: Int = 0,
    val activeApp: PhoneAppId? = null,
    val selectedMessageIndex: Int? = null,
    val selectedPhotoPath: String? = null,
    val isSyncing: Boolean = false,
    val syncError: String? = null,
    val economyNotice: String? = null,
    val economyNoticeIsError: Boolean = false,
    val paidSyncEligibilityDialog: PhoneSyncEligibility? = null,
    val clearMessagesConfirmSecret: Boolean? = null,
    val showClockControlDialog: Boolean = false,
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
    private val paidSyncDialogFlow = MutableStateFlow<PhoneSyncEligibility?>(null)
    private val clearMessagesConfirmSecretFlow = MutableStateFlow<Boolean?>(null)
    private val showClockControlDialogFlow = MutableStateFlow(false)
    private val nowTickerFlow = MutableStateFlow(System.currentTimeMillis())

    private val repoDataFlow = combine(
        repository.observeCharacter(characterId),
        repository.observeMessages(characterId),
        repository.observeGachaCards(characterId),
        repository.observeGachaPool(characterId),
        repository.observeCharacterPhoneEconomy(characterId)
    ) { character, messages, unlockedCards, poolCards, economy ->
        val virtualNow = VirtualClockHelper.computeVirtualNowMs(economy?.virtualClockOffsetMs ?: 0L)
        val phoneData = character?.let {
            CharacterPhoneGenerator.fromStoredOrFallback(
                character = it,
                messages = messages,
                unlockedCards = unlockedCards,
                poolCards = poolCards,
                economyLoyaltyDelta = economy?.loyaltyModifier ?: 0,
                virtualNowMs = virtualNow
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

    private val modalStateFlow = combine(
        economyNoticeFlow,
        paidSyncDialogFlow,
        clearMessagesConfirmSecretFlow,
        showClockControlDialogFlow
    ) { notice, paidDialog, clearSecret, showClock ->
        PhoneModalControls(notice, paidDialog, clearSecret, showClock)
    }

    val uiState: StateFlow<CharacterPhoneUiState> = combine(
        repoDataFlow,
        navStateFlow,
        modalStateFlow,
        repository.settingsFlow,
        nowTickerFlow
    ) { (character, phoneData, economy), controls, modals, settings, nowMs ->
        val virtualNowMs = VirtualClockHelper.computeVirtualNowMs(
            virtualClockOffsetMs = economy?.virtualClockOffsetMs ?: 0L,
            realNowMs = nowMs
        )
        val syncEval = PhoneSyncPolicy.evaluate(
            lastPhoneSyncAt = economy?.lastPhoneSyncAt ?: 0L,
            dailyCouponsRemaining = settings.dailyPhoneSyncCouponsRemaining,
            nowMs = nowMs
        )
        CharacterPhoneUiState(
            character = character,
            phoneData = phoneData,
            economyState = economy,
            virtualNowMs = virtualNowMs,
            dailySyncCouponsRemaining = syncEval.couponsRemaining,
            syncCooldownRemainingMs = syncEval.cooldownRemainingMs,
            diamondBalance = settings.diamondBalance,
            activeApp = controls.activeApp,
            selectedMessageIndex = controls.selectedMessageIndex,
            selectedPhotoPath = controls.selectedPhotoPath,
            isSyncing = controls.isSyncing,
            syncError = controls.syncError,
            economyNotice = modals.notice?.first,
            economyNoticeIsError = modals.notice?.second ?: false,
            paidSyncEligibilityDialog = modals.paidDialog,
            clearMessagesConfirmSecret = modals.clearSecret,
            showClockControlDialog = modals.showClock,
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

    private data class PhoneModalControls(
        val notice: Pair<String, Boolean>?,
        val paidDialog: PhoneSyncEligibility?,
        val clearSecret: Boolean?,
        val showClock: Boolean
    )

    init {
        viewModelScope.launch {
            repository.ensurePhoneInitializedForView(characterId)
            repository.settleCharacterPassiveIncome(characterId)
            while (isActive) {
                delay(15_000L)
                nowTickerFlow.value = System.currentTimeMillis()
                repository.settleCharacterPassiveIncome(characterId)
            }
        }
    }

    fun requestSyncPhone() {
        if (isSyncingFlow.value) return
        isSyncingFlow.value = true
        syncErrorFlow.value = null

        viewModelScope.launch {
            val result = repository.syncCharacterPhoneWithAi(
                characterId = characterId,
                forceWithDiamonds = false
            )
            isSyncingFlow.value = false
            nowTickerFlow.value = System.currentTimeMillis()
            result.onSuccess { msg ->
                economyNoticeFlow.value = msg to false
            }.onFailure { err ->
                if (err is PhoneSyncRequiresDiamondsException) {
                    paidSyncDialogFlow.value = err.eligibility
                } else {
                    syncErrorFlow.value = err.message ?: "Gagal menyinkronkan isi HP karakter."
                }
            }
        }
    }

    fun confirmPaidPhoneSync() {
        paidSyncDialogFlow.value = null
        if (isSyncingFlow.value) return
        isSyncingFlow.value = true
        syncErrorFlow.value = null

        viewModelScope.launch {
            val result = repository.syncCharacterPhoneWithAi(
                characterId = characterId,
                forceWithDiamonds = true
            )
            isSyncingFlow.value = false
            nowTickerFlow.value = System.currentTimeMillis()
            result.onSuccess { msg ->
                economyNoticeFlow.value = msg to false
            }.onFailure { err ->
                syncErrorFlow.value = err.message ?: "Gagal menyinkronkan isi HP karakter."
            }
        }
    }

    fun dismissPaidPhoneSyncDialog() {
        paidSyncDialogFlow.value = null
    }

    fun openClockControlDialog() {
        showClockControlDialogFlow.value = true
    }

    fun dismissClockControlDialog() {
        showClockControlDialogFlow.value = false
    }

    fun shiftVirtualClock(hours: Int) {
        runEconomyAction {
            repository.shiftVirtualClockHours(characterId, hours).also {
                nowTickerFlow.value = System.currentTimeMillis()
            }
        }
    }

    fun setVirtualClockTime(hour: Int, minute: Int) {
        runEconomyAction {
            repository.setVirtualClockTime(characterId, hour, minute).also {
                nowTickerFlow.value = System.currentTimeMillis()
            }
        }
    }

    fun resetVirtualClock() {
        runEconomyAction {
            repository.resetVirtualClockToRealWib(characterId).also {
                nowTickerFlow.value = System.currentTimeMillis()
            }
        }
    }

    fun toggleLeftAlone(isLeftAlone: Boolean, reason: String) {
        runEconomyAction {
            repository.setLeftAloneStatus(characterId, isLeftAlone, reason)
        }
    }

    fun deletePhoneMessageThread(isSecret: Boolean, index: Int) {
        selectedMessageIndexFlow.value = null
        runEconomyAction {
            repository.deletePhoneMessageThread(characterId, isSecret, index)
        }
    }

    fun requestClearPhoneMessages(isSecret: Boolean) {
        clearMessagesConfirmSecretFlow.value = isSecret
    }

    fun dismissClearPhoneMessages() {
        clearMessagesConfirmSecretFlow.value = null
    }

    fun confirmClearPhoneMessages() {
        val isSecret = clearMessagesConfirmSecretFlow.value ?: return
        clearMessagesConfirmSecretFlow.value = null
        selectedMessageIndexFlow.value = null
        runEconomyAction {
            repository.clearPhoneMessages(characterId, isSecret)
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
