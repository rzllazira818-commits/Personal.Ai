package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class CharacterGender(val label: String) {
    FEMALE("Perempuan (Cewek)"),
    MALE("Laki-laki (Cowok)");

    companion object {
        fun fromStored(value: String?): CharacterGender {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: FEMALE
        }
    }
}

enum class VoicePreset(
    val label: String,
    val gender: CharacterGender,
    val defaultPitch: Float,
    val defaultSpeed: Float,
    val promptDirective: String
) {
    MANJA_LEMBUT(
        label = "Manja Lembut",
        gender = CharacterGender.FEMALE,
        defaultPitch = 1.18f,
        defaultSpeed = 0.92f,
        promptDirective = "Gaya bicara lembut, manja, hangat, dan penuh perhatian."
    ),
    DEWASA_KEIBUAN(
        label = "Dewasa Keibuan",
        gender = CharacterGender.FEMALE,
        defaultPitch = 0.95f,
        defaultSpeed = 0.90f,
        promptDirective = "Gaya bicara dewasa, keibuan, tenang, sabar, dan mengayomi."
    ),
    CERIA(
        label = "Ceria",
        gender = CharacterGender.FEMALE,
        defaultPitch = 1.15f,
        defaultSpeed = 1.10f,
        promptDirective = "Gaya bicara ceria, antusias, ekspresif, dan penuh semangat."
    ),
    DINGIN(
        label = "Dingin",
        gender = CharacterGender.FEMALE,
        defaultPitch = 0.88f,
        defaultSpeed = 0.96f,
        promptDirective = "Gaya bicara tenang, dingin, elegan, singkat, dan misterius."
    ),
    SERAK_SENSUAL(
        label = "Serak Sensual",
        gender = CharacterGender.FEMALE,
        defaultPitch = 0.80f,
        defaultSpeed = 0.85f,
        promptDirective = "Gaya bicara rendah, pelan, intim, memikat, dan berbisik halus."
    ),
    COWOK_KARMIS(
        label = "Cowok Karismatik",
        gender = CharacterGender.MALE,
        defaultPitch = 0.72f,
        defaultSpeed = 0.94f,
        promptDirective = "Gaya bicara pria karismatik, tegas, tenang, berwibawa, dan ramah."
    ),
    COWOK_CERIA(
        label = "Cowok Ceria & Asik",
        gender = CharacterGender.MALE,
        defaultPitch = 0.85f,
        defaultSpeed = 1.05f,
        promptDirective = "Gaya bicara pria ceria, humoris, santai, seru, dan penuh energi positif."
    ),
    COWOK_DINGIN(
        label = "Cowok Tsundere / Cool",
        gender = CharacterGender.MALE,
        defaultPitch = 0.68f,
        defaultSpeed = 0.92f,
        promptDirective = "Gaya bicara pria cool, sedikit cuek di luar namun perhatian dan protektif di dalam."
    ),
    COWOK_DEWASA(
        label = "Pria Dewasa / Gentle",
        gender = CharacterGender.MALE,
        defaultPitch = 0.65f,
        defaultSpeed = 0.88f,
        promptDirective = "Gaya bicara pria dewasa yang bijaksana, lembut, menenangkan, dan dapat diandalkan."
    );

    companion object {
        fun fromStored(value: String?): VoicePreset {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: MANJA_LEMBUT
        }
    }
}

@Entity(tableName = "characters")
data class CharacterEntity(
    @PrimaryKey val id: String,
    val name: String,
    val avatarPath: String? = null,
    val wallpaperPath: String? = null,
    val accentColorHex: Long = 0xFF38BDF8L,
    val greeting: String,
    val systemPrompt: String,
    val voicePreset: String = VoicePreset.MANJA_LEMBUT.name,
    val voicePitch: Float = VoicePreset.MANJA_LEMBUT.defaultPitch,
    val voiceSpeed: Float = VoicePreset.MANJA_LEMBUT.defaultSpeed,
    val voiceStyleDescription: String = "",
    val exp: Int = 0,
    val level: Int = 1,
    val gachaTickets: Int = 3,
    val phoneStateJson: String? = null,
    val phoneSummary: String? = null,
    val isPublic: Boolean = false,
    val creatorId: String = "",
    val creatorName: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = CharacterEntity::class,
            parentColumns = ["id"],
            childColumns = ["characterId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["characterId"])]
)
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val characterId: String,
    val role: String, // "user" or "model"
    val content: String,
    val imagePath: String? = null,
    val videoPath: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val isGreeting: Boolean = false
)

