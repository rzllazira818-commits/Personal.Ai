package com.example.data.repository

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.json.AvatarStorageHelper
import com.example.data.json.CharacterJsonCodec
import com.example.data.json.VideoClipGenerator
import com.example.data.local.AffinityTier
import com.example.data.local.CharacterDao
import com.example.data.local.CharacterEntity
import com.example.data.local.ChatMessageDao
import com.example.data.local.ChatMessageEntity
import com.example.data.local.GachaCardDao
import com.example.data.local.GachaCardEntity
import com.example.data.local.GachaPoolCardDao
import com.example.data.local.GachaPoolCardEntity
import com.example.data.local.VoicePreset
import com.example.data.preferences.AppSettings
import com.example.data.preferences.DiamondEconomy
import com.example.data.preferences.ReplyStyle
import com.example.data.preferences.SettingsDataStore
import com.example.data.remote.ChatTurnInput
import com.example.data.remote.GeminiApiService
import com.example.ui.phone.CharacterPhoneGenerator
import java.io.File
import java.util.UUID
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

class MissingAiAccessKeyException :
    IllegalStateException("Kode Akses AI Pribadi belum diatur. Ambil kode gratis di Google AI Studio lalu tempel di Pengaturan.")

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
    private val gachaPoolCardDao: GachaPoolCardDao,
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
            val preview = when {
                lastMsg == null -> char.greeting.takeIf { it.isNotBlank() }
                !lastMsg.videoPath.isNullOrBlank() && lastMsg.content.isNotBlank() ->
                    "[Video Pendek] ${lastMsg.content}"
                !lastMsg.videoPath.isNullOrBlank() -> "[Video Pendek Karakter]"
                lastMsg.content.isNotBlank() && !lastMsg.imagePath.isNullOrBlank() ->
                    "[Foto] ${lastMsg.content}"
                !lastMsg.imagePath.isNullOrBlank() -> "[Mengirim Foto / Screenshot]"
                else -> lastMsg.content
            }
            CharacterSummary(
                character = char,
                lastMessage = preview,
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

    val allGachaCardsFlow: Flow<List<GachaCardEntity>> = gachaCardDao.getAllCards()

    val allMessagesFlow: Flow<List<ChatMessageEntity>> = chatMessageDao.getAllMessages()

    fun observeGachaCards(characterId: String): Flow<List<GachaCardEntity>> =
        gachaCardDao.getCardsForCharacter(characterId)

    fun observeGachaPool(characterId: String): Flow<List<GachaPoolCardEntity>> =
        gachaPoolCardDao.getPoolForCharacter(characterId)

    suspend fun getGachaPoolOnce(characterId: String): List<GachaPoolCardEntity> =
        gachaPoolCardDao.getPoolForCharacterOnce(characterId)

    suspend fun getCharacterOnce(characterId: String): CharacterEntity? =
        characterDao.getCharacterByIdOnce(characterId)

    suspend fun savePickedAvatar(uri: Uri): String? =
        avatarStorageHelper.saveAvatarFromUri(uri)

    suspend fun savePickedUserAvatar(uri: Uri): String? =
        avatarStorageHelper.saveUserAvatarFromUri(uri)

    suspend fun savePickedWallpaper(uri: Uri): String? =
        avatarStorageHelper.saveWallpaperFromUri(uri)

    suspend fun saveGachaPoolCardFromUri(uri: Uri): String? =
        avatarStorageHelper.saveGachaPoolCardFromUri(uri)

    suspend fun saveChatImageFromUri(uri: Uri): String? =
        avatarStorageHelper.saveChatImageFromUri(uri)

    suspend fun updateCharacterWallpaper(characterId: String, wallpaperPath: String?) {
        characterDao.updateWallpaper(
            id = characterId,
            wallpaperPath = wallpaperPath,
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun toggleCharacterVisibility(characterId: String, isPublic: Boolean) {
        characterDao.updateVisibility(
            id = characterId,
            isPublic = isPublic,
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun generateCharacterPortrait(
        description: String,
        styleLabel: String
    ): Result<String> {
        val settings = settingsDataStore.getSettingsOnce()
        if (settings.apiKey.isBlank()) {
            return Result.failure(MissingAiAccessKeyException())
        }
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
        systemPrompt: String,
        voicePreset: String = VoicePreset.MANJA_LEMBUT.name,
        voicePitch: Float = VoicePreset.MANJA_LEMBUT.defaultPitch,
        voiceSpeed: Float = VoicePreset.MANJA_LEMBUT.defaultSpeed,
        voiceStyleDescription: String = "",
        isPublic: Boolean? = null,
        gachaPoolCards: List<GachaPoolCardEntity>? = null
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
        val cleanPrompt = systemPrompt.trim()
        val promptUnchanged = existing != null && existing.systemPrompt.trim() == cleanPrompt

        val entity = CharacterEntity(
            id = characterId,
            name = name.trim(),
            avatarPath = avatarPath,
            wallpaperPath = resolvedWallpaper,
            accentColorHex = accentColorHex,
            greeting = greeting.trim(),
            systemPrompt = cleanPrompt,
            voicePreset = voicePreset,
            voicePitch = voicePitch.coerceIn(0.6f, 1.5f),
            voiceSpeed = voiceSpeed.coerceIn(0.65f, 1.45f),
            voiceStyleDescription = voiceStyleDescription.trim(),
            exp = existing?.exp ?: 0,
            level = existing?.level ?: 1,
            gachaTickets = existing?.gachaTickets ?: 3,
            phoneStateJson = if (promptUnchanged) existing?.phoneStateJson else null,
            phoneSummary = if (promptUnchanged) existing?.phoneSummary else null,
            isPublic = isPublic ?: existing?.isPublic ?: false,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        characterDao.upsertCharacter(entity)

        if (gachaPoolCards != null) {
            val previousPool = gachaPoolCardDao.getPoolForCharacterOnce(characterId)
            val newPaths = gachaPoolCards.map { it.imagePath }.toSet()
            previousPool.filter { it.imagePath !in newPaths }.forEach { removed ->
                avatarStorageHelper.deleteManagedFile(removed.imagePath)
            }
            gachaPoolCardDao.deletePoolForCharacter(characterId)
            if (gachaPoolCards.isNotEmpty()) {
                val boundCards = gachaPoolCards.map { card ->
                    card.copy(characterId = characterId)
                }
                gachaPoolCardDao.insertPoolCards(boundCards)
            }
        }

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
        val poolCards = gachaPoolCardDao.getPoolForCharacterOnce(characterId)
        val messages = chatMessageDao.getMessagesForCharacterOnce(characterId)
        avatarStorageHelper.deleteManagedFile(existing?.avatarPath)
        avatarStorageHelper.deleteManagedFile(existing?.wallpaperPath)
        cards.forEach { avatarStorageHelper.deleteManagedFile(it.imagePath) }
        poolCards.forEach { avatarStorageHelper.deleteManagedFile(it.imagePath) }
        messages.forEach {
            avatarStorageHelper.deleteManagedFile(it.imagePath)
            avatarStorageHelper.deleteManagedFile(it.videoPath)
        }
        characterDao.deleteCharacterById(characterId)
    }

    suspend fun sendMessageAndGetReply(
        characterId: String,
        userText: String,
        imagePath: String? = null
    ): Result<SendReplyOutcome> {
        val cleanText = userText.trim()
        val hasImage = !imagePath.isNullOrBlank()
        if (cleanText.isEmpty() && !hasImage) return Result.success(SendReplyOutcome())

        val character = characterDao.getCharacterByIdOnce(characterId)
            ?: return Result.failure(IllegalStateException("Karakter tidak ditemukan."))
        val settings = settingsDataStore.getSettingsOnce()
        if (settings.apiKey.isBlank()) {
            return Result.failure(MissingAiAccessKeyException())
        }
        val now = System.currentTimeMillis()

        chatMessageDao.insertMessage(
            ChatMessageEntity(
                characterId = characterId,
                role = "user",
                content = cleanText,
                imagePath = imagePath,
                timestamp = now,
                isGreeting = false
            )
        )
        settingsDataStore.recordDailyChatMessage()

        val outcome = awardAffinityExp(character, now)

        val rawHistory = chatMessageDao.getMessagesForCharacterOnce(characterId)
        val turnInputs = buildChatTurnInputs(rawHistory)

        val replyResult = geminiApiService.sendConversation(
            apiKey = settings.apiKey,
            model = settings.modelName,
            systemPrompt = character.systemPrompt,
            messages = turnInputs,
            temperature = settings.temperature,
            replyStyle = settings.replyStyle,
            voicePreset = VoicePreset.fromStored(character.voicePreset),
            voiceStyleDescription = character.voiceStyleDescription,
            adultModeEnabled = settings.adultModeEnabled,
            phoneContextSummary = character.phoneSummary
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

    suspend fun requestCharacterPap(
        characterId: String,
        sceneHint: String = ""
    ): Result<SendReplyOutcome> {
        val character = characterDao.getCharacterByIdOnce(characterId)
            ?: return Result.failure(IllegalStateException("Karakter tidak ditemukan."))
        val settings = settingsDataStore.getSettingsOnce()
        if (settings.apiKey.isBlank()) {
            return Result.failure(MissingAiAccessKeyException())
        }

        val spendResult = settingsDataStore.spendDiamonds(
            amount = DiamondEconomy.COST_REQUEST_PAP,
            actionLabel = "Minta Pap / Selfie"
        )
        if (spendResult.isFailure) {
            return Result.failure(spendResult.exceptionOrNull()!!)
        }

        val recentMessages = chatMessageDao.getMessagesForCharacterOnce(characterId)
        val recentContext = recentMessages.takeLast(4).joinToString(" | ") { it.content.take(80) }

        val imageBase64Result = geminiApiService.generateCharacterMediaImage(
            apiKey = settings.apiKey,
            characterName = character.name,
            systemPrompt = character.systemPrompt,
            isVideoFrame = false,
            sceneHint = sceneHint,
            recentChatContext = recentContext
        )

        val base64 = imageBase64Result.getOrElse { err ->
            settingsDataStore.addDiamonds(DiamondEconomy.COST_REQUEST_PAP)
            return Result.failure(err)
        }

        val savedPath = avatarStorageHelper.saveChatImageBase64(base64)
        if (savedPath.isNullOrBlank()) {
            settingsDataStore.addDiamonds(DiamondEconomy.COST_REQUEST_PAP)
            return Result.failure(IllegalStateException("Gagal menyimpan foto Pap karakter."))
        }

        val captionPrompt = buildString {
            append("User baru saja meminta Pap / foto selfie darimu")
            if (sceneHint.isNotBlank()) append(" dengan permintaan: \"$sceneHint\"")
            append(". Kamu baru saja mengirimkan foto selfienya. Tulis 1 aksi pendek dalam *tanda bintang* dan 1 kalimat dialog natural seolah baru mengirim Pap itu.")
        }

        val captionResult = geminiApiService.sendConversation(
            apiKey = settings.apiKey,
            model = settings.modelName,
            systemPrompt = character.systemPrompt,
            messages = listOf(ChatTurnInput(role = "user", text = captionPrompt)),
            temperature = settings.temperature,
            replyStyle = ReplyStyle.SHORT,
            voicePreset = VoicePreset.fromStored(character.voicePreset),
            voiceStyleDescription = character.voiceStyleDescription,
            adultModeEnabled = settings.adultModeEnabled,
            phoneContextSummary = character.phoneSummary
        )

        val caption = captionResult.getOrElse {
            "*Tersenyum tipis ke arah kamera lalu mengirim fotonya.* Nih, pap khusus buat kamu."
        }

        val now = System.currentTimeMillis()
        chatMessageDao.insertMessage(
            ChatMessageEntity(
                characterId = characterId,
                role = "model",
                content = caption,
                imagePath = savedPath,
                timestamp = now,
                isGreeting = false
            )
        )
        val outcome = awardAffinityExp(character, now)
        characterDao.touchCharacter(characterId, now)
        return Result.success(outcome)
    }

    suspend fun requestCharacterShortVideo(
        characterId: String,
        sceneHint: String = ""
    ): Result<SendReplyOutcome> {
        val character = characterDao.getCharacterByIdOnce(characterId)
            ?: return Result.failure(IllegalStateException("Karakter tidak ditemukan."))
        val settings = settingsDataStore.getSettingsOnce()
        if (settings.apiKey.isBlank()) {
            return Result.failure(MissingAiAccessKeyException())
        }

        val spendResult = settingsDataStore.spendDiamonds(
            amount = DiamondEconomy.COST_CREATE_VIDEO,
            actionLabel = "Bikin Video Pendek Karakter"
        )
        if (spendResult.isFailure) {
            return Result.failure(spendResult.exceptionOrNull()!!)
        }

        val recentMessages = chatMessageDao.getMessagesForCharacterOnce(characterId)
        val recentContext = recentMessages.takeLast(4).joinToString(" | ") { it.content.take(80) }

        val frameBase64Result = geminiApiService.generateCharacterMediaImage(
            apiKey = settings.apiKey,
            characterName = character.name,
            systemPrompt = character.systemPrompt,
            isVideoFrame = true,
            sceneHint = sceneHint,
            recentChatContext = recentContext
        )

        val base64 = frameBase64Result.getOrElse { err ->
            settingsDataStore.addDiamonds(DiamondEconomy.COST_CREATE_VIDEO)
            return Result.failure(err)
        }

        val savedThumbPath = avatarStorageHelper.saveChatImageBase64(base64)
        if (savedThumbPath.isNullOrBlank()) {
            settingsDataStore.addDiamonds(DiamondEconomy.COST_CREATE_VIDEO)
            return Result.failure(IllegalStateException("Gagal menyimpan frame video pendek."))
        }

        val videoFile = avatarStorageHelper.createChatVideoFile()
        val videoRenderResult = VideoClipGenerator.createMp4FromImageFile(
            sourceImagePath = savedThumbPath,
            outputVideoFile = videoFile,
            characterName = character.name
        )

        val savedVideoPath = videoRenderResult.getOrElse { err ->
            avatarStorageHelper.deleteManagedFile(savedThumbPath)
            settingsDataStore.addDiamonds(DiamondEconomy.COST_CREATE_VIDEO)
            return Result.failure(err)
        }

        val captionPrompt = buildString {
            append("User baru saja memintamu merekam video pendek berdurasi singkat")
            if (sceneHint.isNotBlank()) append(" bertema: \"$sceneHint\"")
            append(". Kamu baru saja mengirim video itu. Tulis 1 aksi pendek dalam *tanda bintang* dan 1 kalimat dialog manis/natural mengomentari videomu.")
        }

        val captionResult = geminiApiService.sendConversation(
            apiKey = settings.apiKey,
            model = settings.modelName,
            systemPrompt = character.systemPrompt,
            messages = listOf(ChatTurnInput(role = "user", text = captionPrompt)),
            temperature = settings.temperature,
            replyStyle = ReplyStyle.SHORT,
            voicePreset = VoicePreset.fromStored(character.voicePreset),
            voiceStyleDescription = character.voiceStyleDescription,
            adultModeEnabled = settings.adultModeEnabled,
            phoneContextSummary = character.phoneSummary
        )

        val caption = captionResult.getOrElse {
            "*Melambaikan tangan lembut ke kamera sebelum mematikan rekaman.* Ini video pendek khusus buat kamu."
        }

        val now = System.currentTimeMillis()
        chatMessageDao.insertMessage(
            ChatMessageEntity(
                characterId = characterId,
                role = "model",
                content = caption,
                imagePath = savedThumbPath,
                videoPath = savedVideoPath,
                timestamp = now,
                isGreeting = false
            )
        )
        val outcome = awardAffinityExp(character, now)
        characterDao.touchCharacter(characterId, now)
        return Result.success(outcome)
    }

    suspend fun spendDiamondsForCharacterPhone(): Result<Unit> {
        val settings = settingsDataStore.getSettingsOnce()
        if (settings.apiKey.isBlank()) {
            return Result.failure(MissingAiAccessKeyException())
        }
        return settingsDataStore.spendDiamonds(
            amount = DiamondEconomy.COST_OPEN_PHONE,
            actionLabel = "Buka HP Pribadi Karakter"
        ).map { Unit }
    }

    private suspend fun buildChatTurnInputs(history: List<ChatMessageEntity>): List<ChatTurnInput> {
        val imageIdsToEncode = history
            .filter { !it.imagePath.isNullOrBlank() && it.videoPath.isNullOrBlank() }
            .takeLast(3)
            .map { it.id }
            .toSet()

        return history.map { msg ->
            val shouldAttachImage = msg.id in imageIdsToEncode && !msg.imagePath.isNullOrBlank()
            val encodedBase64 = if (shouldAttachImage) {
                avatarStorageHelper.encodeAvatarToBase64(msg.imagePath)
            } else {
                null
            }
            val text = when {
                msg.content.isNotBlank() -> msg.content
                encodedBase64 != null -> ""
                !msg.videoPath.isNullOrBlank() -> "[Mengirim Video Pendek]"
                !msg.imagePath.isNullOrBlank() -> "[Pengguna mengirim foto/screenshot]"
                else -> ""
            }
            ChatTurnInput(
                role = msg.role,
                text = text,
                imageBase64 = encodedBase64,
                mimeType = "image/jpeg"
            )
        }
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
        if (settings.apiKey.isBlank()) {
            return Result.failure(MissingAiAccessKeyException())
        }
        val rawHistory = chatMessageDao.getMessagesForCharacterOnce(characterId)
        if (rawHistory.isEmpty()) return Result.success(Unit)
        val turnInputs = buildChatTurnInputs(rawHistory)

        val replyResult = geminiApiService.sendConversation(
            apiKey = settings.apiKey,
            model = settings.modelName,
            systemPrompt = character.systemPrompt,
            messages = turnInputs,
            temperature = settings.temperature,
            replyStyle = settings.replyStyle,
            voicePreset = VoicePreset.fromStored(character.voicePreset),
            voiceStyleDescription = character.voiceStyleDescription,
            adultModeEnabled = settings.adultModeEnabled,
            phoneContextSummary = character.phoneSummary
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

    suspend fun syncCharacterPhoneWithAi(characterId: String): Result<Unit> {
        val character = characterDao.getCharacterByIdOnce(characterId)
            ?: return Result.failure(IllegalStateException("Karakter tidak ditemukan."))
        val messages = chatMessageDao.getMessagesForCharacterOnce(characterId)
        val unlockedCards = gachaCardDao.getCardsForCharacterOnce(characterId)
        val poolCards = gachaPoolCardDao.getPoolForCharacterOnce(characterId)
        val settings = settingsDataStore.getSettingsOnce()

        val loyaltyProfile = CharacterPhoneGenerator.computeLoyaltyProfile(character, messages)
        val randomThirdParty = CharacterPhoneGenerator.pickRandomThirdParty(character.name)
        val randomVenue = CharacterPhoneGenerator.pickRandomVenue()

        val aiResult = geminiApiService.generateCharacterPhoneJson(
            apiKey = settings.apiKey,
            model = settings.modelName,
            characterName = character.name,
            systemPrompt = character.systemPrompt,
            voicePreset = VoicePreset.fromStored(character.voicePreset),
            level = character.level,
            loyaltyPercent = loyaltyProfile.percent,
            isAbsolutelyLoyal = loyaltyProfile.isAbsolutelyLoyal,
            allowCheatingScenario = loyaltyProfile.allowCheatingScenario,
            randomThirdPartySeed = randomThirdParty,
            randomVenueSeed = randomVenue,
            recentMessages = messages
        )

        return aiResult.fold(
            onSuccess = { rawJson ->
                val parsed = CharacterPhoneGenerator.parseAiPhoneJson(
                    rawJson = rawJson,
                    character = character,
                    unlockedCards = unlockedCards,
                    poolCards = poolCards,
                    loyaltyProfile = loyaltyProfile
                )
                if (parsed != null) {
                    val (_, summary) = parsed
                    characterDao.updatePhoneSyncState(
                        id = characterId,
                        phoneStateJson = rawJson,
                        phoneSummary = summary,
                        updatedAt = System.currentTimeMillis()
                    )
                    Result.success(Unit)
                } else {
                    val fallbackData = CharacterPhoneGenerator.generateDynamicFallback(
                        character = character,
                        messages = messages,
                        unlockedCards = unlockedCards,
                        poolCards = poolCards,
                        loyaltyProfile = loyaltyProfile
                    )
                    val fallbackSummary = CharacterPhoneGenerator.buildSummaryFromPhoneData(fallbackData)
                    characterDao.updatePhoneSyncState(
                        id = characterId,
                        phoneStateJson = null,
                        phoneSummary = fallbackSummary,
                        updatedAt = System.currentTimeMillis()
                    )
                    Result.failure(IllegalStateException("Format JSON HP dari AI kurang lengkap, menampilkan data adaptif lokal."))
                }
            },
            onFailure = { err ->
                if (character.phoneSummary.isNullOrBlank()) {
                    val fallbackData = CharacterPhoneGenerator.generateDynamicFallback(
                        character = character,
                        messages = messages,
                        unlockedCards = unlockedCards,
                        poolCards = poolCards,
                        loyaltyProfile = loyaltyProfile
                    )
                    val fallbackSummary = CharacterPhoneGenerator.buildSummaryFromPhoneData(fallbackData)
                    characterDao.updatePhoneSyncState(
                        id = characterId,
                        phoneStateJson = character.phoneStateJson,
                        phoneSummary = fallbackSummary,
                        updatedAt = System.currentTimeMillis()
                    )
                }
                Result.failure(err)
            }
        )
    }

    suspend fun rollGachaCard(characterId: String): Result<GachaCardEntity> {
        val character = characterDao.getCharacterByIdOnce(characterId)
            ?: return Result.failure(IllegalStateException("Karakter tidak ditemukan."))

        val poolCards = gachaPoolCardDao.getPoolForCharacterOnce(characterId)
        if (poolCards.size < AffinityTier.MIN_GACHA_POOL_SIZE) {
            return Result.failure(
                IllegalStateException(
                    "Minimal ${AffinityTier.MIN_GACHA_POOL_SIZE} gambar kartu eksklusif diperlukan agar Gacha aktif " +
                        "(saat ini baru ${poolCards.size}/${AffinityTier.MIN_GACHA_POOL_SIZE}). Tambahkan di Edit Karakter."
                )
            )
        }

        val spendResult = settingsDataStore.spendDiamonds(
            amount = DiamondEconomy.COST_GACHA_PULL,
            actionLabel = "Tarik Gacha Kartu 1x"
        )
        if (spendResult.isFailure) {
            return Result.failure(spendResult.exceptionOrNull()!!)
        }

        return try {
            val roll = Random.nextInt(100)
            val rolledRarity = when {
                roll < 8 -> "SSR"
                roll < 35 -> "SR"
                else -> "R"
            }

            val matchingPool = poolCards.filter { it.rarity == rolledRarity }
            val chosenPoolCard = (matchingPool.ifEmpty { poolCards }).random()
            val effectiveRarity = chosenPoolCard.rarity.takeIf { it in setOf("R", "SR", "SSR") } ?: rolledRarity
            val (defaultTitle, _, flavor) = pickCardMetadata(character.name, effectiveRarity)
            val cardTitle = chosenPoolCard.title.takeIf {
                it.isNotBlank() && it != "Kartu Eksklusif"
            } ?: defaultTitle

            val copiedPath = avatarStorageHelper.copyPoolCardToUnlockedCollection(chosenPoolCard.imagePath)
                ?: chosenPoolCard.imagePath

            val card = GachaCardEntity(
                id = UUID.randomUUID().toString(),
                characterId = characterId,
                title = cardTitle,
                rarity = effectiveRarity,
                description = flavor,
                imagePath = copiedPath,
                obtainedAt = System.currentTimeMillis()
            )
            gachaCardDao.insertCard(card)
            characterDao.touchCharacter(characterId, System.currentTimeMillis())
            Result.success(card)
        } catch (t: Throwable) {
            settingsDataStore.addDiamonds(DiamondEconomy.COST_GACHA_PULL)
            Result.failure(t)
        }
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
        val target = chatMessageDao.getMessageByIdOnce(messageId)
        avatarStorageHelper.deleteManagedFile(target?.imagePath)
        avatarStorageHelper.deleteManagedFile(target?.videoPath)
        chatMessageDao.deleteMessageById(messageId)
        characterDao.touchCharacter(characterId, System.currentTimeMillis())
    }

    suspend fun resetConversation(characterId: String) {
        val character = characterDao.getCharacterByIdOnce(characterId) ?: return
        val messages = chatMessageDao.getMessagesForCharacterOnce(characterId)
        messages.forEach {
            avatarStorageHelper.deleteManagedFile(it.imagePath)
            avatarStorageHelper.deleteManagedFile(it.videoPath)
        }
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
        characterDao.updatePhoneSyncState(characterId, null, null, now)
    }

    suspend fun saveApiKey(apiKey: String) = settingsDataStore.saveApiKey(apiKey)

    suspend fun clearApiKey() = settingsDataStore.clearApiKey()

    suspend fun saveModelName(modelName: String) = settingsDataStore.saveModelName(modelName)

    suspend fun saveTemperature(temperature: Float) = settingsDataStore.saveTemperature(temperature)

    suspend fun saveReplyStyle(style: ReplyStyle) = settingsDataStore.saveReplyStyle(style)

    suspend fun saveAutoVoiceEnabled(enabled: Boolean) =
        settingsDataStore.saveAutoVoiceEnabled(enabled)

    suspend fun ensureUserAccountId() = settingsDataStore.ensureUserAccountId()

    suspend fun saveUserProfile(name: String, bio: String, avatarPath: String?) {
        val oldPath = settingsDataStore.getSettingsOnce().userAvatarPath
        if (!oldPath.isNullOrBlank() && oldPath != avatarPath) {
            avatarStorageHelper.deleteManagedFile(oldPath)
        }
        settingsDataStore.saveUserProfile(name, bio, avatarPath)
    }

    suspend fun setAgeVerified18Plus(verified: Boolean) =
        settingsDataStore.setAgeVerified18Plus(verified)

    suspend fun expireAdultModeIfNeeded() =
        settingsDataStore.expireAdultModeIfNeeded()

    suspend fun setAdultModeEnabled(enabled: Boolean) =
        settingsDataStore.setAdultModeEnabled(enabled)

    suspend fun unlockAdultMode30DaysWithDiamonds(): Result<Long> =
        settingsDataStore.unlockAdultMode30DaysWithDiamonds()

    suspend fun activateOwnerVipPermanent() =
        settingsDataStore.activateOwnerVipPermanent()

    suspend fun claimDailyLoginMission(): Result<Int> =
        settingsDataStore.claimDailyLoginMission()

    suspend fun claimDailyChatMission(): Result<Int> =
        settingsDataStore.claimDailyChatMission()

    suspend fun claimDailyExportMission(): Result<Int> =
        settingsDataStore.claimDailyExportMission()

    suspend fun redeemDiamondCode(code: String): Result<Int> =
        settingsDataStore.redeemDiamondCode(code)

    suspend fun testApiKey(apiKey: String, modelName: String): Result<String> {
        return geminiApiService.verifyApiKey(
            apiKey = apiKey,
            model = modelName
        )
    }

    suspend fun verifyAdultIdPhotoWithVision(uri: Uri): Result<Boolean> {
        val settings = settingsDataStore.getSettingsOnce()
        if (settings.apiKey.isBlank()) {
            return Result.failure(MissingAiAccessKeyException())
        }
        val savedPath = avatarStorageHelper.saveChatImageFromUri(uri)
            ?: return Result.failure(IllegalStateException("Gagal membaca foto ID dari galeri."))
        return try {
            val base64 = avatarStorageHelper.encodeAvatarToBase64(savedPath)
                ?: return Result.failure(IllegalStateException("Gagal memproses foto ID."))
            val currentYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
            geminiApiService.verifyAdultIdBirthDateWithVision(
                apiKey = settings.apiKey,
                model = settings.modelName,
                imageBase64 = base64,
                currentYear = currentYear
            )
        } finally {
            avatarStorageHelper.deleteManagedFile(savedPath)
        }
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
                settingsDataStore.recordCharacterExport()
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
                val file = File(exportDir, "${safeName}.velvet")
                file.writeText(jsonString, Charsets.UTF_8)
                settingsDataStore.recordCharacterExport()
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
            } ?: throw IllegalStateException("Gagal membaca file karakter (.velvet / .json).")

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
                systemPrompt = payload.systemPrompt,
                voicePreset = payload.voicePreset,
                voicePitch = payload.voicePitch,
                voiceSpeed = payload.voiceSpeed,
                voiceStyleDescription = payload.voiceStyleDescription
            )
        }
    }
}
