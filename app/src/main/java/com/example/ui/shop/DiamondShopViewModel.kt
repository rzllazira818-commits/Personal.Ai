package com.example.ui.shop

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.GiftCodeEntity
import com.example.data.preferences.DiamondEconomy
import com.example.data.remote.ServerHistoryEntry
import com.example.data.repository.PersonaRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DiamondShopUiState(
    val diamondBalance: Int = 0,
    val userAccountId: String = "",
    val isOwnerAccount: Boolean = false,
    val isBackendSynced: Boolean = false,
    val isSyncingServer: Boolean = false,
    val dailyLoginClaimed: Boolean = false,
    val dailyChatCount: Int = 0,
    val dailyChatClaimed: Boolean = false,
    val dailyExportDone: Boolean = false,
    val dailyExportClaimed: Boolean = false,
    val redeemInput: String = "",
    val isRedeeming: Boolean = false,
    val redeemMessage: String? = null,
    val isRedeemSuccess: Boolean = false,
    val adultModePurchased: Boolean = false,
    val isVipUnlocked: Boolean = false,
    val selectedGiftNominal: Int = 25,
    val customGiftCodeInput: String = "",
    val isCreatingGift: Boolean = false,
    val giftCodes: List<GiftCodeEntity> = emptyList(),
    val ownedServerItems: Set<String> = emptySet(),
    val serverHistory: List<ServerHistoryEntry> = emptyList()
) {
    val chatTarget: Int get() = DiamondEconomy.DAILY_CHAT_TARGET
}

