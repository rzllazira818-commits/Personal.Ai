package com.example.ui.chat

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.CharacterEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.GachaCardEntity
import com.example.data.preferences.AppSettings
import com.example.data.preferences.ReplyStyle
import com.example.data.repository.MissingAiAccessKeyException
import com.example.data.repository.PersonaRepository
import java.io.File
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MediaRequestType {
    PAP,
    VIDEO
}

data class ChatUiState(
    val character: CharacterEntity? = null,
    val messages: List<ChatMessageEntity> = emptyList(),
    val gachaCards: List<GachaCardEntity> = emptyList(),
    val inputText: String = "",
    val pendingImagePath: String? = null,
    val isTyping: Boolean = false,
    val generatingMediaLabel: String? = null,
    val isApiKeyConfigured: Boolean = false,
    val modelName: String = AppSettings.DEFAULT_MODEL,
    val replyStyle: ReplyStyle = ReplyStyle.SHORT,
    val autoVoiceEnabled: Boolean = false,
    val diamondBalance: Int = 0,
    val claimableDailyCount: Int = 0,
    val errorMessage: String? = null,
    val editingMessage: ChatMessageEntity? = null,
    val showDeleteLastConfirm: Boolean = false,
    val showWallpaperSheet: Boolean = false,
    val showAiKeyGuideDialog: Boolean = false,
    val showPhoneUnlockDialog: Boolean = false,
    val pendingMediaRequest: MediaRequestType? = null,
    val mediaHintInput: String = ""
)

sealed interface ChatEvent {
    data class ShowSnackbar(val message: String) : ChatEvent
    data class LaunchShareJson(val uri: Uri, val characterName: String) : ChatEvent
    data class NavigateToPhone(val characterId: String) : ChatEvent
    data class SpeakAutoReply(
        val messageId: Long,
        val content: String,
        val pitch: Float,
        val speed: Float
    ) : ChatEvent
}

