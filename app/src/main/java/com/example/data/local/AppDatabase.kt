package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CharacterEntity::class,
        ChatMessageEntity::class,
        GachaCardEntity::class,
        GachaPoolCardEntity::class,
        CharacterMemoryProfileEntity::class,
        CharacterMemoryItemEntity::class,
        GiftCodeEntity::class,
        CharacterPhoneEconomyEntity::class
    ],
    version = 13,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun characterDao(): CharacterDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun gachaCardDao(): GachaCardDao
    abstract fun gachaPoolCardDao(): GachaPoolCardDao
    abstract fun characterMemoryDao(): CharacterMemoryDao
    abstract fun giftCodeDao(): GiftCodeDao
    abstract fun characterPhoneEconomyDao(): CharacterPhoneEconomyDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE characters ADD COLUMN wallpaperPath TEXT")
                db.execSQL("ALTER TABLE characters ADD COLUMN exp INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE characters ADD COLUMN level INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE characters ADD COLUMN gachaTickets INTEGER NOT NULL DEFAULT 3")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS gacha_cards (
                        id TEXT NOT NULL PRIMARY KEY,
                        characterId TEXT NOT NULL,
                        title TEXT NOT NULL,
                        rarity TEXT NOT NULL,
                        description TEXT NOT NULL,
                        imagePath TEXT,
                        obtainedAt INTEGER NOT NULL,
                        FOREIGN KEY(characterId) REFERENCES characters(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_gacha_cards_characterId ON gacha_cards(characterId)"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE characters ADD COLUMN voicePreset TEXT NOT NULL DEFAULT 'MANJA_LEMBUT'"
                )
                db.execSQL(
                    "ALTER TABLE characters ADD COLUMN voicePitch REAL NOT NULL DEFAULT 1.18"
                )
                db.execSQL(
                    "ALTER TABLE characters ADD COLUMN voiceSpeed REAL NOT NULL DEFAULT 0.92"
                )
                db.execSQL(
                    "ALTER TABLE characters ADD COLUMN voiceStyleDescription TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS gacha_pool_cards (
                        id TEXT NOT NULL PRIMARY KEY,
                        characterId TEXT NOT NULL,
                        imagePath TEXT NOT NULL,
                        rarity TEXT NOT NULL DEFAULT 'R',
                        title TEXT NOT NULL DEFAULT 'Kartu Eksklusif',
                        createdAt INTEGER NOT NULL,
                        FOREIGN KEY(characterId) REFERENCES characters(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_gacha_pool_cards_characterId ON gacha_pool_cards(characterId)"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE characters ADD COLUMN phoneStateJson TEXT")
                db.execSQL("ALTER TABLE characters ADD COLUMN phoneSummary TEXT")
                db.execSQL("ALTER TABLE chat_messages ADD COLUMN imagePath TEXT")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE chat_messages ADD COLUMN videoPath TEXT")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE characters ADD COLUMN isPublic INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS character_memory_profiles (
                        id TEXT NOT NULL PRIMARY KEY,
                        characterId TEXT NOT NULL,
                        scope TEXT NOT NULL,
                        nickname TEXT NOT NULL DEFAULT '',
                        age TEXT NOT NULL DEFAULT '',
                        gender TEXT NOT NULL DEFAULT '',
                        corePersonality TEXT NOT NULL DEFAULT '',
                        likes TEXT NOT NULL DEFAULT '',
                        dislikes TEXT NOT NULL DEFAULT '',
                        identity TEXT NOT NULL DEFAULT '',
                        origin TEXT NOT NULL DEFAULT '',
                        currentLocation TEXT NOT NULL DEFAULT '',
                        communicationStyle TEXT NOT NULL DEFAULT '',
                        longTermGoals TEXT NOT NULL DEFAULT '',
                        currentConcerns TEXT NOT NULL DEFAULT '',
                        updatedAt INTEGER NOT NULL,
                        FOREIGN KEY(characterId) REFERENCES characters(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_character_memory_profiles_characterId ON character_memory_profiles(characterId)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS character_memory_items (
                        id TEXT NOT NULL PRIMARY KEY,
                        characterId TEXT NOT NULL,
                        category TEXT NOT NULL DEFAULT 'PERISTIWA_PENTING',
                        content TEXT NOT NULL,
                        isCore INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        FOREIGN KEY(characterId) REFERENCES characters(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_character_memory_items_characterId ON character_memory_items(characterId)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS gift_codes (
                        code TEXT NOT NULL PRIMARY KEY,
                        amount INTEGER NOT NULL,
                        createdByAccountId TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        expiresAt INTEGER NOT NULL,
                        isRedeemed INTEGER NOT NULL DEFAULT 0,
                        redeemedAt INTEGER,
                        quota INTEGER NOT NULL DEFAULT 1,
                        claimedCount INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE gift_codes ADD COLUMN quota INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE gift_codes ADD COLUMN claimedCount INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE characters ADD COLUMN creatorId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE characters ADD COLUMN creatorName TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS character_phone_economies (
                        characterId TEXT NOT NULL PRIMARY KEY,
                        userWalletRp INTEGER NOT NULL DEFAULT 150000,
                        characterWalletRp INTEGER NOT NULL DEFAULT 350000,
                        jointWalletRp INTEGER NOT NULL DEFAULT 0,
                        isMarried INTEGER NOT NULL DEFAULT 0,
                        isJointWalletEnabled INTEGER NOT NULL DEFAULT 0,
                        dowryCompleted INTEGER NOT NULL DEFAULT 0,
                        dowryAmountRp INTEGER NOT NULL DEFAULT 0,
                        loyaltyModifier INTEGER NOT NULL DEFAULT 0,
                        characterJobTitle TEXT NOT NULL DEFAULT '',
                        characterLastWorkAt INTEGER NOT NULL DEFAULT 0,
                        characterLastActivityNote TEXT NOT NULL DEFAULT '',
                        userCompletedJobsCount INTEGER NOT NULL DEFAULT 0,
                        missionCooldownsJson TEXT NOT NULL DEFAULT '{}',
                        inventoryJson TEXT NOT NULL DEFAULT '[]',
                        loansJson TEXT NOT NULL DEFAULT '[]',
                        ledgerJson TEXT NOT NULL DEFAULT '[]',
                        lastReactionMessage TEXT NOT NULL DEFAULT '',
                        updatedAt INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY(characterId) REFERENCES characters(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_character_phone_economies_characterId ON character_phone_economies(characterId)"
                )
            }
        }

        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE character_phone_economies ADD COLUMN userJobLevel INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE character_phone_economies ADD COLUMN characterJobLevel INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE character_phone_economies ADD COLUMN lastPassiveIncomeAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE character_phone_economies ADD COLUMN workGearIdsJson TEXT NOT NULL DEFAULT '[]'")
            }
        }

        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE character_phone_economies ADD COLUMN lastPhoneSyncAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE character_phone_economies ADD COLUMN virtualClockOffsetMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE character_phone_economies ADD COLUMN isLeftAlone INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE character_phone_economies ADD COLUMN leftAloneReason TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE character_phone_economies ADD COLUMN pendingAppointmentsJson TEXT NOT NULL DEFAULT '[]'")
            }
        }

        private val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE character_phone_economies ADD COLUMN consecutiveWorkShiftsWithoutChat INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE character_phone_economies ADD COLUMN lastWorkShiftTitle TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE character_phone_economies ADD COLUMN pendingWorkReturnNote TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "persona_ai_offline.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                        MIGRATION_10_11,
                        MIGRATION_11_12,
                        MIGRATION_12_13
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
