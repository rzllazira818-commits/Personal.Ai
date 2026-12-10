package com.example.data.repository

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.json.AvatarStorageHelper
import com.example.data.json.CharacterJsonCodec
import com.example.data.local.CharacterDao
import com.example.data.local.CharacterEntity
import com.example.data.local.ChatMessageDao
import com.example.data.local.ChatMessageEntity
import com.example.data.preferences.AppSettings
import com.example.data.preferences.SettingsDataStore
import com.example.data.remote.GeminiApiService
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

data class CharacterSummary(
    val character: CharacterEntity,
    val lastMessage: String?,
    val lastMessageRole: String?,
    val messageCount: Int,
    val lastActivityAt: Long
)

class PersonaRepository(
    private val context: Context,
    private val characterDao: CharacterDao,
    private val chatMessageDao: ChatMessageDao,
    private val settingsDataStore: SettingsDataStore,
    private val geminiApiService: GeminiApiService,
    private val avatarStorageHelper: AvatarStorageHelper
) {
    val settingsFlow: Flow<AppSettings> = settingsDataStore.settingsFlow

    val characterSummariesFlow: Flow<List<CharacterSummary>> = combine(
        characterDao.getAllCharacters(),
        chatMessageDao.getAllMessages()
    ) { characters, allMessages ->
        val grouped = allMessages.groupBy { it.characterId }
        characters.map { char ->
            val msgs = grouped[char.id].orEmpty()
            val lastMsg = msgs.lastOrNull()
            CharacterSummary(
                character = char,
                lastMessage = lastMsg?.content ?: char.greeting.takeIf { it.isNotBlank() },
                lastMessageRole = lastMsg?.role,
                messageCount = msgs.size,
                lastActivityAt = lastMsg?.timestamp ?: char.updatedAt
            )
        }.sortedByDescending { it.lastActivityAt }
    }

    fun observeCharacter(characterId: String): Flow<CharacterEntity?> =
        characterDao.getCharacterById(characterId)

    fun observeMessages(characterId: String): Flow<List<ChatMessageEntity>> =
        chatMessageDao.getMessagesForCharacter(characterId)

    suspend fun getCharacterOnce(characterId: String): CharacterEntity? =
        characterDao.getCharacterByIdOnce(characterId)

    suspend fun savePickedAvatar(uri: Uri): String? =
        avatarStorageHelper.saveAvatarFromUri(uri)

    suspend fun saveCharacter(
        existingId: String?,
        name: String,
        avatarPath: String?,
        accentColorHex: Long,
        greeting: String,
        systemPrompt: String
    ): String {
        val now = System.currentTimeMillis()
        val existing = existingId?.let { characterDao.getCharacterByIdOnce(it) }
        val characterId = existing?.id ?: UUID.randomUUID().toString()

        if (existing != null && existing.avatarPath != avatarPath) {
            avatarStorageHelper.deleteAvatarFile(existing.avatarPath)
        }

        val entity = CharacterEntity(
            id = characterId,
            name = name.trim(),
            avatarPath = avatarPath,
            accentColorHex = accentColorHex,
            greeting = greeting.trim(),
            systemPrompt = systemPrompt.trim(),
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        characterDao.upsertCharacter(entity)

        val currentMessages = chatMessageDao.getMessagesForCharacterOnce(characterId)
        if (currentMessages.isEmpty() && entity.greeting.isNotBlank()) {
            chatMessageDao.insertMessage(
                ChatMessageEntity(
                    characterId = characterId,
                    role = "model",
                    content = entity.greeting,
                    timestamp = now,
                    isGreeting = true
                )
            )
        } else if (existing != null && currentMessages.size == 1 && currentMessages.first().isGreeting) {
            val firstMsg = currentMessages.first()
            if (entity.greeting.isNotBlank()) {
                chatMessageDao.updateMessageContent(firstMsg.id, entity.greeting)
            } else {
                chatMessageDao.deleteMessageById(firstMsg.id)
            }
        }

        return characterId
    }

    suspend fun deleteCharacter(characterId: String) {
        val existing = characterDao.getCharacterByIdOnce(characterId)
        avatarStorageHelper.deleteAvatarFile(existing?.avatarPath)
        characterDao.deleteCharacterById(characterId)
    }

    suspend fun sendMessageAndGetReply(
        characterId: String,
        userText: String
    ): Result<Unit> {
        val cleanText = userText.trim()
        if (cleanText.isEmpty()) return Result.success(Unit)

        val character = characterDao.getCharacterByIdOnce(characterId)
            ?: return Result.failure(IllegalStateException("Karakter tidak ditemukan."))
        val settings = settingsDataStore.getSettingsOnce()
        val now = System.currentTimeMillis()

        chatMessageDao.insertMessage(
            ChatMessageEntity(
                characterId = characterId,
                role = "user",
                content = cleanText,
                timestamp = now,
                isGreeting = false
            )
        )
        characterDao.touchCharacter(characterId, now)

        val history = chatMessageDao.getMessagesForCharacterOnce(characterId)
            .map { it.role to it.content }

        val replyResult = geminiApiService.sendConversation(
            apiKey = settings.apiKey,
            model = settings.modelName,
            systemPrompt = character.systemPrompt,
            messages = history,
            temperature = settings.temperature
        )

        return replyResult.fold(
            onSuccess = { replyText ->
                val replyTime = System.currentTimeMillis()
                chatMessageDao.insertMessage(
                    ChatMessageEntity(
                        characterId = characterId,
                        role = "model",
                        content = replyText,
                        timestamp = replyTime,
                        isGreeting = false
                    )
                )
                characterDao.touchCharacter(characterId, replyTime)
                Result.success(Unit)
            },
            onFailure = { err ->
                Result.failure(err)
            }
        )
    }

    suspend fun retryLastUserTurn(characterId: String): Result<Unit> {
        val character = characterDao.getCharacterByIdOnce(characterId)
            ?: return Result.failure(IllegalStateException("Karakter tidak ditemukan."))
        val settings = settingsDataStore.getSettingsOnce()
        val history = chatMessageDao.getMessagesForCharacterOnce(characterId)
            .map { it.role to it.content }
        if (history.isEmpty()) return Result.success(Unit)

        val replyResult = geminiApiService.sendConversation(
            apiKey = settings.apiKey,
            model = settings.modelName,
            systemPrompt = character.systemPrompt,
            messages = history,
            temperature = settings.temperature
        )

        return replyResult.fold(
            onSuccess = { replyText ->
                val replyTime = System.currentTimeMillis()
                chatMessageDao.insertMessage(
                    ChatMessageEntity(
                        characterId = characterId,
                        role = "model",
                        content = replyText,
                        timestamp = replyTime,
                        isGreeting = false
                    )
                )
                characterDao.touchCharacter(characterId, replyTime)
                Result.success(Unit)
            },
            onFailure = { err -> Result.failure(err) }
        )
    }

    suspend fun editLastMessage(characterId: String, messageId: Long, newContent: String) {
        val clean = newContent.trim()
        if (clean.isEmpty()) return
        chatMessageDao.updateMessageContent(messageId, clean)
        characterDao.touchCharacter(characterId, System.currentTimeMillis())
    }

    suspend fun deleteLastMessage(characterId: String, messageId: Long) {
        chatMessageDao.deleteMessageById(messageId)
        characterDao.touchCharacter(characterId, System.currentTimeMillis())
    }

    suspend fun resetConversation(characterId: String) {
        val character = characterDao.getCharacterByIdOnce(characterId) ?: return
        chatMessageDao.deleteAllMessagesForCharacter(characterId)
        val now = System.currentTimeMillis()
        if (character.greeting.isNotBlank()) {
            chatMessageDao.insertMessage(
                ChatMessageEntity(
                    characterId = characterId,
                    role = "model",
                    content = character.greeting,
                    timestamp = now,
                    isGreeting = true
                )
            )
        }
        characterDao.touchCharacter(characterId, now)
    }

    suspend fun saveApiKey(apiKey: String) = settingsDataStore.saveApiKey(apiKey)

    suspend fun clearApiKey() = settingsDataStore.clearApiKey()

    suspend fun saveModelName(modelName: String) = settingsDataStore.saveModelName(modelName)

    suspend fun saveTemperature(temperature: Float) = settingsDataStore.saveTemperature(temperature)

    suspend fun testApiKey(apiKey: String, modelName: String): Result<String> {
        return geminiApiService.verifyApiKey(
            apiKey = apiKey,
            model = modelName
        )
    }

    suspend fun exportCharacterToJson(characterId: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val character = characterDao.getCharacterByIdOnce(characterId)
                ?: throw IllegalStateException("Karakter tidak ditemukan.")
            val avatarBase64 = avatarStorageHelper.encodeAvatarToBase64(character.avatarPath)
            CharacterJsonCodec.toJsonString(character, avatarBase64)
        }
    }

    suspend fun exportCharacterToUri(characterId: String, targetUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            exportCharacterToJson(characterId).mapCatching { jsonString ->
                context.contentResolver.openOutputStream(targetUri)?.use { out ->
                    out.write(jsonString.toByteArray(Charsets.UTF_8))
                } ?: throw IllegalStateException("Tidak dapat menulis file ke tujuan yang dipilih.")
            }
        }

    suspend fun createShareableJsonUri(characterId: String): Result<Pair<Uri, String>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val character = characterDao.getCharacterByIdOnce(characterId)
                    ?: throw IllegalStateException("Karakter tidak ditemukan.")
                val jsonString = exportCharacterToJson(characterId).getOrThrow()
                val exportDir = File(context.cacheDir, "exports").apply {
                    if (!exists()) mkdirs()
                }
                val safeName = character.name
                    .lowercase()
                    .replace(Regex("[^a-z0-9]+"), "_")
                    .trim('_')
                    .ifBlank { "character" }
                val file = File(exportDir, "${safeName}_persona.json")
                file.writeText(jsonString, Charsets.UTF_8)
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                uri to character.name
            }
        }

    suspend fun importCharacterFromUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val jsonText = context.contentResolver.openInputStream(uri)?.use {
                it.bufferedReader(Charsets.UTF_8).readText()
            } ?: throw IllegalStateException("Gagal membaca file JSON.")

            val payload = CharacterJsonCodec.fromJsonString(jsonText).getOrThrow()
            val savedAvatarPath = payload.avatarBase64?.let {
                avatarStorageHelper.saveAvatarFromBase64(it)
            }

            saveCharacter(
                existingId = null,
                name = payload.name,
                avatarPath = savedAvatarPath,
                accentColorHex = payload.accentColorHex,
                greeting = payload.greeting,
                systemPrompt = payload.systemPrompt
            )
        }
    }
}
