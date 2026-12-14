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
import com.example.data.local.CharacterMemoryDao
import com.example.data.local.CharacterMemoryItemEntity
import com.example.data.local.CharacterMemoryProfileEntity
import com.example.data.local.CharacterPhoneEconomyDao
import com.example.data.local.CharacterPhoneEconomyEntity
import com.example.data.local.ChatMessageDao
import com.example.data.local.ChatMessageEntity
import com.example.data.local.GachaCardDao
import com.example.data.local.GachaCardEntity
import com.example.data.local.GachaPoolCardDao
import com.example.data.local.GachaPoolCardEntity
import com.example.data.local.GiftCodeDao
import com.example.data.local.GiftCodeEntity
import com.example.data.local.MemoryCategory
import com.example.data.local.MemoryScope
import com.example.data.local.VoicePreset
import com.example.data.local.AppDatabase
import com.example.data.local.CharacterGender
import com.example.data.memory.MemoryExtractor
import com.example.data.preferences.AppSettings
import com.example.data.preferences.DiamondEconomy
import com.example.data.preferences.ReplyStyle
import com.example.data.preferences.SaldoSyncCalculator
import com.example.data.preferences.SettingsDataStore
import com.example.auth.GoogleAccountProfile
import com.example.data.remote.BackendApiException
import com.example.data.remote.ChatTurnInput
import com.example.data.remote.GeminiApiService
import com.example.data.remote.SupabaseAuthSession
import com.example.data.remote.SupabaseCharacterRecord
import com.example.data.remote.SupabasePlayerProfile
import com.example.data.remote.VelvetBackendApi
import com.example.ui.phone.BankLoanRecord
import com.example.ui.phone.CharacterPhoneEconomyEngine
import com.example.ui.phone.CharacterPhoneEconomyState
import com.example.ui.phone.CharacterPhoneGenerator
import com.example.ui.phone.ChatPhoneBridgeHelper
import com.example.ui.phone.EconomyTransactionItem
import com.example.ui.phone.InventoryGiftItem
import com.example.ui.phone.JointTransferAction
import com.example.ui.phone.LeftAloneDetector
import com.example.ui.phone.LoyaltyTierPolicy
import com.example.ui.phone.PhoneAppointmentItem
import com.example.ui.phone.PhoneAppointmentStorage
import com.example.ui.phone.PhoneLoyaltyAction
import com.example.ui.phone.PhoneSyncEligibility
import com.example.ui.phone.PhoneSyncPolicy
import com.example.ui.phone.ShopItemCategory
import com.example.ui.phone.VirtualClockHelper
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock


class MissingAiAccessKeyException :
    IllegalStateException("Kode Akses AI Pribadi belum diatur. Ambil kode gratis di Google AI Studio lalu tempel di Pengaturan.")

class PhoneSyncRequiresDiamondsException(
    val eligibility: PhoneSyncEligibility
) : IllegalStateException(eligibility.reasonMessage)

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

data class AccountSyncSummary(
    val accountId: String,
    val username: String?,
    val displayName: String,
    val email: String?,
    val balance: Int
)

