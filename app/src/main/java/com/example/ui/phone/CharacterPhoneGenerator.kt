package com.example.ui.phone

import com.example.data.local.CharacterEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.GachaCardEntity
import com.example.data.local.GachaPoolCardEntity
import com.example.data.local.VoicePreset
import kotlin.math.abs
import kotlin.random.Random
import org.json.JSONArray
import org.json.JSONObject

enum class PhoneAppId(
    val title: String
) {
    MUSIC("Music"),
    GROUP_CHAT("Group Chat"),
    AFTER_HOURS("After Hours"),
    MEMORY_ROLL("Memory Roll"),
    SECOND_HAND("Second-hand"),
    MM_CHAT("MM Chat"),
    CALENDAR("Calendar"),
    MOOD_DIARY("Mood Diary"),
    WISHLIST("Wishlist"),
    VOICE_MEMO("Voice Memo"),
    HEART_STOCK("HeartStock"),
    GEMINI("Gemini"),
    CONFESSIONS_100("100 Confessions"),
    LIFE_SNAPSHOT("Life Snapshot"),
    LOVE_RECEIPTS("Love Receipts"),
    DRAW_TOGETHER("Draw Together"),
    FM("FM"),
    ISLAND("Island"),
    BEDSIDE_NOTES("Bedside Notes"),
    ONLY_YOU("Only You"),
    OUR_FISH("Our Fish"),
    HEART_TO_HEART("Heart to Heart"),
    ELSEWHEN("Elsewhen"),
    INSTAGRAM("Instagram"),
    HEALTH("Health"),
    PODCAST("Podcast"),
    READING_NOTES("Reading Notes"),
    SOCIAL("Social"),
    IF_LINE("IF Line"),
    FILE_MANAGER("File Manager"),
    DAYS_MATTER("Days Matter"),
    MAILBOX("Mailbox"),
    VIRTUAL_MAP("Virtual Map"),
    CARD_ALBUM("Card Album"),
    ALBUM("Album"),
    DEBATE_ARENA("Debate Arena"),
    MESSAGES("Messages"),
    ECHO_CHAT("Echo Chat"),
    PRIVATE_ALBUM("Private Album"),
    PRIVATE_PHONE("Private Phone"),
    DIARY("Diary"),
    SCREEN_ACTIVITY("Screen Activity"),
    CONTACTS("Contacts"),
    ECONOMY_BANK("Dompet & Bank"),
    WORK_MISSIONS("Misi Kerja")
}

data class LoyaltyProfile(
    val percent: Int,
    val statusLabel: String,
    val isAbsolutelyLoyal: Boolean,
    val isTraitVulnerable: Boolean,
    val allowCheatingScenario: Boolean,
    val hasActiveConflict: Boolean = false
)

data class PhoneMessageItem(
    val sender: String,
    val preview: String,
    val time: String,
    val isSuspicious: Boolean = false,
    val fullThread: List<Pair<String, String>> = emptyList()
)

data class PhoneCallLogItem(
    val name: String,
    val phoneNumber: String,
    val callType: String, // "Masuk", "Keluar", "Tak Terjawab"
    val duration: String,
    val time: String,
    val isSuspicious: Boolean = false
)

data class PhoneDiaryEntry(
    val dateLabel: String,
    val mood: String,
    val title: String,
    val content: String
)

data class PhoneNoteItem(
    val title: String,
    val body: String,
    val updatedAt: String,
    val isPinned: Boolean = false
)

data class PhoneMapLocation(
    val placeName: String,
    val addressHint: String,
    val timeLabel: String,
    val xFraction: Float,
    val yFraction: Float,
    val isCurrent: Boolean = false,
    val isSuspicious: Boolean = false
)

data class PhoneScreenUsage(
    val appName: String,
    val minutesUsed: Int,
    val colorHex: Long
)

data class PhoneContactItem(
    val name: String,
    val relationTag: String,
    val number: String,
    val secretNote: String,
    val isSuspicious: Boolean = false
)

data class PhoneAlbumItem(
    val title: String,
    val caption: String,
    val imagePath: String?,
    val tag: String
)

data class CharacterPhoneData(
    val characterName: String,
    val loyaltyPercent: Int,
    val loyaltyStatus: String,
    val isAbsolutelyLoyal: Boolean,
    val batteryPercent: Int,
    val signalLabel: String,
    val voiceMemoTitle: String,
    val voiceMemoDuration: String,
    val voiceMemoTranscript: String,
    val diarySnippet: String,
    val regularMessages: List<PhoneMessageItem>,
    val echoSecretChats: List<PhoneMessageItem>,
    val albumItems: List<PhoneAlbumItem>,
    val callLogs: List<PhoneCallLogItem>,
    val diaryEntries: List<PhoneDiaryEntry>,
    val bedsideNotes: List<PhoneNoteItem>,
    val mapLocations: List<PhoneMapLocation>,
    val screenActivities: List<PhoneScreenUsage>,
    val contacts: List<PhoneContactItem>
) {
    fun badgeCountFor(appId: PhoneAppId): Int = when (appId) {
        PhoneAppId.MESSAGES -> regularMessages.size.coerceAtMost(9)
        PhoneAppId.ECHO_CHAT -> echoSecretChats.count { it.isSuspicious }
            .takeIf { it > 0 } ?: echoSecretChats.size.coerceAtMost(3)
        PhoneAppId.PRIVATE_PHONE -> callLogs.count { it.isSuspicious || it.callType == "Tak Terjawab" }.coerceAtLeast(1)
        PhoneAppId.GROUP_CHAT, PhoneAppId.MM_CHAT, PhoneAppId.IF_LINE -> 2
        PhoneAppId.INSTAGRAM, PhoneAppId.SOCIAL, PhoneAppId.MAILBOX -> 3
        PhoneAppId.CONFESSIONS_100, PhoneAppId.HEART_TO_HEART, PhoneAppId.PRIVATE_ALBUM -> 1
        PhoneAppId.ECONOMY_BANK -> 1
        PhoneAppId.WORK_MISSIONS -> 1
        PhoneAppId.CONTACTS -> contacts.count { it.isSuspicious }.takeIf { it > 0 } ?: 1
        else -> 0
    }
}

