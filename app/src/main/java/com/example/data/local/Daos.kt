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

    @Query("SELECT * FROM characters ORDER BY updatedAt DESC")
    suspend fun getAllCharactersOnce(): List<CharacterEntity>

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

@Dao
interface CharacterMemoryDao {
    @Query("SELECT * FROM character_memory_profiles WHERE characterId = :characterId")
    fun getProfilesForCharacter(characterId: String): Flow<List<CharacterMemoryProfileEntity>>

    @Query("SELECT * FROM character_memory_profiles WHERE characterId = :characterId")
    suspend fun getProfilesForCharacterOnce(characterId: String): List<CharacterMemoryProfileEntity>

    @Query("SELECT * FROM character_memory_profiles WHERE id = :id LIMIT 1")
    suspend fun getProfileByIdOnce(id: String): CharacterMemoryProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: CharacterMemoryProfileEntity)

    @Query(
        "SELECT * FROM character_memory_items WHERE characterId = :characterId ORDER BY isCore DESC, updatedAt DESC"
    )
    fun getMemoryItemsForCharacter(characterId: String): Flow<List<CharacterMemoryItemEntity>>

    @Query(
        "SELECT * FROM character_memory_items WHERE characterId = :characterId ORDER BY isCore DESC, updatedAt DESC"
    )
    suspend fun getMemoryItemsForCharacterOnce(characterId: String): List<CharacterMemoryItemEntity>

    @Query("SELECT * FROM character_memory_items WHERE id = :id LIMIT 1")
    suspend fun getMemoryItemByIdOnce(id: String): CharacterMemoryItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemoryItem(item: CharacterMemoryItemEntity)

    @Query("UPDATE character_memory_items SET isCore = :isCore, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateCorePin(id: String, isCore: Boolean, updatedAt: Long)

    @Query("DELETE FROM character_memory_items WHERE id = :id")
    suspend fun deleteMemoryItemById(id: String)

    @Query("DELETE FROM character_memory_items WHERE characterId = :characterId")
    suspend fun deleteAllMemoryItemsForCharacter(characterId: String)

    @Query("DELETE FROM character_memory_profiles WHERE characterId = :characterId")
    suspend fun deleteAllProfilesForCharacter(characterId: String)
}

@Dao
interface GiftCodeDao {
    @Query("SELECT * FROM gift_codes ORDER BY createdAt DESC")
    fun getAllGiftCodes(): Flow<List<GiftCodeEntity>>

    @Query("SELECT * FROM gift_codes WHERE code = :code LIMIT 1")
    suspend fun getGiftCodeByCode(code: String): GiftCodeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGiftCode(giftCode: GiftCodeEntity)

    @Query("UPDATE gift_codes SET isRedeemed = 1, redeemedAt = :redeemedAt WHERE code = :code")
    suspend fun markGiftCodeRedeemed(code: String, redeemedAt: Long)

    @Query(
        "UPDATE gift_codes SET claimedCount = claimedCount + 1, isRedeemed = CASE WHEN (claimedCount + 1) >= quota THEN 1 ELSE 0 END, redeemedAt = :redeemedAt WHERE code = :code"
    )
    suspend fun recordClaim(code: String, redeemedAt: Long)
}

@Dao
interface CharacterPhoneEconomyDao {
    @Query("SELECT * FROM character_phone_economies WHERE characterId = :characterId LIMIT 1")
    fun observeEconomy(characterId: String): Flow<CharacterPhoneEconomyEntity?>

    @Query("SELECT * FROM character_phone_economies WHERE characterId = :characterId LIMIT 1")
    suspend fun getEconomyOnce(characterId: String): CharacterPhoneEconomyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEconomy(economy: CharacterPhoneEconomyEntity)

    @Query("DELETE FROM character_phone_economies WHERE characterId = :characterId")
    suspend fun deleteEconomy(characterId: String)
}
