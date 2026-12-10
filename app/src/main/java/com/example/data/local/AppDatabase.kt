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
        GachaPoolCardEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun characterDao(): CharacterDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun gachaCardDao(): GachaCardDao
    abstract fun gachaPoolCardDao(): GachaPoolCardDao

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

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "persona_ai_offline.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
