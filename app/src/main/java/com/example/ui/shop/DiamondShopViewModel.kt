package com.example.ui.shop

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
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

data class DiamondShopUiState(
    val diamondBalance: Int = 0,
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
    val isVipUnlocked: Boolean = false
) {
    val chatTarget: Int get() = DiamondEconomy.DAILY_CHAT_TARGET
}

class DiamondShopViewModel(
    private val repository: PersonaRepository
) : ViewModel() {

    private val redeemInputFlow = MutableStateFlow("")
    private val isRedeemingFlow = MutableStateFlow(false)
    private val redeemFeedbackFlow = MutableStateFlow<Pair<String, Boolean>?>(null)

    private val _snackbarEvents = MutableSharedFlow<String>()
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    val uiState: StateFlow<DiamondShopUiState> = combine(
        repository.settingsFlow,
        redeemInputFlow,
        isRedeemingFlow,
        redeemFeedbackFlow
    ) { settings, redeemInput, isRedeeming, feedback ->
        DiamondShopUiState(
            diamondBalance = settings.diamondBalance,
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
            isVipUnlocked = settings.isVipUnlocked
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DiamondShopUiState()
    )

    fun onRedeemInputChange(value: String) {
        redeemInputFlow.value = value
        redeemFeedbackFlow.value = null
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
                onSuccess = { reward ->
                    redeemInputFlow.value = ""
                    val msg = "Berhasil! +$reward Diamond langsung ditambahkan ke saldomu."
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
