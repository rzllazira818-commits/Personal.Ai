package com.example.data.repository

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.json.AvatarStorageHelper
import com.example.data.json.CharacterJsonCodec
import com.example.data.local.AffinityTier
import com.example.data.local.CharacterDao
import com.example.data.local.CharacterEntity
import com.example.data.local.ChatMessageDao
import com.example.data.local.ChatMessageEntity
import com.example.data.local.GachaCardDao
import com.example.data.local.GachaCardEntity
import com.example.data.preferences.AppSettings
import com.example.data.preferences.ReplyStyle
import com.example.data.preferences.SettingsDataStore
import com.example.data.remote.GeminiApiService
import java.io.File
import java.util.UUID
import kotlin.random.Random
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

data class SendReplyOutcome(
    val leveledUpTo: Int? = null,
    val ticketsEarned: Int = 0
)

class PersonaRepository(
    private val context: Context,
    private val characterDao: CharacterDao,
    private val chatMessageDao: ChatMessageDao,
    private val gachaCardDao: GachaCardDao,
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

    fun observeGachaCards(characterId: String): Flow<List<GachaCardEntity>> =
        gachaCardDao.getCardsForCharacter(characterId)

    suspend fun getCharacterOnce(characterId: String): CharacterEntity? =
        characterDao.getCharacterByIdOnce(characterId)

    suspend fun savePickedAvatar(uri: Uri): String? =
        avatarStorageHelper.saveAvatarFromUri(uri)

    suspend fun savePickedWallpaper(uri: Uri): String? =
        avatarStorageHelper.saveWallpaperFromUri(uri)

    suspend fun updateCharacterWallpaper(characterId: String, wallpaperPath: String?) {
        characterDao.updateWallpaper(
            id = characterId,
            wallpaperPath = wallpaperPath,
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun generateCharacterPortrait(
        description: String,
        styleLabel: String
    ): Result<String> {
        val settings = settingsDataStore.getSettingsOnce()
        val base64Result = geminiApiService.generatePortraitImage(
            apiKey = settings.apiKey,
            description = description,
            styleLabel = styleLabel
        )
        return base64Result.mapCatching { base64 ->
            avatarStorageHelper.saveGeneratedPortraitBase64(base64)
                ?: throw IllegalStateException("Gagal menyimpan file gambar hasil AI.")
        }
    }

    suspend fun saveCharacter(
        existingId: String?,
        name: String,
        avatarPath: String?,
        wallpaperPath: String? = null,
        accentColorHex: Long,
        greeting: String,
        systemPrompt: String
    ): String {
        val now = System.currentTimeMillis()
        val existing = existingId?.let { characterDao.getCharacterByIdOnce(it) }
        val characterId = existing?.id ?: UUID.randomUUID().toString()

        if (existing != null && existing.avatarPath != avatarPath &&
            existing.avatarPath != existing.wallpaperPath
        ) {
            avatarStorageHelper.deleteAvatarFile(existing.avatarPath)
        }

        val resolvedWallpaper = wallpaperPath ?: existing?.wallpaperPath ?: avatarPath

        val entity = CharacterEntity(
            id = characterId,
            name = name.trim(),
            avatarPath = avatarPath,
            wallpaperPath = resolvedWallpaper,
            accentColorHex = accentColorHex,
            greeting = greeting.trim(),
            systemPrompt = systemPrompt.trim(),
            exp = existing?.exp ?: 0,
            level = existing?.level ?: 1,
            gachaTickets = existing?.gachaTickets ?: 3,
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
        val cards = gachaCardDao.getCardsForCharacterOnce(characterId)
        avatarStorageHelper.deleteManagedFile(existing?.avatarPath)
        avatarStorageHelper.deleteManagedFile(existing?.wallpaperPath)
        cards.forEach { avatarStorageHelper.deleteManagedFile(it.imagePath) }
        characterDao.deleteCharacterById(characterId)
    }

    suspend fun sendMessageAndGetReply(
        characterId: String,
        userText: String
    ): Result<SendReplyOutcome> {
        val cleanText = userText.trim()
        if (cleanText.isEmpty()) return Result.success(SendReplyOutcome())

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

        val outcome = awardAffinityExp(character, now)

        val history = chatMessageDao.getMessagesForCharacterOnce(characterId)
            .map { it.role to it.content }

        val replyResult = geminiApiService.sendConversation(
            apiKey = settings.apiKey,
            model = settings.modelName,
            systemPrompt = character.systemPrompt,
            messages = history,
            temperature = settings.temperature,
            replyStyle = settings.replyStyle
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
                Result.success(outcome)
            },
            onFailure = { err ->
                Result.failure(err)
            }
        )
    }

    private suspend fun awardAffinityExp(
        character: CharacterEntity,
        now: Long
    ): SendReplyOutcome {
        val maxExp = (AffinityTier.MAX_LEVEL - 1) * AffinityTier.EXP_PER_LEVEL
        val newExp = (character.exp + AffinityTier.EXP_PER_MESSAGE).coerceAtMost(maxExp)
        val oldLevel = character.level.coerceIn(1, AffinityTier.MAX_LEVEL)
        val newLevel = AffinityTier.calculateLevel(newExp)
        val gainedLevels = (newLevel - oldLevel).coerceAtLeast(0)
        val newTickets = character.gachaTickets + gainedLevels

        characterDao.updateAffinityAndTickets(
            id = character.id,
            exp = newExp,
            level = newLevel,
            gachaTickets = newTickets,
            updatedAt = now
        )

        return SendReplyOutcome(
            leveledUpTo = if (gainedLevels > 0) newLevel else null,
            ticketsEarned = gainedLevels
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
            temperature = settings.temperature,
            replyStyle = settings.replyStyle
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

    suspend fun rollGachaCard(characterId: String): Result<GachaCardEntity> {
        val character = characterDao.getCharacterByIdOnce(characterId)
            ?: return Result.failure(IllegalStateException("Karakter tidak ditemukan."))

        if (character.gachaTickets <= 0) {
            return Result.failure(
                IllegalStateException("Tiket Gacha habis. Kirim pesan di chat untuk menaikkan level dan mendapat tiket baru!")
            )
        }

        val now = System.currentTimeMillis()
        characterDao.updateAffinityAndTickets(
            id = character.id,
            exp = character.exp,
            level = character.level,
            gachaTickets = character.gachaTickets - 1,
            updatedAt = now
        )

        val roll = Random.nextInt(100)
        val rarity = when {
            roll < 8 -> "SSR"
            roll < 35 -> "SR"
            else -> "R"
        }

        val (title, sceneDesc, flavor) = pickCardMetadata(character.name, rarity)
        val settings = settingsDataStore.getSettingsOnce()

        var savedCardImage: String? = null
        if (settings.apiKey.isNotBlank()) {
            val promptDesc = "${character.name}, ${character.systemPrompt.take(180)}. Scene: $sceneDesc"
            val style = when (rarity) {
                "SSR" -> "Semi-Realistis"
                "SR" -> "Anime Ilustrasi"
                else -> "Anime Ilustrasi"
            }
            val aiImg = geminiApiService.generatePortraitImage(
                apiKey = settings.apiKey,
                description = promptDesc,
                styleLabel = style
            ).getOrNull()

            if (!aiImg.isNullOrBlank()) {
                savedCardImage = avatarStorageHelper.saveGachaCardImageBase64(aiImg)
            }
        }

        val finalImagePath = savedCardImage ?: character.avatarPath ?: character.wallpaperPath

        val card = GachaCardEntity(
            id = UUID.randomUUID().toString(),
            characterId = characterId,
            title = title,
            rarity = rarity,
            description = flavor,
            imagePath = finalImagePath,
            obtainedAt = System.currentTimeMillis()
        )
        gachaCardDao.insertCard(card)
        return Result.success(card)
    }

    private fun pickCardMetadata(name: String, rarity: String): Triple<String, String, String> {
        return when (rarity) {
            "SSR" -> listOf(
                Triple(
                    "Takdir Bintang Stellar",
                    "dressed in celestial evening attire under glowing aurora and stardust, dramatic golden rim lighting",
                    "\"Di antara jutaan bintang malam ini, hanya tatapanmu yang selalu kutemukan.\""
                ),
                Triple(
                    "Mahkota Cahaya Abadi",
                    "royal dark cyber-fantasy coat with radiant rose-gold particles, confident warm gaze",
                    "\"Apapun yang terjadi nanti, $name akan selalu berdiri di sisimu.\""
                )
            ).random()
            "SR" -> listOf(
                Triple(
                    "Sorot Neon Tengah Malam",
                    "leaning by a rain-streaked glass window with cyan and violet city neon reflections",
                    "\"Kota ini terlalu berisik, tapi bersamamu semuanya terasa tenang.\""
                ),
                Triple(
                    "Gema Senja di Balkon",
                    "warm twilight golden hour breeze on a rooftop balcony, soft gentle smile",
                    "\"Momen seperti ini yang diam-diam selalu kutunggu.\""
                )
            ).random()
            else -> listOf(
                Triple(
                    "Sapaan Pagi Hangat",
                    "casual stylish dark-toned outfit in a cozy moody cafe with warm coffee steam",
                    "\"Sudah sarapan? Jangan lupa cerita rencanamu hari ini ke $name.\""
                ),
                Triple(
                    "Jeda Santai",
                    "relaxed evening indoor ambient lighting, calm thoughtful expression",
                    "\"Istirahat sebentar yuk, biar aku temani ngobrol.\""
                ),
                Triple(
                    "Langkah Pertama",
                    "sleek modern streetwear portrait with soft cyan backlight",
                    "\"Awal yang baik untuk cerita panjang kita.\""
                )
            ).random()
        }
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

    suspend fun saveReplyStyle(style: ReplyStyle) = settingsDataStore.saveReplyStyle(style)

    suspend fun saveAutoVoiceEnabled(enabled: Boolean) =
        settingsDataStore.saveAutoVoiceEnabled(enabled)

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
                wallpaperPath = savedAvatarPath,
                accentColorHex = payload.accentColorHex,
                greeting = payload.greeting,
                systemPrompt = payload.systemPrompt
            )
        }
    }
}