@Entity(
    tableName = "gacha_cards",
    foreignKeys = [
        ForeignKey(
            entity = CharacterEntity::class,
            parentColumns = ["id"],
            childColumns = ["characterId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["characterId"])]
)
data class GachaCardEntity(
    @PrimaryKey val id: String,
    val characterId: String,
    val title: String,
    val rarity: String, // "R", "SR", "SSR"
    val description: String,
    val imagePath: String? = null,
    val obtainedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "gacha_pool_cards",
    foreignKeys = [
        ForeignKey(
            entity = CharacterEntity::class,
            parentColumns = ["id"],
            childColumns = ["characterId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["characterId"])]
)
data class GachaPoolCardEntity(
    @PrimaryKey val id: String,
    val characterId: String,
    val imagePath: String,
    val rarity: String = "R", // "R", "SR", "SSR"
    val title: String = "Kartu Eksklusif",
    val createdAt: Long = System.currentTimeMillis()
)

enum class MemoryScope(val label: String) {
    CHARACTER("Karakter"),
    ME("Me")
}

enum class MemoryCategory(val label: String) {
    PERISTIWA_PENTING("Peristiwa Penting"),
    KESEPAKATAN_JANJI("Kesepakatan & Tugas / Janji"),
    SEDANG_APA("Sedang Apa / Kondisi");

    companion object {
        fun fromStored(value: String?): MemoryCategory {
            return entries.firstOrNull { it.name == value } ?: PERISTIWA_PENTING
        }
    }
}

@Entity(
    tableName = "character_memory_profiles",
    foreignKeys = [
        ForeignKey(
            entity = CharacterEntity::class,
            parentColumns = ["id"],
            childColumns = ["characterId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["characterId"])]
)
data class CharacterMemoryProfileEntity(
    @PrimaryKey val id: String, // "${characterId}_${scope}"
    val characterId: String,
    val scope: String, // "CHARACTER" or "ME"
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

@Entity(
    tableName = "character_memory_items",
    foreignKeys = [
        ForeignKey(
            entity = CharacterEntity::class,
            parentColumns = ["id"],
            childColumns = ["characterId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["characterId"])]
)
data class CharacterMemoryItemEntity(
    @PrimaryKey val id: String,
    val characterId: String,
    val category: String = MemoryCategory.PERISTIWA_PENTING.name,
    val content: String,
    val isCore: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "gift_codes")
data class GiftCodeEntity(
    @PrimaryKey val code: String,
    val amount: Int,
    val createdByAccountId: String,
    val createdAt: Long = System.currentTimeMillis(),
    val expiresAt: Long,
    val isRedeemed: Boolean = false,
    val redeemedAt: Long? = null,
    val quota: Int = 1,
    val claimedCount: Int = 0
)

@Entity(
    tableName = "character_phone_economies",
    foreignKeys = [
        ForeignKey(
            entity = CharacterEntity::class,
            parentColumns = ["id"],
            childColumns = ["characterId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["characterId"])]
)
data class CharacterPhoneEconomyEntity(
    @PrimaryKey val characterId: String,
    val userWalletRp: Long = 150_000L,
    val characterWalletRp: Long = 350_000L,
    val jointWalletRp: Long = 0L,
    val isMarried: Boolean = false,
    val isJointWalletEnabled: Boolean = false,
    val dowryCompleted: Boolean = false,
    val dowryAmountRp: Long = 0L,
    val loyaltyModifier: Int = 0,
    val characterJobTitle: String = "",
    val characterLastWorkAt: Long = 0L,
    val characterLastActivityNote: String = "",
    val userCompletedJobsCount: Int = 0,
    val missionCooldownsJson: String = "{}",
    val inventoryJson: String = "[]",
    val loansJson: String = "[]",
    val ledgerJson: String = "[]",
    val lastReactionMessage: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val userJobLevel: Int = 1,
    val characterJobLevel: Int = 1,
    val lastPassiveIncomeAt: Long = 0L,
    val workGearIdsJson: String = "[]",
    val lastPhoneSyncAt: Long = 0L,
    val virtualClockOffsetMs: Long = 0L,
    val isLeftAlone: Boolean = false,
    val leftAloneReason: String = "",
    val pendingAppointmentsJson: String = "[]",
    val consecutiveWorkShiftsWithoutChat: Int = 0,
    val lastWorkShiftTitle: String = "",
    val pendingWorkReturnNote: String = ""
)

enum class AffinityTier(
    val displayName: String,
    val levelRange: IntRange,
    val accentHex: Long,
    val description: String
) {
    KERLAP_KERLIP(
        displayName = "Kerlap-kerlip",
        levelRange = 1..5,
        accentHex = 0xFF38BDF8L,
        description = "Percikan awal perkenalan. Setiap obrolan membangun kedekatan baru."
    ),
    CAHAYA(
        displayName = "Cahaya",
        levelRange = 6..10,
        accentHex = 0xFFFBBF24L,
        description = "Sinar kehangatan mulai terasa. Karakter semakin akrab dan terbuka."
    ),
    NOVA(
        displayName = "Nova",
        levelRange = 11..15,
        accentHex = 0xFFA78BFAL,
        description = "Ikatan batin bersinar kuat dengan kepercayaan yang mendalam."
    ),
    STELLAR(
        displayName = "Stellar",
        levelRange = 16..20,
        accentHex = 0xFFF472B6L,
        description = "Tingkat kedekatan tertinggi. Koneksi tak tergantikan di antara bintang."
    );

    companion object {
        const val MAX_LEVEL = 20
        const val EXP_PER_LEVEL = 100
        const val EXP_PER_MESSAGE = 15
        const val MIN_GACHA_POOL_SIZE = 5

        fun forLevel(level: Int): AffinityTier {
            return entries.firstOrNull { level in it.levelRange } ?: STELLAR
        }

        fun calculateLevel(exp: Int): Int {
            return ((exp / EXP_PER_LEVEL) + 1).coerceIn(1, MAX_LEVEL)
        }

        fun expProgressInCurrentLevel(exp: Int, level: Int): Pair<Int, Int> {
            if (level >= MAX_LEVEL) return EXP_PER_LEVEL to EXP_PER_LEVEL
            val currentFloor = (level - 1) * EXP_PER_LEVEL
            return (exp - currentFloor).coerceIn(0, EXP_PER_LEVEL) to EXP_PER_LEVEL
        }
    }
}