object CharacterPhoneGenerator {

    private val indonesianThirdPartyPool = listOf(
        "Dimas (Rekan Kantor)",
        "Reza (Pelatih Gym)",
        "Raka (Teman Lama)",
        "Kak Hendra",
        "Bima (Fotografer)",
        "Fajar (Klien Proyek)",
        "Bagas Pratama",
        "Galih (Kenalan Kafe)",
        "Aldi (Senior Kampus)",
        "Dito Kurniawan",
        "Nando Wijaya"
    )

    private val indonesianFriendPool = listOf(
        "Nadia (Sahabat)",
        "Salsa (Teman Dekat)",
        "Tania (Rekan Kerja)",
        "Vina (Adik Sepupu)"
    )

    private val indonesianVenuePool = listOf(
        "Kopi Kenangan Senopati",
        "Studio Gym Kemang",
        "Bistro Rooftop SCBD",
        "Kafe Taman Menteng",
        "Lobby Hotel Dharmawangsa",
        "Kedai Ramen Blok M",
        "Co-working Space Kuningan",
        "Resto Tepi Danau BSD",
        "Apartemen Casa Grande",
        "Teras Senja Kemang"
    )

    private val safeHomePool = listOf(
        "Apartemen Velvet Residence",
        "Kost Eksklusif Menteng",
        "Rumah Taman Cilandak",
        "Studio Pribadi Kemang"
    )

    private val screenUsageColors = listOf(
        0xFF38BDF8L,
        0xFFF472B6L,
        0xFFA78BFAL,
        0xFF34D399L,
        0xFFFBBF24L
    )

    fun pickRandomThirdParty(excludeCharacterName: String): String {
        val cleanExclude = excludeCharacterName.trim().lowercase()
        val candidates = indonesianThirdPartyPool.filter { !it.lowercase().contains(cleanExclude) }
        return (candidates.ifEmpty { indonesianThirdPartyPool }).random()
    }

    fun pickRandomVenue(): String = indonesianVenuePool.random()

    fun computeLoyaltyProfile(
        character: CharacterEntity,
        messages: List<ChatMessageEntity>,
        economyLoyaltyDelta: Int = 0
    ): LoyaltyProfile {
        val promptLower = character.systemPrompt.lowercase()

        val absoluteLoyaltyMarkers = listOf(
            "setia mutlak",
            "cinta mati",
            "tidak akan pernah selingkuh",
            "tak akan pernah selingkuh",
            "anti selingkuh",
            "loyalitas mutlak",
            "hanya mencintai",
            "setia selamanya",
            "tidak mungkin selingkuh",
            "setia 100%",
            "sangat setia"
        )
        val isAbsolutelyLoyal = absoluteLoyaltyMarkers.any { promptLower.contains(it) }

        val romanticKeywords = listOf(
            "sayang", "cinta", "kangen", "rindu", "peluk", "cium", "maaf", "maafin",
            "setia", "percaya", "jujur", "manis", "cantik", "ganteng", "lindungi",
            "makasih", "terima kasih", "selamanya", "khawatir", "perhatian", "nyaman",
            "temani", "peduli", "hangat", "tenang"
        )
        val conflictKeywords = listOf(
            "benci", "muak", "bohong", "selingkuh", "cuek", "pergi",
            "putus", "jelek", "bodoh", "marah", "kecewa", "curiga",
            "sibuk terus", "nggak peduli", "gak peduli", "siapa dia",
            "keterlaluan", "egois", "toxic", "males", "bosan",
            "bertengkar", "berantem", "hantam", "serang", "hajar",
            "khianat", "pengkhianat", "duel", "berkelahi", "bentak",
            "tampar", "hancur", "ancur", "dingin", "sakiti", "sakit hati",
            "tega", "tinggalkan", "balas dendam", "musuh", "kabur"
        )

        val recentSlice = messages.takeLast(20)
        val immediateSlice = messages.takeLast(6)
        val combinedText = recentSlice.joinToString(" ") { it.content.lowercase() }
        val immediateText = immediateSlice.joinToString(" ") { it.content.lowercase() }

        val romanticHits = romanticKeywords.count { combinedText.contains(it) }
        val conflictHits = conflictKeywords.count { combinedText.contains(it) }
        val immediateConflictHits = conflictKeywords.count { immediateText.contains(it) }
        val immediateRomanticHits = romanticKeywords.count { immediateText.contains(it) }
        val hasActiveConflict = immediateConflictHits > immediateRomanticHits || conflictHits >= romanticHits + 2

        if (isAbsolutelyLoyal) {
            val baseLocked = (97 + (character.level / 5)).coerceIn(95, 100)
            val giftAdjustment = (economyLoyaltyDelta / 4).coerceIn(-5, 3)
            val lockedPercent = (baseLocked - (immediateConflictHits.coerceAtMost(2)) + giftAdjustment).coerceIn(90, 100)
            return LoyaltyProfile(
                percent = lockedPercent,
                statusLabel = if (hasActiveConflict) {
                    "Setia Mutlak • Tegang ($lockedPercent%)"
                } else {
                    "Setia Mutlak ($lockedPercent%)"
                },
                isAbsolutelyLoyal = true,
                isTraitVulnerable = false,
                allowCheatingScenario = false,
                hasActiveConflict = hasActiveConflict
            )
        }

        val vulnerableMarkers = listOf(
            "gampang tergoda",
            "mudah tergoda",
            "matre",
            "sering selingkuh",
            "ganjen",
            "tukang selingkuh",
            "tidak setia",
            "playgirl",
            "playboy",
            "suka selingkuh",
            "mata keranjang",
            "materialistis",
            "genit"
        )
        val isTraitVulnerable = vulnerableMarkers.any { promptLower.contains(it) }

        val baseline = if (isTraitVulnerable) 38 else 64
        val levelBonus = (character.level * 2).coerceAtMost(32)
        val sentimentDelta =
            ((romanticHits * 3) + (immediateRomanticHits * 2)).coerceAtMost(26) -
                ((conflictHits * 6) + (immediateConflictHits * 4)).coerceAtMost(50)
        val percent = (baseline + levelBonus + sentimentDelta + economyLoyaltyDelta).coerceIn(10, 99)

        val allowCheating = isTraitVulnerable || percent < 50
        val statusLabel = when {
            hasActiveConflict && percent >= 50 -> "Tegang / Konflik ($percent%)"
            percent >= 80 -> "Sangat Setia ($percent%)"
            percent >= 50 -> "Cukup Terbuka ($percent%)"
            else -> "Ragu & Rawan Goyah ($percent%)"
        }

        return LoyaltyProfile(
            percent = percent,
            statusLabel = statusLabel,
            isAbsolutelyLoyal = false,
            isTraitVulnerable = isTraitVulnerable,
            allowCheatingScenario = allowCheating,
            hasActiveConflict = hasActiveConflict
        )
    }

