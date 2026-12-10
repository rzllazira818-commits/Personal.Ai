package com.example.ui.chat

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.CharacterEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.repository.PersonaRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ChatUiState(
    val character: CharacterEntity? = null,
    val messages: List<ChatMessageEntity> = emptyList(),
    val inputText: String = "",
    val isTyping: Boolean = false,
    val isApiKeyConfigured: Boolean = false,
    val modelName: String = com.example.data.preferences.AppSettings.DEFAULT_MODEL,
    val errorMessage: String? = null,
    val editingMessage: ChatMessageEntity? = null,
    val showDeleteLastConfirm: Boolean = false
)

sealed interface ChatEvent {
    data class ShowSnackbar(val message: String) : ChatEvent
    data class LaunchShareJson(val uri: Uri, val characterName: String) : ChatEvent
}

class ChatViewModel(
    private val repository: PersonaRepository,
    private val characterId: String
) : ViewModel() {

    private val inputTextFlow = MutableStateFlow("")
    private val isTypingFlow = MutableStateFlow(false)
    private val errorMessageFlow = MutableStateFlow<String?>(null)
    private val editingMessageFlow = MutableStateFlow<ChatMessageEntity?>(null)
    private val showDeleteConfirmFlow = MutableStateFlow(false)

    private val _events = MutableSharedFlow<ChatEvent>()
    val events = _events.asSharedFlow()

    private val modalStateFlow = combine(
        errorMessageFlow,
        editingMessageFlow,
        showDeleteConfirmFlow
    ) { error, editing, deleteConfirm ->
        Triple(error, editing, deleteConfirm)
    }

    private val chatDataFlow = combine(
        repository.observeCharacter(characterId),
        repository.observeMessages(characterId),
        repository.settingsFlow
    ) { character, messages, settings ->
        Triple(character, messages, settings)
    }

    private val inputStateFlow = combine(
        inputTextFlow,
        isTypingFlow
    ) { input, isTyping ->
        input to isTyping
    }

    val uiState: StateFlow<ChatUiState> = combine(
        chatDataFlow,
        inputStateFlow,
        modalStateFlow
    ) { (character, messages, settings), (input, isTyping), (error, editing, deleteConfirm) ->
        ChatUiState(
            character = character,
            messages = messages,
            inputText = input,
            isTyping = isTyping,
            isApiKeyConfigured = settings.apiKey.isNotBlank(),
            modelName = settings.modelName,
            errorMessage = error,
            editingMessage = editing,
            showDeleteLastConfirm = deleteConfirm
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ChatUiState()
    )

    fun onInputChange(text: String) {
        inputTextFlow.value = text
    }

    fun dismissError() {
        errorMessageFlow.value = null
    }

    fun sendMessage() {
        val text = inputTextFlow.value.trim()
        if (text.isEmpty() || isTypingFlow.value) return

        inputTextFlow.value = ""
        errorMessageFlow.value = null
        isTypingFlow.value = true

        viewModelScope.launch {
            val result = repository.sendMessageAndGetReply(characterId, text)
            isTypingFlow.value = false
            result.onFailure { err ->
                errorMessageFlow.value = err.message ?: "Gagal mendapatkan balasan dari Gemini."
            }
        }
    }

    fun retryLastTurn() {
        if (isTypingFlow.value) return
        errorMessageFlow.value = null
        isTypingFlow.value = true

        viewModelScope.launch {
            val result = repository.retryLastUserTurn(characterId)
            isTypingFlow.value = false
            result.onFailure { err ->
                errorMessageFlow.value = err.message ?: "Gagal mengirim ulang permintaan."
            }
        }
    }

    fun requestEditLastMessage() {
        val last = uiState.value.messages.lastOrNull() ?: return
        editingMessageFlow.value = last
    }

    fun dismissEditDialog() {
        editingMessageFlow.value = null
    }

    fun confirmEditLastMessage(newText: String, regenerateReply: Boolean) {
        val target = editingMessageFlow.value ?: return
        val trimmed = newText.trim()
        if (trimmed.isEmpty()) return
        editingMessageFlow.value = null

        viewModelScope.launch {
            repository.editLastMessage(characterId, target.id, trimmed)
            if (regenerateReply && target.role == "user") {
                errorMessageFlow.value = null
                isTypingFlow.value = true
                val result = repository.retryLastUserTurn(characterId)
                isTypingFlow.value = false
                result.onFailure { err ->
                    errorMessageFlow.value = err.message ?: "Gagal meminta balasan baru."
                }
            }
        }
    }

    fun requestDeleteLastMessage() {
        if (uiState.value.messages.isEmpty()) return
        showDeleteConfirmFlow.value = true
    }

    fun dismissDeleteLastConfirm() {
        showDeleteConfirmFlow.value = false
    }

    fun confirmDeleteLastMessage() {
        val last = uiState.value.messages.lastOrNull() ?: return
        showDeleteConfirmFlow.value = false
        viewModelScope.launch {
            repository.deleteLastMessage(characterId, last.id)
            errorMessageFlow.value = null
            _events.emit(ChatEvent.ShowSnackbar("Pesan terakhir dihapus."))
        }
    }

    fun resetConversation() {
        if (isTypingFlow.value) return
        viewModelScope.launch {
            errorMessageFlow.value = null
            repository.resetConversation(characterId)
            _events.emit(ChatEvent.ShowSnackbar("Riwayat obrolan diatur ulang."))
        }
    }

    fun exportToUri(uri: Uri) {
        viewModelScope.launch {
            repository.exportCharacterToUri(characterId, uri).fold(
                onSuccess = {
                    _events.emit(ChatEvent.ShowSnackbar("Profil karakter diekspor ke JSON."))
                },
                onFailure = { err ->
                    _events.emit(ChatEvent.ShowSnackbar(err.message ?: "Gagal mengekspor JSON."))
                }
            )
        }
    }

    fun shareCharacterJson() {
        viewModelScope.launch {
            repository.createShareableJsonUri(characterId).fold(
                onSuccess = { (uri, name) ->
                    _events.emit(ChatEvent.LaunchShareJson(uri, name))
                },
                onFailure = { err ->
                    _events.emit(ChatEvent.ShowSnackbar(err.message ?: "Gagal membagikan JSON."))
                }
            )
        }
    }

    class Factory(
        private val repository: PersonaRepository,
        private val characterId: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChatViewModel(repository, characterId) as T
        }
    }
}
