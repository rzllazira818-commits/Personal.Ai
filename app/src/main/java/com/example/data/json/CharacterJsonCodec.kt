package com.example.data.json

import com.example.data.local.CharacterEntity
import com.example.data.local.VoicePreset
import org.json.JSONObject

data class ImportedCharacterPayload(
    val name: String,
    val greeting: String,
    val systemPrompt: String,
    val accentColorHex: Long,
    val avatarBase64: String?,
    val voicePreset: String = VoicePreset.MANJA_LEMBUT.name,
    val voicePitch: Float = VoicePreset.MANJA_LEMBUT.defaultPitch,
    val voiceSpeed: Float = VoicePreset.MANJA_LEMBUT.defaultSpeed,
    val voiceStyleDescription: String = ""
)

object CharacterJsonCodec {
    private const val SCHEMA_VERSION = 2

    fun toJsonString(
        character: CharacterEntity,
        avatarBase64: String?
    ): String {
        val obj = JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("app", "VelvetChat")
            put("name", character.name)
            put("greeting", character.greeting)
            put("systemPrompt", character.systemPrompt)
            put("accentColorHex", character.accentColorHex)
            put("voicePreset", character.voicePreset)
            put("voicePitch", character.voicePitch.toDouble())
            put("voiceSpeed", character.voiceSpeed.toDouble())
            put("voiceStyleDescription", character.voiceStyleDescription)
            if (!avatarBase64.isNullOrBlank()) {
                put("avatarBase64", avatarBase64)
            }
        }
        return obj.toString(2)
    }

    fun fromJsonString(jsonText: String): Result<ImportedCharacterPayload> {
        return runCatching {
            val obj = JSONObject(jsonText.trim())
            val name = obj.optString("name").trim()
            require(name.isNotEmpty()) { "Field 'name' wajib diisi di file JSON karakter." }

            val greeting = obj.optString("greeting").ifBlank {
                obj.optString("first_mes")
            }.trim()

            val systemPrompt = obj.optString("systemPrompt").ifBlank {
                obj.optString("system_prompt").ifBlank {
                    obj.optString("personality")
                }
            }.trim()

            val accent = if (obj.has("accentColorHex")) {
                obj.optLong("accentColorHex", 0xFF38BDF8L)
            } else {
                0xFF38BDF8L
            }

            val avatarBase64 = obj.optString("avatarBase64").takeIf { it.isNotBlank() }
            val preset = VoicePreset.fromStored(obj.optString("voicePreset"))
            val pitch = if (obj.has("voicePitch")) {
                obj.optDouble("voicePitch", preset.defaultPitch.toDouble()).toFloat()
            } else {
                preset.defaultPitch
            }
            val speed = if (obj.has("voiceSpeed")) {
                obj.optDouble("voiceSpeed", preset.defaultSpeed.toDouble()).toFloat()
            } else {
                preset.defaultSpeed
            }
            val voiceStyleDescription = obj.optString("voiceStyleDescription").trim()

            ImportedCharacterPayload(
                name = name,
                greeting = greeting,
                systemPrompt = systemPrompt,
                accentColorHex = accent,
                avatarBase64 = avatarBase64,
                voicePreset = preset.name,
                voicePitch = pitch,
                voiceSpeed = speed,
                voiceStyleDescription = voiceStyleDescription
            )
        }
    }
}