    fun fromStoredOrFallback(
        character: CharacterEntity,
        messages: List<ChatMessageEntity>,
        unlockedCards: List<GachaCardEntity>,
        poolCards: List<GachaPoolCardEntity>,
        economyLoyaltyDelta: Int = 0
    ): CharacterPhoneData {
        val profile = computeLoyaltyProfile(character, messages, economyLoyaltyDelta)
        val storedJson = character.phoneStateJson?.trim()
        if (!storedJson.isNullOrEmpty()) {
            parseAiPhoneJson(
                rawJson = storedJson,
                character = character,
                unlockedCards = unlockedCards,
                poolCards = poolCards,
                loyaltyProfile = profile
            )?.let { (data, _) ->
                return data
            }
        }
        return generateDynamicFallback(
            character = character,
            messages = messages,
            unlockedCards = unlockedCards,
            poolCards = poolCards,
            loyaltyProfile = profile
        )
    }

    fun parseAiPhoneJson(
        rawJson: String,
        character: CharacterEntity,
        unlockedCards: List<GachaCardEntity>,
        poolCards: List<GachaPoolCardEntity>,
        loyaltyProfile: LoyaltyProfile
    ): Pair<CharacterPhoneData, String>? {
        return runCatching {
            val cleaned = extractJsonObjectString(rawJson) ?: return null
            val root = JSONObject(cleaned)
            val charName = character.name
            val replacementName = pickRandomThirdParty(charName)
            val replacementVenue = pickRandomVenue()
            val forceClean = loyaltyProfile.isAbsolutelyLoyal || !loyaltyProfile.allowCheatingScenario

            fun cleanText(value: String): String =
                sanitizeNoBannedTemplates(value.trim(), replacementName, replacementVenue)

            val voiceMemoTitle = cleanText(
                root.optString("voiceMemoTitle").ifBlank {
                    if (forceClean) "Catatan_Suara_${charName.take(8)}.m4a" else "Rekaman_Malam_${Random.nextInt(100, 999)}.m4a"
                }
            )
            val voiceMemoDuration = root.optString("voiceMemoDuration").ifBlank { "00:21" }
            val voiceMemoTranscript = cleanText(
                root.optString("voiceMemoTranscript").ifBlank {
                    if (forceClean) {
                        "Hari ini aku terus kepikiran obrolan kita. Rasanya tenang banget kalau kamu ada di dekatku."
                    } else {
                        "Aku harus hati-hati mengatur jadwalku malam ini supaya nggak ada yang curiga."
                    }
                }
            )
            val diarySnippet = cleanText(
                root.optString("diarySnippet").ifBlank {
                    if (forceClean) {
                        "Senang sekali bisa mengobrol hangat hari ini tanpa ada hal yang kututupi."
                    } else {
                        "Ada beberapa pesan masuk yang sengaja belum kubalas di ruang utama."
                    }
                }
            )

            val regularMessages = parseMessageList(
                array = root.optJSONArray("regularMessages"),
                forceClean = forceClean,
                clean = ::cleanText
            )
            val echoSecretChats = parseMessageList(
                array = root.optJSONArray("echoSecretChats"),
                forceClean = forceClean,
                clean = ::cleanText
            )

            val callLogs = buildList {
                val arr = root.optJSONArray("callLogs")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val suspicious = if (forceClean) false else obj.optBoolean("isSuspicious", false)
                        add(
                            PhoneCallLogItem(
                                name = cleanText(obj.optString("name").ifBlank { "Kontak" }),
                                phoneNumber = obj.optString("phoneNumber").ifBlank { "+62 812-••••-0000" },
                                callType = obj.optString("callType").ifBlank { "Masuk" },
                                duration = obj.optString("duration").ifBlank { "03m 12d" },
                                time = obj.optString("time").ifBlank { "20:15" },
                                isSuspicious = suspicious
                            )
                        )
                    }
                }
            }

