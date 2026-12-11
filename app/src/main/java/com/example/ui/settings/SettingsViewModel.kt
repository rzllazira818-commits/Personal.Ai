package com.example.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.AppSettings
import com.example.data.preferences.ReplyStyle
import com.example.data.repository.PersonaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val savedApiKey: String = "",
    val apiKeyInput: String = "",
    val isApiKeyVisible: Boolean = false,
    val modelName: String = AppSettings.DEFAULT_MODEL,
    val temperature: Float = AppSettings.DEFAULT_TEMPERATURE,
    val replyStyle: ReplyStyle = ReplyStyle.SHORT,
    val autoVoiceEnabled: Boolean = false,
    val ageVerified18Plus: Boolean = false,
    val adultModeEnabled: Boolean = false,
    val adultModePurchased: Boolean = false,
    val adultModeExpiresAtMillis: Long = 0L,
    val isVipUnlocked: Boolean = false,
    val isOwnerBypass: Boolean = false,
    val diamondBalance: Int = 0,
    val isTestingConnection: Boolean = false,
    val isCheckingIdPhoto: Boolean = false,
    val statusMessage: String? = null,
    val isStatusSuccess: Boolean = false,
    val adultUnlockError: String? = null,
    val savedBackendUrl: String = AppSettings.DEFAULT_BACKEND_URL,
    val backendUrlInput: String = AppSettings.DEFAULT_BACKEND_URL,
    val isBackendSynced: Boolean = false,
    val isSyncingBackend: Boolean = false,
    val backendStatusMessage: String? = null,
    val isBackendStatusSuccess: Boolean = false
)

