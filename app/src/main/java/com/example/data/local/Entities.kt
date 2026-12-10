package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "characters")
data class CharacterEntity(
    @PrimaryKey val id: String,
    val name: String,
    val avatarPath: String? = null,
    val wallpaperPath: String? = null,
    val accentColorHex: Long = 0xFF38BDF8L,
    val greeting: String,
    val systemPrompt: String,
    val exp: Int = 0,
    val level: Int = 1,
    val gachaTickets: Int = 3,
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