            val diaryEntries = buildList {
                val arr = root.optJSONArray("diaryEntries")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        add(
                            PhoneDiaryEntry(
                                dateLabel = cleanText(obj.optString("dateLabel").ifBlank { "Hari Ini" }),
                                mood = cleanText(obj.optString("mood").ifBlank { "Tenang" }),
                                title = cleanText(obj.optString("title").ifBlank { "Catatan Pribadi" }),
                                content = cleanText(obj.optString("content"))
                            )
                        )
                    }
                }
            }

            val bedsideNotes = buildList {
                val arr = root.optJSONArray("bedsideNotes")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        add(
                            PhoneNoteItem(
                                title = cleanText(obj.optString("title").ifBlank { "Catatan" }),
                                body = cleanText(obj.optString("body")),
                                updatedAt = obj.optString("updatedAt").ifBlank { "Hari ini" },
                                isPinned = obj.optBoolean("isPinned", i == 0)
                            )
                        )
                    }
                }
            }

            val defaultCoords = listOf(0.66f to 0.34f, 0.34f to 0.56f, 0.54f to 0.76f)
            val mapLocations = buildList {
                val arr = root.optJSONArray("mapLocations")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val (dx, dy) = defaultCoords.getOrElse(i) { 0.45f to 0.50f }
                        val suspicious = if (forceClean) false else obj.optBoolean("isSuspicious", false)
                        add(
                            PhoneMapLocation(
                                placeName = cleanText(obj.optString("placeName").ifBlank { replacementVenue }),
                                addressHint = cleanText(obj.optString("addressHint").ifBlank { "Aktivitas tercatat" }),
                                timeLabel = obj.optString("timeLabel").ifBlank { "Baru saja" },
                                xFraction = dx,
                                yFraction = dy,
                                isCurrent = obj.optBoolean("isCurrent", i == 0),
                                isSuspicious = suspicious
                            )
                        )
                    }
                }
            }

            val screenActivities = buildList {
                val arr = root.optJSONArray("screenActivities")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        add(
                            PhoneScreenUsage(
                                appName = cleanText(obj.optString("appName").ifBlank { "VelvetChat" }),
                                minutesUsed = obj.optInt("minutesUsed", 30).coerceIn(5, 360),
                                colorHex = screenUsageColors[i % screenUsageColors.size]
                            )
                        )
                    }
                }
            }

            val contacts = buildList {
                val arr = root.optJSONArray("contacts")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val suspicious = if (forceClean) false else obj.optBoolean("isSuspicious", false)
                        add(
                            PhoneContactItem(
                                name = cleanText(obj.optString("name").ifBlank { "Kenalan" }),
                                relationTag = cleanText(obj.optString("relationTag").ifBlank { "Kontak" }),
                                number = obj.optString("number").ifBlank { "+62 812-••••-1122" },
                                secretNote = cleanText(obj.optString("secretNote")),
                                isSuspicious = suspicious
                            )
                        )
                    }
                }
            }

            val albumItems = buildAlbumItems(character, unlockedCards, poolCards)
            val seed = abs(character.id.hashCode())
            val phoneData = CharacterPhoneData(
                characterName = charName,
                loyaltyPercent = loyaltyProfile.percent,
                loyaltyStatus = loyaltyProfile.statusLabel,
                isAbsolutelyLoyal = loyaltyProfile.isAbsolutelyLoyal,
                batteryPercent = 58 + (seed % 38),
                signalLabel = "5G • VelvetNet",
                voiceMemoTitle = voiceMemoTitle,
                voiceMemoDuration = voiceMemoDuration,
                voiceMemoTranscript = voiceMemoTranscript,
                diarySnippet = diarySnippet,
                regularMessages = regularMessages,
                echoSecretChats = echoSecretChats,
                albumItems = albumItems,
                callLogs = callLogs,
                diaryEntries = diaryEntries,
                bedsideNotes = bedsideNotes,
                mapLocations = mapLocations,
                screenActivities = screenActivities,
                contacts = contacts
            )

            val rawSummary = cleanText(root.optString("summaryForChatContext"))
            val summary = rawSummary.ifBlank { buildSummaryFromPhoneData(phoneData) }
            phoneData to summary
        }.getOrNull()
    }

    fun generateDynamicFallback(
        character: CharacterEntity,
        messages: List<ChatMessageEntity>,
        unlockedCards: List<GachaCardEntity>,
        poolCards: List<GachaPoolCardEntity>,
        loyaltyProfile: LoyaltyProfile = computeLoyaltyProfile(character, messages),
        virtualNowMs: Long = System.currentTimeMillis(),
        isLeftAlone: Boolean = false,
        leftAloneReason: String = ""
    ): CharacterPhoneData {
        val name = character.name
        val loyaltyPercent = loyaltyProfile.percent
        val hasAffairScenario = loyaltyProfile.allowCheatingScenario && !loyaltyProfile.isAbsolutelyLoyal

        val friendName = indonesianFriendPool[abs(character.id.hashCode()) % indonesianFriendPool.size]
        val friendShort = friendName.substringBefore(" (")
        val randomThirdParty = pickRandomThirdParty(name)
        val thirdPartyShort = randomThirdParty.substringBefore(" (")
        val randomVenue = pickRandomVenue()
        val secondVenue = indonesianVenuePool.filter { it != randomVenue }.random()
        val homePlace = safeHomePool[abs(character.id.hashCode()) % safeHomePool.size]

        val lastUserMsg = messages.lastOrNull { it.role == "user" }?.content?.take(80)
        val lastModelMsg = messages.lastOrNull { it.role == "model" }?.content?.take(80)

        val hasActiveConflict = loyaltyProfile.hasActiveConflict

        val voiceMemoTranscript = when {
            hasAffairScenario ->
                "Aku masih kepikiran pertemuan dengan $thirdPartyShort tadi. Semoga percakapan kita di chat tetap aman dan nggak bikin salah paham."
            hasActiveConflict ->
                "Detak jantungku masih kencang habis ketegangan dan konflik kita barusan. Aku butuh waktu sebentar buat menenangkan diri, tapi perasaanku belum berubah."
            else ->
                "Hari ini aku kangen banget ngobrol lebih lama sama kamu. Rasanya selalu tenang kalau dengar kabarmu."
        }

        val diarySnippet = when {
            hasAffairScenario ->
                "Hari ini pikiranku agak terbagi antara obrolan kita dan ajakan dari $thirdPartyShort di $randomVenue."
            hasActiveConflict ->
                "Konflik barusan bikin suasana hatiku terguncang. Aku berharap kita bisa bicara jujur setelah emosi reda."
            else ->
                "Kesetiaanku tetap utuh buat kamu. Obrolan tadi bikin malamku terasa hangat."
        }

        val nowHHmm = VirtualClockHelper.formatTimeHHmm(virtualNowMs)
        val futureTargetMs = virtualNowMs + (2 * 3_600_000L)
        val futureHHmm = VirtualClockHelper.formatTimeHHmm(futureTargetMs)

        val regularMessages = buildList {
            if (!lastUserMsg.isNullOrBlank()) {
                add(
                    PhoneMessageItem(
                        sender = "Kamu (Chat Utama)",
                        preview = lastUserMsg,
                        time = nowHHmm,
                        isSuspicious = false,
                        fullThread = messages.takeLast(6).map {
                            (if (it.role == "user") "Kamu" else name) to it.content
                        }
                    )
                )
            }
            add(
                PhoneMessageItem(
                    sender = friendName,
                    preview = if (hasAffairScenario) {
                        "Eh serius kamu nanti jam $futureHHmm jadi ketemu di $randomVenue bareng $thirdPartyShort?"
                    } else if (isLeftAlone) {
                        "Lagi sendirian dulu ya $name (${leftAloneReason.ifBlank { "lagi ditinggal sebentar" }})? Jangan lupa kabari dia nanti!"
                    } else {
                        "Jangan lupa istirahat ya $name, salam buat pasanganmu juga!"
                    },
                    time = nowHHmm,
                    isSuspicious = hasAffairScenario,
                    fullThread = if (hasAffairScenario) {
                        listOf(
                            friendShort to "Eh, kamu lagi di mana malam ini?",
                            name to "Baru selesai urusan di sekitar $randomVenue nih.",
                            friendShort to "Eh serius kamu tadi mampir ke $randomVenue bareng $thirdPartyShort?"
                        )
                    } else {
                        listOf(
                            friendShort to "Lagi ngapain sekarang, $name?",
                            name to "Baru beres ngobrol hangat sama dia, lagi santai aja di rumah.",
                            friendShort to "Jangan lupa istirahat ya $name, salam buat pasanganmu juga!"
                        )
                    }
                )
            )
            add(
                PhoneMessageItem(
                    sender = "Kurir Ekspres",
                    preview = "Paket atas nama $name sudah diterima di resepsionis.",
                    time = "16:35",
                    isSuspicious = false,
                    fullThread = listOf(
                        "Kurir Ekspres" to "Permisi Kak $name, paket sudah dititipkan di lobi ya.",
                        name to "Siap, terima kasih banyak Mas."
                    )
                )
            )
        }

        val echoSecretChats = if (hasAffairScenario) {
            listOf(
                PhoneMessageItem(
                    sender = "$randomThirdParty (Terkunci)",
                    preview = "Jangan lupa ya jam $futureHHmm nanti ketemu di $randomVenue, kabari kalau sudah jalan.",
                    time = nowHHmm,
                    isSuspicious = true,
                    fullThread = listOf(
                        thirdPartyShort to "Nanti jam $futureHHmm jadi mampir ke $randomVenue kan?",
                        name to "Bentar ya, aku lagi bales chat dia dulu biar nggak curiga.",
                        thirdPartyShort to "Oke, aku tunggu di $randomVenue jam $futureHHmm. Jangan lupa hapus notif chat ini ya."
                    )
                ),
                PhoneMessageItem(
                    sender = "$friendShort (Arsip Pribadi)",
                    preview = "Pokoknya aku bilang ke dia tadi lagi lembur kerja.",
                    time = nowHHmm,
                    isSuspicious = true,
                    fullThread = listOf(
                        name to "Kalau dia nanya, bilang aja aku tadi ketemu klien ya.",
                        friendShort to "Duh $name, hati-hati loh. Jangan sampai ketahuan beneran."
                    )
                )
            )
        } else {
            listOf(
                PhoneMessageItem(
                    sender = "$friendShort (Rencana Kejutan)",
                    preview = "Bantu pilihin kado spesial buat dia dong, pengen kasih kejutan minggu ini.",
                    time = "20:30",
                    isSuspicious = false,
                    fullThread = listOf(
                        name to "Lagi nyari kado yang berkesan nih buat dia, menurutmu bagusnya apa?",
                        friendShort to "Beliin barang kesukaannya aja, pasti dia seneng banget!",
                        name to "Sip, rahasiain dulu ya biar jadi kejutan."
                    )
                ),
                PhoneMessageItem(
                    sender = "Wishlist Hadiah",
                    preview = "Daftar ide kencan & kejutan romantis untuk berdua.",
                    time = "18:10",
                    isSuspicious = false,
                    fullThread = listOf(
                        name to "Pengen ngajak dia makan malam tenang di $secondVenue akhir pekan nanti."
                    )
                )
            )
        }

        val callLogs = if (hasAffairScenario) {
            listOf(
                PhoneCallLogItem(
                    name = randomThirdParty,
                    phoneNumber = "+62 813-••••-4729",
                    callType = "Keluar",
                    duration = "11m 48d",
                    time = "22:12",
                    isSuspicious = true
                ),
                PhoneCallLogItem(
                    name = friendName,
                    phoneNumber = "+62 812-3390-8811",
                    callType = "Masuk",
                    duration = "06m 15d",
                    time = "19:40",
                    isSuspicious = false
                ),
                PhoneCallLogItem(
                    name = "Kamu",
                    phoneNumber = "Panggilan Suara",
                    callType = "Masuk",
                    duration = "09m 30d",
                    time = "17:15",
                    isSuspicious = false
                )
            )
        } else {
            listOf(
                PhoneCallLogItem(
                    name = "Kamu",
                    phoneNumber = "Panggilan Suara",
                    callType = "Masuk",
                    duration = "18m 40d",
                    time = "20:45",
                    isSuspicious = false
                ),
                PhoneCallLogItem(
                    name = friendName,
                    phoneNumber = "+62 812-3390-8811",
                    callType = "Masuk",
                    duration = "05m 12d",
                    time = "18:20",
                    isSuspicious = false
                )
            )
        }

        val diaryEntries = listOf(
            PhoneDiaryEntry(
                dateLabel = "Hari Ini • 23:10",
                mood = when {
                    hasAffairScenario -> "Gelisah & Bimbang"
                    hasActiveConflict -> "Tegang & Terluka"
                    else -> "Hangat & Setia"
                },
                title = when {
                    hasAffairScenario -> "Dilema Malam Ini"
                    hasActiveConflict -> "Setelah Ketegangan Tadi"
                    else -> "Tentang Kita Hari Ini"
                },
                content = buildString {
                    if (!lastUserMsg.isNullOrBlank()) {
                        append("Tadi kamu sempat mengirim pesan: \"$lastUserMsg\". ")
                    }
                    if (!lastModelMsg.isNullOrBlank()) {
                        append("Aku menanggapinya sesuai perasaanku saat itu. ")
                    }
                    append(
                        when {
                            hasAffairScenario ->
                                "Jujur ada godaan dari $thirdPartyShort yang mengajak bertemu di $randomVenue. Kesetiaanku sedang diuji ($loyaltyPercent%)."
                            hasActiveConflict ->
                                "Ketegangan atau konflik barusan masih membekas, tapi kesetiaanku ($loyaltyPercent%) tetap terjaga tanpa ada orang ketiga."
                            else ->
                                "Nggak ada satu pun yang bisa menggantikan posisimu (Lv.${character.level}, Kesetiaan $loyaltyPercent%). Aku selalu ingin jujur dan terbuka."
                        }
                    )
                }
            ),
            PhoneDiaryEntry(
                dateLabel = "Kemarin • 21:50",
                mood = "Reflektif",
                title = "Catatan Sebelum Tidur",
                content = "Gaya bicaraku yang ${VoicePreset.fromStored(character.voicePreset).label.lowercase()} selalu membawaku memikirkan bagaimana obrolan kita berlanjut besok."
            )
        )

        val bedsideNotes = listOf(
            PhoneNoteItem(
                title = when {
                    hasAffairScenario -> "Pengingat Mendesak"
                    hasActiveConflict -> "Setelah Emosi Reda"
                    else -> "Rencana Esok Hari"
                },
                body = when {
                    hasAffairScenario ->
                        "1. Jangan sebut soal $randomVenue di chat utama\n2. Cek pesan $thirdPartyShort sebelum tidur\n3. Siapkan alasan soal jam pulang"
                    hasActiveConflict ->
                        "1. Tarik napas dan tenangkan pikiran dulu\n2. Dengarkan sisi ceritamu setelah suasana dingin\n3. Jangan biarkan jarak merusak kepercayaan"
                    else ->
                        "1. Sapa kamu lebih dulu besok pagi\n2. Simpan kenangan foto kita di album\n3. Jaga komunikasi tetap hangat dan jujur"
                },
                updatedAt = "22:55",
                isPinned = true
            ),
            PhoneNoteItem(
                title = "Catatan Hati $name",
                body = "Tingkat Kedekatan: Lv.${character.level} • Indeks Kesetiaan: $loyaltyPercent%.",
                updatedAt = "Hari ini"
            )
        )

        val mapLocations = listOf(
            PhoneMapLocation(
                placeName = if (hasAffairScenario) randomVenue else homePlace,
                addressHint = if (hasAffairScenario) {
                    "Check-in bersama $thirdPartyShort"
                } else {
                    "Beristirahat tenang di rumah"
                },
                timeLabel = "Sekarang",
                xFraction = 0.68f,
                yFraction = 0.34f,
                isCurrent = true,
                isSuspicious = hasAffairScenario
            ),
            PhoneMapLocation(
                placeName = secondVenue,
                addressHint = "Singgah sebentar mencari kopi",
                timeLabel = "18:45",
                xFraction = 0.32f,
                yFraction = 0.58f
            ),
            PhoneMapLocation(
                placeName = homePlace,
                addressHint = "Titik awal aktivitas hari ini",
                timeLabel = "14:15",
                xFraction = 0.52f,
                yFraction = 0.78f
            )
        )

        val screenActivities = listOf(
            PhoneScreenUsage("VelvetChat (Kamu)", if (hasAffairScenario) 68 else 135, 0xFF38BDF8L),
            PhoneScreenUsage("Echo Chat", if (hasAffairScenario) 114 else 18, 0xFFF472B6L),
            PhoneScreenUsage("Private Album", 42, 0xFFA78BFAL),
            PhoneScreenUsage("Virtual Map", if (hasAffairScenario) 46 else 14, 0xFF34D399L),
            PhoneScreenUsage("Private Phone", if (hasAffairScenario) 38 else 22, 0xFFFBBF24L)
        )

        val contacts = buildList {
            add(
                PhoneContactItem(
                    name = "Kamu",
                    relationTag = "Prioritas Utama • Lv.${character.level}",
                    number = "Terhubung",
                    secretNote = if (loyaltyProfile.isAbsolutelyLoyal) {
                        "Satu-satunya orang di hati $name."
                    } else {
                        "Kontak yang disematkan di layar utama."
                    }
                )
            )
            if (hasAffairScenario) {
                add(
                    PhoneContactItem(
                        name = randomThirdParty,
                        relationTag = "Chat Rahasia • Waspada",
                        number = "+62 813-••••-4729",
                        secretNote = "Sering janjian diam-diam di $randomVenue lewat Echo Chat.",
                        isSuspicious = true
                    )
                )
            }
            add(
                PhoneContactItem(
                    name = friendName,
                    relationTag = "Sahabat Dekat",
                    number = "+62 812-3390-8811",
                    secretNote = "Tempat curhat soal kehidupan sehari-hari $name."
                )
            )
        }

        val seed = abs(character.id.hashCode())
        return CharacterPhoneData(
            characterName = name,
            loyaltyPercent = loyaltyPercent,
            loyaltyStatus = loyaltyProfile.statusLabel,
            isAbsolutelyLoyal = loyaltyProfile.isAbsolutelyLoyal,
            batteryPercent = 58 + (seed % 38),
            signalLabel = "5G • VelvetNet",
            voiceMemoTitle = if (hasAffairScenario) {
                "Memo_Privat_${100 + (seed % 899)}.m4a"
            } else {
                "Catatan_Untuk_Kamu.m4a"
            },
            voiceMemoDuration = "00:19",
            voiceMemoTranscript = voiceMemoTranscript,
            diarySnippet = diarySnippet,
            regularMessages = regularMessages,
            echoSecretChats = echoSecretChats,
            albumItems = buildAlbumItems(character, unlockedCards, poolCards),
            callLogs = callLogs,
            diaryEntries = diaryEntries,
            bedsideNotes = bedsideNotes,
            mapLocations = mapLocations,
            screenActivities = screenActivities,
            contacts = contacts
        )
    }

    fun buildSummaryFromPhoneData(data: CharacterPhoneData): String {
        val currentLocation = data.mapLocations.firstOrNull()
        val topEcho = data.echoSecretChats.firstOrNull()
        val topCall = data.callLogs.firstOrNull()
        val topDiary = data.diaryEntries.firstOrNull()
        return buildString {
            append("Kesetiaan saat ini: ${data.loyaltyPercent}% (${data.loyaltyStatus}). ")
            if (data.isAbsolutelyLoyal) {
                append("${data.characterName} sangat setia mutlak dan TIDAK selingkuh. ")
            }
            if (currentLocation != null) {
                append("Lokasi GPS terakhir: ${currentLocation.placeName} (${currentLocation.addressHint}). ")
            }
            if (topEcho != null) {
                append("Isi Echo Chat terbaru dengan ${topEcho.sender}: \"${topEcho.preview}\". ")
            }
            if (topCall != null) {
                append("Log panggilan terbaru: ${topCall.name} (${topCall.callType}, ${topCall.time}). ")
            }
            if (topDiary != null) {
                append("Catatan diary: \"${topDiary.content.take(140)}\".")
            }
        }.trim()
    }

    private fun buildAlbumItems(
        character: CharacterEntity,
        unlockedCards: List<GachaCardEntity>,
        poolCards: List<GachaPoolCardEntity>
    ): List<PhoneAlbumItem> {
        val name = character.name
        return (unlockedCards.mapNotNull { card ->
            card.imagePath?.let { PhoneAlbumItem(card.title, card.description, it, "Kartu ${card.rarity}") }
        } + poolCards.mapIndexed { idx, pool ->
            PhoneAlbumItem(
                title = pool.title,
                caption = "Foto tersimpan di Private Album (${pool.rarity})",
                imagePath = pool.imagePath,
                tag = "Private #${idx + 1}"
            )
        } + listOfNotNull(
            character.wallpaperPath?.takeIf { it.isNotBlank() }?.let {
                PhoneAlbumItem("Wallpaper Utama", "Foto pribadi pilihan $name", it, "Favorit")
            },
            character.avatarPath?.takeIf { it.isNotBlank() }?.let {
                PhoneAlbumItem("Potret Profil", "Swafoto terbaru $name", it, "Selfie")
            }
        )).distinctBy { it.imagePath }
    }

    private fun parseMessageList(
        array: JSONArray?,
        forceClean: Boolean,
        clean: (String) -> String
    ): List<PhoneMessageItem> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val threadArr = obj.optJSONArray("thread")
                val thread = buildList {
                    if (threadArr != null) {
                        for (j in 0 until threadArr.length()) {
                            val tObj = threadArr.optJSONObject(j) ?: continue
                            val speaker = clean(tObj.optString("speaker").ifBlank { "Kontak" })
                            val text = clean(tObj.optString("text"))
                            if (text.isNotEmpty()) {
                                add(speaker to text)
                            }
                        }
                    }
                }
                val suspicious = if (forceClean) false else obj.optBoolean("isSuspicious", false)
                add(
                    PhoneMessageItem(
                        sender = clean(obj.optString("sender").ifBlank { "Kontak" }),
                        preview = clean(obj.optString("preview")),
                        time = obj.optString("time").ifBlank { "21:00" },
                        isSuspicious = suspicious,
                        fullThread = thread
                    )
                )
            }
        }
    }

    private fun extractJsonObjectString(raw: String): String? {
        val trimmed = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start == -1 || end <= start) return null
        return trimmed.substring(start, end + 1)
    }

    private fun sanitizeNoBannedTemplates(
        input: String,
        replacementName: String,
        replacementVenue: String
    ): String {
        return input
            .replace(Regex("\\bMr\\.?\\s*K\\b", RegexOption.IGNORE_CASE), replacementName.substringBefore(" ("))
            .replace(Regex("Skyline Lounge\\s*Lt\\.?\\s*4", RegexOption.IGNORE_CASE), replacementVenue)
            .replace(Regex("lounge\\s*lantai\\s*4", RegexOption.IGNORE_CASE), replacementVenue)
    }

    fun mergePhoneDataAppendOnly(
        existing: CharacterPhoneData?,
        incoming: CharacterPhoneData
    ): CharacterPhoneData {
        if (existing == null) return incoming

        fun appendMessages(
            oldList: List<PhoneMessageItem>,
            newList: List<PhoneMessageItem>
        ): List<PhoneMessageItem> {
            val result = oldList.toMutableList()
            newList.forEach { candidate ->
                val isDuplicate = result.any { old ->
                    old.sender.equals(candidate.sender, ignoreCase = true) &&
                        old.preview.equals(candidate.preview, ignoreCase = true) &&
                        old.time.equals(candidate.time, ignoreCase = true)
                }
                if (!isDuplicate) {
                    result.add(candidate)
                }
            }
            return result
        }

        val mergedRegular = appendMessages(existing.regularMessages, incoming.regularMessages)
        val mergedEcho = appendMessages(existing.echoSecretChats, incoming.echoSecretChats)

        val mergedCalls = (existing.callLogs + incoming.callLogs.filter { inc ->
            existing.callLogs.none { old ->
                old.name.equals(inc.name, ignoreCase = true) &&
                    old.time == inc.time &&
                    old.callType == inc.callType
            }
        }).takeLast(30)

        val mergedDiary = (existing.diaryEntries + incoming.diaryEntries.filter { inc ->
            existing.diaryEntries.none { old -> old.title == inc.title && old.content == inc.content }
        }).takeLast(20)

        val mergedNotes = (existing.bedsideNotes + incoming.bedsideNotes.filter { inc ->
            existing.bedsideNotes.none { old -> old.title == inc.title && old.body == inc.body }
        }).takeLast(20)

        val demotedOldMaps = existing.mapLocations.map { it.copy(isCurrent = false) }
        val newMaps = incoming.mapLocations.filter { inc ->
            demotedOldMaps.none { old ->
                old.placeName.equals(inc.placeName, ignoreCase = true) && old.timeLabel == inc.timeLabel
            }
        }
        val mergedMaps = (demotedOldMaps + newMaps).ifEmpty { incoming.mapLocations }.takeLast(12)

        val mergedContacts = (existing.contacts + incoming.contacts.filter { inc ->
            existing.contacts.none { old -> old.name.equals(inc.name, ignoreCase = true) }
        })

        return incoming.copy(
            regularMessages = mergedRegular,
            echoSecretChats = mergedEcho,
            callLogs = mergedCalls,
            diaryEntries = mergedDiary,
            bedsideNotes = mergedNotes,
            mapLocations = mergedMaps,
            contacts = mergedContacts
        )
    }

    fun toJsonString(
        data: CharacterPhoneData,
        summaryForChatContext: String = buildSummaryFromPhoneData(data)
    ): String {
        fun serializeMessages(list: List<PhoneMessageItem>): JSONArray {
            val arr = JSONArray()
            list.forEach { item ->
                val threadArr = JSONArray()
                item.fullThread.forEach { (speaker, text) ->
                    threadArr.put(
                        JSONObject().apply {
                            put("speaker", speaker)
                            put("text", text)
                        }
                    )
                }
                arr.put(
                    JSONObject().apply {
                        put("sender", item.sender)
                        put("preview", item.preview)
                        put("time", item.time)
                        put("isSuspicious", item.isSuspicious)
                        put("thread", threadArr)
                    }
                )
            }
            return arr
        }

        val callsArr = JSONArray().apply {
            data.callLogs.forEach { c ->
                put(
                    JSONObject().apply {
                        put("name", c.name)
                        put("phoneNumber", c.phoneNumber)
                        put("callType", c.callType)
                        put("duration", c.duration)
                        put("time", c.time)
                        put("isSuspicious", c.isSuspicious)
                    }
                )
            }
        }
        val diaryArr = JSONArray().apply {
            data.diaryEntries.forEach { d ->
                put(
                    JSONObject().apply {
                        put("dateLabel", d.dateLabel)
                        put("mood", d.mood)
                        put("title", d.title)
                        put("content", d.content)
                    }
                )
            }
        }
        val notesArr = JSONArray().apply {
            data.bedsideNotes.forEach { n ->
                put(
                    JSONObject().apply {
                        put("title", n.title)
                        put("body", n.body)
                        put("updatedAt", n.updatedAt)
                        put("isPinned", n.isPinned)
                    }
                )
            }
        }
        val mapsArr = JSONArray().apply {
            data.mapLocations.forEach { m ->
                put(
                    JSONObject().apply {
                        put("placeName", m.placeName)
                        put("addressHint", m.addressHint)
                        put("timeLabel", m.timeLabel)
                        put("isCurrent", m.isCurrent)
                        put("isSuspicious", m.isSuspicious)
                    }
                )
            }
        }
        val screenArr = JSONArray().apply {
            data.screenActivities.forEach { s ->
                put(
                    JSONObject().apply {
                        put("appName", s.appName)
                        put("minutesUsed", s.minutesUsed)
                    }
                )
            }
        }
        val contactsArr = JSONArray().apply {
            data.contacts.forEach { ct ->
                put(
                    JSONObject().apply {
                        put("name", ct.name)
                        put("relationTag", ct.relationTag)
                        put("number", ct.number)
                        put("secretNote", ct.secretNote)
                        put("isSuspicious", ct.isSuspicious)
                    }
                )
            }
        }

        return JSONObject().apply {
            put("voiceMemoTitle", data.voiceMemoTitle)
            put("voiceMemoDuration", data.voiceMemoDuration)
            put("voiceMemoTranscript", data.voiceMemoTranscript)
            put("diarySnippet", data.diarySnippet)
            put("regularMessages", serializeMessages(data.regularMessages))
            put("echoSecretChats", serializeMessages(data.echoSecretChats))
            put("callLogs", callsArr)
            put("diaryEntries", diaryArr)
            put("bedsideNotes", notesArr)
            put("mapLocations", mapsArr)
            put("screenActivities", screenArr)
            put("contacts", contactsArr)
            put("summaryForChatContext", summaryForChatContext)
        }.toString()
    }
}
