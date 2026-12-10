package com.example.data.json

import com.example.data.local.CharacterEntity
import org.json.JSONObject

data class ImportedCharacterPayload(
    val name: String,
    val greeting: String,
    val systemPrompt: String,
    val accentColorHex: Long,
    val avatarBase64: String?
)

object CharacterJsonCodec {
    private const val SCHEMA_VERSION = 1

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

            ImportedCharacterPayload(
                name = name,
                greeting = greeting,
                systemPrompt = systemPrompt,
                accentColorHex = accent,
                avatarBase64 = avatarBase64
            )
        }
    }
}