class ChatViewModel(
    private val repository: PersonaRepository,
    private val characterId: String
) : ViewModel() {

    private val inputTextFlow = MutableStateFlow("")
    private val pendingImagePathFlow = MutableStateFlow<String?>(null)
    private val isTypingFlow = MutableStateFlow(false)
    private val generatingMediaLabelFlow = MutableStateFlow<String?>(null)
    private val errorMessageFlow = MutableStateFlow<String?>(null)
    private val editingMessageFlow = MutableStateFlow<ChatMessageEntity?>(null)
    private val showDeleteConfirmFlow = MutableStateFlow(false)
    private val showWallpaperSheetFlow = MutableStateFlow(false)
    private val showAiKeyGuideFlow = MutableStateFlow(false)
    private val showPhoneUnlockFlow = MutableStateFlow(false)
    private val pendingMediaRequestFlow = MutableStateFlow<MediaRequestType?>(null)
    private val mediaHintInputFlow = MutableStateFlow("")

    private val _events = MutableSharedFlow<ChatEvent>()
    val events = _events.asSharedFlow()

    private val modalStateFlow = combine(
        errorMessageFlow,
        editingMessageFlow,
        showDeleteConfirmFlow,
        showWallpaperSheetFlow
    ) { error, editing, deleteConfirm, wallpaperSheet ->
        listOf(error, editing, deleteConfirm, wallpaperSheet)
    }

    private val dialogStateFlow = combine(
        showAiKeyGuideFlow,
        showPhoneUnlockFlow,
        pendingMediaRequestFlow,
        mediaHintInputFlow
    ) { aiGuide, phoneUnlock, mediaReq, mediaHint ->
        DialogBundle(aiGuide, phoneUnlock, mediaReq, mediaHint)
    }

    private val chatDataFlow = combine(
        repository.observeCharacter(characterId),
        repository.observeMessages(characterId),
        repository.observeGachaCards(characterId),
        repository.settingsFlow
    ) { character, messages, cards, settings ->
        ChatDataBundle(character, messages, cards, settings)
    }

    private val inputStateFlow = combine(
        inputTextFlow,
        pendingImagePathFlow,
        isTypingFlow,
        generatingMediaLabelFlow
    ) { input, pendingImage, isTyping, mediaLabel ->
        InputBundle(input, pendingImage, isTyping, mediaLabel)
    }

    val uiState: StateFlow<ChatUiState> = combine(
        chatDataFlow,
        inputStateFlow,
        modalStateFlow,
        dialogStateFlow
    ) { bundle, inputBundle, modals, dialogs ->
        ChatUiState(
            character = bundle.character,
            messages = bundle.messages,
            gachaCards = bundle.cards,
            inputText = inputBundle.input,
            pendingImagePath = inputBundle.pendingImage,
            isTyping = inputBundle.isTyping,
            generatingMediaLabel = inputBundle.mediaLabel,
            isApiKeyConfigured = bundle.settings.apiKey.isNotBlank(),
            modelName = bundle.settings.modelName,
            replyStyle = bundle.settings.replyStyle,
            autoVoiceEnabled = bundle.settings.autoVoiceEnabled,
            diamondBalance = bundle.settings.diamondBalance,
            claimableDailyCount = bundle.settings.claimableDailyRewardsCount,
            errorMessage = modals[0] as String?,
            editingMessage = modals[1] as ChatMessageEntity?,
            showDeleteLastConfirm = modals[2] as Boolean,
            showWallpaperSheet = modals[3] as Boolean,
            showAiKeyGuideDialog = dialogs.showAiKeyGuide,
            showPhoneUnlockDialog = dialogs.showPhoneUnlock,
            pendingMediaRequest = dialogs.pendingMediaRequest,
            mediaHintInput = dialogs.mediaHint
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ChatUiState()
    )

    private data class ChatDataBundle(
        val character: CharacterEntity?,
        val messages: List<ChatMessageEntity>,
        val cards: List<GachaCardEntity>,
        val settings: AppSettings
    )

    private data class InputBundle(
        val input: String,
        val pendingImage: String?,
        val isTyping: Boolean,
        val mediaLabel: String?
    )

    private data class DialogBundle(
        val showAiKeyGuide: Boolean,
        val showPhoneUnlock: Boolean,
        val pendingMediaRequest: MediaRequestType?,
        val mediaHint: String
    )

    fun onInputChange(text: String) {
        inputTextFlow.value = text
    }

    fun openAiKeyGuide() {
        showAiKeyGuideFlow.value = true
    }

    fun dismissAiKeyGuide() {
        showAiKeyGuideFlow.value = false
    }

    fun activateApiKeyFromGuide(key: String) {
        val clean = key.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.saveApiKey(clean)
            showAiKeyGuideFlow.value = false
            errorMessageFlow.value = null
            _events.emit(ChatEvent.ShowSnackbar("Kode Akses AI Pribadi aktif! Silakan lanjutkan."))
        }
    }

    fun attachImageFromUri(uri: Uri) {
        viewModelScope.launch {
            val savedPath = repository.saveChatImageFromUri(uri)
            if (savedPath != null) {
                pendingImagePathFlow.value?.let { oldPath ->
                    if (oldPath != savedPath) {
                        runCatching { File(oldPath).delete() }
                    }
                }
                pendingImagePathFlow.value = savedPath
            } else {
                _events.emit(ChatEvent.ShowSnackbar("Gagal memuat gambar dari galeri."))
            }
        }
    }

    fun removePendingImage() {
        pendingImagePathFlow.value?.let { oldPath ->
            runCatching { File(oldPath).delete() }
        }
        pendingImagePathFlow.value = null
    }

    fun dismissError() {
        errorMessageFlow.value = null
    }

    fun toggleAutoVoice() {
        val next = !uiState.value.autoVoiceEnabled
        viewModelScope.launch {
            repository.saveAutoVoiceEnabled(next)
            _events.emit(
                ChatEvent.ShowSnackbar(
                    if (next) "Auto-Voice diaktifkan" else "Auto-Voice dimatikan"
                )
            )
        }
    }

    fun setReplyStyle(style: ReplyStyle) {
        viewModelScope.launch {
            repository.saveReplyStyle(style)
            _events.emit(ChatEvent.ShowSnackbar("Gaya balasan: ${style.label}"))
        }
    }

    fun openWallpaperSheet() {
        showWallpaperSheetFlow.value = true
    }

    fun dismissWallpaperSheet() {
        showWallpaperSheetFlow.value = false
    }

    fun setWallpaperPath(path: String?) {
        showWallpaperSheetFlow.value = false
        viewModelScope.launch {
            repository.updateCharacterWallpaper(characterId, path)
            _events.emit(ChatEvent.ShowSnackbar("Wallpaper ruang chat diperbarui."))
        }
    }

    fun pickWallpaperFromGallery(uri: Uri) {
        showWallpaperSheetFlow.value = false
        viewModelScope.launch {
            val saved = repository.savePickedWallpaper(uri)
            if (saved != null) {
                repository.updateCharacterWallpaper(characterId, saved)
                _events.emit(ChatEvent.ShowSnackbar("Wallpaper galeri berhasil dipasang."))
            } else {
                _events.emit(ChatEvent.ShowSnackbar("Gagal memuat gambar wallpaper dari galeri."))
            }
        }
    }

    fun requestOpenCharacterPhone() {
        if (!uiState.value.isApiKeyConfigured) {
            showAiKeyGuideFlow.value = true
            return
        }
        showPhoneUnlockFlow.value = true
    }

    fun dismissPhoneUnlockDialog() {
        showPhoneUnlockFlow.value = false
    }

    fun confirmOpenCharacterPhone() {
        showPhoneUnlockFlow.value = false
        viewModelScope.launch {
            repository.spendDiamondsForCharacterPhone().fold(
                onSuccess = {
                    _events.emit(ChatEvent.NavigateToPhone(characterId))
                },
                onFailure = { err ->
                    if (err is MissingAiAccessKeyException) {
                        showAiKeyGuideFlow.value = true
                    } else {
                        _events.emit(ChatEvent.ShowSnackbar(err.message ?: "Gagal membuka HP karakter."))
                    }
                }
            )
        }
    }

    fun openMediaRequestDialog(type: MediaRequestType) {
        if (isTypingFlow.value) return
        if (!uiState.value.isApiKeyConfigured) {
            showAiKeyGuideFlow.value = true
            return
        }
        mediaHintInputFlow.value = ""
        pendingMediaRequestFlow.value = type
    }

    fun dismissMediaRequestDialog() {
        pendingMediaRequestFlow.value = null
        mediaHintInputFlow.value = ""
    }

    fun onMediaHintChange(text: String) {
        mediaHintInputFlow.value = text
    }

    fun confirmMediaRequest() {
        val type = pendingMediaRequestFlow.value ?: return
        val hint = mediaHintInputFlow.value.trim()
        pendingMediaRequestFlow.value = null
        mediaHintInputFlow.value = ""

        if (isTypingFlow.value) return
        errorMessageFlow.value = null
        isTypingFlow.value = true
        generatingMediaLabelFlow.value = when (type) {
            MediaRequestType.PAP -> "Mengambil foto selfie…"
            MediaRequestType.VIDEO -> "Merekam video pendek…"
        }

        viewModelScope.launch {
            val result = when (type) {
                MediaRequestType.PAP -> repository.requestCharacterPap(characterId, hint)
                MediaRequestType.VIDEO -> repository.requestCharacterShortVideo(characterId, hint)
            }
            isTypingFlow.value = false
            generatingMediaLabelFlow.value = null
            result.fold(
                onSuccess = { outcome ->
                    if (outcome.leveledUpTo != null) {
                        _events.emit(
                            ChatEvent.ShowSnackbar(
                                "Tingkat Kedekatan naik ke Level ${outcome.leveledUpTo}!"
                            )
                        )
                    }
                },
                onFailure = { err ->
                    if (err is MissingAiAccessKeyException) {
                        showAiKeyGuideFlow.value = true
                    } else {
                        errorMessageFlow.value = err.message ?: "Gagal memproses media karakter."
                    }
                }
            )
        }
    }

    fun sendMessage() {
        val text = inputTextFlow.value.trim()
        val imagePath = pendingImagePathFlow.value
        if ((text.isEmpty() && imagePath.isNullOrBlank()) || isTypingFlow.value) return

        if (!uiState.value.isApiKeyConfigured) {
            showAiKeyGuideFlow.value = true
            return
        }

        inputTextFlow.value = ""
        pendingImagePathFlow.value = null
        errorMessageFlow.value = null
        isTypingFlow.value = true
        generatingMediaLabelFlow.value = null

        viewModelScope.launch {
            val result = repository.sendMessageAndGetReply(characterId, text, imagePath)
            isTypingFlow.value = false
            result.fold(
                onSuccess = { outcome ->
                    if (outcome.leveledUpTo != null) {
                        _events.emit(
                            ChatEvent.ShowSnackbar(
                                "Tingkat Kedekatan naik ke Level ${outcome.leveledUpTo}! +${outcome.ticketsEarned} Tiket Gacha"
                            )
                        )
                    }
                    if (uiState.value.autoVoiceEnabled) {
                        val latestModelMsg = repository.observeMessages(characterId).first()
                            .lastOrNull { it.role == "model" }
                        val char = uiState.value.character
                        if (latestModelMsg != null) {
                            _events.emit(
                                ChatEvent.SpeakAutoReply(
                                    messageId = latestModelMsg.id,
                                    content = latestModelMsg.content,
                                    pitch = char?.voicePitch ?: 1.0f,
                                    speed = char?.voiceSpeed ?: 1.0f
                                )
                            )
                        }
                    }
                },
                onFailure = { err ->
                    if (err is MissingAiAccessKeyException) {
                        showAiKeyGuideFlow.value = true
                    } else {
                        errorMessageFlow.value = err.message ?: "Gagal mendapatkan balasan dari Gemini."
                    }
                }
            )
        }
    }

    fun retryLastTurn() {
        if (isTypingFlow.value) return
        if (!uiState.value.isApiKeyConfigured) {
            showAiKeyGuideFlow.value = true
            return
        }
        errorMessageFlow.value = null
        isTypingFlow.value = true
        generatingMediaLabelFlow.value = null

        viewModelScope.launch {
            val result = repository.retryLastUserTurn(characterId)
            isTypingFlow.value = false
            result.fold(
                onSuccess = {
                    if (uiState.value.autoVoiceEnabled) {
                        val latestModelMsg = repository.observeMessages(characterId).first()
                            .lastOrNull { it.role == "model" }
                        val char = uiState.value.character
                        if (latestModelMsg != null) {
                            _events.emit(
                                ChatEvent.SpeakAutoReply(
                                    messageId = latestModelMsg.id,
                                    content = latestModelMsg.content,
                                    pitch = char?.voicePitch ?: 1.0f,
                                    speed = char?.voiceSpeed ?: 1.0f
                                )
                            )
                        }
                    }
                },
                onFailure = { err ->
                    if (err is MissingAiAccessKeyException) {
                        showAiKeyGuideFlow.value = true
                    } else {
                        errorMessageFlow.value = err.message ?: "Gagal mengirim ulang permintaan."
                    }
                }
            )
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
                if (!uiState.value.isApiKeyConfigured) {
                    showAiKeyGuideFlow.value = true
                    return@launch
                }
                errorMessageFlow.value = null
                isTypingFlow.value = true
                val result = repository.retryLastUserTurn(characterId)
                isTypingFlow.value = false
                result.fold(
                    onSuccess = {
                        if (uiState.value.autoVoiceEnabled) {
                            val latestModelMsg = repository.observeMessages(characterId).first()
                                .lastOrNull { it.role == "model" }
                            val char = uiState.value.character
                            if (latestModelMsg != null) {
                                _events.emit(
                                    ChatEvent.SpeakAutoReply(
                                        messageId = latestModelMsg.id,
                                        content = latestModelMsg.content,
                                        pitch = char?.voicePitch ?: 1.0f,
                                        speed = char?.voiceSpeed ?: 1.0f
                                    )
                                )
                            }
                        }
                    },
                    onFailure = { err ->
                        errorMessageFlow.value = err.message ?: "Gagal meminta balasan baru."
                    }
                )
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
                    _events.emit(ChatEvent.ShowSnackbar("Profil karakter diekspor ke file .velvet."))
                },
                onFailure = { err ->
                    _events.emit(ChatEvent.ShowSnackbar(err.message ?: "Gagal mengekspor file karakter."))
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
                    _events.emit(ChatEvent.ShowSnackbar(err.message ?: "Gagal membagikan file karakter."))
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
