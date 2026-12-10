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

    fun toggleSpeak(
        messageId: Long,
        rawContent: String,
        pitch: Float = 1.0f,
        speed: Float = 1.0f
    ) {
        if (_speakingMessageId.value == messageId) {
            stop()
            return
        }
        speakDialogue(messageId, rawContent, pitch, speed)
    }

    fun speakDialogue(
        messageId: Long,
        rawContent: String,
        pitch: Float = 1.0f,
        speed: Float = 1.0f
    ) {
        val dialogue = ChatTextFormatter.extractDialogueOnlyForVoice(rawContent)
        if (dialogue.isBlank() || !isReady) return
        _speakingMessageId.value = messageId
        tts?.setPitch(pitch.coerceIn(0.5f, 1.8f))
        tts?.setSpeechRate(speed.coerceIn(0.5f, 1.6f))
        tts?.speak(
            dialogue,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "velvet_msg_$messageId"
        )
    }

    fun previewVoice(
        pitch: Float,
        speed: Float,
        sampleText: String = "Halo, senang bisa mengobrol denganmu malam ini."
    ) {
        if (!isReady) return
        if (_speakingMessageId.value == PREVIEW_UTTERANCE_ID) {
            stop()
            return
        }
        _speakingMessageId.value = PREVIEW_UTTERANCE_ID
        tts?.setPitch(pitch.coerceIn(0.5f, 1.8f))
        tts?.setSpeechRate(speed.coerceIn(0.5f, 1.6f))
        tts?.speak(
            sampleText,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "velvet_preview"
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

    companion object {
        const val PREVIEW_UTTERANCE_ID = -999L
    }
}