class PersonaRepository(
    private val context: Context,
    private val characterDao: CharacterDao,
    private val chatMessageDao: ChatMessageDao,
    private val gachaCardDao: GachaCardDao,
    private val gachaPoolCardDao: GachaPoolCardDao,
    private val characterMemoryDao: CharacterMemoryDao,
    private val giftCodeDao: GiftCodeDao,
    private val settingsDataStore: SettingsDataStore,
    private val geminiApiService: GeminiApiService,
    private val velvetBackendApi: VelvetBackendApi = VelvetBackendApi(),
    private val avatarStorageHelper: AvatarStorageHelper,
    private val characterPhoneEconomyDao: CharacterPhoneEconomyDao = AppDatabase.getInstance(context).characterPhoneEconomyDao()
) {
    private val saldoSyncMutex = Mutex()
    private val phoneEconomyMutex = Mutex()
    val settingsFlow: Flow<AppSettings> = settingsDataStore.settingsFlow

    init {
        kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
            com.example.data.local.DefaultCharactersInitializer.seedDefaultCharactersIfNeeded(context)
        }
    }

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

    fun observeMemoryProfiles(characterId: String): Flow<List<CharacterMemoryProfileEntity>> =
        characterMemoryDao.getProfilesForCharacter(characterId)

    fun observeMemoryItems(characterId: String): Flow<List<CharacterMemoryItemEntity>> =
        characterMemoryDao.getMemoryItemsForCharacter(characterId)

    fun observeGiftCodes(): Flow<List<GiftCodeEntity>> =
        giftCodeDao.getAllGiftCodes()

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
        val now = System.currentTimeMillis()
        characterDao.updateVisibility(
            id = characterId,
            isPublic = isPublic,
            updatedAt = now
        )
        val updated = characterDao.getCharacterByIdOnce(characterId) ?: return
        syncCharacterToSupabaseBestEffort(updated)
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
        gachaPoolCards: List<GachaPoolCardEntity>? = null,
        creatorIdOverride: String? = null,
        creatorNameOverride: String? = null
    ): String {
        val now = System.currentTimeMillis()
        val settings = settingsDataStore.getSettingsOnce()
        val existing = existingId?.let { characterDao.getCharacterByIdOnce(it) }
        val characterId = existing?.id ?: UUID.randomUUID().toString()

        if (existing != null && existing.avatarPath != avatarPath &&
            existing.avatarPath != existing.wallpaperPath
        ) {
            avatarStorageHelper.deleteAvatarFile(existing.avatarPath)
        }

        val resolvedWallpaper = wallpaperPath ?: existing?.wallpaperPath ?: avatarPath
        val cleanPrompt = systemPrompt.trim()
        val resolvedCreatorId = creatorIdOverride?.trim()?.takeIf { it.isNotBlank() }
            ?: existing?.creatorId?.takeIf { it.isNotBlank() }
            ?: settings.userAccountId
        val resolvedCreatorName = creatorNameOverride?.trim()?.removePrefix("@")?.takeIf { it.isNotBlank() }
            ?: existing?.creatorName?.takeIf { it.isNotBlank() }
            ?: settings.accountUsername?.takeIf { it.isNotBlank() }
            ?: settings.userName.takeIf { it.isNotBlank() }
            ?: resolvedCreatorId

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
            phoneStateJson = existing?.phoneStateJson,
            phoneSummary = existing?.phoneSummary,
            isPublic = isPublic ?: existing?.isPublic ?: false,
            creatorId = resolvedCreatorId,
            creatorName = resolvedCreatorName,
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

        if (creatorIdOverride.isNullOrBlank()) {
            syncCharacterToSupabaseBestEffort(entity)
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

        val energyCheck = settingsDataStore.consumeSessionEnergyOrFail()
        if (energyCheck.isFailure) {
            return Result.failure(energyCheck.exceptionOrNull()!!)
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

        updateLeftAloneFromUserTextLocked(characterId, cleanText)
        val freshCharacter = characterDao.getCharacterByIdOnce(characterId) ?: character
        val outcome = awardAffinityExp(freshCharacter, now)

        val rawHistory = chatMessageDao.getMessagesForCharacterOnce(characterId)
        val turnInputs = buildChatTurnInputs(rawHistory)
        val memoryBlock = buildMemoryBlockForCharacter(freshCharacter.id, freshCharacter.name)
        val livePhoneSummary = buildLivePhoneAndEconomyContext(freshCharacter)

        val replyResult = geminiApiService.sendConversation(
            apiKey = settings.apiKey,
            model = settings.modelName,
            systemPrompt = freshCharacter.systemPrompt,
            messages = turnInputs,
            temperature = settings.temperature,
            replyStyle = settings.replyStyle,
            voicePreset = VoicePreset.fromStored(freshCharacter.voicePreset),
            voiceStyleDescription = freshCharacter.voiceStyleDescription,
            adultModeEnabled = settings.adultModeEnabled,
            phoneContextSummary = livePhoneSummary,
            memoryContext = memoryBlock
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
                extractAndSaveMemoryTurn(
                    character = freshCharacter,
                    userName = settings.userName,
                    userText = cleanText,
                    modelText = replyText
                )
                bridgeMainChatTurnToPhoneLocked(
                    characterId = characterId,
                    userText = cleanText,
                    modelText = replyText
                )
                clearPendingWorkReturnNoteLocked(characterId)
                Result.success(outcome)
            },
            onFailure = { err ->
                Result.failure(err)
            }
        )
    }

    suspend fun continueCharacterReply(
        characterId: String,
        isAutoProactive: Boolean
    ): Result<SendReplyOutcome> {
        val character = characterDao.getCharacterByIdOnce(characterId)
            ?: return Result.failure(IllegalStateException("Karakter tidak ditemukan."))
        val settings = settingsDataStore.getSettingsOnce()

        if (!isAutoProactive) {
            val energyCheck = settingsDataStore.consumeSessionEnergyOrFail()
            if (energyCheck.isFailure) {
                return Result.failure(energyCheck.exceptionOrNull()!!)
            }
        }

        val stateSnapshot = phoneEconomyMutex.withLock {
            getOrCreateEconomyStateLocked(characterId).second
        }
        val virtualNowMs = VirtualClockHelper.computeVirtualNowMs(stateSnapshot.virtualClockOffsetMs)
        val timeHHmm = VirtualClockHelper.formatTimeHHmm(virtualNowMs)
        val ongoingAppointments = PhoneAppointmentStorage.findOngoingAppointments(
            stateSnapshot.pendingAppointments,
            virtualNowMs
        )
        val completedAppointments = PhoneAppointmentStorage.findCompletedAppointments(
            stateSnapshot.pendingAppointments,
            virtualNowMs
        )
        if (completedAppointments.isNotEmpty()) {
            val updatedAppointments = stateSnapshot.pendingAppointments.map { appt: PhoneAppointmentItem ->
                if (completedAppointments.any { it.id == appt.id }) appt.copy(isResolved = true) else appt
            }
            phoneEconomyMutex.withLock {
                saveEconomyStateAndSummary(character, stateSnapshot.copy(pendingAppointments = updatedAppointments))
            }
        }

        val ongoingOuting = ongoingAppointments.firstOrNull()
        val ongoingHint = ongoingOuting?.let { appt ->
            val place = if (appt.venue.isNotBlank()) " di ${appt.venue}" else ""
            val alibi = if (appt.alibiReason.isNotBlank()) " dengan alibi/alasan: \"${appt.alibiReason}\"" else ""
            val endHHmm = VirtualClockHelper.formatTimeHHmm(appt.endEpochMs)
            " [SEDANG BERADA DI LUAR]: Karakter saat ini sedang berada di luar$place untuk urusannya (dimulai jam ${appt.targetTimeLabel}, berlangsung hingga $endHHmm WIB)$alibi. ATURAN PENTING: Jam virtual saat ini ($timeHHmm) MASIH DALAM WAKTU KEGIATAN TERSEBUT. DILARANG KERAS tiba-tiba sudah berada di rumah/kamar seolah urusan sudah selesai!"
        }.orEmpty()

        val isUserSleeping = stateSnapshot.isLeftAlone && stateSnapshot.leftAloneReason.lowercase().contains("tidur")
        val sleepingHint = if (isUserSleeping) {
            " [KONDISI PENGGUNA]: PENGGUNA SEDANG TIDUR/BERISTIRAHAT. Pengguna tidak bisa diajak bicara langsung di dalam adegan sampai bangun. Hanya berbisik pelan, memandangi pengguna tidur, mengirim pesan pelan, atau beraktivitas sendiri secara diam-diam tanpa ada dialog dari pengguna."
        } else ""

        val dueAppointments = PhoneAppointmentStorage.findDueAppointments(
            stateSnapshot.pendingAppointments,
            virtualNowMs
        )
        val dueHint = dueAppointments.firstOrNull()?.let { appt ->
            val place = if (appt.venue.isNotBlank()) " di ${appt.venue}" else ""
            val alibiText = if (appt.isSecretEcho && appt.alibiReason.isNotBlank()) " Gunakan alibi: \"${appt.alibiReason}\"." else ""
            " Saat ini waktu janji (${appt.targetTimeLabel}) dengan ${appt.partnerName}$place tentang \"${appt.topic}\" SUDAH TIBA;$alibiText singgung atau respons agenda ini secara alami sesuai sifat & kesetiaanmu!"
        }.orEmpty()
        val leftAloneHint = if (stateSnapshot.isLeftAlone) {
            " Karakter saat ini sedang sendiri/ditinggal sementara (${stateSnapshot.leftAloneReason.ifBlank { "tanpa pengguna di dekatnya" }})."
        } else {
            ""
        }
        val workReturnHint = if (stateSnapshot.pendingWorkReturnNote.isNotBlank()) {
            " MOMEN KEPULANGAN KERJA: ${stateSnapshot.pendingWorkReturnNote}. Sambut dan respons kepulangan pengguna secara alami sesuai sifat dan kesetiaanmu."
        } else {
            ""
        }
        val noMetaTail = " Wajib perlakukan pukul $timeHHmm WIB sebagai waktu alami cerita tanpa pernah menyadari pengguna mengubah jam, membuka HP, menekan tombol kerja di HP, atau menekan sinkronkan."

        val rawHistory = chatMessageDao.getMessagesForCharacterOnce(characterId)
        val continuationPrompt = if (settings.adultModeEnabled) {
            if (isAutoProactive) {
                "Mode 18+ aktif (pukul $timeHHmm WIB).$leftAloneHint$sleepingHint$workReturnHint$ongoingHint$dueHint Pengguna diam sejenak—kirim 1 pesan lanjutan bernuansa romansa dewasa yang hangat, intim, dan sedikit menggoda sambil menyambung percakapan terakhir (jangan ulangi kalimat sebelumnya). Gunakan *aksi* kedekatan yang ekspresif.$noMetaTail"
            } else {
                "Mode 18+ aktif (pukul $timeHHmm WIB).$leftAloneHint$sleepingHint$workReturnHint$ongoingHint$dueHint Lanjutkan narasi atau obrolanmu dengan nuansa romansa dewasa yang lebih intim, ekspresif, dan matang sambil menyambung adegan terakhir tanpa mengulang kalimat sebelumnya.$noMetaTail"
            }
        } else {
            if (isAutoProactive) {
                "Mode Standar aktif (pukul $timeHHmm WIB).$leftAloneHint$sleepingHint$workReturnHint$ongoingHint$dueHint Pengguna belum membalas beberapa saat—kirim 1 pesan lanjutan yang ringan, ramah, santai, dan menyambung obrolan terakhir (jangan ulangi kalimat yang sama).$noMetaTail"
            } else {
                "Mode Standar aktif (pukul $timeHHmm WIB).$leftAloneHint$sleepingHint$workReturnHint$ongoingHint$dueHint Lanjutkan narasi atau obrolanmu dengan gaya ringan, ramah, dan umum secara natural tanpa mengulang kalimat sebelumnya.$noMetaTail"
            }
        }

        val livePhoneSummary = buildLivePhoneAndEconomyContext(character)
        val aiReply = if (settings.apiKey.isNotBlank()) {
            val baseTurns = buildChatTurnInputs(rawHistory)
            val augmentedTurns = baseTurns + ChatTurnInput(
                role = "user",
                text = when {
                    stateSnapshot.pendingWorkReturnNote.isNotBlank() ->
                        "(Sekarang pukul $timeHHmm WIB. Aku baru saja pulang kerja dan menemuimu lagi.)"
                    ongoingOuting != null -> {
                        val endHHmm = VirtualClockHelper.formatTimeHHmm(ongoingOuting.endEpochMs)
                        "(Sekarang pukul $timeHHmm WIB. Karakter masih berada di ${ongoingOuting.venue.ifBlank { "luar" }} untuk urusannya hingga $endHHmm WIB dan belum pulang. Lanjutkan narasinya.)"
                    }
                    isUserSleeping ->
                        "(Sekarang pukul $timeHHmm WIB. Pengguna masih tertidur lelap. Lanjutkan aktivitas atau monolog diam-diammu.)"
                    isAutoProactive ->
                        if (settings.adultModeEnabled) {
                            "(Sekarang pukul $timeHHmm WIB. Pengguna masih terdiam menatapmu dalam suasana yang hangat dan intim. Lanjutkan inisiatifmu.)"
                        } else {
                            "(Sekarang pukul $timeHHmm WIB. Pengguna masih terdiam sejenak. Lanjutkan obrolan santai dengan ramah.)"
                        }
                    else ->
                        "(Sekarang pukul $timeHHmm WIB. Lanjutkan narasi atau kalimatmu berikutnya secara alami sesuai kondisi terkini.)"
                }
            )
            val memoryBlock = buildMemoryBlockForCharacter(character.id, character.name)
            geminiApiService.sendConversation(
                apiKey = settings.apiKey,
                model = settings.modelName,
                systemPrompt = character.systemPrompt,
                messages = augmentedTurns,
                temperature = settings.temperature,
                replyStyle = settings.replyStyle,
                voicePreset = VoicePreset.fromStored(character.voicePreset),
                voiceStyleDescription = character.voiceStyleDescription,
                adultModeEnabled = settings.adultModeEnabled,
                phoneContextSummary = livePhoneSummary,
                memoryContext = memoryBlock,
                continuationDirective = continuationPrompt
            ).getOrNull()
        } else {
            null
        }

        val finalContent = aiReply?.takeIf { it.isNotBlank() }
            ?: buildContextualContinuationFallback(
                character = character,
                replyStyle = settings.replyStyle,
                recentMessages = rawHistory,
                isAutoProactive = isAutoProactive,
                adultModeEnabled = settings.adultModeEnabled,
                virtualNowMs = virtualNowMs,
                isLeftAlone = stateSnapshot.isLeftAlone,
                dueAppointment = dueAppointments.firstOrNull(),
                ongoingAppointment = ongoingOuting,
                isSleeping = isUserSleeping,
                pendingWorkReturnNote = stateSnapshot.pendingWorkReturnNote
            )

        val now = System.currentTimeMillis()
        chatMessageDao.insertMessage(
            ChatMessageEntity(
                characterId = characterId,
                role = "model",
                content = finalContent,
                timestamp = now,
                isGreeting = false
            )
        )
        characterDao.touchCharacter(characterId, now)
        bridgeMainChatTurnToPhoneLocked(
            characterId = characterId,
            userText = "",
            modelText = finalContent
        )
        if (stateSnapshot.pendingWorkReturnNote.isNotBlank()) {
            clearPendingWorkReturnNoteLocked(characterId)
        }
        val outcome = if (!isAutoProactive) awardAffinityExp(character, now) else SendReplyOutcome()
        return Result.success(outcome)
    }

    suspend fun returnFromWorkAndContinueReply(characterId: String): Result<SendReplyOutcome> {
        phoneEconomyMutex.withLock {
            val (character, state) = getOrCreateEconomyStateLocked(characterId)
            if (state.consecutiveWorkShiftsWithoutChat > 0) {
                val virtualNowMs = VirtualClockHelper.computeVirtualNowMs(state.virtualClockOffsetMs)
                val returnNote = buildWorkReturnNote(state, virtualNowMs)
                val updated = state.copy(
                    isLeftAlone = false,
                    leftAloneReason = "",
                    consecutiveWorkShiftsWithoutChat = 0,
                    lastWorkShiftTitle = "",
                    pendingWorkReturnNote = returnNote
                )
                saveEconomyStateAndSummary(character, updated)
            }
        }
        return continueCharacterReply(characterId = characterId, isAutoProactive = false)
    }

    suspend fun regenerateLastCharacterReply(characterId: String): Result<Unit> {
        val messages = chatMessageDao.getMessagesForCharacterOnce(characterId)
        val last = messages.lastOrNull() ?: return Result.success(Unit)
        if (last.role == "model" && !last.isGreeting) {
            chatMessageDao.deleteMessageById(last.id)
        }
        val remaining = chatMessageDao.getMessagesForCharacterOnce(characterId)
        return if (remaining.any { it.role == "user" }) {
            retryLastUserTurn(characterId)
        } else {
            continueCharacterReply(characterId, isAutoProactive = false).map { Unit }
        }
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

        val spendResult = spendDiamondsAuthoritative(
            amount = DiamondEconomy.COST_REQUEST_PAP,
            itemKey = "pap_selfie:$characterId",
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
            recentChatContext = recentContext,
            adultModeEnabled = settings.adultModeEnabled
        )

        val base64 = imageBase64Result.getOrElse { err ->
            refundDiamondsAndSync(DiamondEconomy.COST_REQUEST_PAP)
            return Result.failure(err)
        }

        val savedPath = avatarStorageHelper.saveChatImageBase64(base64)
        if (savedPath.isNullOrBlank()) {
            refundDiamondsAndSync(DiamondEconomy.COST_REQUEST_PAP)
            return Result.failure(IllegalStateException("Gagal menyimpan foto Pap karakter."))
        }

        val captionPrompt = buildString {
            append("User baru saja meminta Pap / foto selfie darimu")
            if (sceneHint.isNotBlank()) append(" dengan permintaan: \"$sceneHint\"")
            if (settings.adultModeEnabled) {
                append(". Mode 18+ sedang aktif: kamu baru saja mengirim selfie dengan nuansa romantis yang lebih intim dan memikat. Tulis 1 aksi intim dalam *tanda bintang* dan 1 kalimat dialog dewasa yang menggoda namun tetap elegan.")
            } else {
                append(". Mode Standar aktif: kamu baru saja mengirim selfie santai dan ramah. Tulis 1 aksi ringan dalam *tanda bintang* dan 1 kalimat dialog ceria yang sopan.")
            }
        }

        val livePhoneSummary = buildLivePhoneAndEconomyContext(character)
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
            phoneContextSummary = livePhoneSummary
        )

        val caption = captionResult.getOrElse {
            if (settings.adultModeEnabled) {
                "*Mengirim foto sambil menggigit bibir bawah tipis dan menatap kamera dengan sorot lembut.* Khusus buat kamu malam ini... gimana menurutmu?"
            } else {
                "*Tersenyum ramah ke arah kamera sambil melambaikan tangan.* Nih, foto baruku buat kamu!"
            }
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

        val spendResult = spendDiamondsAuthoritative(
            amount = DiamondEconomy.COST_CREATE_VIDEO,
            itemKey = "short_video:$characterId",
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
            recentChatContext = recentContext,
            adultModeEnabled = settings.adultModeEnabled
        )

        val base64 = frameBase64Result.getOrElse { err ->
            refundDiamondsAndSync(DiamondEconomy.COST_CREATE_VIDEO)
            return Result.failure(err)
        }

        val savedThumbPath = avatarStorageHelper.saveChatImageBase64(base64)
        if (savedThumbPath.isNullOrBlank()) {
            refundDiamondsAndSync(DiamondEconomy.COST_CREATE_VIDEO)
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
            refundDiamondsAndSync(DiamondEconomy.COST_CREATE_VIDEO)
            return Result.failure(err)
        }

        val captionPrompt = buildString {
            append("User baru saja memintamu merekam video pendek berdurasi singkat")
            if (sceneHint.isNotBlank()) append(" bertema: \"$sceneHint\"")
            if (settings.adultModeEnabled) {
                append(". Mode 18+ aktif: tulis 1 aksi intim dalam *tanda bintang* dan 1 kalimat dialog romantis dewasa yang ekspresif dan menggoda untuk video pribadimu ini.")
            } else {
                append(". Mode Standar aktif: tulis 1 aksi ceria dalam *tanda bintang* dan 1 kalimat dialog ramah yang ringan mengomentari videomu.")
            }
        }

        val livePhoneSummary = buildLivePhoneAndEconomyContext(character)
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
            phoneContextSummary = livePhoneSummary
        )

        val caption = captionResult.getOrElse {
            if (settings.adultModeEnabled) {
                "*Menatap lensa kamera dengan senyum lembut yang memikat sebelum mematikan rekaman.* Aku rekam video ini diam-diam cuma buat kamu."
            } else {
                "*Melambaikan tangan ceria ke kamera sebelum mematikan rekaman.* Ini video pendek khusus buat kamu!"
            }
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

    suspend fun isCharacterPhoneUnlocked(characterId: String): Boolean {
        val settings = settingsDataStore.getSettingsOnce()
        val itemKey = "phone_unlocked:$characterId"
        return settings.isOwnerAccount || settings.isVipUnlocked || settings.isOwnerBypass || settings.ownedServerItems.contains(itemKey)
    }

    suspend fun unlockCharacterPhoneOnce(characterId: String): Result<Unit> {
        val settings = settingsDataStore.getSettingsOnce()
        if (settings.apiKey.isBlank()) {
            return Result.failure(MissingAiAccessKeyException())
        }
        val itemKey = "phone_unlocked:$characterId"
        if (isCharacterPhoneUnlocked(characterId)) {
            settingsDataStore.recordOwnedItem(itemKey)
            return Result.success(Unit)
        }
        val cost = if (settings.isOwnerAccount || settings.isVipUnlocked) 0 else DiamondEconomy.COST_OPEN_PHONE
        val spendResult = spendDiamondsAuthoritative(
            amount = cost,
            itemKey = itemKey,
            actionLabel = "Buka HP Pribadi Karakter (Permanen)"
        )
        return spendResult.mapCatching {
            settingsDataStore.recordOwnedItem(itemKey)
        }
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
        val memoryBlock = buildMemoryBlockForCharacter(character.id, character.name)
        val livePhoneSummary = buildLivePhoneAndEconomyContext(character)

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
            phoneContextSummary = livePhoneSummary,
            memoryContext = memoryBlock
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

    suspend fun ensurePhoneInitializedForView(characterId: String) = phoneEconomyMutex.withLock {
        runCatching {
            val (character, state) = getOrCreateEconomyStateLocked(characterId)
            val messages = chatMessageDao.getMessagesForCharacterOnce(characterId)
            val unlockedCards = gachaCardDao.getCardsForCharacterOnce(characterId)
            val poolCards = gachaPoolCardDao.getPoolForCharacterOnce(characterId)
            val virtualNowMs = VirtualClockHelper.computeVirtualNowMs(state.virtualClockOffsetMs)
            val loyaltyProfile = CharacterPhoneGenerator.computeLoyaltyProfile(
                character = character,
                messages = messages,
                economyLoyaltyDelta = state.loyaltyModifier
            )

            val phoneData = if (!character.phoneStateJson.isNullOrBlank()) {
                CharacterPhoneGenerator.fromStoredOrFallback(
                    character = character,
                    messages = messages,
                    unlockedCards = unlockedCards,
                    poolCards = poolCards,
                    economyLoyaltyDelta = state.loyaltyModifier,
                    virtualNowMs = virtualNowMs
                )
            } else {
                CharacterPhoneGenerator.generateDynamicFallback(
                    character = character,
                    messages = messages,
                    unlockedCards = unlockedCards,
                    poolCards = poolCards,
                    loyaltyProfile = loyaltyProfile,
                    virtualNowMs = virtualNowMs,
                    isLeftAlone = state.isLeftAlone,
                    leftAloneReason = state.leftAloneReason
                )
            }

            val mergedAppointments = PhoneAppointmentStorage.mergePersistentAppointments(
                existing = state.pendingAppointments,
                phoneData = phoneData,
                virtualNowMs = virtualNowMs,
                characterName = character.name
            )
            val updatedState = if (mergedAppointments != state.pendingAppointments) {
                state.copy(pendingAppointments = mergedAppointments).also {
                    characterPhoneEconomyDao.upsertEconomy(CharacterPhoneEconomyEngine.toEntity(it))
                }
            } else {
                state
            }

            if (character.phoneStateJson.isNullOrBlank()) {
                val summary = CharacterPhoneGenerator.buildSummaryFromPhoneData(phoneData)
                val initialJson = CharacterPhoneGenerator.toJsonString(phoneData, summary)
                val refreshedChar = character.copy(
                    phoneStateJson = initialJson,
                    phoneSummary = summary
                )
                saveEconomyStateAndSummary(refreshedChar, updatedState)
            }
        }
    }

    suspend fun syncCharacterPhoneWithAi(
        characterId: String,
        forceWithDiamonds: Boolean = false
    ): Result<String> {
        val settings = settingsDataStore.getSettingsOnce()
        if (settings.apiKey.isBlank()) {
            return Result.failure(MissingAiAccessKeyException())
        }

        val now = System.currentTimeMillis()
        val (character, stateSnapshot) = phoneEconomyMutex.withLock {
            getOrCreateEconomyStateLocked(characterId)
        }
        val eligibility = PhoneSyncPolicy.evaluate(
            lastPhoneSyncAt = stateSnapshot.lastPhoneSyncAt,
            dailyCouponsRemaining = settings.dailyPhoneSyncCouponsRemaining,
            nowMs = now
        )
        if (!eligibility.canSyncFree && !forceWithDiamonds) {
            return Result.failure(PhoneSyncRequiresDiamondsException(eligibility))
        }

        val usedPaidDiamonds = !eligibility.canSyncFree && forceWithDiamonds
        if (usedPaidDiamonds) {
            val spendRes = spendDiamondsAuthoritative(
                amount = DiamondEconomy.COST_FORCE_PHONE_SYNC,
                itemKey = null,
                actionLabel = "Sinkronkan HP ${character.name}"
            )
            if (spendRes.isFailure) {
                return Result.failure(spendRes.exceptionOrNull()!!)
            }
        }

        val messages = chatMessageDao.getMessagesForCharacterOnce(characterId)
        val unlockedCards = gachaCardDao.getCardsForCharacterOnce(characterId)
        val poolCards = gachaPoolCardDao.getPoolForCharacterOnce(characterId)
        val loyaltyProfile = CharacterPhoneGenerator.computeLoyaltyProfile(
            character = character,
            messages = messages,
            economyLoyaltyDelta = stateSnapshot.loyaltyModifier
        )
        val virtualNowMs = VirtualClockHelper.computeVirtualNowMs(stateSnapshot.virtualClockOffsetMs, now)
        val virtualTimeLabel = "${VirtualClockHelper.formatTimeHHmm(virtualNowMs)} WIB (${VirtualClockHelper.getTimeOfDayLabel(virtualNowMs)})"
        val (tierDirective, loyaltyRule) = LoyaltyTierPolicy.tierLabelAndDirective(
            loyaltyPercent = loyaltyProfile.percent,
            isAbsolutelyLoyal = loyaltyProfile.isAbsolutelyLoyal
        )
        val existingPhoneData = if (!character.phoneStateJson.isNullOrBlank()) {
            CharacterPhoneGenerator.fromStoredOrFallback(
                character = character,
                messages = messages,
                unlockedCards = unlockedCards,
                poolCards = poolCards,
                economyLoyaltyDelta = stateSnapshot.loyaltyModifier,
                virtualNowMs = virtualNowMs
            )
        } else {
            null
        }
        val pendingAppointmentsHint = stateSnapshot.pendingAppointments
            .filter { !it.isResolved }
            .joinToString("\n") { appt ->
                val kind = if (appt.isSecretEcho) "Echo Chat" else "Pesan"
                val place = if (appt.venue.isNotBlank()) " di ${appt.venue}" else ""
                "- ($kind ${appt.targetTimeLabel}) dengan ${appt.partnerName}$place: ${appt.topic}"
            }
        val existingHistoryHint = existingPhoneData?.let { existing ->
            val reg = existing.regularMessages.takeLast(3).joinToString(" | ") { "${it.time} ${it.sender}: ${it.preview}" }
            val echo = existing.echoSecretChats.takeLast(3).joinToString(" | ") { "${it.time} ${it.sender}: ${it.preview}" }
            "Pesan ada: [$reg]; Echo ada: [$echo]"
        }.orEmpty()

        val voicePreset = VoicePreset.fromStored(character.voicePreset)
        val primarySecretContact = CharacterPhoneGenerator.getPrimarySecretContact(character.id, character.name, voicePreset)
        val primaryVenueSpec = CharacterPhoneGenerator.pickActivityVenue(character.id, 0)

        val aiResult = geminiApiService.generateCharacterPhoneJson(
            apiKey = settings.apiKey,
            model = settings.modelName,
            characterName = character.name,
            systemPrompt = character.systemPrompt,
            voicePreset = voicePreset,
            level = character.level,
            loyaltyPercent = loyaltyProfile.percent,
            isAbsolutelyLoyal = loyaltyProfile.isAbsolutelyLoyal,
            allowCheatingScenario = loyaltyProfile.allowCheatingScenario,
            randomThirdPartySeed = primarySecretContact,
            randomVenueSeed = primaryVenueSpec.name,
            recentMessages = messages,
            virtualTimeLabel = virtualTimeLabel,
            isLeftAlone = stateSnapshot.isLeftAlone,
            leftAloneReason = stateSnapshot.leftAloneReason,
            loyaltyBehaviorDirective = "$tierDirective | $loyaltyRule",
            pendingAppointmentsHint = pendingAppointmentsHint,
            existingHistoryHint = existingHistoryHint
        )

        val rawJson = aiResult.getOrElse { err ->
            if (usedPaidDiamonds) {
                refundDiamondsAndSync(DiamondEconomy.COST_FORCE_PHONE_SYNC)
            }
            return Result.failure(err)
        }

        val parsed = CharacterPhoneGenerator.parseAiPhoneJson(
            rawJson = rawJson,
            character = character,
            unlockedCards = unlockedCards,
            poolCards = poolCards,
            loyaltyProfile = loyaltyProfile,
            virtualNowMs = virtualNowMs
        ) ?: run {
            if (usedPaidDiamonds) {
                refundDiamondsAndSync(DiamondEconomy.COST_FORCE_PHONE_SYNC)
            }
            return Result.failure(IllegalStateException("Format JSON HP dari AI kurang lengkap. Coba sinkronkan ulang sebentar lagi."))
        }

        if (!usedPaidDiamonds) {
            settingsDataStore.consumeDailyPhoneSyncCoupon()
        }

        val (incomingData, parsedSummary) = parsed
        val mergedData = CharacterPhoneGenerator.mergePhoneDataAppendOnly(existingPhoneData, incomingData)
        val mergedSummary = parsedSummary.ifBlank { CharacterPhoneGenerator.buildSummaryFromPhoneData(mergedData) }
        val mergedJson = CharacterPhoneGenerator.toJsonString(mergedData, mergedSummary)

        val newRegCount = (mergedData.regularMessages.size - (existingPhoneData?.regularMessages?.size ?: 0)).coerceAtLeast(0)
        val newEchoCount = (mergedData.echoSecretChats.size - (existingPhoneData?.echoSecretChats?.size ?: 0)).coerceAtLeast(0)

        phoneEconomyMutex.withLock {
            val (freshChar, freshState) = getOrCreateEconomyStateLocked(characterId)
            val mergedAppointments = PhoneAppointmentStorage.mergePersistentAppointments(
                existing = freshState.pendingAppointments,
                phoneData = mergedData,
                virtualNowMs = virtualNowMs,
                characterName = freshChar.name
            )
            val updatedState = freshState.copy(
                lastPhoneSyncAt = now,
                pendingAppointments = mergedAppointments
            )
            val charWithPhone = freshChar.copy(
                phoneStateJson = mergedJson,
                phoneSummary = mergedSummary
            )
            saveEconomyStateAndSummary(charWithPhone, updatedState)
        }

        if (newRegCount > 0 || newEchoCount > 0) {
            val narrative = ChatPhoneBridgeHelper.buildPhoneActivityChatNarrative(
                characterName = character.name,
                virtualNowMs = virtualNowMs,
                newRegularCount = newRegCount,
                newEchoCount = newEchoCount,
                latestRegular = mergedData.regularMessages.lastOrNull(),
                latestEcho = mergedData.echoSecretChats.lastOrNull(),
                isLeftAlone = stateSnapshot.isLeftAlone,
                loyaltyProfile = loyaltyProfile
            )
            appendPhoneActivityNarrativeIfUnique(characterId, narrative, now)
        }

        val syncTimeText = VirtualClockHelper.formatTimeHHmm(virtualNowMs)
        val totalAdded = newRegCount + newEchoCount
        return Result.success(
            if (totalAdded > 0) {
                "HP ${character.name} tersinkronisasi untuk pukul $syncTimeText WIB (+$totalAdded chat baru ditambahkan tanpa menghapus riwayat lama)."
            } else {
                "HP ${character.name} tersinkronisasi untuk pukul $syncTimeText WIB."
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

        val spendResult = spendDiamondsAuthoritative(
            amount = DiamondEconomy.COST_GACHA_PULL,
            itemKey = "gacha_card:$characterId",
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
            refundDiamondsAndSync(DiamondEconomy.COST_GACHA_PULL)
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

    suspend fun saveProactiveFollowUpEnabled(enabled: Boolean) =
        settingsDataStore.saveProactiveFollowUpEnabled(enabled)

    suspend fun ensureUserAccountId() = settingsDataStore.ensureUserAccountId()

    suspend fun syncOwnerByAccountIdIfMatched() = settingsDataStore.syncOwnerByAccountIdIfMatched()

    private suspend fun <T> withFreshAccessToken(block: suspend (String) -> Result<T>): Result<T> {
        val settings = settingsDataStore.getSettingsOnce()
        val token = settings.authToken?.takeIf { it.isNotBlank() && !it.startsWith("owner_token_local") }
            ?: return Result.failure(IllegalStateException("Masuk ke akun VelvetChat terlebih dahulu."))
        val first = block(token)
        val err = first.exceptionOrNull()
        if (err is BackendApiException && (err.statusCode == 401 || err.statusCode == 403) &&
            !settings.supabaseRefreshToken.isNullOrBlank()
        ) {
            val refreshed = velvetBackendApi.supabaseRefreshSession(settings.supabaseRefreshToken).getOrNull()
            val newToken = refreshed?.accessToken
            if (!newToken.isNullOrBlank()) {
                settingsDataStore.saveSupabaseAuthSession(
                    accessToken = newToken,
                    refreshToken = refreshed.refreshToken ?: settings.supabaseRefreshToken,
                    authUserId = refreshed.authUserId.ifBlank { settings.supabaseAuthUserId.orEmpty() },
                    velvetUserId = settings.userAccountId,
                    email = refreshed.email ?: settings.accountEmail,
                    username = refreshed.username ?: settings.accountUsername,
                    displayName = refreshed.displayName ?: settings.userName,
                    authProvider = settings.authProvider,
                    photoUrl = settings.googlePhotoUrl,
                    remoteSaldo = null
                )
                return block(newToken)
            }
        }
        return first
    }

    private suspend fun refundDiamondsAndSync(amount: Int) {
        settingsDataStore.addDiamonds(amount)
        reconcileSaldoWithSupabaseBestEffort()
    }

    private suspend fun reconcileSaldoWithSupabaseBestEffort() {
        reconcileSaldoWithSupabase()
    }

    private suspend fun reconcileSaldoWithSupabase(): Result<Int> = saldoSyncMutex.withLock {
        val snapshot = settingsDataStore.getLocalSaldoSnapshot()
        if (snapshot.userAccountId.isBlank()) {
            return@withLock Result.failure(IllegalStateException("ID akun VelvetChat belum tersedia."))
        }
        val hasUserJwt = !snapshot.authToken.isNullOrBlank() &&
            !snapshot.authToken.startsWith("owner_token_local")

        val remoteFetchRes = if (hasUserJwt) {
            withFreshAccessToken { token ->
                velvetBackendApi.fetchSupabaseSaldo(
                    userId = snapshot.userAccountId,
                    accessToken = token
                )
            }
        } else {
            velvetBackendApi.fetchSupabaseSaldo(
                userId = snapshot.userAccountId,
                accessToken = null
            )
        }

        val remoteRow = remoteFetchRes.getOrElse { err ->
            // Do NOT touch or zero out local diamondBalance when Supabase fetch fails
            return@withLock Result.failure(err)
        }

        val plan = SaldoSyncCalculator.computeReconciliationPlan(
            accountId = snapshot.userAccountId,
            localBalance = snapshot.diamondBalance,
            pendingDelta = snapshot.pendingDelta,
            lastSyncedSupabaseSaldo = snapshot.lastSyncedSupabaseSaldo,
            lastSyncedAccountId = snapshot.lastSyncedAccountId,
            remoteSaldo = remoteRow?.diamonds,
            isOwnerOrVip = snapshot.isOwnerOrVip
        )

        val authoritativeRemote = if (plan.needsRemoteUpsert) {
            val upsertRes = if (hasUserJwt) {
                withFreshAccessToken { token ->
                    velvetBackendApi.upsertSupabaseSaldo(
                        userId = snapshot.userAccountId,
                        diamonds = plan.targetRemoteSaldo,
                        accessToken = token
                    )
                }
            } else {
                velvetBackendApi.upsertSupabaseSaldo(
                    userId = snapshot.userAccountId,
                    diamonds = plan.targetRemoteSaldo,
                    accessToken = null
                )
            }
            val upserted = upsertRes.getOrElse { err ->
                // Upsert failed: keep local diamondBalance & pendingDelta untouched
                return@withLock Result.failure(err)
            }
            upserted.diamonds
        } else {
            remoteRow!!.diamonds
        }

        val committed = settingsDataStore.commitReconciledSupabaseSaldo(
            accountId = snapshot.userAccountId,
            remoteAuthoritativeBalance = authoritativeRemote,
            appliedDelta = snapshot.pendingDelta
        )
        Result.success(committed)
    }

    private suspend fun syncCharacterToSupabaseBestEffort(entity: CharacterEntity) {
        val settings = settingsDataStore.getSettingsOnce()
        val token = settings.authToken?.takeIf { it.isNotBlank() && !it.startsWith("owner_token_local") } ?: return
        val creatorId = entity.creatorId.ifBlank { settings.userAccountId }
        val creatorName = entity.creatorName.ifBlank {
            settings.accountUsername ?: settings.userName
        }.removePrefix("@")
        withFreshAccessToken { activeToken ->
            velvetBackendApi.upsertSupabaseCharacter(
                accessToken = activeToken,
                record = SupabaseCharacterRecord(
                    id = entity.id,
                    name = entity.name,
                    greeting = entity.greeting,
                    systemPrompt = entity.systemPrompt,
                    isPublic = entity.isPublic,
                    creatorId = creatorId,
                    creatorName = creatorName,
                    accentColorHex = entity.accentColorHex,
                    voicePreset = entity.voicePreset
                )
            )
        }
    }

    private suspend fun pushLocalOwnedCharactersToSupabaseBestEffort(
        accessToken: String,
        velvetUserId: String,
        username: String
    ) {
        val allLocal = characterDao.getAllCharactersOnce()
        val cleanUser = username.trim().removePrefix("@").ifBlank { velvetUserId }
        allLocal.forEach { localChar ->
            val owned = localChar.creatorId.isBlank() ||
                localChar.creatorId.equals(velvetUserId, ignoreCase = true)
            if (owned) {
                val updated = if (localChar.creatorId.isBlank() || localChar.creatorName.isBlank()) {
                    localChar.copy(
                        creatorId = velvetUserId,
                        creatorName = cleanUser
                    ).also { characterDao.upsertCharacter(it) }
                } else {
                    localChar
                }
                velvetBackendApi.upsertSupabaseCharacter(
                    accessToken = accessToken,
                    record = SupabaseCharacterRecord(
                        id = updated.id,
                        name = updated.name,
                        greeting = updated.greeting,
                        systemPrompt = updated.systemPrompt,
                        isPublic = updated.isPublic,
                        creatorId = updated.creatorId,
                        creatorName = updated.creatorName,
                        accentColorHex = updated.accentColorHex,
                        voicePreset = updated.voicePreset
                    )
                )
            }
        }
    }

    suspend fun loginWithGoogleAndSync(profile: GoogleAccountProfile): Result<Boolean> {
        val isOwner = profile.email?.equals(AppSettings.OWNER_EMAIL, ignoreCase = true) == true
        val remoteResult = velvetBackendApi.supabaseSignInWithGoogleIdToken(idToken = profile.idToken)
        return remoteResult.fold(
            onSuccess = { session ->
                val accessToken = session.accessToken
                    ?: return@fold Result.failure(IllegalStateException("Token sesi Supabase tidak diterima."))
                val existingProfile = velvetBackendApi.fetchUserProfileById(
                    userId = session.velvetUserId,
                    accessToken = accessToken
                ).getOrNull()

                val baseUsername = (existingProfile?.username ?: session.username
                    ?: profile.email?.substringBefore("@") ?: session.velvetUserId.lowercase(Locale.US))
                    .replace(Regex("[^a-zA-Z0-9_.-]"), "_")
                    .take(28)
                    .ifBlank { "velvet_${session.velvetUserId.takeLast(4).lowercase(Locale.US)}" }
                val baseDisplay = existingProfile?.namaTampilan
                    ?: session.displayName
                    ?: profile.displayName?.takeIf { it.isNotBlank() }
                    ?: baseUsername

                val upsertedProfile = velvetBackendApi.upsertUserProfile(
                    accessToken = accessToken,
                    userId = session.velvetUserId,
                    username = baseUsername,
                    namaTampilan = baseDisplay
                ).getOrNull()

                val finalUsername = upsertedProfile?.username ?: baseUsername
                val finalDisplay = upsertedProfile?.namaTampilan ?: baseDisplay

                settingsDataStore.saveSupabaseAuthSession(
                    accessToken = accessToken,
                    refreshToken = session.refreshToken,
                    authUserId = session.authUserId,
                    velvetUserId = session.velvetUserId,
                    email = session.email ?: profile.email,
                    username = finalUsername,
                    displayName = finalDisplay,
                    authProvider = "google",
                    photoUrl = profile.photoUrl,
                    remoteSaldo = null
                )
                reconcileSaldoWithSupabase()
                pushLocalOwnedCharactersToSupabaseBestEffort(accessToken, session.velvetUserId, finalUsername)
                Result.success(isOwner)
            },
            onFailure = { err ->
                Result.failure(err)
            }
        )
    }

    suspend fun loginWithPasswordAndSync(
        email: String,
        password: String
    ): Result<AccountSyncSummary> {
        val cleanEmail = email.trim()
        if (!cleanEmail.contains("@")) {
            return Result.failure(IllegalArgumentException("Masukkan alamat email yang valid untuk masuk ke akun Supabase."))
        }
        if (password.isEmpty()) {
            return Result.failure(IllegalArgumentException("Masukkan kata sandi."))
        }

        val currentSettings = settingsDataStore.getSettingsOnce()
        val authRes = velvetBackendApi.supabaseSignInWithPassword(
            email = cleanEmail,
            password = password
        )
        return authRes.mapCatching { session ->
            val token = session.accessToken
                ?: throw IllegalStateException("Sesi Supabase tidak valid. Silakan coba lagi.")
            val velvetId = session.velvetUserId

            val remoteProfile = velvetBackendApi.fetchUserProfileById(
                userId = velvetId,
                accessToken = token
            ).getOrNull()

            val fallbackUsername = (session.username ?: cleanEmail.substringBefore("@"))
                .replace(Regex("[^a-zA-Z0-9_.-]"), "_")
                .take(28)
                .ifBlank { velvetId.lowercase(Locale.US) }
            val resolvedUsername = remoteProfile?.username?.takeIf { it.isNotBlank() } ?: fallbackUsername
            val resolvedDisplay = remoteProfile?.namaTampilan?.takeIf { it.isNotBlank() }
                ?: session.displayName?.takeIf { it.isNotBlank() }
                ?: currentSettings.userName.takeIf { it.isNotBlank() && it != "Pengguna Velvet" }
                ?: resolvedUsername

            // Ensure profil_pengguna row exists (strictly without email or password)
            if (remoteProfile == null) {
                velvetBackendApi.upsertUserProfile(
                    accessToken = token,
                    userId = velvetId,
                    username = resolvedUsername,
                    namaTampilan = resolvedDisplay
                )
            }

            settingsDataStore.saveSupabaseAuthSession(
                accessToken = token,
                refreshToken = session.refreshToken,
                authUserId = session.authUserId,
                velvetUserId = velvetId,
                email = session.email ?: cleanEmail,
                username = resolvedUsername,
                displayName = resolvedDisplay,
                authProvider = "supabase",
                photoUrl = null,
                remoteSaldo = null
            )

            val resolvedSaldo = reconcileSaldoWithSupabase().getOrElse {
                settingsDataStore.getSettingsOnce().diamondBalance
            }

            pushLocalOwnedCharactersToSupabaseBestEffort(token, velvetId, resolvedUsername)

            AccountSyncSummary(
                accountId = velvetId,
                username = resolvedUsername,
                displayName = resolvedDisplay,
                email = session.email ?: cleanEmail,
                balance = resolvedSaldo
            )
        }
    }

    suspend fun registerWithPasswordAndSync(
        email: String,
        username: String,
        password: String,
        displayName: String
    ): Result<SupabaseAuthSession> {
        val cleanEmail = email.trim()
        val rawUsername = username.trim().removePrefix("@")
        val cleanDisplay = displayName.trim().ifBlank { rawUsername }

        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            return Result.failure(IllegalArgumentException("Masukkan alamat email yang valid."))
        }
        if (rawUsername.isBlank() || rawUsername.contains(" ")) {
            return Result.failure(IllegalArgumentException("Username wajib diisi tanpa spasi."))
        }
        if (!rawUsername.matches(Regex("^[a-zA-Z0-9_.-]{3,30}$"))) {
            return Result.failure(IllegalArgumentException("Username harus 3-30 karakter (huruf, angka, _, ., - tanpa spasi)."))
        }
        if (password.length < 6) {
            return Result.failure(IllegalArgumentException("Kata sandi minimal 6 karakter."))
        }

        val currentSettings = settingsDataStore.getSettingsOnce()
        val isOwner = cleanEmail.equals(AppSettings.OWNER_EMAIL, ignoreCase = true)

        val usernameTaken = velvetBackendApi.isUsernameTaken(rawUsername).getOrDefault(false)
        if (usernameTaken) {
            return Result.failure(IllegalStateException("Username @$rawUsername sudah dipakai pengguna lain. Pilih username unik."))
        }

        val preferredId = if (isOwner) {
            AppSettings.OWNER_ACCOUNT_ID
        } else {
            currentSettings.userAccountId.takeIf {
                it.isNotBlank() && !it.equals(AppSettings.OWNER_ACCOUNT_ID, ignoreCase = true)
            } ?: "VC-${Random.nextInt(100000, 999999)}"
        }

        val signUpRes = velvetBackendApi.supabaseSignUp(
            email = cleanEmail,
            password = password,
            username = rawUsername,
            displayName = cleanDisplay,
            preferredUserId = preferredId
        )

        return signUpRes.mapCatching { session ->
            val token = session.accessToken
            if (token != null) {
                val velvetId = session.velvetUserId
                val profileRes = velvetBackendApi.upsertUserProfile(
                    accessToken = token,
                    userId = velvetId,
                    username = rawUsername,
                    namaTampilan = cleanDisplay
                )
                if (profileRes.isFailure) {
                    throw (profileRes.exceptionOrNull()
                        ?: IllegalStateException("Gagal menyimpan profil pengguna ke Supabase."))
                }

                settingsDataStore.saveSupabaseAuthSession(
                    accessToken = token,
                    refreshToken = session.refreshToken,
                    authUserId = session.authUserId,
                    velvetUserId = velvetId,
                    email = session.email ?: cleanEmail,
                    username = rawUsername,
                    displayName = cleanDisplay,
                    authProvider = "supabase",
                    photoUrl = null,
                    remoteSaldo = null
                )

                reconcileSaldoWithSupabase()

                pushLocalOwnedCharactersToSupabaseBestEffort(token, velvetId, rawUsername)
            }
            session
        }
    }

    suspend fun refreshAccountStateFromServer(): Result<AccountSyncSummary> {
        val settings = settingsDataStore.getSettingsOnce()
        if (settings.authToken.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Masuk ke akun VelvetChat terlebih dahulu untuk sinkronisasi Supabase."))
        }
        return withFreshAccessToken { token ->
            runCatching {
                val remoteProfile = velvetBackendApi.fetchUserProfileById(
                    userId = settings.userAccountId,
                    accessToken = token
                ).getOrNull()

                val finalUsername = remoteProfile?.username?.takeIf { it.isNotBlank() }
                    ?: settings.accountUsername
                val finalDisplay = remoteProfile?.namaTampilan?.takeIf { it.isNotBlank() }
                    ?: settings.userName
                val activeAccountId = remoteProfile?.userId?.takeIf { it.isNotBlank() }
                    ?: settings.userAccountId

                if (remoteProfile != null) {
                    settingsDataStore.updateSupabaseProfileFields(
                        username = finalUsername,
                        displayName = finalDisplay,
                        velvetUserId = remoteProfile.userId
                    )
                } else if (!finalUsername.isNullOrBlank()) {
                    velvetBackendApi.upsertUserProfile(
                        accessToken = token,
                        userId = settings.userAccountId,
                        username = finalUsername,
                        namaTampilan = finalDisplay
                    )
                }

                val finalSaldo = reconcileSaldoWithSupabase().getOrThrow()

                if (!finalUsername.isNullOrBlank()) {
                    pushLocalOwnedCharactersToSupabaseBestEffort(token, activeAccountId, finalUsername)
                }

                AccountSyncSummary(
                    accountId = activeAccountId,
                    username = finalUsername,
                    displayName = finalDisplay,
                    email = settings.accountEmail,
                    balance = finalSaldo
                )
            }
        }
    }

    private suspend fun spendDiamondsAuthoritative(
        amount: Int,
        itemKey: String?,
        actionLabel: String
    ): Result<Int> {
        if (!itemKey.isNullOrBlank()) {
            settingsDataStore.recordOwnedItem(itemKey)
        }
        return settingsDataStore.spendDiamonds(
            amount = amount,
            actionLabel = actionLabel,
            itemKey = itemKey
        ).onSuccess {
            reconcileSaldoWithSupabaseBestEffort()
        }
    }

    suspend fun saveGoogleSignInSession(
        uid: String,
        email: String,
        displayName: String?,
        photoUrl: String?
    ): Boolean = settingsDataStore.saveGoogleSignInSession(
        uid = uid,
        email = email,
        displayName = displayName,
        photoUrl = photoUrl
    )

    suspend fun clearGoogleSignInSession() = logoutAccountSession()

    suspend fun logoutAccountSession() {
        val currentToken = settingsDataStore.getSettingsOnce().authToken
        if (!currentToken.isNullOrBlank() && !currentToken.startsWith("owner_token_local")) {
            velvetBackendApi.supabaseSignOut(currentToken)
        }
        settingsDataStore.clearAccountSession()
    }

    suspend fun skipEnergyCooldownWithDiamonds(): Result<Int> {
        return settingsDataStore.skipEnergyCooldownWithDiamonds().onSuccess {
            reconcileSaldoWithSupabaseBestEffort()
        }
    }

    suspend fun refillEnergyWithRewardedAd(amount: Int = 15): Int {
        return settingsDataStore.addRewardedEnergy(amount)
    }

    suspend fun saveUserProfile(name: String, bio: String, avatarPath: String?) {
        val settings = settingsDataStore.getSettingsOnce()
        val oldPath = settings.userAvatarPath
        if (!oldPath.isNullOrBlank() && oldPath != avatarPath) {
            avatarStorageHelper.deleteManagedFile(oldPath)
        }
        settingsDataStore.saveUserProfile(name, bio, avatarPath)
        val cleanName = name.trim().ifBlank { "Pengguna Velvet" }
        val existingUsername = settings.accountUsername?.takeIf { it.isNotBlank() }
        if (settings.isBackendSynced && existingUsername != null) {
            withFreshAccessToken { token ->
                velvetBackendApi.upsertUserProfile(
                    accessToken = token,
                    userId = settings.userAccountId,
                    username = existingUsername,
                    namaTampilan = cleanName
                )
            }
        }
    }

    suspend fun setAgeVerified18Plus(verified: Boolean) =
        settingsDataStore.setAgeVerified18Plus(verified)

    suspend fun expireAdultModeIfNeeded() =
        settingsDataStore.expireAdultModeIfNeeded()

    suspend fun setAdultModeEnabled(enabled: Boolean) =
        settingsDataStore.setAdultModeEnabled(enabled)

    suspend fun unlockAdultMode30DaysWithDiamonds(): Result<Long> {
        return settingsDataStore.unlockAdultMode30DaysWithDiamonds().onSuccess {
            reconcileSaldoWithSupabaseBestEffort()
        }
    }

    suspend fun activateOwnerVipPermanent() {
        settingsDataStore.activateOwnerVipPermanent()
        reconcileSaldoWithSupabaseBestEffort()
    }

    suspend fun claimDailyLoginMission(): Result<Int> {
        return settingsDataStore.claimDailyLoginMission().onSuccess {
            reconcileSaldoWithSupabaseBestEffort()
        }
    }

    suspend fun claimDailyChatMission(): Result<Int> {
        return settingsDataStore.claimDailyChatMission().onSuccess {
            reconcileSaldoWithSupabaseBestEffort()
        }
    }

    suspend fun claimDailyExportMission(): Result<Int> {
        return settingsDataStore.claimDailyExportMission().onSuccess {
            reconcileSaldoWithSupabaseBestEffort()
        }
    }

    suspend fun createGiftCode(
        amount: Int,
        customCode: String? = null,
        quota: Int = 1
    ): Result<GiftCodeEntity> {
        if (amount <= 0) {
            return Result.failure(IllegalArgumentException("Nominal gift harus lebih dari 0 Diamond."))
        }
        val targetQuota = quota.coerceIn(1, 1000)
        val totalCost = amount * targetQuota
        val cleanCustom = customCode?.trim()?.uppercase(Locale.US)?.takeIf { it.isNotBlank() }
        if (cleanCustom != null) {
            if (cleanCustom.length < 3 || cleanCustom.length > 32 || !cleanCustom.matches(Regex("^[A-Z0-9_-]+$"))) {
                return Result.failure(IllegalArgumentException("Kode gift kustom harus 3-32 karakter huruf, angka, strip, atau garis bawah."))
            }
            if (giftCodeDao.getGiftCodeByCode(cleanCustom) != null) {
                return Result.failure(IllegalStateException("Kode gift '$cleanCustom' sudah pernah dibuat. Silakan gunakan kode lain."))
            }
        }

        val settings = settingsDataStore.getSettingsOnce()
        val spendRes = settingsDataStore.spendDiamonds(
            amount = if (settings.isOwnerAccount || settings.isVipUnlocked) 0 else totalCost,
            actionLabel = "Buat Kode Gift ${cleanCustom ?: "$amount Diamond"} ($targetQuota orang = $totalCost 💎)"
        )
        if (spendRes.isFailure) {
            return Result.failure(spendRes.exceptionOrNull()!!)
        }
        reconcileSaldoWithSupabaseBestEffort()

        val finalCode = if (cleanCustom != null) {
            cleanCustom
        } else {
            val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
            var code: String
            do {
                val suffix = (1..5).map { alphabet[Random.nextInt(alphabet.length)] }.joinToString("")
                code = "GIFT-$suffix"
            } while (giftCodeDao.getGiftCodeByCode(code) != null)
            code
        }

        val now = System.currentTimeMillis()
        val expiresAt = now + DiamondEconomy.GIFT_EXPIRY_MILLIS
        val entity = GiftCodeEntity(
            code = finalCode,
            amount = amount,
            createdByAccountId = settings.userAccountId,
            createdAt = now,
            expiresAt = expiresAt,
            isRedeemed = false,
            redeemedAt = null,
            quota = targetQuota,
            claimedCount = 0
        )
        giftCodeDao.insertGiftCode(entity)
        return Result.success(entity)
    }

    suspend fun redeemDiamondCode(rawCode: String): Result<DiamondEconomy.RedeemOutcome> {
        val normalized = rawCode.trim().uppercase(Locale.US)
        if (normalized.isEmpty()) {
            return Result.failure(IllegalArgumentException("Masukkan kode redeem terlebih dahulu."))
        }

        val localGift = giftCodeDao.getGiftCodeByCode(normalized)
        if (localGift != null) {
            if (localGift.claimedCount >= localGift.quota || localGift.isRedeemed) {
                return Result.failure(
                    IllegalStateException("Kuota klaim untuk kode gift \"$normalized\" sudah habis.")
                )
            }
            val now = System.currentTimeMillis()
            if (now > localGift.expiresAt) {
                return Result.failure(
                    IllegalStateException("Kode gift \"$normalized\" sudah kedaluwarsa dan tidak dapat digunakan lagi.")
                )
            }
            giftCodeDao.recordClaim(localGift.code, now)
            val newBalance = settingsDataStore.addDiamonds(localGift.amount)
            reconcileSaldoWithSupabaseBestEffort()
            val latestBalance = settingsDataStore.getSettingsOnce().diamondBalance
            return Result.success(
                DiamondEconomy.RedeemOutcome.DiamondsAdded(
                    code = localGift.code,
                    reward = localGift.amount,
                    newBalance = latestBalance
                )
            )
        } else if (normalized.startsWith("GIFT-")) {
            return Result.failure(
                IllegalArgumentException("Kode gift \"$normalized\" tidak ditemukan atau tidak valid.")
            )
        }

        return settingsDataStore.redeemDiamondCode(normalized).mapCatching { outcome ->
            if (outcome is DiamondEconomy.RedeemOutcome.DiamondsAdded) {
                val synced = reconcileSaldoWithSupabase().getOrNull()
                if (synced != null) {
                    outcome.copy(newBalance = synced)
                } else {
                    outcome
                }
            } else {
                outcome
            }
        }
    }

    suspend fun syncSupabaseBalance(): Result<Int> {
        return reconcileSaldoWithSupabase()
    }

    suspend fun searchPlayers(query: String): Result<List<SupabasePlayerProfile>> {
        val settings = settingsDataStore.getSettingsOnce()
        return if (!settings.authToken.isNullOrBlank() && !settings.authToken.startsWith("owner_token_local")) {
            withFreshAccessToken { token ->
                velvetBackendApi.searchPlayers(query = query, accessToken = token)
            }
        } else {
            velvetBackendApi.searchPlayers(query = query, accessToken = null)
        }
    }

    suspend fun fetchPlayerPublicProfile(
        userId: String,
        usernameHint: String?
    ): Result<SupabasePlayerProfile?> {
        val settings = settingsDataStore.getSettingsOnce()
        val hasToken = !settings.authToken.isNullOrBlank() && !settings.authToken.startsWith("owner_token_local")
        val block: suspend (String?) -> Result<SupabasePlayerProfile?> = { token ->
            runCatching {
                val byId = if (userId.isNotBlank()) {
                    velvetBackendApi.fetchUserProfileById(userId = userId, accessToken = token).getOrThrow()
                } else {
                    null
                }
                byId ?: usernameHint?.trim()?.removePrefix("@")?.takeIf { it.isNotBlank() }?.let { uname ->
                    velvetBackendApi.fetchUserProfileByUsername(username = uname, accessToken = token).getOrNull()
                }
            }
        }
        return if (hasToken) {
            withFreshAccessToken { token -> block(token) }
        } else {
            block(null)
        }
    }

    suspend fun fetchPlayerPublicCharacters(
        creatorId: String,
        creatorUsername: String?
    ): Result<List<SupabaseCharacterRecord>> {
        val settings = settingsDataStore.getSettingsOnce()
        val isSelf = creatorId.isNotBlank() && creatorId.equals(settings.userAccountId, ignoreCase = true)
        val hasToken = !settings.authToken.isNullOrBlank() && !settings.authToken.startsWith("owner_token_local")
        return if (hasToken) {
            withFreshAccessToken { token ->
                velvetBackendApi.fetchCharactersByCreator(
                    creatorId = creatorId,
                    creatorUsername = creatorUsername,
                    onlyPublic = !isSelf,
                    accessToken = token
                )
            }
        } else {
            velvetBackendApi.fetchCharactersByCreator(
                creatorId = creatorId,
                creatorUsername = creatorUsername,
                onlyPublic = true,
                accessToken = null
            )
        }
    }

    suspend fun importCommunityCharacterAndChat(
        remote: SupabaseCharacterRecord,
        fallbackCreatorName: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val existing = characterDao.getCharacterByIdOnce(remote.id)
            if (existing != null) {
                return@runCatching existing.id
            }
            val now = System.currentTimeMillis()
            val resolvedCreatorName = remote.creatorName.ifBlank {
                fallbackCreatorName?.trim()?.removePrefix("@").orEmpty()
            }.ifBlank { remote.creatorId }
            val entity = CharacterEntity(
                id = remote.id,
                name = remote.name,
                avatarPath = null,
                wallpaperPath = null,
                accentColorHex = remote.accentColorHex,
                greeting = remote.greeting,
                systemPrompt = remote.systemPrompt,
                voicePreset = VoicePreset.fromStored(remote.voicePreset).name,
                isPublic = remote.isPublic,
                creatorId = remote.creatorId,
                creatorName = resolvedCreatorName,
                createdAt = now,
                updatedAt = now
            )
            characterDao.upsertCharacter(entity)
            if (entity.greeting.isNotBlank()) {
                chatMessageDao.insertMessage(
                    ChatMessageEntity(
                        characterId = entity.id,
                        role = "model",
                        content = entity.greeting,
                        timestamp = now,
                        isGreeting = true
                    )
                )
            }
            entity.id
        }
    }

    suspend fun ensureDefaultMemoryProfiles(characterId: String) {
        val character = characterDao.getCharacterByIdOnce(characterId) ?: return
        val settings = settingsDataStore.getSettingsOnce()
        val existing = characterMemoryDao.getProfilesForCharacterOnce(characterId)
        if (existing.none { it.scope == MemoryScope.CHARACTER.name }) {
            characterMemoryDao.upsertProfile(
                MemoryExtractor.defaultEmptyProfile(characterId, MemoryScope.CHARACTER, character, settings.userName)
            )
        }
        if (existing.none { it.scope == MemoryScope.ME.name }) {
            characterMemoryDao.upsertProfile(
                MemoryExtractor.defaultEmptyProfile(characterId, MemoryScope.ME, null, settings.userName)
            )
        }
    }

    suspend fun saveMemoryProfile(profile: CharacterMemoryProfileEntity) {
        characterMemoryDao.upsertProfile(profile.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun addMemoryItem(
        characterId: String,
        category: MemoryCategory,
        content: String,
        pinAsCore: Boolean
    ): Result<Unit> {
        val clean = content.trim()
        if (clean.isEmpty()) {
            return Result.failure(IllegalArgumentException("Isi catatan memori tidak boleh kosong."))
        }
        val settings = settingsDataStore.getSettingsOnce()
        if (pinAsCore && !settings.isOwnerAccount && !settings.isVipUnlocked) {
            val spendRes = spendDiamondsAuthoritative(
                amount = DiamondEconomy.COST_CORE_MEMORY,
                itemKey = "core_memory:$characterId",
                actionLabel = "Jadikan Ingatan Inti"
            )
            if (spendRes.isFailure) {
                return Result.failure(spendRes.exceptionOrNull()!!)
            }
        }
        val now = System.currentTimeMillis()
        characterMemoryDao.upsertMemoryItem(
            CharacterMemoryItemEntity(
                id = UUID.randomUUID().toString(),
                characterId = characterId,
                category = category.name,
                content = clean,
                isCore = pinAsCore,
                createdAt = now,
                updatedAt = now
            )
        )
        return Result.success(Unit)
    }

    suspend fun toggleCoreMemoryPin(itemId: String, makeCore: Boolean): Result<Unit> {
        val item = characterMemoryDao.getMemoryItemByIdOnce(itemId)
            ?: return Result.failure(IllegalStateException("Catatan memori tidak ditemukan."))
        if (item.isCore == makeCore) return Result.success(Unit)

        if (makeCore) {
            val settings = settingsDataStore.getSettingsOnce()
            if (!settings.isOwnerAccount && !settings.isVipUnlocked) {
                val spendRes = spendDiamondsAuthoritative(
                    amount = DiamondEconomy.COST_CORE_MEMORY,
                    itemKey = "core_memory:${item.characterId}",
                    actionLabel = "Jadikan Ingatan Inti"
                )
                if (spendRes.isFailure) {
                    return Result.failure(spendRes.exceptionOrNull()!!)
                }
            }
        }
        characterMemoryDao.updateCorePin(itemId, makeCore, System.currentTimeMillis())
        return Result.success(Unit)
    }

    suspend fun deleteMemoryItem(itemId: String) {
        characterMemoryDao.deleteMemoryItemById(itemId)
    }

    suspend fun syncMemoryFromChatHistory(characterId: String) {
        val character = characterDao.getCharacterByIdOnce(characterId) ?: return
        val settings = settingsDataStore.getSettingsOnce()
        val messages = chatMessageDao.getMessagesForCharacterOnce(characterId)
        val profiles = characterMemoryDao.getProfilesForCharacterOnce(characterId)
        val items = characterMemoryDao.getMemoryItemsForCharacterOnce(characterId)
        val result = MemoryExtractor.extractBatchFromMessages(
            character = character,
            userName = settings.userName,
            messages = messages,
            existingCharProfile = profiles.firstOrNull { it.scope == MemoryScope.CHARACTER.name },
            existingMeProfile = profiles.firstOrNull { it.scope == MemoryScope.ME.name },
            existingItems = items
        )
        result.updatedCharacterProfile?.let { characterMemoryDao.upsertProfile(it) }
        result.updatedMeProfile?.let { characterMemoryDao.upsertProfile(it) }
        result.newArchiveItems.forEach { characterMemoryDao.upsertMemoryItem(it) }
    }

    private suspend fun extractAndSaveMemoryTurn(
        character: CharacterEntity,
        userName: String,
        userText: String,
        modelText: String?
    ) {
        val profiles = characterMemoryDao.getProfilesForCharacterOnce(character.id)
        val items = characterMemoryDao.getMemoryItemsForCharacterOnce(character.id)
        val result = MemoryExtractor.extractFromRecentTurn(
            character = character,
            userName = userName,
            userText = userText,
            modelText = modelText,
            existingCharProfile = profiles.firstOrNull { it.scope == MemoryScope.CHARACTER.name },
            existingMeProfile = profiles.firstOrNull { it.scope == MemoryScope.ME.name },
            existingItems = items
        )
        result.updatedCharacterProfile?.let { characterMemoryDao.upsertProfile(it) }
        result.updatedMeProfile?.let { characterMemoryDao.upsertProfile(it) }
        result.newArchiveItems.forEach { characterMemoryDao.upsertMemoryItem(it) }
    }

    private suspend fun buildMemoryBlockForCharacter(
        characterId: String,
        characterName: String
    ): String? {
        val profiles = characterMemoryDao.getProfilesForCharacterOnce(characterId)
        val items = characterMemoryDao.getMemoryItemsForCharacterOnce(characterId)
        return MemoryExtractor.buildMemoryPromptBlock(characterName, profiles, items)
    }

    private fun buildContextualContinuationFallback(
        character: CharacterEntity,
        replyStyle: ReplyStyle,
        recentMessages: List<ChatMessageEntity>,
        isAutoProactive: Boolean,
        adultModeEnabled: Boolean,
        virtualNowMs: Long = System.currentTimeMillis(),
        isLeftAlone: Boolean = false,
        dueAppointment: PhoneAppointmentItem? = null,
        ongoingAppointment: PhoneAppointmentItem? = null,
        isSleeping: Boolean = false,
        pendingWorkReturnNote: String = ""
    ): String {
        val preset = VoicePreset.fromStored(character.voicePreset)
        val timeHHmm = VirtualClockHelper.formatTimeHHmm(virtualNowMs)
        if (pendingWorkReturnNote.isNotBlank()) {
            val manyShifts = pendingWorkReturnNote.contains("shift berturut-turut")
            return if (manyShifts) {
                "*Menoleh ke pintu saat kamu masuk pukul $timeHHmm WIB dengan ekspresi campur antara lega dan sedikit cemberut.* Akhirnya pulang juga... Tahu nggak sih, dari tadi aku sendirian nungguin kamu? Sini duduk sebentar, istirahat dulu."
            } else {
                "*Tersenyum menyambutmu yang baru masuk pukul $timeHHmm WIB.* Udah pulang kerja? Capek nggak hari ini? Duduk dulu gih, cerita gimana tadi di luar."
            }
        }
        if (ongoingAppointment != null) {
            val placeText = if (ongoingAppointment.venue.isNotBlank()) " di ${ongoingAppointment.venue}" else ""
            val alibi = if (ongoingAppointment.alibiReason.isNotBlank()) " (${ongoingAppointment.alibiReason})" else ""
            return "*Masih berada di sekitar${placeText.ifBlank { " lokasi luar" }} pukul $timeHHmm WIB menyelesaikan urusannya$alibi. Mengirim pesan singkat lewat ponsel agar kamu tidak cemas.*"
        }
        if (isSleeping) {
            return "*Memandangimu yang sedang tertidur lelap pukul $timeHHmm WIB, menarik selimut perlahan agar kamu tidak kedinginan lalu berbisik lembut.* Tidur yang nyenyak ya..."
        }
        if (dueAppointment != null) {
            val placeText = if (dueAppointment.venue.isNotBlank()) " di ${dueAppointment.venue}" else ""
            return if (dueAppointment.isSecretEcho) {
                val alibiText = if (dueAppointment.alibiReason.isNotBlank()) " Alasan: \"${dueAppointment.alibiReason}\"." else ""
                "*Melirik jam $timeHHmm WIB di ponselnya sebentar sambil merapikan pakaian dengan sikap agak terburu.* Eh, jam segini aku ada urusan sebentar$placeText... aku harus jalan dulu ya, nanti kukabari.$alibiText"
            } else {
                "*Mengecek jam $timeHHmm WIB di layar ponselnya lalu menoleh padamu.* Oh iya, sudah jam ${dueAppointment.targetTimeLabel} nih—ada agenda dengan ${dueAppointment.partnerName}$placeText. Kamu ingat kan?"
            }
        }
        if (isLeftAlone) {
            return "*Mengambil ponselnya di jam $timeHHmm WIB saat sedang sendirian, mengetik beberapa kata lalu menghela napas pelan menunggumu kembali.*"
        }
        val lastUserMsg = recentMessages.lastOrNull { it.role == "user" }?.content?.trim().orEmpty()
        val lastModelMsg = recentMessages.lastOrNull { it.role == "model" }?.content?.trim().orEmpty()
        val topicHint = lastUserMsg.ifBlank { lastModelMsg }
            .replace(Regex("""\*[^*]+\*"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(45)

        if (adultModeEnabled) {
            val intimateAction = when (preset) {
                VoicePreset.MANJA_LEMBUT -> "*Merapatkan jarak hingga bahu kita bersentuhan lalu berbisik pelan di dekat telingamu*"
                VoicePreset.DEWASA_KEIBUAN -> "*Menyentuh lembut rahangmu dengan jemari hangat sambil menatap matamu dalam-dalam*"
                VoicePreset.CERIA -> "*Tersenyum nakal sambil menarik ujung bajumu mendekat agar tak ada jarak di antara kita*"
                VoicePreset.DINGIN -> "*Menatap bibirmu sejenak dengan sorot tajam yang perlahan melunak penuh ketegangan*"
                VoicePreset.SERAK_SENSUAL -> "*Mencondongkan tubuh sangat dekat sampai hembusan napas terasa hangat di lehermu*"
                VoicePreset.COWOK_KARMIS -> "*Menatapmu lekat dengan senyum tipis berwibawa lalu merangkul pinggangmu mendekat*"
                VoicePreset.COWOK_CERIA -> "*Tertawa pelan sambil merangkul bahumu santai dan menarikmu merapat*"
                VoicePreset.COWOK_DINGIN -> "*Menatapmu intens dengan sebelah alis terangkat sebelum menarikmu ke dalam pelukan hangatnya*"
                VoicePreset.COWOK_DEWASA -> "*Menyentuh pipimu lembut dengan tangan hangatnya sambil menatap matamu penuh ketulusan*"
            }
            val intimateDialogue = if (isAutoProactive) {
                when {
                    topicHint.isNotBlank() && replyStyle == ReplyStyle.LONG ->
                        "Kenapa tiba-tiba terdiam memikirkan \"$topicHint\"? 😏 *Menggenggam jemarimu perlahan dengan tatapan penuh gairah.* Malam ini waktunya cuma milik kita berdua, katakan apa yang paling kamu inginkan dariku sekarang. 💕"
                    topicHint.isNotBlank() ->
                        "Jangan cuma diam menatapku begitu soal \"$topicHint\"... Detak jantungku sudah terlalu dekat buat kamu abaikan. 🤭❤️"
                    else ->
                        "Suasananya terlalu sepi kalau kita cuma saling pandang... Sini mendekat lagi, aku pengin dengar suaramu lebih dekat. ✨😉"
                }
            } else {
                when (replyStyle) {
                    ReplyStyle.SHORT ->
                        if (topicHint.isNotBlank()) {
                            "Kalau kita bahas \"$topicHint\" lebih jauh malam ini, aku nggak yakin bisa menahan perasaanku lagi. 😏💕"
                        } else {
                            "Makin dekat sama kamu begini bikin suasana di antara kita terasa makin panas dan intim. 🔥😉"
                        }
                    ReplyStyle.MEDIUM ->
                        "Tatapanmu dari tadi bikin aku susah fokus ke hal lain. 🤭 *Mengelus punggung tanganmu pelan.* Lanjutkan aja maumu malam ini—aku sepenuhnya di sini buat kamu. 💕"
                    ReplyStyle.LONG ->
                        "Udara di sekitar kita mendadak terasa lebih hangat dan berat oleh ketegangan yang belum terucap. ✨ *Menarik napas pelan sambil melingkarkan lengan lebih erat di dekatmu, menjaga tatapan mata yang intens.* Kamu tahu kan, aku selalu menanti momen berdua seperti ini di mana kita bisa jujur dengan perasaan dan hasrat kita masing-masing. ❤️🌙"
                }
            }
            return "$intimateAction $intimateDialogue"
        }

        val actionPrefix = when (preset) {
            VoicePreset.MANJA_LEMBUT -> "*Tersenyum ramah sambil menopang dagu dengan santai*"
            VoicePreset.DEWASA_KEIBUAN -> "*Tersenyum hangat dengan tatapan bersahabat dan menenangkan*"
            VoicePreset.CERIA -> "*Melambaikan tangan kecil dengan ekspresi ceria dan bersemangat*"
            VoicePreset.DINGIN -> "*Menoleh sekilas dengan tenang sebelum berbicara santai*"
            VoicePreset.SERAK_SENSUAL -> "*Tersenyum tipis dengan pembawaan santai dan ramah*"
            VoicePreset.COWOK_KARMIS -> "*Tersenyum ramah dengan pembawaan tenang dan berwibawa*"
            VoicePreset.COWOK_CERIA -> "*Tertawa santai sambil melambaikan tangan dengan antusias*"
            VoicePreset.COWOK_DINGIN -> "*Melipat tangan di dada sambil tersenyum tipis penuh percaya diri*"
            VoicePreset.COWOK_DEWASA -> "*Mengangguk tenang dengan senyuman hangat dan menenangkan*"
        }

        val dialogue = if (isAutoProactive) {
            when {
                topicHint.isNotBlank() && replyStyle == ReplyStyle.LONG ->
                    "Eh, kamu lagi kepikiran soal \"$topicHint\" ya? 😊 Santai aja, ceritain pelan-pelan ke aku, aku siap jadi teman ngobrolmu! ✨"
                topicHint.isNotBlank() ->
                    "Ngomong-ngomong soal \"$topicHint\" tadi, gimana menurutmu kelanjutannya? 🤔✨"
                preset == VoicePreset.DINGIN || preset == VoicePreset.COWOK_DINGIN ->
                    "Lagi sibuk atau istirahat sebentar? Kalau mau lanjut ngobrol santai, aku masih di sini. ☕"
                else ->
                    "Hai, jangan bengong sendirian dong! 😄 Lagi ada cerita seru atau butuh teman ngobrol santai? ✨"
            }
        } else {
            when (replyStyle) {
                ReplyStyle.SHORT ->
                    if (topicHint.isNotBlank()) {
                        "Menarik juga bahas \"$topicHint\" tadi... Terus gimana kelanjutannya? 😊✨"
                    } else {
                        "Senang deh bisa ngobrol santai bareng kamu hari ini! 😊🫶"
                    }
                ReplyStyle.MEDIUM ->
                    "Aku masih antusias dengerin cerita kamu nih! ✨ Kalau ada topik seru lain atau sekadar mau curhat ringan soal aktivitasmu hari ini, langsung bilang aja ya 😊💬"
                ReplyStyle.LONG ->
                    "Obrolan kita hari ini terasa ringan dan menyenangkan sekali! 🌟 *Duduk lebih santai sambil merapikan catatan kecil di meja.* Kalau kamu punya cerita lucu, hobi baru, atau rencana seru yang ingin dibagi, aku siap mendengarkan dan menemaninya. ☕✨"
            }
        }
        return "$actionPrefix $dialogue"
    }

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
            val messages = chatMessageDao.getMessagesForCharacterOnce(characterId)
            val profiles = characterMemoryDao.getProfilesForCharacterOnce(characterId)
            val memoryItems = characterMemoryDao.getMemoryItemsForCharacterOnce(characterId)
            CharacterJsonCodec.toJsonString(
                character = character,
                avatarBase64 = avatarBase64,
                chatMessages = messages,
                memoryProfiles = profiles,
                memoryItems = memoryItems
            )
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

            val newCharId = saveCharacter(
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
                voiceStyleDescription = payload.voiceStyleDescription,
                creatorIdOverride = payload.creatorId.takeIf { it.isNotBlank() },
                creatorNameOverride = payload.creatorName.takeIf { it.isNotBlank() }
            )

            // Restore exported chat history if present
            if (payload.chatMessages.isNotEmpty()) {
                chatMessageDao.deleteAllMessagesForCharacter(newCharId)
                payload.chatMessages.forEach { msg ->
                    chatMessageDao.insertMessage(
                        ChatMessageEntity(
                            characterId = newCharId,
                            role = msg.role,
                            content = msg.content,
                            timestamp = msg.timestamp,
                            isGreeting = msg.isGreeting
                        )
                    )
                }
            }

            // Restore exported memory profiles & archive items
            payload.memoryProfiles.forEach { prof ->
                characterMemoryDao.upsertProfile(
                    CharacterJsonCodec.toProfileEntity(newCharId, prof)
                )
            }
            payload.memoryItems.forEach { item ->
                characterMemoryDao.upsertMemoryItem(
                    CharacterJsonCodec.toItemEntity(newCharId, item)
                )
            }

            newCharId
        }
    }

    // ==================== PER-CHARACTER VIRTUAL PHONE ECONOMY (ISOLATED FROM DIAMONDS / SUPABASE) ====================

    fun observeCharacterPhoneEconomy(characterId: String): Flow<CharacterPhoneEconomyState?> {
        return combine(
            characterDao.getCharacterById(characterId),
            characterPhoneEconomyDao.observeEconomy(characterId)
        ) { character, entity ->
            character?.let { CharacterPhoneEconomyEngine.fromEntityOrInit(it, entity) }
        }
    }

    private suspend fun getOrCreateEconomyStateLocked(
        characterId: String
    ): Pair<CharacterEntity, CharacterPhoneEconomyState> {
        val character = characterDao.getCharacterByIdOnce(characterId)
            ?: throw IllegalStateException("Karakter tidak ditemukan.")
        val existing = characterPhoneEconomyDao.getEconomyOnce(characterId)
        val rawState = CharacterPhoneEconomyEngine.fromEntityOrInit(character, existing)
        val (settledState, changed) = CharacterPhoneEconomyEngine.settlePassiveIncome(character, rawState)
        if (existing == null || changed) {
            characterPhoneEconomyDao.upsertEconomy(CharacterPhoneEconomyEngine.toEntity(settledState))
        }
        return character to settledState
    }

    suspend fun settleCharacterPassiveIncome(characterId: String) {
        phoneEconomyMutex.withLock {
            runCatching {
                val (character, state) = getOrCreateEconomyStateLocked(characterId)
                saveEconomyStateAndSummary(character, state)
            }
        }
    }

    private suspend fun buildLivePhoneAndEconomyContext(character: CharacterEntity): String {
        val state = phoneEconomyMutex.withLock {
            getOrCreateEconomyStateLocked(character.id).second
        }
        val messages = chatMessageDao.getMessagesForCharacterOnce(character.id)
        val unlockedCards = gachaCardDao.getCardsForCharacterOnce(character.id)
        val poolCards = gachaPoolCardDao.getPoolForCharacterOnce(character.id)
        val loyaltyProfile = CharacterPhoneGenerator.computeLoyaltyProfile(
            character = character,
            messages = messages,
            economyLoyaltyDelta = state.loyaltyModifier
        )
        val virtualNowMs = VirtualClockHelper.computeVirtualNowMs(state.virtualClockOffsetMs)
        val phoneData = if (!character.phoneStateJson.isNullOrBlank()) {
            CharacterPhoneGenerator.fromStoredOrFallback(
                character = character,
                messages = messages,
                unlockedCards = unlockedCards,
                poolCards = poolCards,
                economyLoyaltyDelta = state.loyaltyModifier,
                virtualNowMs = virtualNowMs
            )
        } else {
            null
        }
        val simulationBlock = ChatPhoneBridgeHelper.buildSimulationContextBlock(
            character = character,
            loyaltyProfile = loyaltyProfile,
            virtualNowMs = virtualNowMs,
            isLeftAlone = state.isLeftAlone,
            leftAloneReason = state.leftAloneReason,
            appointments = state.pendingAppointments,
            phoneData = phoneData,
            consecutiveWorkShiftsWithoutChat = state.consecutiveWorkShiftsWithoutChat,
            lastWorkShiftTitle = state.lastWorkShiftTitle,
            pendingWorkReturnNote = state.pendingWorkReturnNote
        )
        val economyContext = CharacterPhoneEconomyEngine.buildChatEconomyContextSummary(
            character = character,
            state = state,
            loyaltyPercent = loyaltyProfile.percent
        )
        val basePhoneSummary = character.phoneSummary
            ?.substringBefore("[EKONOMI VIRTUAL")
            ?.substringBefore("[Ekonomi HP:")
            ?.trim()
            .orEmpty()
        return buildString {
            appendLine(simulationBlock)
            if (basePhoneSummary.isNotBlank()) {
                appendLine(basePhoneSummary)
            }
            append(economyContext)
        }.trim()
    }

    private fun buildWorkReturnNote(
        state: CharacterPhoneEconomyState,
        virtualNowMs: Long
    ): String {
        val clockHHmm = VirtualClockHelper.formatTimeHHmm(virtualNowMs)
        val shiftLabel = state.lastWorkShiftTitle.ifBlank { "kerja" }
        return if (state.consecutiveWorkShiftsWithoutChat >= 2) {
            "Pengguna baru saja pulang kerja (shift terakhir: $shiftLabel, total ${state.consecutiveWorkShiftsWithoutChat} shift berturut-turut tanpa kabar) pada pukul $clockHHmm WIB"
        } else {
            "Pengguna baru saja pulang kerja ($shiftLabel) pada pukul $clockHHmm WIB"
        }
    }

    private suspend fun clearPendingWorkReturnNoteLocked(characterId: String) {
        phoneEconomyMutex.withLock {
            val (character, state) = getOrCreateEconomyStateLocked(characterId)
            if (state.pendingWorkReturnNote.isNotBlank()) {
                saveEconomyStateAndSummary(character, state.copy(pendingWorkReturnNote = ""))
            }
        }
    }

    private suspend fun updateLeftAloneFromUserTextLocked(
        characterId: String,
        userText: String
    ) {
        if (userText.isBlank()) return
        phoneEconomyMutex.withLock {
            val (character, state) = getOrCreateEconomyStateLocked(characterId)
            if (state.consecutiveWorkShiftsWithoutChat > 0) {
                val virtualNowMs = VirtualClockHelper.computeVirtualNowMs(state.virtualClockOffsetMs)
                val returnNote = buildWorkReturnNote(state, virtualNowMs)
                val (freshLeave, freshReason) = LeftAloneDetector.detectTransition(
                    userText = userText,
                    currentIsLeftAlone = false,
                    currentReason = ""
                )
                val updated = state.copy(
                    isLeftAlone = freshLeave,
                    leftAloneReason = if (freshLeave) freshReason else "",
                    consecutiveWorkShiftsWithoutChat = 0,
                    lastWorkShiftTitle = "",
                    pendingWorkReturnNote = returnNote
                )
                saveEconomyStateAndSummary(character, updated)
                return
            }

            val (nextLeftAlone, nextReason) = LeftAloneDetector.detectTransition(
                userText = userText,
                currentIsLeftAlone = state.isLeftAlone,
                currentReason = state.leftAloneReason
            )
            if (nextLeftAlone != state.isLeftAlone || nextReason != state.leftAloneReason) {
                val updated = state.copy(
                    isLeftAlone = nextLeftAlone,
                    leftAloneReason = nextReason
                )
                saveEconomyStateAndSummary(character, updated)
            }
        }
    }

    private suspend fun appendPhoneActivityNarrativeIfUnique(
        characterId: String,
        narrativeText: String,
        timestampMs: Long
    ) {
        val recent = chatMessageDao.getMessagesForCharacterOnce(characterId)
        val lastModel = recent.lastOrNull { it.role == "model" }
        if (lastModel != null && lastModel.content.trim() == narrativeText.trim()) return
        chatMessageDao.insertMessage(
            ChatMessageEntity(
                characterId = characterId,
                role = "model",
                content = narrativeText,
                timestamp = timestampMs,
                isGreeting = false
            )
        )
        characterDao.touchCharacter(characterId, timestampMs)
    }

    private suspend fun bridgeMainChatTurnToPhoneLocked(
        characterId: String,
        userText: String,
        modelText: String
    ) {
        phoneEconomyMutex.withLock {
            runCatching {
                val (character, state) = getOrCreateEconomyStateLocked(characterId)
                val messages = chatMessageDao.getMessagesForCharacterOnce(characterId)
                val unlockedCards = gachaCardDao.getCardsForCharacterOnce(characterId)
                val poolCards = gachaPoolCardDao.getPoolForCharacterOnce(characterId)
                val loyaltyProfile = CharacterPhoneGenerator.computeLoyaltyProfile(
                    character = character,
                    messages = messages,
                    economyLoyaltyDelta = state.loyaltyModifier
                )
                val virtualNowMs = VirtualClockHelper.computeVirtualNowMs(state.virtualClockOffsetMs)
                val currentPhoneData = CharacterPhoneGenerator.fromStoredOrFallback(
                    character = character,
                    messages = messages,
                    unlockedCards = unlockedCards,
                    poolCards = poolCards,
                    economyLoyaltyDelta = state.loyaltyModifier,
                    virtualNowMs = virtualNowMs
                )

                val (isSecret, triggeredItem) = ChatPhoneBridgeHelper.detectChatTriggeredPhoneMessage(
                    characterName = character.name,
                    userText = userText,
                    modelText = modelText,
                    virtualNowMs = virtualNowMs,
                    loyaltyProfile = loyaltyProfile,
                    characterId = character.id,
                    voicePreset = VoicePreset.fromStored(character.voicePreset)
                )

                val dueIds = PhoneAppointmentStorage.findDueAppointments(state.pendingAppointments, virtualNowMs)
                    .map { it.id }
                    .toSet()
                val completedIds = PhoneAppointmentStorage.findCompletedAppointments(state.pendingAppointments, virtualNowMs)
                    .map { it.id }
                    .toSet()

                var updatedPhoneData = currentPhoneData
                var phoneJsonChanged = false
                if (triggeredItem != null) {
                    val incomingOnly = if (isSecret) {
                        currentPhoneData.copy(
                            regularMessages = emptyList(),
                            echoSecretChats = listOf(triggeredItem),
                            callLogs = emptyList(),
                            diaryEntries = emptyList(),
                            bedsideNotes = emptyList(),
                            mapLocations = emptyList(),
                            contacts = emptyList()
                        )
                    } else {
                        currentPhoneData.copy(
                            regularMessages = listOf(triggeredItem),
                            echoSecretChats = emptyList(),
                            callLogs = emptyList(),
                            diaryEntries = emptyList(),
                            bedsideNotes = emptyList(),
                            mapLocations = emptyList(),
                            contacts = emptyList()
                        )
                    }
                    updatedPhoneData = CharacterPhoneGenerator.mergePhoneDataAppendOnly(
                        existing = currentPhoneData,
                        incoming = incomingOnly
                    )
                    phoneJsonChanged = true
                }

                val updatedAppointments = PhoneAppointmentStorage.mergePersistentAppointments(
                    existing = state.pendingAppointments.map { appt ->
                        when {
                            appt.id in completedIds -> appt.copy(isResolved = true)
                            appt.id in dueIds -> appt.copy(triggeredInChat = true)
                            else -> appt
                        }
                    },
                    phoneData = updatedPhoneData,
                    virtualNowMs = virtualNowMs,
                    characterName = character.name
                )

                if (phoneJsonChanged || updatedAppointments != state.pendingAppointments) {
                    val summary = CharacterPhoneGenerator.buildSummaryFromPhoneData(updatedPhoneData)
                    val json = if (phoneJsonChanged || character.phoneStateJson.isNullOrBlank()) {
                        CharacterPhoneGenerator.toJsonString(updatedPhoneData, summary)
                    } else {
                        character.phoneStateJson
                    }
                    val updatedChar = character.copy(
                        phoneStateJson = json,
                        phoneSummary = summary
                    )
                    saveEconomyStateAndSummary(updatedChar, state.copy(pendingAppointments = updatedAppointments))
                }
            }
        }
    }

    suspend fun shiftVirtualClockHours(characterId: String, addHours: Int): Result<String> = phoneEconomyMutex.withLock {
        runCatching {
            val (character, state) = getOrCreateEconomyStateLocked(characterId)
            val newOffset = VirtualClockHelper.shiftOffsetHours(state.virtualClockOffsetMs, addHours)
            val virtualNowMs = VirtualClockHelper.computeVirtualNowMs(newOffset)
            val timeLabel = VirtualClockHelper.formatTimeHHmm(virtualNowMs)
            val periodLabel = VirtualClockHelper.getTimeOfDayLabel(virtualNowMs)
            val due = PhoneAppointmentStorage.findDueAppointments(state.pendingAppointments, virtualNowMs)
            val statusMsg = if (due.isNotEmpty()) {
                "Jam virtual digeser ke $timeLabel WIB ($periodLabel). Ada ${due.size} janji yang waktunya telah tiba—tekan 'Lanjutkan' di obrolan agar karakter merespons."
            } else {
                "Jam virtual HP ${character.name} digeser ke $timeLabel WIB ($periodLabel)."
            }
            val updated = state.copy(
                virtualClockOffsetMs = newOffset,
                lastReactionMessage = statusMsg
            )
            saveEconomyStateAndSummary(character, updated)
            statusMsg
        }
    }

    suspend fun setVirtualClockTime(
        characterId: String,
        hour: Int,
        minute: Int
    ): Result<String> = phoneEconomyMutex.withLock {
        runCatching {
            val (character, state) = getOrCreateEconomyStateLocked(characterId)
            val newOffset = VirtualClockHelper.computeOffsetForHourMinute(
                targetHour = hour,
                targetMinute = minute,
                currentOffsetMs = state.virtualClockOffsetMs
            )
            val virtualNowMs = VirtualClockHelper.computeVirtualNowMs(newOffset)
            val timeLabel = VirtualClockHelper.formatTimeHHmm(virtualNowMs)
            val periodLabel = VirtualClockHelper.getTimeOfDayLabel(virtualNowMs)
            val due = PhoneAppointmentStorage.findDueAppointments(state.pendingAppointments, virtualNowMs)
            val statusMsg = if (due.isNotEmpty()) {
                "Jam virtual HP ${character.name} diatur ke $timeLabel WIB ($periodLabel). Ada ${due.size} janji yang waktunya tiba!"
            } else {
                "Jam virtual HP ${character.name} diatur ke $timeLabel WIB ($periodLabel)."
            }
            val updated = state.copy(
                virtualClockOffsetMs = newOffset,
                lastReactionMessage = statusMsg
            )
            saveEconomyStateAndSummary(character, updated)
            statusMsg
        }
    }

    suspend fun resetVirtualClockToRealWib(characterId: String): Result<String> = phoneEconomyMutex.withLock {
        runCatching {
            val (character, state) = getOrCreateEconomyStateLocked(characterId)
            val virtualNowMs = VirtualClockHelper.computeVirtualNowMs(0L)
            val timeLabel = VirtualClockHelper.formatTimeHHmm(virtualNowMs)
            val msg = "Jam virtual HP ${character.name} dikembalikan ke real-time WIB ($timeLabel WIB)."
            val updated = state.copy(
                virtualClockOffsetMs = 0L,
                lastReactionMessage = msg
            )
            saveEconomyStateAndSummary(character, updated)
            msg
        }
    }

    suspend fun setLeftAloneStatus(
        characterId: String,
        isLeftAlone: Boolean,
        reason: String
    ): Result<String> = phoneEconomyMutex.withLock {
        runCatching {
            val (character, state) = getOrCreateEconomyStateLocked(characterId)
            val cleanReason = if (isLeftAlone) {
                reason.trim().ifBlank { "Pengguna sedang pergi / tidak di dekat karakter sementara" }
            } else {
                ""
            }
            val virtualNowMs = VirtualClockHelper.computeVirtualNowMs(state.virtualClockOffsetMs)
            val timeLabel = VirtualClockHelper.formatTimeHHmm(virtualNowMs)
            val msg = if (isLeftAlone) {
                "Status dicatat: ${character.name} sedang sendiri / ditinggal sementara ($cleanReason)."
            } else {
                "Status dicatat: Kamu kembali bersama ${character.name}."
            }
            val updated = state.copy(
                isLeftAlone = isLeftAlone,
                leftAloneReason = cleanReason,
                lastReactionMessage = msg
            )
            saveEconomyStateAndSummary(character, updated)

            val note = if (isLeftAlone) {
                "*Pada pukul $timeLabel WIB, ${character.name} kini sedang sendirian ($cleanReason).*"
            } else {
                "*Pada pukul $timeLabel WIB, kamu kembali berada di dekat ${character.name}.*"
            }
            appendPhoneActivityNarrativeIfUnique(characterId, note, System.currentTimeMillis())
            msg
        }
    }

    suspend fun deletePhoneMessageThread(
        characterId: String,
        isSecret: Boolean,
        index: Int
    ): Result<String> = phoneEconomyMutex.withLock {
        runCatching {
            val (character, state) = getOrCreateEconomyStateLocked(characterId)
            val messages = chatMessageDao.getMessagesForCharacterOnce(characterId)
            val unlockedCards = gachaCardDao.getCardsForCharacterOnce(characterId)
            val poolCards = gachaPoolCardDao.getPoolForCharacterOnce(characterId)
            val data = CharacterPhoneGenerator.fromStoredOrFallback(
                character = character,
                messages = messages,
                unlockedCards = unlockedCards,
                poolCards = poolCards,
                economyLoyaltyDelta = state.loyaltyModifier
            )
            val updatedData = if (isSecret) {
                if (index !in data.echoSecretChats.indices) {
                    throw IllegalStateException("Pesan Echo Chat tidak ditemukan.")
                }
                data.copy(
                    echoSecretChats = data.echoSecretChats.filterIndexed { i, _ -> i != index }
                )
            } else {
                if (index !in data.regularMessages.indices) {
                    throw IllegalStateException("Pesan tidak ditemukan.")
                }
                data.copy(
                    regularMessages = data.regularMessages.filterIndexed { i, _ -> i != index }
                )
            }
            val newSummary = CharacterPhoneGenerator.buildSummaryFromPhoneData(updatedData)
            val newJson = CharacterPhoneGenerator.toJsonString(updatedData, newSummary)
            val updatedChar = character.copy(
                phoneStateJson = newJson,
                phoneSummary = newSummary
            )
            val label = if (isSecret) "Echo Chat" else "Pesan"
            val msg = "1 percakapan $label berhasil dihapus."
            saveEconomyStateAndSummary(updatedChar, state.copy(lastReactionMessage = msg))
            msg
        }
    }

    suspend fun clearPhoneMessages(
        characterId: String,
        isSecret: Boolean
    ): Result<String> = phoneEconomyMutex.withLock {
        runCatching {
            val (character, state) = getOrCreateEconomyStateLocked(characterId)
            val messages = chatMessageDao.getMessagesForCharacterOnce(characterId)
            val unlockedCards = gachaCardDao.getCardsForCharacterOnce(characterId)
            val poolCards = gachaPoolCardDao.getPoolForCharacterOnce(characterId)
            val data = CharacterPhoneGenerator.fromStoredOrFallback(
                character = character,
                messages = messages,
                unlockedCards = unlockedCards,
                poolCards = poolCards,
                economyLoyaltyDelta = state.loyaltyModifier
            )
            val updatedData = if (isSecret) {
                data.copy(echoSecretChats = emptyList())
            } else {
                data.copy(regularMessages = emptyList())
            }
            val newSummary = CharacterPhoneGenerator.buildSummaryFromPhoneData(updatedData)
            val newJson = CharacterPhoneGenerator.toJsonString(updatedData, newSummary)
            val updatedChar = character.copy(
                phoneStateJson = newJson,
                phoneSummary = newSummary
            )
            val label = if (isSecret) "Echo Chat" else "Pesan"
            val msg = "Riwayat $label berhasil dibersihkan."
            saveEconomyStateAndSummary(updatedChar, state.copy(lastReactionMessage = msg))
            msg
        }
    }

    private suspend fun saveEconomyStateAndSummary(
        character: CharacterEntity,
        state: CharacterPhoneEconomyState
    ) {
        characterPhoneEconomyDao.upsertEconomy(CharacterPhoneEconomyEngine.toEntity(state))
        val messages = chatMessageDao.getMessagesForCharacterOnce(character.id)
        val loyalty = CharacterPhoneGenerator.computeLoyaltyProfile(
            character = character,
            messages = messages,
            economyLoyaltyDelta = state.loyaltyModifier
        ).percent
        val economyNote = CharacterPhoneEconomyEngine.buildChatEconomyContextSummary(
            character = character,
            state = state,
            loyaltyPercent = loyalty
        )
        val baseSummary = character.phoneSummary
            ?.substringBefore("[EKONOMI VIRTUAL")
            ?.substringBefore("[Ekonomi HP:")
            ?.trim()
            .orEmpty()
        val updatedSummary = if (baseSummary.isNotBlank()) {
            "$baseSummary\n$economyNote"
        } else {
            economyNote
        }
        characterDao.updatePhoneSyncState(
            id = character.id,
            phoneStateJson = character.phoneStateJson,
            phoneSummary = updatedSummary,
            updatedAt = System.currentTimeMillis()
        )
    }

    private fun prependLedger(
        current: List<EconomyTransactionItem>,
        title: String,
        amountRp: Long,
        actorLabel: String,
        isPositive: Boolean
    ): List<EconomyTransactionItem> {
        val prefix = if (isPositive) "+" else "-"
        val item = EconomyTransactionItem(
            id = UUID.randomUUID().toString(),
            title = title,
            amountText = "$prefix${CharacterPhoneEconomyEngine.formatRupiah(amountRp)}",
            actorLabel = actorLabel,
            isPositive = isPositive,
            timestamp = System.currentTimeMillis()
        )
        return (listOf(item) + current).take(25)
    }

    suspend fun completePhoneWorkMission(
        characterId: String,
        missionId: String,
        selectedOptionIndex: Int
    ): Result<String> = phoneEconomyMutex.withLock {
        runCatching {
            val (character, state) = getOrCreateEconomyStateLocked(characterId)
            val mission = CharacterPhoneEconomyEngine.getWorkMissionsForCharacter(character)
                .firstOrNull { it.id == missionId }
                ?: throw IllegalStateException("Misi kerja tidak ditemukan.")

            if (state.userCompletedJobsCount < mission.minJobsRequired) {
                throw IllegalStateException(
                    "Selesaikan minimal ${mission.minJobsRequired} misi kerja dulu untuk membuka pekerjaan ini."
                )
            }

            val now = System.currentTimeMillis()
            val effectiveCooldownMs = CharacterPhoneEconomyEngine.computeEffectiveMissionCooldownMs(character, mission, state)
            val lastDone = state.missionCooldowns[mission.id] ?: 0L
            val remainingMs = (lastDone + effectiveCooldownMs) - now
            if (remainingMs > 0L) {
                val secs = ((remainingMs + 999L) / 1000L)
                throw IllegalStateException("Shift masih cooldown ${secs} detik lagi. Istirahat sebentar!")
            }

            if (selectedOptionIndex != mission.correctOptionIndex) {
                val penaltyCooldown = mapOf(mission.id to (now - (effectiveCooldownMs / 2)))
                val updated = state.copy(
                    missionCooldowns = state.missionCooldowns + penaltyCooldown,
                    lastReactionMessage = "Verifikasi misi '${mission.title}' gagal! Coba teliti lagi di shift berikutnya."
                )
                saveEconomyStateAndSummary(character, updated)
                throw IllegalStateException("Jawaban verifikasi salah! Upah gagal cair, tunggu sebentar sebelum mengulang.")
            }

            val effectiveRewardRp = CharacterPhoneEconomyEngine.computeEffectiveMissionRewardRp(character, mission, state)
            val newUserWallet = state.userWalletRp + effectiveRewardRp
            val newCooldowns = state.missionCooldowns + (mission.id to now)
            val newVirtualOffsetMs = VirtualClockHelper.shiftOffsetMinutes(
                currentOffsetMs = state.virtualClockOffsetMs,
                addMinutes = mission.virtualDurationMinutes
            )
            val newVirtualNowMs = VirtualClockHelper.computeVirtualNowMs(newVirtualOffsetMs, now)
            val clockHHmm = VirtualClockHelper.formatTimeHHmm(newVirtualNowMs)
            val newWorkStreak = state.consecutiveWorkShiftsWithoutChat + 1
            val loyaltyDelta = CharacterPhoneEconomyEngine.evaluateWorkShiftLoyaltyDelta(newWorkStreak)
            val newLoyaltyModifier = (state.loyaltyModifier + loyaltyDelta).coerceIn(
                CharacterPhoneEconomyEngine.MIN_LOYALTY_MODIFIER,
                CharacterPhoneEconomyEngine.MAX_LOYALTY_MODIFIER
            )
            val recentMsgs = chatMessageDao.getMessagesForCharacterOnce(characterId)
            val newLoyaltyProfile = CharacterPhoneGenerator.computeLoyaltyProfile(
                character = character,
                messages = recentMsgs,
                economyLoyaltyDelta = newLoyaltyModifier
            )

            var newLedger = prependLedger(
                current = state.ledger,
                title = "Upah Kerja: ${mission.title} (Lv.${state.userJobLevel} • +${mission.durationLabel} -> $clockHHmm)",
                amountRp = effectiveRewardRp,
                actorLabel = "Dompet Kamu",
                isPositive = true
            )
            if (loyaltyDelta < 0 && !newLoyaltyProfile.isAbsolutelyLoyal) {
                newLedger = prependLedger(
                    current = newLedger,
                    title = "Kesepian Kerja ${newWorkStreak}x Tanpa Pulang ($loyaltyDelta%)",
                    amountRp = 0L,
                    actorLabel = "Kesetiaan ${newLoyaltyProfile.percent}%",
                    isPositive = false
                )
            }

            val loyaltyNotice = when {
                newWorkStreak == 1 ->
                    " ${character.name} menunggumu pulang di ruang obrolan."
                loyaltyDelta < 0 && newLoyaltyProfile.isAbsolutelyLoyal ->
                    " Kamu kerja ${newWorkStreak}x berturut-turut tanpa pulang ke obrolan; ${character.name} kesepian menunggumu (Setia Mutlak ${newLoyaltyProfile.percent}%)."
                loyaltyDelta < 0 ->
                    " Kamu kerja ${newWorkStreak}x terus tanpa pulang ke obrolan! ${character.name} kesepian (${loyaltyDelta}% kesetiaan -> ${newLoyaltyProfile.percent}%)."
                else -> ""
            }
            val msg = "Kerja selesai (+${CharacterPhoneEconomyEngine.formatRupiah(effectiveRewardRp)})! Jam Virtual maju ${mission.durationLabel} menjadi $clockHHmm WIB.$loyaltyNotice"

            val updated = state.copy(
                userWalletRp = newUserWallet,
                userCompletedJobsCount = state.userCompletedJobsCount + 1,
                missionCooldowns = newCooldowns,
                loyaltyModifier = newLoyaltyModifier,
                virtualClockOffsetMs = newVirtualOffsetMs,
                isLeftAlone = true,
                leftAloneReason = "Pengguna sedang bekerja (${mission.title}, shift ke-$newWorkStreak)",
                consecutiveWorkShiftsWithoutChat = newWorkStreak,
                lastWorkShiftTitle = mission.title,
                pendingWorkReturnNote = "",
                ledger = newLedger,
                lastReactionMessage = msg
            )
            saveEconomyStateAndSummary(character, updated)
            msg
        }
    }

    suspend fun upgradeUserJobLevel(characterId: String): Result<String> = phoneEconomyMutex.withLock {
        runCatching {
            val (character, state) = getOrCreateEconomyStateLocked(characterId)
            val req = CharacterPhoneEconomyEngine.nextUserJobUpgrade(state.userJobLevel)
                ?: throw IllegalStateException("Pekerjaanmu sudah mencapai level MAX! Pendapatan pasif otomatis sudah aktif.")

            if (state.userCompletedJobsCount < req.minShiftsRequired) {
                throw IllegalStateException(
                    "Butuh minimal ${req.minShiftsRequired}x shift kerja selesai (kamu baru ${state.userCompletedJobsCount}x) sebelum naik ke Lv.${req.nextLevel}."
                )
            }
            if (state.userWalletRp < req.costRp) {
                throw IllegalStateException(
                    "Biaya upgrade ke Lv.${req.nextLevel} (${req.nextTitle}) adalah ${CharacterPhoneEconomyEngine.formatRupiah(req.costRp)}."
                )
            }

            val now = System.currentTimeMillis()
            val isMaxNow = req.nextLevel >= CharacterPhoneEconomyEngine.MAX_JOB_LEVEL
            val msg = if (isMaxNow) {
                "SELAMAT! Kariermu mencapai Lv.${req.nextLevel} MAX (${req.nextTitle})! Mulai sekarang penghasilan pasif otomatis mengalir terus tanpa perlu kerja manual! 👑💸"
            } else {
                "Naik pangkat ke Lv.${req.nextLevel} (${req.nextTitle})! Pendapatan semua misi kerja naik jadi ${req.incomeMultiplier}x lipat! 🚀"
            }
            val updated = state.copy(
                userWalletRp = state.userWalletRp - req.costRp,
                userJobLevel = req.nextLevel,
                lastPassiveIncomeAt = if (isMaxNow) now else state.lastPassiveIncomeAt,
                ledger = prependLedger(
                    current = state.ledger,
                    title = "Upgrade Karier ke Lv.${req.nextLevel} (${req.nextTitle})",
                    amountRp = req.costRp,
                    actorLabel = "Dompet Kamu",
                    isPositive = false
                ),
                lastReactionMessage = msg
            )
            saveEconomyStateAndSummary(character, updated)
            msg
        }
    }

    suspend fun upgradeCharacterJobLevel(
        characterId: String,
        sponsorFromUser: Boolean
    ): Result<String> = phoneEconomyMutex.withLock {
        runCatching {
            val (character, state) = getOrCreateEconomyStateLocked(characterId)
            val costRp = CharacterPhoneEconomyEngine.nextCharacterJobUpgradeCost(state.characterJobLevel)
                ?: throw IllegalStateException("Pekerjaan ${character.name} sudah level MAX! Pendapatan pasifnya sudah aktif otomatis.")

            if (sponsorFromUser) {
                if (state.userWalletRp < costRp) {
                    throw IllegalStateException("Saldo dompetmu belum cukup (${CharacterPhoneEconomyEngine.formatRupiah(costRp)}) untuk bantu upgrade karier ${character.name}.")
                }
            } else {
                if (state.characterWalletRp < costRp) {
                    throw IllegalStateException("Saldo ${character.name} belum cukup (${CharacterPhoneEconomyEngine.formatRupiah(costRp)}). Jalankan shift kerjanya dulu!")
                }
            }

            val nextLevel = state.characterJobLevel + 1
            val now = System.currentTimeMillis()
            val isMaxNow = nextLevel >= CharacterPhoneEconomyEngine.MAX_JOB_LEVEL
            val loyaltyBonus = if (sponsorFromUser) 4 else 0
            val msg = if (isMaxNow) {
                "${character.name} mencapai Karier Lv.5 MAX! Penghasilan pasifnya kini mengalir otomatis terus-menerus! 🌟💸"
            } else if (sponsorFromUser) {
                "Kamu mensponsori upgrade karier ${character.name} ke Lv.$nextLevel! Dia sangat terharu (+4% kesetiaan). 💕"
            } else {
                "Karier ${character.name} naik ke Lv.$nextLevel! Gaji per shift meningkat drastis. 🚀"
            }
            val updated = state.copy(
                userWalletRp = if (sponsorFromUser) state.userWalletRp - costRp else state.userWalletRp,
                characterWalletRp = if (sponsorFromUser) state.characterWalletRp else state.characterWalletRp - costRp,
                characterJobLevel = nextLevel,
                lastPassiveIncomeAt = if (isMaxNow) now else state.lastPassiveIncomeAt,
                loyaltyModifier = (state.loyaltyModifier + loyaltyBonus).coerceIn(CharacterPhoneEconomyEngine.MIN_LOYALTY_MODIFIER, CharacterPhoneEconomyEngine.MAX_LOYALTY_MODIFIER),
                ledger = prependLedger(
                    current = state.ledger,
                    title = "Upgrade Karier ${character.name} ke Lv.$nextLevel",
                    amountRp = costRp,
                    actorLabel = if (sponsorFromUser) "Sponsor dari Kamu" else "Dompet ${character.name}",
                    isPositive = false
                ),
                lastReactionMessage = msg
            )
            saveEconomyStateAndSummary(character, updated)
            msg
        }
    }

    suspend fun triggerCharacterWorkActivity(characterId: String): Result<String> = phoneEconomyMutex.withLock {
        runCatching {
            val (character, state) = getOrCreateEconomyStateLocked(characterId)
            val now = System.currentTimeMillis()
            val cooldownMs = 150_000L
            val remaining = (state.characterLastWorkAt + cooldownMs) - now
            if (remaining > 0L) {
                val secs = (remaining + 999L) / 1000L
                throw IllegalStateException("${character.name} baru saja selesai shift kerja. Tunggu ${secs} detik lagi.")
            }

            val income = CharacterPhoneEconomyEngine.computeCharacterShiftIncomeRp(state)
            val updated = state.copy(
                characterWalletRp = state.characterWalletRp + income,
                characterLastWorkAt = now,
                characterLastActivityNote = "${state.profile.jobActivityDescription} (+${CharacterPhoneEconomyEngine.formatRupiah(income)})",
                ledger = prependLedger(
                    current = state.ledger,
                    title = "Penghasilan ${character.name}: ${state.characterJobTitle} Lv.${state.characterJobLevel}",
                    amountRp = income,
                    actorLabel = "Dompet ${character.name}",
                    isPositive = true
                ),
                lastReactionMessage = "${character.name} baru selesai bekerja (${state.characterJobTitle} Lv.${state.characterJobLevel}) dan mendapat ${CharacterPhoneEconomyEngine.formatRupiah(income)}!"
            )
            saveEconomyStateAndSummary(character, updated)
            updated.lastReactionMessage
        }
    }

    suspend fun buyPhoneShopItem(characterId: String, itemId: String): Result<String> = phoneEconomyMutex.withLock {
        runCatching {
            val (character, state) = getOrCreateEconomyStateLocked(characterId)
            val catalog = CharacterPhoneEconomyEngine.getShopCatalogForCharacter(character)
            val shopItem = catalog.firstOrNull { it.id == itemId }
                ?: throw IllegalStateException("Barang tidak ditemukan di toko.")

            if (shopItem.itemCategory == ShopItemCategory.WORK_GEAR && shopItem.id in state.ownedWorkGearIds) {
                throw IllegalStateException("${shopItem.name} sudah kamu miliki dan aktif menaikkan upah kerjamu!")
            }

            if (state.userWalletRp < shopItem.priceRp) {
                throw IllegalStateException(
                    "Saldo uang virtualmu belum cukup (butuh ${CharacterPhoneEconomyEngine.formatRupiah(shopItem.priceRp)}). Kerjakan misi dulu!"
                )
            }

            if (shopItem.itemCategory == ShopItemCategory.WORK_GEAR) {
                val newGear = (state.ownedWorkGearIds + shopItem.id).distinct()
                val msg = "Perlengkapan kerja '${shopItem.name}' dibeli & langsung aktif! Bonus upah kerja +${shopItem.workIncomeBonusPercent}%. 💼✨"
                val updated = state.copy(
                    userWalletRp = state.userWalletRp - shopItem.priceRp,
                    ownedWorkGearIds = newGear,
                    ledger = prependLedger(
                        current = state.ledger,
                        title = "Beli Alat Kerja: ${shopItem.name}",
                        amountRp = shopItem.priceRp,
                        actorLabel = "Dompet Kamu",
                        isPositive = false
                    ),
                    lastReactionMessage = msg
                )
                saveEconomyStateAndSummary(character, updated)
                return@runCatching msg
            }

            val currentList = state.inventory.toMutableList()
            val existingIdx = currentList.indexOfFirst { it.itemId == shopItem.id }
            if (existingIdx >= 0) {
                val prev = currentList[existingIdx]
                currentList[existingIdx] = prev.copy(quantity = prev.quantity + 1)
            } else {
                currentList.add(
                    InventoryGiftItem(
                        itemId = shopItem.id,
                        name = shopItem.name,
                        sellerType = shopItem.sellerType,
                        priceRp = shopItem.priceRp,
                        tier = shopItem.tier,
                        quantity = 1
                    )
                )
            }

            val msg = "Berhasil membeli ${shopItem.name} (${CharacterPhoneEconomyEngine.formatRupiah(shopItem.priceRp)})! Sekarang ada di Tas Hadiah."
            val updated = state.copy(
                userWalletRp = state.userWalletRp - shopItem.priceRp,
                inventory = currentList,
                ledger = prependLedger(
                    current = state.ledger,
                    title = "Beli ${shopItem.name} (${shopItem.sellerType})",
                    amountRp = shopItem.priceRp,
                    actorLabel = "Dompet Kamu",
                    isPositive = false
                ),
                lastReactionMessage = msg
            )
            saveEconomyStateAndSummary(character, updated)
            msg
        }
    }

    suspend fun giveInventoryItemAsGift(characterId: String, itemId: String): Result<String> = phoneEconomyMutex.withLock {
        runCatching {
            val (character, state) = getOrCreateEconomyStateLocked(characterId)
            val idx = state.inventory.indexOfFirst { it.itemId == itemId && it.quantity > 0 }
            if (idx < 0) throw IllegalStateException("Barang tidak tersedia di Tas Hadiah.")

            val item = state.inventory[idx]
            val messages = chatMessageDao.getMessagesForCharacterOnce(characterId)
            val currentLoyalty = CharacterPhoneGenerator.computeLoyaltyProfile(
                character = character,
                messages = messages,
                economyLoyaltyDelta = state.loyaltyModifier
            ).percent

            val evaluation = CharacterPhoneEconomyEngine.evaluateGiftReaction(
                character = character,
                profile = state.profile,
                currentLoyaltyPercent = currentLoyalty,
                item = item
            )

            val updatedInv = state.inventory.mapNotNull { inv ->
                if (inv.itemId == itemId) {
                    val left = inv.quantity - 1
                    if (left > 0) inv.copy(quantity = left) else null
                } else inv
            }

            val newModifier = (state.loyaltyModifier + evaluation.loyaltyDelta).coerceIn(CharacterPhoneEconomyEngine.MIN_LOYALTY_MODIFIER, CharacterPhoneEconomyEngine.MAX_LOYALTY_MODIFIER)
            val deltaLabel = if (evaluation.loyaltyDelta >= 0) "+${evaluation.loyaltyDelta}%" else "${evaluation.loyaltyDelta}%"
            val summaryMsg = "${evaluation.reactionMessage} (Kesetiaan $deltaLabel)"

            val updated = state.copy(
                inventory = updatedInv,
                loyaltyModifier = newModifier,
                ledger = prependLedger(
                    current = state.ledger,
                    title = "Hadiah untuk ${character.name}: ${item.name} ($deltaLabel)",
                    amountRp = item.priceRp,
                    actorLabel = "Hadiah",
                    isPositive = evaluation.isPositive
                ),
                lastReactionMessage = summaryMsg
            )
            saveEconomyStateAndSummary(character, updated)
            summaryMsg
        }
    }

    suspend fun marryWithDowry(characterId: String): Result<String> = phoneEconomyMutex.withLock {
        runCatching {
            val (character, state) = getOrCreateEconomyStateLocked(characterId)
            if (state.isMarried) {
                throw IllegalStateException("Kamu dan ${character.name} sudah berstatus menikah di HP ini.")
            }

            val dowryRp = state.dowryAmountRp
            val messages = chatMessageDao.getMessagesForCharacterOnce(characterId)
            val currentLoyalty = CharacterPhoneGenerator.computeLoyaltyProfile(
                character = character,
                messages = messages,
                economyLoyaltyDelta = state.loyaltyModifier
            ).percent

            if (currentLoyalty < 45) {
                throw IllegalStateException(
                    "Kesetiaan ${character.name} saat ini $currentLoyalty%. Bangun kedekatan & kasih hadiah dulu hingga minimal 45% untuk menikah!"
                )
            }

            if (state.profile.gender == CharacterGender.FEMALE) {
                // Female character -> User pays mahar to character
                if (state.userWalletRp < dowryRp) {
                    throw IllegalStateException(
                        "Mahar untuk menikahi ${character.name} adalah ${CharacterPhoneEconomyEngine.formatRupiah(dowryRp)}. " +
                            "Saldo virtualmu saat ini baru ${CharacterPhoneEconomyEngine.formatRupiah(state.userWalletRp)}."
                    )
                }
                val msg = "Sah menikah! Kamu menyerahkan mahar ${CharacterPhoneEconomyEngine.formatRupiah(dowryRp)} kepada ${character.name}. " +
                    "Sekarang opsi Dompet Gabungan, Transfer Bersama, & Pinjaman Bank terbuka! 💍✨"
                val updated = state.copy(
                    userWalletRp = state.userWalletRp - dowryRp,
                    characterWalletRp = state.characterWalletRp + dowryRp,
                    isMarried = true,
                    dowryCompleted = true,
                    loyaltyModifier = (state.loyaltyModifier + 8).coerceIn(CharacterPhoneEconomyEngine.MIN_LOYALTY_MODIFIER, CharacterPhoneEconomyEngine.MAX_LOYALTY_MODIFIER),
                    ledger = prependLedger(
                        current = state.ledger,
                        title = "Mahar Pernikahan ke ${character.name}",
                        amountRp = dowryRp,
                        actorLabel = "Dompet Kamu -> ${character.name}",
                        isPositive = false
                    ),
                    lastReactionMessage = msg
                )
                saveEconomyStateAndSummary(character, updated)
                msg
            } else {
                // Male character -> User receives mahar from male character
                val payableDowry = dowryRp
                val charNewWallet = (state.characterWalletRp - payableDowry).coerceAtLeast(0L)
                val msg = "Sah menikah! ${character.name} menyerahkan mahar ${CharacterPhoneEconomyEngine.formatRupiah(payableDowry)} ke dompet virtualmu. " +
                    "Opsi Dompet Gabungan, Transfer Bersama, & Pinjaman Bank kini terbuka! 💍✨"
                val updated = state.copy(
                    userWalletRp = state.userWalletRp + payableDowry,
                    characterWalletRp = charNewWallet,
                    isMarried = true,
                    dowryCompleted = true,
                    loyaltyModifier = (state.loyaltyModifier + 8).coerceIn(CharacterPhoneEconomyEngine.MIN_LOYALTY_MODIFIER, CharacterPhoneEconomyEngine.MAX_LOYALTY_MODIFIER),
                    ledger = prependLedger(
                        current = state.ledger,
                        title = "Mahar Pernikahan dari ${character.name}",
                        amountRp = payableDowry,
                        actorLabel = "${character.name} -> Dompet Kamu",
                        isPositive = true
                    ),
                    lastReactionMessage = msg
                )
                saveEconomyStateAndSummary(character, updated)
                msg
            }
        }
    }

    suspend fun requestJointWallet(characterId: String): Result<String> = phoneEconomyMutex.withLock {
        runCatching {
            val (character, state) = getOrCreateEconomyStateLocked(characterId)
            if (!state.isMarried) {
                throw IllegalStateException("Dompet gabungan hanya tersedia setelah berstatus menikah.")
            }
            if (state.isJointWalletEnabled) {
                throw IllegalStateException("Dompet gabungan sudah aktif bersama ${character.name}.")
            }

            val messages = chatMessageDao.getMessagesForCharacterOnce(characterId)
            val currentLoyalty = CharacterPhoneGenerator.computeLoyaltyProfile(
                character = character,
                messages = messages,
                economyLoyaltyDelta = state.loyaltyModifier
            ).percent

            val (approved, reaction) = CharacterPhoneEconomyEngine.evaluateJointWalletRequest(
                character = character,
                profile = state.profile,
                currentLoyaltyPercent = currentLoyalty
            )
            if (!approved) {
                val updated = state.copy(lastReactionMessage = reaction)
                saveEconomyStateAndSummary(character, updated)
                throw IllegalStateException(reaction)
            }

            // Character contributes 35% of their wallet into the initial joint wallet
            val charSeed = (state.characterWalletRp * 35L) / 100L
            val updated = state.copy(
                characterWalletRp = state.characterWalletRp - charSeed,
                jointWalletRp = state.jointWalletRp + charSeed,
                isJointWalletEnabled = true,
                ledger = prependLedger(
                    current = state.ledger,
                    title = "Aktifkan Dompet Gabungan (Setoran Awal ${character.name})",
                    amountRp = charSeed,
                    actorLabel = "Dompet Gabungan",
                    isPositive = true
                ),
                lastReactionMessage = reaction
            )
            saveEconomyStateAndSummary(character, updated)
            reaction
        }
    }

    suspend fun executeSharedTransfer(
        characterId: String,
        action: JointTransferAction,
        amountRp: Long
    ): Result<String> = phoneEconomyMutex.withLock {
        runCatching {
            if (amountRp <= 0L) throw IllegalStateException("Nominal transfer harus lebih dari Rp 0.")
            val (character, state) = getOrCreateEconomyStateLocked(characterId)
            if (!state.isMarried) {
                throw IllegalStateException("Transfer bersama hanya tersedia setelah menikah.")
            }

            when (action) {
                JointTransferAction.DEPOSIT_TO_JOINT -> {
                    if (!state.isJointWalletEnabled) {
                        throw IllegalStateException("Aktifkan dan dapatkan persetujuan Dompet Gabungan terlebih dahulu.")
                    }
                    if (state.userWalletRp < amountRp) {
                        throw IllegalStateException("Saldo dompetmu tidak cukup untuk setor ke dompet gabungan.")
                    }
                    val msg = "Berhasil setor ${CharacterPhoneEconomyEngine.formatRupiah(amountRp)} ke Dompet Gabungan."
                    val updated = state.copy(
                        userWalletRp = state.userWalletRp - amountRp,
                        jointWalletRp = state.jointWalletRp + amountRp,
                        loyaltyModifier = (state.loyaltyModifier + 1).coerceIn(CharacterPhoneEconomyEngine.MIN_LOYALTY_MODIFIER, CharacterPhoneEconomyEngine.MAX_LOYALTY_MODIFIER),
                        ledger = prependLedger(state.ledger, "Setor ke Dompet Gabungan", amountRp, "Dompet Gabungan", true),
                        lastReactionMessage = msg
                    )
                    saveEconomyStateAndSummary(character, updated)
                    msg
                }

                JointTransferAction.WITHDRAW_FROM_JOINT -> {
                    if (!state.isJointWalletEnabled) {
                        throw IllegalStateException("Dompet Gabungan belum aktif.")
                    }
                    if (state.jointWalletRp < amountRp) {
                        throw IllegalStateException("Saldo Dompet Gabungan tidak mencukupi.")
                    }
                    val msg = "Berhasil tarik ${CharacterPhoneEconomyEngine.formatRupiah(amountRp)} dari Dompet Gabungan ke dompetmu."
                    val updated = state.copy(
                        userWalletRp = state.userWalletRp + amountRp,
                        jointWalletRp = state.jointWalletRp - amountRp,
                        ledger = prependLedger(state.ledger, "Tarik dari Dompet Gabungan", amountRp, "Dompet Kamu", true),
                        lastReactionMessage = msg
                    )
                    saveEconomyStateAndSummary(character, updated)
                    msg
                }

                JointTransferAction.SEND_TO_CHARACTER -> {
                    if (state.userWalletRp < amountRp) {
                        throw IllegalStateException("Saldo dompetmu tidak mencukupi untuk transfer.")
                    }
                    val msg = "Kamu mentransfer ${CharacterPhoneEconomyEngine.formatRupiah(amountRp)} untuk ${character.name}. Dia tampak senang! 💕"
                    val updated = state.copy(
                        userWalletRp = state.userWalletRp - amountRp,
                        characterWalletRp = state.characterWalletRp + amountRp,
                        loyaltyModifier = (state.loyaltyModifier + 2).coerceIn(CharacterPhoneEconomyEngine.MIN_LOYALTY_MODIFIER, CharacterPhoneEconomyEngine.MAX_LOYALTY_MODIFIER),
                        ledger = prependLedger(state.ledger, "Transfer ke ${character.name}", amountRp, "Pasangan", false),
                        lastReactionMessage = msg
                    )
                    saveEconomyStateAndSummary(character, updated)
                    msg
                }

                JointTransferAction.ASK_FROM_CHARACTER -> {
                    val messages = chatMessageDao.getMessagesForCharacterOnce(characterId)
                    val currentLoyalty = CharacterPhoneGenerator.computeLoyaltyProfile(
                        character = character,
                        messages = messages,
                        economyLoyaltyDelta = state.loyaltyModifier
                    ).percent
                    val (approved, reaction) = CharacterPhoneEconomyEngine.evaluateCharacterTransferRequest(
                        character = character,
                        profile = state.profile,
                        currentLoyaltyPercent = currentLoyalty,
                        characterWalletRp = state.characterWalletRp,
                        amountRp = amountRp
                    )
                    if (!approved) {
                        saveEconomyStateAndSummary(character, state.copy(lastReactionMessage = reaction))
                        throw IllegalStateException(reaction)
                    }
                    val updated = state.copy(
                        userWalletRp = state.userWalletRp + amountRp,
                        characterWalletRp = state.characterWalletRp - amountRp,
                        ledger = prependLedger(state.ledger, "Transfer dari ${character.name}", amountRp, "Dompet Kamu", true),
                        lastReactionMessage = reaction
                    )
                    saveEconomyStateAndSummary(character, updated)
                    reaction
                }
            }
        }
    }

    suspend fun applyForBankLoan(characterId: String, offerId: String): Result<String> = phoneEconomyMutex.withLock {
        runCatching {
            val (character, state) = getOrCreateEconomyStateLocked(characterId)
            val offer = CharacterPhoneEconomyEngine.getBankLoanOffers().firstOrNull { it.id == offerId }
                ?: throw IllegalStateException("Paket pinjaman tidak ditemukan.")

            val messages = chatMessageDao.getMessagesForCharacterOnce(characterId)
            val currentLoyalty = CharacterPhoneGenerator.computeLoyaltyProfile(
                character = character,
                messages = messages,
                economyLoyaltyDelta = state.loyaltyModifier
            ).percent

            val (approved, reaction) = CharacterPhoneEconomyEngine.evaluateLoanRequest(
                character = character,
                profile = state.profile,
                currentLoyaltyPercent = currentLoyalty,
                isMarried = state.isMarried,
                activeLoans = state.loans,
                offer = offer
            )
            if (!approved) {
                saveEconomyStateAndSummary(character, state.copy(lastReactionMessage = reaction))
                throw IllegalStateException(reaction)
            }

            val record = BankLoanRecord(
                id = UUID.randomUUID().toString(),
                title = offer.title,
                principalRp = offer.principalRp,
                interestPercent = offer.interestPercent,
                totalPayableRp = offer.totalPayableRp,
                remainingPayableRp = offer.totalPayableRp,
                installmentAmountRp = offer.installmentAmountRp,
                paidInstallments = 0,
                totalInstallments = offer.totalInstallments,
                createdAt = System.currentTimeMillis()
            )
            val targetJoint = state.isJointWalletEnabled
            val updated = state.copy(
                userWalletRp = if (targetJoint) state.userWalletRp else state.userWalletRp + offer.principalRp,
                jointWalletRp = if (targetJoint) state.jointWalletRp + offer.principalRp else state.jointWalletRp,
                loans = listOf(record) + state.loans,
                ledger = prependLedger(
                    current = state.ledger,
                    title = "Cair ${offer.title} (Bunga ${offer.interestPercent}%)",
                    amountRp = offer.principalRp,
                    actorLabel = if (targetJoint) "Dompet Gabungan" else "Dompet Kamu",
                    isPositive = true
                ),
                lastReactionMessage = reaction
            )
            saveEconomyStateAndSummary(character, updated)
            reaction
        }
    }

    suspend fun payBankLoanInstallment(
        characterId: String,
        loanId: String,
        payFull: Boolean,
        useJointWallet: Boolean
    ): Result<String> = phoneEconomyMutex.withLock {
        runCatching {
            val (character, state) = getOrCreateEconomyStateLocked(characterId)
            val loan = state.loans.firstOrNull { it.id == loanId && !it.isPaidOff }
                ?: throw IllegalStateException("Pinjaman aktif tidak ditemukan.")

            val amountDue = if (payFull) {
                loan.remainingPayableRp
            } else {
                loan.installmentAmountRp.coerceAtMost(loan.remainingPayableRp)
            }

            if (useJointWallet) {
                if (!state.isJointWalletEnabled) throw IllegalStateException("Dompet Gabungan belum aktif.")
                if (state.jointWalletRp < amountDue) {
                    throw IllegalStateException("Saldo Dompet Gabungan belum cukup untuk bayar cicilan ${CharacterPhoneEconomyEngine.formatRupiah(amountDue)}.")
                }
            } else {
                if (state.userWalletRp < amountDue) {
                    throw IllegalStateException("Saldo dompetmu belum cukup untuk bayar cicilan ${CharacterPhoneEconomyEngine.formatRupiah(amountDue)}.")
                }
            }

            val remaining = (loan.remainingPayableRp - amountDue).coerceAtLeast(0L)
            val newPaidCount = if (remaining == 0L) loan.totalInstallments else (loan.paidInstallments + 1).coerceAtMost(loan.totalInstallments)
            val updatedLoan = loan.copy(
                remainingPayableRp = remaining,
                paidInstallments = newPaidCount
            )
            val updatedLoans = state.loans.map { if (it.id == loanId) updatedLoan else it }
            val loyaltyGain = if (remaining == 0L) 3 else 1
            val msg = if (remaining == 0L) {
                "Pinjaman '${loan.title}' LUNAS! ${character.name} lega melihat tanggung jawabmu (+$loyaltyGain% kesetiaan)."
            } else {
                "Cicilan ke-$newPaidCount/${loan.totalInstallments} (${CharacterPhoneEconomyEngine.formatRupiah(amountDue)}) terbayar. Sisa ${CharacterPhoneEconomyEngine.formatRupiah(remaining)}."
            }
            val updated = state.copy(
                userWalletRp = if (useJointWallet) state.userWalletRp else state.userWalletRp - amountDue,
                jointWalletRp = if (useJointWallet) state.jointWalletRp - amountDue else state.jointWalletRp,
                loans = updatedLoans,
                loyaltyModifier = (state.loyaltyModifier + loyaltyGain).coerceIn(CharacterPhoneEconomyEngine.MIN_LOYALTY_MODIFIER, CharacterPhoneEconomyEngine.MAX_LOYALTY_MODIFIER),
                ledger = prependLedger(
                    current = state.ledger,
                    title = if (remaining == 0L) "Pelunasan ${loan.title}" else "Cicilan ${loan.title}",
                    amountRp = amountDue,
                    actorLabel = if (useJointWallet) "Dompet Gabungan" else "Dompet Kamu",
                    isPositive = false
                ),
                lastReactionMessage = msg
            )
            saveEconomyStateAndSummary(character, updated)
            msg
        }
    }

    suspend fun triggerPhoneLoyaltyAction(
        characterId: String,
        action: PhoneLoyaltyAction
    ): Result<String> = phoneEconomyMutex.withLock {
        runCatching {
            val (character, state) = getOrCreateEconomyStateLocked(characterId)
            val messages = chatMessageDao.getMessagesForCharacterOnce(characterId)
            val newModifier = (state.loyaltyModifier + action.delta).coerceIn(
                CharacterPhoneEconomyEngine.MIN_LOYALTY_MODIFIER,
                CharacterPhoneEconomyEngine.MAX_LOYALTY_MODIFIER
            )
            val newProfile = CharacterPhoneGenerator.computeLoyaltyProfile(
                character = character,
                messages = messages,
                economyLoyaltyDelta = newModifier
            )
            val reaction = CharacterPhoneEconomyEngine.evaluatePhoneLoyaltyAction(
                character = character,
                profile = state.profile,
                action = action
            )
            val msg = if (newProfile.isAbsolutelyLoyal) {
                "$reaction (Kesetiaan ${newProfile.percent}% — karakter ini Setia Mutlak di prompt-nya)"
            } else {
                "$reaction (Kesetiaan ${action.deltaLabel} -> ${newProfile.percent}%)"
            }
            val updated = state.copy(
                loyaltyModifier = newModifier,
                ledger = prependLedger(
                    current = state.ledger,
                    title = "${action.label} (${action.deltaLabel})",
                    amountRp = 0L,
                    actorLabel = "Kesetiaan ${newProfile.percent}%",
                    isPositive = action.delta >= 0
                ),
                lastReactionMessage = msg
            )
            saveEconomyStateAndSummary(character, updated)
            msg
        }
    }
}
