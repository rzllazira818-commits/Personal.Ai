package com.example.ui.chat

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.CharacterEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.GachaCardEntity
import com.example.data.preferences.AppSettings
import com.example.data.preferences.DiamondEconomy
import com.example.data.preferences.ReplyStyle
import com.example.data.preferences.SessionEnergyCooldownException
import com.example.data.repository.MissingAiAccessKeyException
import com.example.data.repository.PersonaRepository
import com.example.ui.phone.CharacterPhoneEconomyState
import com.example.ui.phone.VirtualClockHelper
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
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
    val proactiveFollowUpEnabled: Boolean = true,
    val adultModeEnabled: Boolean = false,
    val isOwnerAccount: Boolean = false,
    val sessionEnergyRemaining: Int = DiamondEconomy.MAX_SESSION_ENERGY,
    val energyCooldownUntilMillis: Long = 0L,
    val showEnergyCooldownModal: Boolean = false,
    val cooldownRemainingMillis: Long = 0L,
    val diamondBalance: Int = 0,
    val claimableDailyCount: Int = 0,
    val errorMessage: String? = null,
    val editingMessage: ChatMessageEntity? = null,
    val showDeleteLastConfirm: Boolean = false,
    val showWallpaperSheet: Boolean = false,
    val showAiKeyGuideDialog: Boolean = false,
    val showPhoneUnlockDialog: Boolean = false,
    val pendingMediaRequest: MediaRequestType? = null,
    val mediaHintInput: String = "",
    val virtualClockLabel: String = "",
    val isLeftAlone: Boolean = false,
    val pendingWorkShiftsCount: Int = 0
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

    private val isScreenActiveFlow = MutableStateFlow(false)
    private val consecutiveAutoFollowUpsFlow = MutableStateFlow(0)
    private val showEnergyCooldownModalFlow = MutableStateFlow(false)
    private val cooldownRemainingMillisFlow = MutableStateFlow(0L)
    private val nowTickerFlow = MutableStateFlow(System.currentTimeMillis())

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
        mediaHintInputFlow,
        combine(showEnergyCooldownModalFlow, cooldownRemainingMillisFlow) { showCd, remMs ->
            showCd to remMs
        }
    ) { aiGuide, phoneUnlock, mediaReq, mediaHint, cooldownPair ->
        DialogBundle(aiGuide, phoneUnlock, mediaReq, mediaHint, cooldownPair.first, cooldownPair.second)
    }

    private val phoneClockFlow = combine(
        repository.observeCharacterPhoneEconomy(characterId),
        nowTickerFlow
    ) { economy, nowMs ->
        economy to nowMs
    }

    private val chatDataFlow = combine(
        repository.observeCharacter(characterId),
        repository.observeMessages(characterId),
        repository.observeGachaCards(characterId),
        repository.settingsFlow,
        phoneClockFlow
    ) { character, messages, cards, settings, (economy, nowMs) ->
        ChatDataBundle(character, messages, cards, settings, economy, nowMs)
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
        val virtualNowMs = VirtualClockHelper.computeVirtualNowMs(
            virtualClockOffsetMs = bundle.economy?.virtualClockOffsetMs ?: 0L,
            realNowMs = bundle.nowMs
        )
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
            proactiveFollowUpEnabled = bundle.settings.proactiveFollowUpEnabled,
            adultModeEnabled = bundle.settings.adultModeEnabled,
            isOwnerAccount = bundle.settings.isOwnerAccount,
            sessionEnergyRemaining = bundle.settings.sessionEnergyRemaining,
            energyCooldownUntilMillis = bundle.settings.energyCooldownUntilMillis,
            showEnergyCooldownModal = dialogs.showEnergyCooldownModal,
            cooldownRemainingMillis = dialogs.cooldownRemainingMillis,
            diamondBalance = bundle.settings.diamondBalance,
            claimableDailyCount = bundle.settings.claimableDailyRewardsCount,
            errorMessage = modals[0] as String?,
            editingMessage = modals[1] as ChatMessageEntity?,
            showDeleteLastConfirm = modals[2] as Boolean,
            showWallpaperSheet = modals[3] as Boolean,
            showAiKeyGuideDialog = dialogs.showAiKeyGuide,
            showPhoneUnlockDialog = dialogs.showPhoneUnlock,
            pendingMediaRequest = dialogs.pendingMediaRequest,
            mediaHintInput = dialogs.mediaHint,
            virtualClockLabel = "${VirtualClockHelper.formatTimeHHmm(virtualNowMs)} WIB",
            isLeftAlone = bundle.economy?.isLeftAlone == true,
            pendingWorkShiftsCount = bundle.economy?.consecutiveWorkShiftsWithoutChat ?: 0
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ChatUiState()
    )

    init {
        viewModelScope.launch {
            repository.syncOwnerByAccountIdIfMatched()
            repository.ensureDefaultMemoryProfiles(characterId)
            while (isActive) {
                delay(15_000L)
                nowTickerFlow.value = System.currentTimeMillis()
            }
        }

        // Proactive auto follow-up after 30s of idle time (capped at max 2 consecutive messages)
        viewModelScope.launch {
            combine(
                chatDataFlow,
                inputStateFlow,
                isScreenActiveFlow,
                consecutiveAutoFollowUpsFlow
            ) { bundle, inputBundle, active, consecutiveCount ->
                ProactiveTriggerSnapshot(
                    hasCharacter = bundle.character != null,
                    hasMessages = bundle.messages.isNotEmpty(),
                    proactiveEnabled = bundle.settings.proactiveFollowUpEnabled,
                    cooldownBlocked = bundle.settings.isEnergyCooldownActive,
                    isTyping = inputBundle.isTyping,
                    hasDraftText = inputBundle.input.isNotBlank(),
                    hasPendingImage = !inputBundle.pendingImage.isNullOrBlank(),
                    isScreenActive = active,
                    consecutiveCount = consecutiveCount
                )
            }.collectLatest { snap ->
                val eligible = snap.hasCharacter &&
                    snap.hasMessages &&
                    snap.proactiveEnabled &&
                    !snap.cooldownBlocked &&
                    !snap.isTyping &&
                    !snap.hasDraftText &&
                    !snap.hasPendingImage &&
                    snap.isScreenActive &&
                    snap.consecutiveCount < MAX_CONSECUTIVE_PROACTIVE
                if (!eligible) return@collectLatest

                delay(PROACTIVE_IDLE_DELAY_MS)

                val currentState = uiState.value
                if (!isScreenActiveFlow.value ||
                    isTypingFlow.value ||
                    inputTextFlow.value.isNotBlank() ||
                    !pendingImagePathFlow.value.isNullOrBlank() ||
                    !currentState.proactiveFollowUpEnabled ||
                    consecutiveAutoFollowUpsFlow.value >= MAX_CONSECUTIVE_PROACTIVE
                ) {
                    return@collectLatest
                }

                isTypingFlow.value = true
                generatingMediaLabelFlow.value = null
                val result = repository.continueCharacterReply(
                    characterId = characterId,
                    isAutoProactive = true
                )
                isTypingFlow.value = false
                if (result.isSuccess) {
                    consecutiveAutoFollowUpsFlow.value = consecutiveAutoFollowUpsFlow.value + 1
                    emitAutoVoiceForLatestReply()
                }
            }
        }
    }

    private data class ProactiveTriggerSnapshot(
        val hasCharacter: Boolean,
        val hasMessages: Boolean,
        val proactiveEnabled: Boolean,
        val cooldownBlocked: Boolean,
        val isTyping: Boolean,
        val hasDraftText: Boolean,
        val hasPendingImage: Boolean,
        val isScreenActive: Boolean,
        val consecutiveCount: Int
    )

    private data class ChatDataBundle(
        val character: CharacterEntity?,
        val messages: List<ChatMessageEntity>,
        val cards: List<GachaCardEntity>,
        val settings: AppSettings,
        val economy: CharacterPhoneEconomyState? = null,
        val nowMs: Long = System.currentTimeMillis()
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
        val mediaHint: String,
        val showEnergyCooldownModal: Boolean,
        val cooldownRemainingMillis: Long
    )

    fun setScreenActive(active: Boolean) {
        isScreenActiveFlow.value = active
    }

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

    fun toggleProactiveFollowUp() {
        val next = !uiState.value.proactiveFollowUpEnabled
        viewModelScope.launch {
            repository.saveProactiveFollowUpEnabled(next)
            if (!next) {
                consecutiveAutoFollowUpsFlow.value = 0
            }
            _events.emit(
                ChatEvent.ShowSnackbar(
                    if (next) "Pesan Lanjutan Otomatis diaktifkan" else "Pesan Lanjutan Otomatis dimatikan"
                )
            )
        }
    }

    fun openEnergyCooldownModal() {
        val until = uiState.value.energyCooldownUntilMillis
        val rem = (until - System.currentTimeMillis()).coerceAtLeast(0L)
        cooldownRemainingMillisFlow.value = rem
        showEnergyCooldownModalFlow.value = true
    }

    fun dismissEnergyCooldownModal() {
        showEnergyCooldownModalFlow.value = false
    }

    fun skipEnergyCooldown(onNeedDiamondShop: () -> Unit) {
        viewModelScope.launch {
            repository.skipEnergyCooldownWithDiamonds().fold(
                onSuccess = {
                    showEnergyCooldownModalFlow.value = false
                    _events.emit(
                        ChatEvent.ShowSnackbar(
                            "Jeda energi dilewati! Energi sesi penuh (${DiamondEconomy.MAX_SESSION_ENERGY}/${DiamondEconomy.MAX_SESSION_ENERGY})."
                        )
                    )
                },
                onFailure = { err ->
                    val msg = err.message ?: "Diamond tidak mencukupi."
                    if (msg.contains("Diamond", ignoreCase = true)) {
                        showEnergyCooldownModalFlow.value = false
                        _events.emit(ChatEvent.ShowSnackbar(msg))
                        onNeedDiamondShop()
                    } else {
                        _events.emit(ChatEvent.ShowSnackbar(msg))
                    }
                }
            )
        }
    }

    fun onRewardedAdWatched(earnedAmount: Int = 15) {
        viewModelScope.launch {
            val updated = repository.refillEnergyWithRewardedAd(earnedAmount)
            showEnergyCooldownModalFlow.value = false
            _events.emit(
                ChatEvent.ShowSnackbar(
                    "Iklan selesai ditonton! +$earnedAmount Energi berhasil diisi ulang ($updated/${DiamondEconomy.MAX_SESSION_ENERGY})."
                )
            )
        }
    }

    fun onRewardedAdDismissedOrFailed(reason: String?) {
        viewModelScope.launch {
            if (!reason.isNullOrBlank()) {
                _events.emit(ChatEvent.ShowSnackbar(reason))
            }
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
        viewModelScope.launch {
            val isUnlocked = repository.isCharacterPhoneUnlocked(characterId)
            if (isUnlocked) {
                _events.emit(ChatEvent.NavigateToPhone(characterId))
            } else {
                showPhoneUnlockFlow.value = true
            }
        }
    }

    fun dismissPhoneUnlockDialog() {
        showPhoneUnlockFlow.value = false
    }

    fun confirmOpenCharacterPhone() {
        showPhoneUnlockFlow.value = false
        viewModelScope.launch {
            repository.unlockCharacterPhoneOnce(characterId).fold(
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

        consecutiveAutoFollowUpsFlow.value = 0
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
                    emitAutoVoiceForLatestReply()
                },
                onFailure = { err ->
                    when (err) {
                        is MissingAiAccessKeyException -> showAiKeyGuideFlow.value = true
                        is SessionEnergyCooldownException -> {
                            cooldownRemainingMillisFlow.value = err.remainingMillis
                            showEnergyCooldownModalFlow.value = true
                        }
                        else -> {
                            errorMessageFlow.value = err.message ?: "Gagal mendapatkan balasan dari Gemini."
                        }
                    }
                }
            )
        }
    }

    fun continueLastNarrative() {
        if (isTypingFlow.value) return
        consecutiveAutoFollowUpsFlow.value = 0
        errorMessageFlow.value = null
        isTypingFlow.value = true
        generatingMediaLabelFlow.value = null

        viewModelScope.launch {
            val result = repository.continueCharacterReply(
                characterId = characterId,
                isAutoProactive = false
            )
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
                    emitAutoVoiceForLatestReply()
                },
                onFailure = { err ->
                    when (err) {
                        is SessionEnergyCooldownException -> {
                            cooldownRemainingMillisFlow.value = err.remainingMillis
                            showEnergyCooldownModalFlow.value = true
                        }
                        else -> {
                            errorMessageFlow.value = err.message ?: "Gagal melanjutkan narasi karakter."
                        }
                    }
                }
            )
        }
    }

    fun returnFromWorkAndGreet() {
        if (isTypingFlow.value) return
        consecutiveAutoFollowUpsFlow.value = 0
        errorMessageFlow.value = null
        isTypingFlow.value = true
        generatingMediaLabelFlow.value = null

        viewModelScope.launch {
            val result = repository.returnFromWorkAndContinueReply(characterId)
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
                    emitAutoVoiceForLatestReply()
                },
                onFailure = { err ->
                    when (err) {
                        is SessionEnergyCooldownException -> {
                            cooldownRemainingMillisFlow.value = err.remainingMillis
                            showEnergyCooldownModalFlow.value = true
                        }
                        else -> {
                            errorMessageFlow.value = err.message ?: "Gagal menyambut kepulangan kerja."
                        }
                    }
                }
            )
        }
    }

    fun regenerateLastCharacterReply() {
        if (isTypingFlow.value) return
        if (!uiState.value.isApiKeyConfigured) {
            showAiKeyGuideFlow.value = true
            return
        }
        consecutiveAutoFollowUpsFlow.value = 0
        errorMessageFlow.value = null
        isTypingFlow.value = true
        generatingMediaLabelFlow.value = null

        viewModelScope.launch {
            val result = repository.regenerateLastCharacterReply(characterId)
            isTypingFlow.value = false
            result.fold(
                onSuccess = {
                    emitAutoVoiceForLatestReply()
                },
                onFailure = { err ->
                    when (err) {
                        is MissingAiAccessKeyException -> showAiKeyGuideFlow.value = true
                        is SessionEnergyCooldownException -> {
                            cooldownRemainingMillisFlow.value = err.remainingMillis
                            showEnergyCooldownModalFlow.value = true
                        }
                        else -> {
                            errorMessageFlow.value = err.message ?: "Gagal meregenerasi balasan."
                        }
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
        consecutiveAutoFollowUpsFlow.value = 0
        errorMessageFlow.value = null
        isTypingFlow.value = true
        generatingMediaLabelFlow.value = null

        viewModelScope.launch {
            val result = repository.retryLastUserTurn(characterId)
            isTypingFlow.value = false
            result.fold(
                onSuccess = {
                    emitAutoVoiceForLatestReply()
                },
                onFailure = { err ->
                    when (err) {
                        is MissingAiAccessKeyException -> showAiKeyGuideFlow.value = true
                        is SessionEnergyCooldownException -> {
                            cooldownRemainingMillisFlow.value = err.remainingMillis
                            showEnergyCooldownModalFlow.value = true
                        }
                        else -> {
                            errorMessageFlow.value = err.message ?: "Gagal mengirim ulang permintaan."
                        }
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
                        emitAutoVoiceForLatestReply()
                    },
                    onFailure = { err ->
                        when (err) {
                            is SessionEnergyCooldownException -> {
                                cooldownRemainingMillisFlow.value = err.remainingMillis
                                showEnergyCooldownModalFlow.value = true
                            }
                            else -> {
                                errorMessageFlow.value = err.message ?: "Gagal meminta balasan baru."
                            }
                        }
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
        consecutiveAutoFollowUpsFlow.value = 0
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
                    _events.emit(ChatEvent.ShowSnackbar("Profil & riwayat karakter diekspor ke file .velvet."))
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

    private suspend fun emitAutoVoiceForLatestReply() {
        if (!uiState.value.autoVoiceEnabled) return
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

    class Factory(
        private val repository: PersonaRepository,
        private val characterId: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChatViewModel(repository, characterId) as T
        }
    }

    companion object {
        private const val PROACTIVE_IDLE_DELAY_MS = 30_000L
        private const val MAX_CONSECUTIVE_PROACTIVE = 2
    }
}
