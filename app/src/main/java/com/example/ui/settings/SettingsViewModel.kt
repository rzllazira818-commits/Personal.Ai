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
    val isVipUnlocked: Boolean = false,
    val isOwnerBypass: Boolean = false,
    val isTestingConnection: Boolean = false,
    val statusMessage: String? = null,
    val isStatusSuccess: Boolean = false
)

class SettingsViewModel(
    private val repository: PersonaRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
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
                    isVipUnlocked = initial.isVipUnlocked,
                    isOwnerBypass = initial.isOwnerBypass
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
                        isVipUnlocked = latest.isVipUnlocked,
                        isOwnerBypass = latest.isOwnerBypass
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

    fun saveApiKey() {
        val key = _uiState.value.apiKeyInput.trim()
        viewModelScope.launch {
            if (key.isEmpty()) {
                _uiState.update {
                    it.copy(
                        statusMessage = "Masukkan Gemini API Key terlebih dahulu.",
                        isStatusSuccess = false
                    )
                }
                return@launch
            }
            repository.saveApiKey(key)
            _uiState.update {
                it.copy(
                    apiKeyInput = key,
                    statusMessage = "API Key tersimpan secara lokal di perangkat.",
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
                    statusMessage = "API Key dihapus dari perangkat.",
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

    fun onAdultModeToggled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAdultModeEnabled(enabled)
        }
    }

    fun verifyOwnerPin(pin: String): Boolean {
        return if (pin.trim() == AppSettings.OWNER_SECRET_PIN) {
            viewModelScope.launch {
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
                    statusMessage = "Masukkan API Key sebelum menguji koneksi.",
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

    class Factory(private val repository: PersonaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(repository) as T
        }
    }
}
