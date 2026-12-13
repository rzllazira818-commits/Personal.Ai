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
    val isSyncingSupabase: Boolean = false,
    val selectedTopUpPackage: DiamondEconomy.TopUpPackage? = null,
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
    val customGiftAmountInput: String = "25",
    val giftQuota: Int = 1,
    val customGiftCodeInput: String = "",
    val isCreatingGift: Boolean = false,
    val giftCodes: List<GiftCodeEntity> = emptyList(),
    val ownedServerItems: Set<String> = emptySet(),
    val serverHistory: List<ServerHistoryEntry> = emptyList()
) {
    val chatTarget: Int get() = DiamondEconomy.DAILY_CHAT_TARGET
    val giftAmountPerPerson: Int get() = customGiftAmountInput.toIntOrNull()?.coerceAtLeast(1) ?: selectedGiftNominal
    val totalGiftCost: Int get() = giftAmountPerPerson * giftQuota.coerceIn(1, 1000)
    val canAffordGift: Boolean get() = isOwnerAccount || isVipUnlocked || diamondBalance >= totalGiftCost
}

class DiamondShopViewModel(
    private val repository: PersonaRepository
) : ViewModel() {

    private val redeemInputFlow = MutableStateFlow("")
    private val isRedeemingFlow = MutableStateFlow(false)
    private val redeemFeedbackFlow = MutableStateFlow<Pair<String, Boolean>?>(null)

    private val selectedGiftNominalFlow = MutableStateFlow(25)
    private val customGiftAmountInputFlow = MutableStateFlow("25")
    private val giftQuotaInputFlow = MutableStateFlow(1)
    private val customGiftCodeInputFlow = MutableStateFlow("")
    private val isCreatingGiftFlow = MutableStateFlow(false)

    private val isSyncingServerFlow = MutableStateFlow(false)
    private val isSyncingSupabaseFlow = MutableStateFlow(false)
    private val selectedTopUpPackageFlow = MutableStateFlow<DiamondEconomy.TopUpPackage?>(null)

    private val _snackbarEvents = MutableSharedFlow<String>()
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.syncOwnerByAccountIdIfMatched()
            val settings = repository.settingsFlow.first()
            if (settings.isBackendSynced) {
                repository.refreshAccountStateFromServer()
            } else {
                repository.syncSupabaseBalance()
            }
        }
    }

    private data class RedeemState(
        val input: String,
        val isRedeeming: Boolean,
        val feedback: Pair<String, Boolean>?
    )

    private val redeemStateFlow = combine(
        redeemInputFlow,
        isRedeemingFlow,
        redeemFeedbackFlow
    ) { input, isRedeeming, feedback ->
        RedeemState(input, isRedeeming, feedback)
    }

    private val giftControlsFlow = combine(
        selectedGiftNominalFlow,
        customGiftAmountInputFlow,
        giftQuotaInputFlow,
        customGiftCodeInputFlow,
        isCreatingGiftFlow
    ) { nominal, amountInput, quota, customCode, creating ->
        GiftParams(nominal, amountInput, quota, customCode, creating)
    }

    private data class SyncState(
        val syncingServer: Boolean,
        val syncingSupabase: Boolean,
        val selectedTopUpPackage: DiamondEconomy.TopUpPackage?
    )

    private val syncStateFlow = combine(
        isSyncingServerFlow,
        isSyncingSupabaseFlow,
        selectedTopUpPackageFlow
    ) { syncingServer, syncingSupabase, topUpPackage ->
        SyncState(syncingServer, syncingSupabase, topUpPackage)
    }

    val uiState: StateFlow<DiamondShopUiState> = combine(
        repository.settingsFlow,
        redeemStateFlow,
        giftControlsFlow,
        repository.observeGiftCodes(),
        syncStateFlow
    ) { settings, redeem, giftParams, codes, syncState ->
        DiamondShopUiState(
            diamondBalance = settings.diamondBalance,
            userAccountId = settings.userAccountId,
            isOwnerAccount = settings.isOwnerAccount,
            isBackendSynced = settings.isBackendSynced,
            isSyncingServer = syncState.syncingServer,
            isSyncingSupabase = syncState.syncingSupabase,
            selectedTopUpPackage = syncState.selectedTopUpPackage,
            dailyLoginClaimed = settings.dailyLoginClaimedToday,
            dailyChatCount = settings.dailyChatCountToday,
            dailyChatClaimed = settings.dailyChatClaimedToday,
            dailyExportDone = settings.dailyExportDoneToday,
            dailyExportClaimed = settings.dailyExportClaimedToday,
            redeemInput = redeem.input,
            isRedeeming = redeem.isRedeeming,
            redeemMessage = redeem.feedback?.first,
            isRedeemSuccess = redeem.feedback?.second ?: false,
            adultModePurchased = settings.adultModePurchased,
            isVipUnlocked = settings.isVipUnlocked,
            selectedGiftNominal = giftParams.nominal,
            customGiftAmountInput = giftParams.amountInput,
            giftQuota = giftParams.quota,
            customGiftCodeInput = giftParams.customCode,
            isCreatingGift = giftParams.creating,
            giftCodes = codes,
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

    fun syncSupabaseBalance() {
        if (isSyncingSupabaseFlow.value) return
        isSyncingSupabaseFlow.value = true
        viewModelScope.launch {
            val res = repository.syncSupabaseBalance()
            isSyncingSupabaseFlow.value = false
            res.fold(
                onSuccess = { newBalance ->
                    _snackbarEvents.emit("Saldo Supabase berhasil disinkronkan: ${DiamondEconomy.formatDiamonds(newBalance)} 💎")
                },
                onFailure = { err ->
                    _snackbarEvents.emit(err.message ?: "Gagal membaca saldo Supabase.")
                }
            )
        }
    }

    fun openTopUpDialog(pack: DiamondEconomy.TopUpPackage) {
        selectedTopUpPackageFlow.value = pack
    }

    fun dismissTopUpDialog() {
        selectedTopUpPackageFlow.value = null
    }

    fun onRedeemInputChange(value: String) {
        redeemInputFlow.value = value
        redeemFeedbackFlow.value = null
    }

    fun selectGiftNominal(amount: Int) {
        selectedGiftNominalFlow.value = amount
        customGiftAmountInputFlow.value = amount.toString()
    }

    fun onCustomGiftAmountChange(value: String) {
        val filtered = value.filter { it.isDigit() }.take(6)
        customGiftAmountInputFlow.value = filtered
        val parsed = filtered.toIntOrNull() ?: 0
        selectedGiftNominalFlow.value = if (parsed in DiamondEconomy.GIFT_NOMINAL_OPTIONS) parsed else 0
    }

    fun onGiftQuotaChange(quota: Int) {
        giftQuotaInputFlow.value = quota.coerceIn(1, 1000)
    }

    fun onGiftQuotaInputChange(value: String) {
        val filtered = value.filter { it.isDigit() }.take(4)
        val parsed = filtered.toIntOrNull() ?: 1
        giftQuotaInputFlow.value = parsed.coerceIn(1, 1000)
    }

    fun onCustomGiftCodeChange(value: String) {
        val filtered = value.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.take(32)
        customGiftCodeInputFlow.value = filtered
    }

    fun createGiftCode() {
        if (isCreatingGiftFlow.value) return
        val amount = customGiftAmountInputFlow.value.toIntOrNull()?.coerceAtLeast(1)
            ?: selectedGiftNominalFlow.value.coerceAtLeast(1)
        val quota = giftQuotaInputFlow.value.coerceIn(1, 1000)
        val custom = customGiftCodeInputFlow.value.trim()
        val totalCost = amount * quota

        viewModelScope.launch {
            isCreatingGiftFlow.value = true
            val result = repository.createGiftCode(
                amount = amount,
                customCode = custom.takeIf { it.isNotBlank() },
                quota = quota
            )
            isCreatingGiftFlow.value = false
            result.fold(
                onSuccess = { gift ->
                    customGiftCodeInputFlow.value = ""
                    _snackbarEvents.emit(
                        "Kode Gift ${gift.code} berhasil dibuat! (${gift.amount} 💎 × ${gift.quota} orang = $totalCost 💎)"
                    )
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
            _snackbarEvents.emit("ID Akun $accountId disalin untuk pesan dukungan Trakteer.")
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

    private data class GiftParams(
        val nominal: Int,
        val amountInput: String,
        val quota: Int,
        val customCode: String,
        val creating: Boolean
    )

    class Factory(private val repository: PersonaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DiamondShopViewModel(repository) as T
        }
    }
}
