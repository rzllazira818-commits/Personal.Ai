package com.example.data.json

import com.example.data.local.CharacterEntity
import com.example.data.local.CharacterMemoryItemEntity
import com.example.data.local.CharacterMemoryProfileEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.MemoryCategory
import com.example.data.local.MemoryScope
import com.example.data.local.VoicePreset
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

data class ExportedChatMessage(
    val role: String,
    val content: String,
    val timestamp: Long,
    val isGreeting: Boolean
)

data class ExportedMemoryProfile(
    val scope: String,
    val nickname: String = "",
    val age: String = "",
    val gender: String = "",
    val corePersonality: String = "",
    val likes: String = "",
    val dislikes: String = "",
    val identity: String = "",
    val origin: String = "",
    val currentLocation: String = "",
    val communicationStyle: String = "",
    val longTermGoals: String = "",
    val currentConcerns: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

data class ExportedMemoryItem(
    val category: String,
    val content: String,
    val isCore: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

data class ImportedCharacterPayload(
    val name: String,
    val greeting: String,
    val systemPrompt: String,
    val accentColorHex: Long,
    val avatarBase64: String?,
    val voicePreset: String = VoicePreset.MANJA_LEMBUT.name,
    val voicePitch: Float = VoicePreset.MANJA_LEMBUT.defaultPitch,
    val voiceSpeed: Float = VoicePreset.MANJA_LEMBUT.defaultSpeed,
    val voiceStyleDescription: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val chatMessages: List<ExportedChatMessage> = emptyList(),
    val memoryProfiles: List<ExportedMemoryProfile> = emptyList(),
    val memoryItems: List<ExportedMemoryItem> = emptyList()
)

object CharacterJsonCodec {
    private const val SCHEMA_VERSION = 3

    fun toJsonString(
        character: CharacterEntity,
        avatarBase64: String?,
        chatMessages: List<ChatMessageEntity> = emptyList(),
        memoryProfiles: List<CharacterMemoryProfileEntity> = emptyList(),
        memoryItems: List<CharacterMemoryItemEntity> = emptyList()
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
            if (character.creatorId.isNotBlank()) {
                put("creatorId", character.creatorId)
            }
            if (character.creatorName.isNotBlank()) {
                put("creatorName", character.creatorName)
            }
            if (!avatarBase64.isNullOrBlank()) {
                put("avatarBase64", avatarBase64)
            }

            if (chatMessages.isNotEmpty()) {
                val msgArr = JSONArray()
                chatMessages.takeLast(150).forEach { msg ->
                    if (msg.content.isNotBlank()) {
                        msgArr.put(
                            JSONObject().apply {
                                put("role", msg.role)
                                put("content", msg.content)
                                put("timestamp", msg.timestamp)
                                put("isGreeting", msg.isGreeting)
                            }
                        )
                    }
                }
                if (msgArr.length() > 0) {
                    put("chatMessages", msgArr)
                }
            }

            if (memoryProfiles.isNotEmpty()) {
                val profArr = JSONArray()
                memoryProfiles.forEach { prof ->
                    profArr.put(
                        JSONObject().apply {
                            put("scope", prof.scope)
                            put("nickname", prof.nickname)
                            put("age", prof.age)
                            put("gender", prof.gender)
                            put("corePersonality", prof.corePersonality)
                            put("likes", prof.likes)
                            put("dislikes", prof.dislikes)
                            put("identity", prof.identity)
                            put("origin", prof.origin)
                            put("currentLocation", prof.currentLocation)
                            put("communicationStyle", prof.communicationStyle)
                            put("longTermGoals", prof.longTermGoals)
                            put("currentConcerns", prof.currentConcerns)
                            put("updatedAt", prof.updatedAt)
                        }
                    )
                }
                put("memoryProfiles", profArr)
            }

            if (memoryItems.isNotEmpty()) {
                val itemArr = JSONArray()
                memoryItems.forEach { item ->
                    itemArr.put(
                        JSONObject().apply {
                            put("category", item.category)
                            put("content", item.content)
                            put("isCore", item.isCore)
                            put("createdAt", item.createdAt)
                            put("updatedAt", item.updatedAt)
                        }
                    )
                }
                put("memoryItems", itemArr)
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

            val parsedMessages = buildList {
                val arr = obj.optJSONArray("chatMessages") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val m = arr.optJSONObject(i) ?: continue
                    val role = m.optString("role").takeIf { it == "user" || it == "model" } ?: continue
                    val content = m.optString("content").trim()
                    if (content.isEmpty()) continue
                    add(
                        ExportedChatMessage(
                            role = role,
                            content = content,
                            timestamp = m.optLong("timestamp", System.currentTimeMillis()),
                            isGreeting = m.optBoolean("isGreeting", false)
                        )
                    )
                }
            }

            val parsedProfiles = buildList {
                val arr = obj.optJSONArray("memoryProfiles") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val p = arr.optJSONObject(i) ?: continue
                    val scope = p.optString("scope").takeIf {
                        it == MemoryScope.CHARACTER.name || it == MemoryScope.ME.name
                    } ?: continue
                    add(
                        ExportedMemoryProfile(
                            scope = scope,
                            nickname = p.optString("nickname").trim(),
                            age = p.optString("age").trim(),
                            gender = p.optString("gender").trim(),
                            corePersonality = p.optString("corePersonality").trim(),
                            likes = p.optString("likes").trim(),
                            dislikes = p.optString("dislikes").trim(),
                            identity = p.optString("identity").trim(),
                            origin = p.optString("origin").trim(),
                            currentLocation = p.optString("currentLocation").trim(),
                            communicationStyle = p.optString("communicationStyle").trim(),
                            longTermGoals = p.optString("longTermGoals").trim(),
                            currentConcerns = p.optString("currentConcerns").trim(),
                            updatedAt = p.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            val parsedItems = buildList {
                val arr = obj.optJSONArray("memoryItems") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val content = item.optString("content").trim()
                    if (content.isEmpty()) continue
                    val cat = MemoryCategory.fromStored(item.optString("category")).name
                    add(
                        ExportedMemoryItem(
                            category = cat,
                            content = content,
                            isCore = item.optBoolean("isCore", false),
                            createdAt = item.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = item.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            val creatorId = obj.optString("creatorId").trim()
            val creatorName = obj.optString("creatorName").trim().removePrefix("@")

            ImportedCharacterPayload(
                name = name,
                greeting = greeting,
                systemPrompt = systemPrompt,
                accentColorHex = accent,
                avatarBase64 = avatarBase64,
                voicePreset = preset.name,
                voicePitch = pitch,
                voiceSpeed = speed,
                voiceStyleDescription = voiceStyleDescription,
                creatorId = creatorId,
                creatorName = creatorName,
                chatMessages = parsedMessages,
                memoryProfiles = parsedProfiles,
                memoryItems = parsedItems
            )
        }
    }

    fun toProfileEntity(characterId: String, src: ExportedMemoryProfile): CharacterMemoryProfileEntity {
        return CharacterMemoryProfileEntity(
            id = "${characterId}_${src.scope}",
            characterId = characterId,
            scope = src.scope,
            nickname = src.nickname,
            age = src.age,
            gender = src.gender,
            corePersonality = src.corePersonality,
            likes = src.likes,
            dislikes = src.dislikes,
            identity = src.identity,
            origin = src.origin,
            currentLocation = src.currentLocation,
            communicationStyle = src.communicationStyle,
            longTermGoals = src.longTermGoals,
            currentConcerns = src.currentConcerns,
            updatedAt = src.updatedAt
        )
    }

    fun toItemEntity(characterId: String, src: ExportedMemoryItem): CharacterMemoryItemEntity {
        return CharacterMemoryItemEntity(
            id = UUID.randomUUID().toString(),
            characterId = characterId,
            category = src.category,
            content = src.content,
            isCore = src.isCore,
            createdAt = src.createdAt,
            updatedAt = src.updatedAt
        )
    }
}