class DiamondShopViewModel(
    private val repository: PersonaRepository
) : ViewModel() {

    private val redeemInputFlow = MutableStateFlow("")
    private val isRedeemingFlow = MutableStateFlow(false)
    private val redeemFeedbackFlow = MutableStateFlow<Pair<String, Boolean>?>(null)
    private val selectedGiftNominalFlow = MutableStateFlow(25)
    private val customGiftCodeInputFlow = MutableStateFlow("")
    private val isCreatingGiftFlow = MutableStateFlow(false)
    private val isSyncingServerFlow = MutableStateFlow(false)

    private val _snackbarEvents = MutableSharedFlow<String>()
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.syncOwnerByAccountIdIfMatched()
            val settings = repository.settingsFlow.first()
            if (settings.isBackendSynced) {
                repository.refreshAccountStateFromServer()
            }
        }
    }

    private val giftControlsFlow = combine(
        selectedGiftNominalFlow,
        customGiftCodeInputFlow,
        isCreatingGiftFlow,
        repository.observeGiftCodes(),
        isSyncingServerFlow
    ) { nominal, customCode, creating, codes, syncing ->
        arrayOf<Any>(nominal, customCode, creating, codes, syncing)
    }

    val uiState: StateFlow<DiamondShopUiState> = combine(
        repository.settingsFlow,
        redeemInputFlow,
        isRedeemingFlow,
        redeemFeedbackFlow,
        giftControlsFlow
    ) { settings, redeemInput, isRedeeming, feedback, giftArr ->
        @Suppress("UNCHECKED_CAST")
        DiamondShopUiState(
            diamondBalance = settings.diamondBalance,
            userAccountId = settings.userAccountId,
            isOwnerAccount = settings.isOwnerAccount,
            isBackendSynced = settings.isBackendSynced,
            isSyncingServer = giftArr[4] as Boolean,
            dailyLoginClaimed = settings.dailyLoginClaimedToday,
            dailyChatCount = settings.dailyChatCountToday,
            dailyChatClaimed = settings.dailyChatClaimedToday,
            dailyExportDone = settings.dailyExportDoneToday,
            dailyExportClaimed = settings.dailyExportClaimedToday,
            redeemInput = redeemInput,
            isRedeeming = isRedeeming,
            redeemMessage = feedback?.first,
            isRedeemSuccess = feedback?.second ?: false,
            adultModePurchased = settings.adultModePurchased,
            isVipUnlocked = settings.isVipUnlocked,
            selectedGiftNominal = giftArr[0] as Int,
            customGiftCodeInput = giftArr[1] as String,
            isCreatingGift = giftArr[2] as Boolean,
            giftCodes = giftArr[3] as List<GiftCodeEntity>,
            ownedServerItems = settings.ownedServerItems,
            serverHistory = settings.serverHistory
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DiamondShopUiState()
    )

    fun syncServerState() {
        if (isSyncingServerFlow.value) return
        isSyncingServerFlow.value = true
        viewModelScope.launch {
            val res = repository.refreshAccountStateFromServer()
            isSyncingServerFlow.value = false
            res.fold(
                onSuccess = {
                    _snackbarEvents.emit("Saldo Diamond, item & riwayat berhasil diperbarui dari server.")
                },
                onFailure = { err ->
                    _snackbarEvents.emit(err.message ?: "Gagal menyinkronkan data toko.")
                }
            )
        }
    }

    fun onRedeemInputChange(value: String) {
        redeemInputFlow.value = value
        redeemFeedbackFlow.value = null
    }

    fun selectGiftNominal(amount: Int) {
        if (amount in DiamondEconomy.GIFT_NOMINAL_OPTIONS) {
            selectedGiftNominalFlow.value = amount
        }
    }

    fun onCustomGiftCodeChange(value: String) {
        val filtered = value.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.take(32)
        customGiftCodeInputFlow.value = filtered
    }

    fun createGiftCode() {
        if (isCreatingGiftFlow.value) return
        val amount = selectedGiftNominalFlow.value
        val custom = customGiftCodeInputFlow.value.trim()
        viewModelScope.launch {
            isCreatingGiftFlow.value = true
            val result = repository.createGiftCode(amount, custom.takeIf { it.isNotBlank() })
            isCreatingGiftFlow.value = false
            result.fold(
                onSuccess = { gift ->
                    customGiftCodeInputFlow.value = ""
                    _snackbarEvents.emit("Kode Gift ${gift.code} (+${gift.amount} 💎) berhasil dibuat!")
                },
                onFailure = { err ->
                    _snackbarEvents.emit(err.message ?: "Gagal membuat kode gift.")
                }
            )
        }
    }

    fun notifyCopiedGiftCode(code: String) {
        viewModelScope.launch {
            _snackbarEvents.emit("Kode Gift $code disalin.")
        }
    }

    fun notifyCopiedAccountId(accountId: String) {
        viewModelScope.launch {
            _snackbarEvents.emit("ID Akun $accountId disalin untuk catatan dukungan Trakteer.")
        }
    }

    fun claimDailyLogin() {
        viewModelScope.launch {
            repository.claimDailyLoginMission().fold(
                onSuccess = { reward ->
                    _snackbarEvents.emit("Misi Login Harian selesai! +$reward Diamond")
                },
                onFailure = { err ->
                    _snackbarEvents.emit(err.message ?: "Gagal mengklaim misi.")
                }
            )
        }
    }

    fun claimDailyChat15() {
        viewModelScope.launch {
            repository.claimDailyChatMission().fold(
                onSuccess = { reward ->
                    _snackbarEvents.emit("Misi 15 Pesan Chat selesai! +$reward Diamond")
                },
                onFailure = { err ->
                    _snackbarEvents.emit(err.message ?: "Belum memenuhi syarat.")
                }
            )
        }
    }

    fun claimDailyExport() {
        viewModelScope.launch {
            repository.claimDailyExportMission().fold(
                onSuccess = { reward ->
                    _snackbarEvents.emit("Misi Export/Bagikan Karakter selesai! +$reward Diamond")
                },
                onFailure = { err ->
                    _snackbarEvents.emit(err.message ?: "Ekspor karakter terlebih dahulu.")
                }
            )
        }
    }

    fun redeemCode() {
        val code = redeemInputFlow.value.trim()
        if (code.isEmpty()) {
            redeemFeedbackFlow.value = "Masukkan kode redeem terlebih dahulu." to false
            return
        }
        viewModelScope.launch {
            isRedeemingFlow.value = true
            val result = repository.redeemDiamondCode(code)
            isRedeemingFlow.value = false
            result.fold(
                onSuccess = { outcome ->
                    redeemInputFlow.value = ""
                    val msg = when (outcome) {
                        is DiamondEconomy.RedeemOutcome.DiamondsAdded ->
                            "Berhasil! +${DiamondEconomy.formatDiamonds(outcome.reward)} Diamond ditambahkan (saldo: ${DiamondEconomy.formatDiamonds(outcome.newBalance)} 💎)."
                    }
                    redeemFeedbackFlow.value = msg to true
                    _snackbarEvents.emit(msg)
                },
                onFailure = { err ->
                    redeemFeedbackFlow.value = (err.message ?: "Kode redeem tidak valid.") to false
                }
            )
        }
    }

    class Factory(private val repository: PersonaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DiamondShopViewModel(repository) as T
        }
    }
}