class SettingsViewModel(
    private val repository: PersonaRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.expireAdultModeIfNeeded()
            val initial = repository.settingsFlow.first()
            _uiState.update {
                it.copy(
                    savedApiKey = initial.apiKey,
                    apiKeyInput = initial.apiKey,
                    modelName = initial.modelName,
                    temperature = initial.temperature,
                    replyStyle = initial.replyStyle,
                    autoVoiceEnabled = initial.autoVoiceEnabled,
                    ageVerified18Plus = initial.ageVerified18Plus,
                    adultModeEnabled = initial.adultModeEnabled,
                    adultModePurchased = initial.adultModePurchased,
                    adultModeExpiresAtMillis = initial.adultModeExpiresAtMillis,
                    isVipUnlocked = initial.isVipUnlocked,
                    isOwnerBypass = initial.isOwnerBypass,
                    diamondBalance = initial.diamondBalance,
                    savedBackendUrl = initial.backendBaseUrl,
                    backendUrlInput = initial.backendBaseUrl,
                    isBackendSynced = initial.isBackendSynced
                )
            }
            repository.settingsFlow.collect { latest ->
                _uiState.update {
                    it.copy(
                        savedApiKey = latest.apiKey,
                        modelName = latest.modelName,
                        temperature = latest.temperature,
                        replyStyle = latest.replyStyle,
                        autoVoiceEnabled = latest.autoVoiceEnabled,
                        ageVerified18Plus = latest.ageVerified18Plus,
                        adultModeEnabled = latest.adultModeEnabled,
                        adultModePurchased = latest.adultModePurchased,
                        adultModeExpiresAtMillis = latest.adultModeExpiresAtMillis,
                        isVipUnlocked = latest.isVipUnlocked,
                        isOwnerBypass = latest.isOwnerBypass,
                        diamondBalance = latest.diamondBalance,
                        savedBackendUrl = latest.backendBaseUrl,
                        isBackendSynced = latest.isBackendSynced
                    )
                }
            }
        }
    }

    fun onApiKeyInputChange(value: String) {
        _uiState.update { it.copy(apiKeyInput = value, statusMessage = null) }
    }

    fun toggleApiKeyVisibility() {
        _uiState.update { it.copy(isApiKeyVisible = !it.isApiKeyVisible) }
    }

    fun pasteAndActivateApiKey(pastedKey: String) {
        val cleanKey = pastedKey.trim()
        if (cleanKey.isEmpty()) {
            _uiState.update {
                it.copy(
                    statusMessage = "Clipboard kosong. Salin kode dari Google AI Studio terlebih dahulu.",
                    isStatusSuccess = false
                )
            }
            return
        }
        viewModelScope.launch {
            repository.saveApiKey(cleanKey)
            _uiState.update {
                it.copy(
                    apiKeyInput = cleanKey,
                    statusMessage = "Kode Akses AI Pribadi berhasil ditempel dan diaktifkan!",
                    isStatusSuccess = true
                )
            }
        }
    }

    fun notifyClipboardEmpty() {
        _uiState.update {
            it.copy(
                statusMessage = "Clipboard masih kosong. Ketuk 'Ambil Kode Gratis', salin kodenya, lalu kembali ke sini.",
                isStatusSuccess = false
            )
        }
    }

    fun saveApiKey() {
        val key = _uiState.value.apiKeyInput.trim()
        viewModelScope.launch {
            if (key.isEmpty()) {
                _uiState.update {
                    it.copy(
                        statusMessage = "Masukkan Kode Akses AI Pribadi terlebih dahulu.",
                        isStatusSuccess = false
                    )
                }
                return@launch
            }
            repository.saveApiKey(key)
            _uiState.update {
                it.copy(
                    apiKeyInput = key,
                    statusMessage = "Kode Akses AI Pribadi tersimpan aman di perangkat.",
                    isStatusSuccess = true
                )
            }
        }
    }

    fun clearApiKey() {
        viewModelScope.launch {
            repository.clearApiKey()
            _uiState.update {
                it.copy(
                    apiKeyInput = "",
                    statusMessage = "Kode Akses AI Pribadi dihapus dari perangkat.",
                    isStatusSuccess = true
                )
            }
        }
    }

    fun onModelSelected(modelName: String) {
        viewModelScope.launch {
            repository.saveModelName(modelName)
            _uiState.update { it.copy(modelName = modelName, statusMessage = null) }
        }
    }

    fun onReplyStyleSelected(style: ReplyStyle) {
        viewModelScope.launch {
            repository.saveReplyStyle(style)
        }
    }

    fun onAutoVoiceToggled(enabled: Boolean) {
        viewModelScope.launch {
            repository.saveAutoVoiceEnabled(enabled)
        }
    }

    fun confirmAgeVerified18Plus() {
        viewModelScope.launch {
            _uiState.update { it.copy(adultUnlockError = null) }
            repository.setAgeVerified18Plus(true)
        }
    }

    fun verifyIdPhotoWithAi(uri: android.net.Uri) {
        if (_uiState.value.isCheckingIdPhoto) return
        _uiState.update { it.copy(isCheckingIdPhoto = true, adultUnlockError = null) }
        viewModelScope.launch {
            val result = repository.verifyAdultIdPhotoWithVision(uri)
            result.fold(
                onSuccess = {
                    repository.setAgeVerified18Plus(true)
                    _uiState.update { it.copy(isCheckingIdPhoto = false, adultUnlockError = null) }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isCheckingIdPhoto = false,
                            adultUnlockError = err.message ?: "Gagal memverifikasi foto ID."
                        )
                    }
                }
            )
        }
    }

    fun onAdultModeToggled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAdultModeEnabled(enabled)
            _uiState.update { it.copy(adultUnlockError = null) }
        }
    }

    fun purchaseAndEnableAdultMode(onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(adultUnlockError = null) }
            repository.unlockAdultMode30DaysWithDiamonds().fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            statusMessage = "Mode Dewasa (18+) aktif selama 30 hari (1 bulan).",
                            isStatusSuccess = true
                        )
                    }
                    onSuccess()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(adultUnlockError = err.message ?: "Saldo Diamond tidak cukup.")
                    }
                }
            )
        }
    }

    fun clearAdultUnlockError() {
        _uiState.update { it.copy(adultUnlockError = null) }
    }

    fun verifyOwnerPin(pin: String): Boolean {
        val clean = pin.trim()
        return if (clean.isNotEmpty() && clean.equals(AppSettings.OWNER_SECRET_PIN, ignoreCase = true)) {
            viewModelScope.launch {
                _uiState.update {
                    it.copy(
                        adultUnlockError = null,
                        statusMessage = "Status VIP Penuh aktif! Mode 18+ terbuka & saldo Diamond diatur ke 999.999.",
                        isStatusSuccess = true
                    )
                }
                repository.activateOwnerVipPermanent()
            }
            true
        } else {
            false
        }
    }

    fun testConnection() {
        val currentState = _uiState.value
        val key = currentState.apiKeyInput.trim()
        val selectedModel = currentState.modelName
        if (key.isEmpty()) {
            _uiState.update {
                it.copy(
                    statusMessage = "Masukkan Kode Akses AI sebelum menguji koneksi.",
                    isStatusSuccess = false
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingConnection = true, statusMessage = null) }
            repository.saveApiKey(key)
            val result = repository.testApiKey(key, selectedModel)
            result.fold(
                onSuccess = { reply ->
                    _uiState.update {
                        it.copy(
                            isTestingConnection = false,
                            statusMessage = "Terhubung ke $selectedModel! Respon: \"$reply\"",
                            isStatusSuccess = true
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isTestingConnection = false,
                            statusMessage = err.message ?: "Gagal menghubungi Gemini API.",
                            isStatusSuccess = false
                        )
                    }
                }
            )
        }
    }

    fun onTemperatureChange(value: Float) {
        viewModelScope.launch {
            repository.saveTemperature(value)
        }
    }

    fun onBackendUrlInputChange(value: String) {
        _uiState.update { it.copy(backendUrlInput = value, backendStatusMessage = null) }
    }

    fun saveBackendUrl() {
        val raw = _uiState.value.backendUrlInput.trim().trimEnd('/')
        if (raw.isNotEmpty() && !raw.startsWith("https://", ignoreCase = true) &&
            !raw.startsWith("http://10.0.2.2", ignoreCase = true) &&
            !raw.startsWith("http://127.0.0.1", ignoreCase = true) &&
            !raw.startsWith("http://localhost", ignoreCase = true)
        ) {
            _uiState.update {
                it.copy(
                    backendStatusMessage = "URL server publik wajib memakai HTTPS (kecuali localhost / 10.0.2.2).",
                    isBackendStatusSuccess = false
                )
            }
            return
        }
        viewModelScope.launch {
            repository.saveBackendBaseUrl(raw)
            val resolved = raw.ifBlank { AppSettings.DEFAULT_BACKEND_URL }
            _uiState.update {
                it.copy(
                    backendUrlInput = resolved,
                    backendStatusMessage = "URL server akun disimpan: $resolved",
                    isBackendStatusSuccess = true
                )
            }
        }
    }

    fun syncAccountNow() {
        if (_uiState.value.isSyncingBackend) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingBackend = true, backendStatusMessage = null) }
            val result = repository.refreshAccountStateFromServer()
            result.fold(
                onSuccess = { snapshot ->
                    _uiState.update {
                        it.copy(
                            isSyncingBackend = false,
                            backendStatusMessage = "Tersinkron! Akun ${snapshot.accountId} • Saldo ${snapshot.balance} 💎.",
                            isBackendStatusSuccess = true
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSyncingBackend = false,
                            backendStatusMessage = err.message ?: "Gagal menghubungi server akun.",
                            isBackendStatusSuccess = false
                        )
                    }
                }
            )
        }
    }

    class Factory(private val repository: PersonaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(repository) as T
        }
    }
}
