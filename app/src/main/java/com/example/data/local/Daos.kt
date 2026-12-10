package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CharacterDao {
    @Query("SELECT * FROM characters ORDER BY updatedAt DESC")
    fun getAllCharacters(): Flow<List<CharacterEntity>>

    @Query("SELECT * FROM characters WHERE id = :id LIMIT 1")
    fun getCharacterById(id: String): Flow<CharacterEntity?>

    @Query("SELECT * FROM characters WHERE id = :id LIMIT 1")
    suspend fun getCharacterByIdOnce(id: String): CharacterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCharacter(character: CharacterEntity)

    @Query("UPDATE characters SET updatedAt = :updatedAt WHERE id = :id")
    suspend fun touchCharacter(id: String, updatedAt: Long)

    @Query("UPDATE characters SET wallpaperPath = :wallpaperPath, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateWallpaper(id: String, wallpaperPath: String?, updatedAt: Long)

    @Query(
        "UPDATE characters SET exp = :exp, level = :level, gachaTickets = :gachaTickets, updatedAt = :updatedAt WHERE id = :id"
    )
    suspend fun updateAffinityAndTickets(
        id: String,
        exp: Int,
        level: Int,
        gachaTickets: Int,
        updatedAt: Long
    )

    @Query(
        "UPDATE characters SET phoneStateJson = :phoneStateJson, phoneSummary = :phoneSummary, updatedAt = :updatedAt WHERE id = :id"
    )
    suspend fun updatePhoneSyncState(
        id: String,
        phoneStateJson: String?,
        phoneSummary: String?,
        updatedAt: Long
    )

    @Query("UPDATE characters SET isPublic = :isPublic, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateVisibility(id: String, isPublic: Boolean, updatedAt: Long)

    @Query("DELETE FROM characters WHERE id = :id")
    suspend fun deleteCharacterById(id: String)
}

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages WHERE characterId = :characterId ORDER BY id ASC")
    fun getMessagesForCharacter(characterId: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE characterId = :characterId ORDER BY id ASC")
    suspend fun getMessagesForCharacterOnce(characterId: String): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_messages ORDER BY id ASC")
    fun getAllMessages(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query("UPDATE chat_messages SET content = :content WHERE id = :messageId")
    suspend fun updateMessageContent(messageId: Long, content: String)

    @Query("SELECT * FROM chat_messages WHERE id = :messageId LIMIT 1")
    suspend fun getMessageByIdOnce(messageId: Long): ChatMessageEntity?

    @Query("DELETE FROM chat_messages WHERE id = :messageId")
    suspend fun deleteMessageById(messageId: Long)

    @Query("DELETE FROM chat_messages WHERE characterId = :characterId")
    suspend fun deleteAllMessagesForCharacter(characterId: String)
}

@Dao
interface GachaCardDao {
    @Query("SELECT * FROM gacha_cards ORDER BY obtainedAt DESC")
    fun getAllCards(): Flow<List<GachaCardEntity>>

    @Query("SELECT * FROM gacha_cards WHERE characterId = :characterId ORDER BY obtainedAt DESC")
    fun getCardsForCharacter(characterId: String): Flow<List<GachaCardEntity>>

    @Query("SELECT * FROM gacha_cards WHERE characterId = :characterId ORDER BY obtainedAt DESC")
    suspend fun getCardsForCharacterOnce(characterId: String): List<GachaCardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCard(card: GachaCardEntity)
}

@Dao
interface GachaPoolCardDao {
    @Query("SELECT * FROM gacha_pool_cards WHERE characterId = :characterId ORDER BY createdAt ASC")
    fun getPoolForCharacter(characterId: String): Flow<List<GachaPoolCardEntity>>

    @Query("SELECT * FROM gacha_pool_cards WHERE characterId = :characterId ORDER BY createdAt ASC")
    suspend fun getPoolForCharacterOnce(characterId: String): List<GachaPoolCardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPoolCards(cards: List<GachaPoolCardEntity>)

    @Query("DELETE FROM gacha_pool_cards WHERE characterId = :characterId")
    suspend fun deletePoolForCharacter(characterId: String)
}
