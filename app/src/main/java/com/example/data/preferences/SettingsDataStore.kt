package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "persona_ai_settings"
)

enum class ReplyStyle(
    val label: String,
    val subtitle: String
) {
    SHORT(
        label = "Singkat / Chat Santai",
        subtitle = "Maksimal 1–2 kalimat dialog + 1 aksi pendek seperti chat WhatsApp alami"
    ),
    MEDIUM(
        label = "Sedang",
        subtitle = "2–4 kalimat dialog ekspresif disertai 1–2 aksi singkat"
    ),
    LONG(
        label = "Panjang / Roleplay",
        subtitle = "Narasi roleplay lebih kaya dan mendalam"
    );

    companion object {
        fun fromStored(value: String?): ReplyStyle {
            return entries.firstOrNull { it.name == value } ?: SHORT
        }
    }
}

data class AppSettings(
    val apiKey: String = "",
    val modelName: String = DEFAULT_MODEL,
    val temperature: Float = DEFAULT_TEMPERATURE,
    val replyStyle: ReplyStyle = ReplyStyle.SHORT,
    val autoVoiceEnabled: Boolean = false
) {
    companion object {
        const val MODEL_FLASH_LITE = "gemini-3.5-flash-lite"
        const val DEFAULT_MODEL = MODEL_FLASH_LITE
        const val DEFAULT_TEMPERATURE = 0.8f
        val AVAILABLE_MODELS = listOf(MODEL_FLASH_LITE)
    }
}

class SettingsDataStore(private val context: Context) {
    private val keyApiKey = stringPreferencesKey("gemini_api_key")
    private val keyModelName = stringPreferencesKey("gemini_model_name")
    private val keyTemperature = floatPreferencesKey("gemini_temperature")
    private val keyReplyStyle = stringPreferencesKey("reply_style")
    private val keyAutoVoice = booleanPreferencesKey("auto_voice_enabled")

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val storedModel = prefs[keyModelName]
        val validModel = if (storedModel in AppSettings.AVAILABLE_MODELS) {
            storedModel!!
        } else {
            AppSettings.DEFAULT_MODEL
        }
        AppSettings(
            apiKey = prefs[keyApiKey].orEmpty(),
            modelName = validModel,
            temperature = prefs[keyTemperature] ?: AppSettings.DEFAULT_TEMPERATURE,
            replyStyle = ReplyStyle.fromStored(prefs[keyReplyStyle]),
            autoVoiceEnabled = prefs[keyAutoVoice] ?: false
        )
    }

    suspend fun getSettingsOnce(): AppSettings = settingsFlow.first()

    suspend fun saveApiKey(apiKey: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[keyApiKey] = apiKey.trim()
        }
    }

    suspend fun saveModelName(modelName: String) {
        val cleanModel = if (modelName in AppSettings.AVAILABLE_MODELS) {
            modelName
        } else {
            AppSettings.DEFAULT_MODEL
        }
        context.settingsDataStore.edit { prefs ->
            prefs[keyModelName] = cleanModel
        }
    }

    suspend fun saveTemperature(temperature: Float) {
        context.settingsDataStore.edit { prefs ->
            prefs[keyTemperature] = temperature.coerceIn(0f, 2f)
        }
    }

    suspend fun saveReplyStyle(style: ReplyStyle) {
        context.settingsDataStore.edit { prefs ->
            prefs[keyReplyStyle] = style.name
        }
    }

    suspend fun saveAutoVoiceEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[keyAutoVoice] = enabled
        }
    }

    suspend fun clearApiKey() {
        context.settingsDataStore.edit { prefs ->
            prefs.remove(keyApiKey)
        }
    }
}
