package com.example.ui.chat

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class VoiceTtsManager(context: Context) {
    private val _speakingMessageId = MutableStateFlow<Long?>(null)
    val speakingMessageId: StateFlow<Long?> = _speakingMessageId.asStateFlow()

    private var tts: TextToSpeech? = null
    private var isReady = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val idLocale = Locale("id", "ID")
                val res = tts?.setLanguage(idLocale)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.setLanguage(Locale.getDefault())
                }
                tts?.setSpeechRate(1.0f)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        _speakingMessageId.value = null
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _speakingMessageId.value = null
                    }
                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _speakingMessageId.value = null
                    }
                })
                isReady = true
            }
        }
    }

    fun toggleSpeak(messageId: Long, rawContent: String) {
        if (_speakingMessageId.value == messageId) {
            stop()
            return
        }
        speakDialogue(messageId, rawContent)
    }

    fun speakDialogue(messageId: Long, rawContent: String) {
        val dialogue = ChatTextFormatter.extractDialogueOnlyForVoice(rawContent)
        if (dialogue.isBlank() || !isReady) return
        _speakingMessageId.value = messageId
        tts?.speak(
            dialogue,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "velvet_msg_$messageId"
        )
    }

    fun stop() {
        _speakingMessageId.value = null
        tts?.stop()
    }

    fun release() {
        _speakingMessageId.value = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        isReady = false
    }
}
