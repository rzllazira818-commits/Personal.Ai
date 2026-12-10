package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "persona_ai_settings"
)

object DiamondEconomy {
    const val COST_OPEN_PHONE = 80
    const val COST_REQUEST_PAP = 50
    const val COST_CREATE_VIDEO = 100
    const val COST_GACHA_PULL = 30
    const val COST_ADULT_MODE_30_DAYS = 120
    const val ADULT_MODE_DURATION_DAYS = 30L
    const val ADULT_MODE_DURATION_MILLIS = ADULT_MODE_DURATION_DAYS * 24L * 60L * 60L * 1000L
    const val OWNER_DEVELOPER_DIAMONDS = 999_999

    const val REWARD_DAILY_LOGIN = 1
    const val REWARD_DAILY_CHAT_15 = 2
    const val DAILY_CHAT_TARGET = 15
    const val REWARD_DAILY_EXPORT = 1

    const val GOOGLE_AI_STUDIO_KEY_URL = "https://aistudio.google.com/app/apikey"
    const val EXTERNAL_TOPUP_URL = "https://trakteer.id"

    data class TopUpPackage(
        val id: String,
        val priceLabel: String,
        val diamonds: Int,
        val title: String,
        val badge: String? = null
    )

    val TOP_UP_PACKAGES = listOf(
        TopUpPackage(
            id = "pack_1",
            priceLabel = "$1",
            diamonds = 240,
            title = "240 Diamond",
            badge = "Hemat"
        ),
        TopUpPackage(
            id = "pack_3",
            priceLabel = "$3",
            diamonds = 820,
            title = "820 Diamond",
            badge = "Populer"
        ),
        TopUpPackage(
            id = "pack_5",
            priceLabel = "$5",
            diamonds = 1500,
            title = "1.500 Diamond",
            badge = "Terbaik"
        )
    )

    val REDEEM_CODES: Map<String, Int> = mapOf(
        "VELVETSTART" to 150,
        "VELVET100" to 100,
        "VELVET240" to 240,
        "VELVET820" to 820,
        "VELVET1500" to 1500
    )

    fun todayDateKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun formatDiamonds(amount: Int): String {
        val formatter = NumberFormat.getIntegerInstance(Locale("id", "ID"))
        return formatter.format(amount)
    }

    fun formatExpiryDate(epochMillis: Long): String {
        if (epochMillis <= 0L) return "-"
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale("id", "ID"))
        return sdf.format(Date(epochMillis))
    }
}

enum class ReplyStyle(
    val label: String,
    val subtitle: String
) {
    SHORT(
        label = "Singkat / Chat Santai",
        subtitle = "Maksimal 1–2 kalimat dialog + 1 aksi pendek seperti chat WhatsApp alami"
    ),
    MEDIUM(
        label = "Sedang",
        subtitle = "2–4 kalimat dialog ekspresif disertai 1–2 aksi singkat"
    ),
    LONG(
        label = "Panjang / Roleplay",
        subtitle = "Narasi roleplay lebih kaya dan mendalam"
    );

    companion object {
        fun fromStored(value: String?): ReplyStyle {
            return entries.firstOrNull { it.name == value } ?: SHORT
        }
    }
}

data class AppSettings(
    val apiKey: String = "",
    val modelName: String = DEFAULT_MODEL,
    val temperature: Float = DEFAULT_TEMPERATURE,
    val replyStyle: ReplyStyle = ReplyStyle.SHORT,
    val autoVoiceEnabled: Boolean = false,
    val ageVerified18Plus: Boolean = false,
    val adultModeEnabled: Boolean = false,
    val adultModePurchased: Boolean = false,
    val adultModeExpiresAtMillis: Long = 0L,
    val isVipUnlocked: Boolean = false,
    val isOwnerBypass: Boolean = false,
    val diamondBalance: Int = 0,
    val dailyLoginClaimedToday: Boolean = false,
    val dailyChatCountToday: Int = 0,
    val dailyChatClaimedToday: Boolean = false,
    val dailyExportDoneToday: Boolean = false,
    val dailyExportClaimedToday: Boolean = false,
    val redeemedCodes: Set<String> = emptySet(),
    val userName: String = "Pengguna Velvet",
    val userBio: String = "Mencari teman ngobrol hangat & cerita roleplay seru.",
    val userAvatarPath: String? = null,
    val userAccountId: String = "VC-104829"
) {
    val hasActiveAdultAccess: Boolean
        get() = isOwnerBypass || isVipUnlocked || (adultModePurchased && adultModeExpiresAtMillis > System.currentTimeMillis())

    val hasPermanentAdultAccess: Boolean
        get() = isOwnerBypass || isVipUnlocked

    val claimableDailyRewardsCount: Int
        get() {
            var count = 0
            if (!dailyLoginClaimedToday) count++
            if (dailyChatCountToday >= DiamondEconomy.DAILY_CHAT_TARGET && !dailyChatClaimedToday) count++
            if (dailyExportDoneToday && !dailyExportClaimedToday) count++
            return count
        }

    companion object {
        const val MODEL_FLASH_LITE = "gemini-3.5-flash-lite"
        const val DEFAULT_MODEL = MODEL_FLASH_LITE
        const val DEFAULT_TEMPERATURE = 0.8f
        const val OWNER_SECRET_PIN = "1101"
        const val ADULT_VERIFICATION_CODE = "VELVET18OK"
        val AVAILABLE_MODELS = listOf(MODEL_FLASH_LITE)
    }
}

class SettingsDataStore(private val context: Context) {
    private val keyApiKey = stringPreferencesKey("gemini_api_key")
    private val keyModelName = stringPreferencesKey("gemini_model_name")
    private val keyTemperature = floatPreferencesKey("gemini_temperature")
    private val keyReplyStyle = stringPreferencesKey("reply_style")
    private val keyAutoVoice = booleanPreferencesKey("auto_voice_enabled")
    private val keyAgeVerified = booleanPreferencesKey("age_verified_18_plus")
    private val keyAdultMode = booleanPreferencesKey("adult_mode_enabled")
    private val keyAdultModePurchased = booleanPreferencesKey("adult_mode_purchased")
    private val keyAdultModeExpiresAt = longPreferencesKey("adult_mode_expires_at")
    private val keyVipUnlocked = booleanPreferencesKey("vip_unlocked")
    private val keyOwnerBypass = booleanPreferencesKey("owner_bypass")

    private val keyDiamondBalance = intPreferencesKey("diamond_balance")
    private val keyMissionDate = stringPreferencesKey("daily_mission_date")
    private val keyDailyLoginClaimed = booleanPreferencesKey("daily_login_claimed")
    private val keyDailyChatCount = intPreferencesKey("daily_chat_count")
    private val keyDailyChatClaimed = booleanPreferencesKey("daily_chat_claimed")
    private val keyDailyExportDone = booleanPreferencesKey("daily_export_done")
    private val keyDailyExportClaimed = booleanPreferencesKey("daily_export_claimed")
    private val keyRedeemedCodes = stringSetPreferencesKey("redeemed_diamond_codes")
    private val keyUserName = stringPreferencesKey("user_profile_name")
    private val keyUserBio = stringPreferencesKey("user_profile_bio")
    private val keyUserAvatarPath = stringPreferencesKey("user_profile_avatar_path")
    private val keyUserAccountId = stringPreferencesKey("user_profile_account_id")

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val storedModel = prefs[keyModelName]
        val validModel = if (storedModel in AppSettings.AVAILABLE_MODELS) {
            storedModel!!
        } else {
            AppSettings.DEFAULT_MODEL
        }

        val today = DiamondEconomy.todayDateKey()
        val storedDate = prefs[keyMissionDate]
        val isSameDay = storedDate == today

        val now = System.currentTimeMillis()
        val ownerBypass = prefs[keyOwnerBypass] ?: false
        val vipUnlocked = prefs[keyVipUnlocked] ?: false
        val expiresAtMillis = prefs[keyAdultModeExpiresAt] ?: 0L
        val has30DayPass = expiresAtMillis > now
        val hasAdultPass = ownerBypass || vipUnlocked || has30DayPass
        val effectiveAdultEnabled = (prefs[keyAdultMode] ?: false) && hasAdultPass

        AppSettings(
            apiKey = prefs[keyApiKey].orEmpty(),
            modelName = validModel,
            temperature = prefs[keyTemperature] ?: AppSettings.DEFAULT_TEMPERATURE,
            replyStyle = ReplyStyle.fromStored(prefs[keyReplyStyle]),
            autoVoiceEnabled = prefs[keyAutoVoice] ?: false,
            ageVerified18Plus = prefs[keyAgeVerified] ?: false,
            adultModeEnabled = effectiveAdultEnabled,
            adultModePurchased = has30DayPass,
            adultModeExpiresAtMillis = if (has30DayPass) expiresAtMillis else 0L,
            isVipUnlocked = vipUnlocked,
            isOwnerBypass = ownerBypass,
            diamondBalance = (prefs[keyDiamondBalance] ?: 0).coerceAtLeast(0),
            dailyLoginClaimedToday = if (isSameDay) (prefs[keyDailyLoginClaimed] ?: false) else false,
            dailyChatCountToday = if (isSameDay) (prefs[keyDailyChatCount] ?: 0).coerceAtLeast(0) else 0,
            dailyChatClaimedToday = if (isSameDay) (prefs[keyDailyChatClaimed] ?: false) else false,
            dailyExportDoneToday = if (isSameDay) (prefs[keyDailyExportDone] ?: false) else false,
            dailyExportClaimedToday = if (isSameDay) (prefs[keyDailyExportClaimed] ?: false) else false,
            redeemedCodes = prefs[keyRedeemedCodes].orEmpty(),
            userName = prefs[keyUserName]?.takeIf { it.isNotBlank() } ?: "Pengguna Velvet",
            userBio = prefs[keyUserBio] ?: "Mencari teman ngobrol hangat & cerita roleplay seru.",
            userAvatarPath = prefs[keyUserAvatarPath],
            userAccountId = prefs[keyUserAccountId]?.takeIf { it.isNotBlank() } ?: "VC-104829"
        )
    }

    suspend fun getSettingsOnce(): AppSettings = settingsFlow.first()

    suspend fun saveApiKey(apiKey: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[keyApiKey] = apiKey.trim()
        }
    }

    suspend fun saveModelName(modelName: String) {
        val cleanModel = if (modelName in AppSettings.AVAILABLE_MODELS) {
            modelName
        } else {
            AppSettings.DEFAULT_MODEL
        }
        context.settingsDataStore.edit { prefs ->
            prefs[keyModelName] = cleanModel
        }
    }

    suspend fun saveTemperature(temperature: Float) {
        context.settingsDataStore.edit { prefs ->
            prefs[keyTemperature] = temperature.coerceIn(0f, 2f)
        }
    }

    suspend fun saveReplyStyle(style: ReplyStyle) {
        context.settingsDataStore.edit { prefs ->
            prefs[keyReplyStyle] = style.name
        }
    }

    suspend fun saveAutoVoiceEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[keyAutoVoice] = enabled
        }
    }

    suspend fun ensureUserAccountId() {
        context.settingsDataStore.edit { prefs ->
            if (prefs[keyUserAccountId].isNullOrBlank()) {
                val randomNum = kotlin.random.Random.nextInt(100000, 999999)
                prefs[keyUserAccountId] = "VC-$randomNum"
            }
        }
    }

    suspend fun saveUserProfile(name: String, bio: String, avatarPath: String?) {
        val cleanName = name.trim().ifBlank { "Pengguna Velvet" }
        val cleanBio = bio.trim()
        context.settingsDataStore.edit { prefs ->
            prefs[keyUserName] = cleanName
            prefs[keyUserBio] = cleanBio
            if (avatarPath.isNullOrBlank()) {
                prefs.remove(keyUserAvatarPath)
            } else {
                prefs[keyUserAvatarPath] = avatarPath
            }
        }
    }

    suspend fun setAgeVerified18Plus(verified: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[keyAgeVerified] = verified
        }
    }

    suspend fun expireAdultModeIfNeeded() {
        val now = System.currentTimeMillis()
        context.settingsDataStore.edit { prefs ->
            val vip = prefs[keyVipUnlocked] ?: false
            val owner = prefs[keyOwnerBypass] ?: false
            val expiresAt = prefs[keyAdultModeExpiresAt] ?: 0L
            if (!vip && !owner && expiresAt <= now) {
                if (prefs[keyAdultMode] == true) {
                    prefs[keyAdultMode] = false
                }
                if (prefs[keyAdultModePurchased] == true) {
                    prefs[keyAdultModePurchased] = false
                }
            }
        }
    }

    suspend fun setAdultModeEnabled(enabled: Boolean) {
        val now = System.currentTimeMillis()
        context.settingsDataStore.edit { prefs ->
            val vip = prefs[keyVipUnlocked] ?: false
            val owner = prefs[keyOwnerBypass] ?: false
            val expiresAt = prefs[keyAdultModeExpiresAt] ?: 0L
            val hasAccess = vip || owner || expiresAt > now

            if (enabled && hasAccess) {
                prefs[keyAdultMode] = true
                prefs[keyAgeVerified] = true
            } else {
                prefs[keyAdultMode] = false
                if (!hasAccess) {
                    prefs[keyAdultModePurchased] = false
                }
            }
        }
    }

    suspend fun unlockAdultMode30DaysWithDiamonds(): Result<Long> {
        var success = false
        var currentBalance = 0
        var expiresAtResult = 0L
        val now = System.currentTimeMillis()

        context.settingsDataStore.edit { prefs ->
            val vip = prefs[keyVipUnlocked] ?: false
            val owner = prefs[keyOwnerBypass] ?: false
            val existingExpiresAt = prefs[keyAdultModeExpiresAt] ?: 0L
            currentBalance = (prefs[keyDiamondBalance] ?: 0).coerceAtLeast(0)

            if (vip || owner || existingExpiresAt > now) {
                expiresAtResult = if (existingExpiresAt > now) existingExpiresAt else 0L
                prefs[keyAdultModePurchased] = existingExpiresAt > now || vip || owner
                prefs[keyAgeVerified] = true
                prefs[keyAdultMode] = true
                success = true
            } else if (currentBalance >= DiamondEconomy.COST_ADULT_MODE_30_DAYS) {
                expiresAtResult = now + DiamondEconomy.ADULT_MODE_DURATION_MILLIS
                prefs[keyDiamondBalance] = currentBalance - DiamondEconomy.COST_ADULT_MODE_30_DAYS
                prefs[keyAdultModePurchased] = true
                prefs[keyAdultModeExpiresAt] = expiresAtResult
                prefs[keyAgeVerified] = true
                prefs[keyAdultMode] = true
                success = true
            }
        }

        return if (success) {
            Result.success(expiresAtResult)
        } else {
            Result.failure(
                IllegalStateException(
                    "Saldo Diamond tidak cukup (butuh ${DiamondEconomy.COST_ADULT_MODE_30_DAYS} Diamond, saldo saat ini $currentBalance Diamond)."
                )
            )
        }
    }

    suspend fun activateOwnerVipPermanent() {
        context.settingsDataStore.edit { prefs ->
            prefs[keyVipUnlocked] = true
            prefs[keyOwnerBypass] = true
            prefs[keyAdultModePurchased] = true
            prefs[keyAgeVerified] = true
            prefs[keyAdultMode] = true
            prefs[keyDiamondBalance] = DiamondEconomy.OWNER_DEVELOPER_DIAMONDS
        }
    }

    suspend fun clearApiKey() {
        context.settingsDataStore.edit { prefs ->
            prefs.remove(keyApiKey)
        }
    }

    suspend fun addDiamonds(amount: Int) {
        if (amount <= 0) return
        context.settingsDataStore.edit { prefs ->
            val current = (prefs[keyDiamondBalance] ?: 0).coerceAtLeast(0)
            prefs[keyDiamondBalance] = current + amount
        }
    }

    suspend fun spendDiamonds(amount: Int, actionLabel: String): Result<Int> {
        if (amount <= 0) return Result.success(getSettingsOnce().diamondBalance)
        var newBalance = 0
        var insufficient = false
        var currentBalance = 0

        context.settingsDataStore.edit { prefs ->
            currentBalance = (prefs[keyDiamondBalance] ?: 0).coerceAtLeast(0)
            if (currentBalance < amount) {
                insufficient = true
            } else {
                newBalance = currentBalance - amount
                prefs[keyDiamondBalance] = newBalance
            }
        }

        return if (insufficient) {
            Result.failure(
                IllegalStateException(
                    "Diamond tidak cukup untuk $actionLabel (butuh $amount Diamond, saldo kamu $currentBalance Diamond)."
                )
            )
        } else {
            Result.success(newBalance)
        }
    }

    private fun resetDayIfNeeded(prefs: androidx.datastore.preferences.core.MutablePreferences, today: String) {
        if (prefs[keyMissionDate] != today) {
            prefs[keyMissionDate] = today
            prefs[keyDailyLoginClaimed] = false
            prefs[keyDailyChatCount] = 0
            prefs[keyDailyChatClaimed] = false
            prefs[keyDailyExportDone] = false
            prefs[keyDailyExportClaimed] = false
        }
    }

    suspend fun recordDailyChatMessage() {
        val today = DiamondEconomy.todayDateKey()
        context.settingsDataStore.edit { prefs ->
            resetDayIfNeeded(prefs, today)
            val current = (prefs[keyDailyChatCount] ?: 0).coerceAtLeast(0)
            prefs[keyDailyChatCount] = current + 1
        }
    }

    suspend fun recordCharacterExport() {
        val today = DiamondEconomy.todayDateKey()
        context.settingsDataStore.edit { prefs ->
            resetDayIfNeeded(prefs, today)
            prefs[keyDailyExportDone] = true
        }
    }

    suspend fun claimDailyLoginMission(): Result<Int> {
        val today = DiamondEconomy.todayDateKey()
        var alreadyClaimed = false
        context.settingsDataStore.edit { prefs ->
            resetDayIfNeeded(prefs, today)
            if (prefs[keyDailyLoginClaimed] == true) {
                alreadyClaimed = true
            } else {
                prefs[keyDailyLoginClaimed] = true
                val cur = (prefs[keyDiamondBalance] ?: 0).coerceAtLeast(0)
                prefs[keyDiamondBalance] = cur + DiamondEconomy.REWARD_DAILY_LOGIN
            }
        }
        return if (alreadyClaimed) {
            Result.failure(IllegalStateException("Hadiah Login Harian sudah diklaim hari ini."))
        } else {
            Result.success(DiamondEconomy.REWARD_DAILY_LOGIN)
        }
    }

    suspend fun claimDailyChatMission(): Result<Int> {
        val today = DiamondEconomy.todayDateKey()
        var errorMsg: String? = null
        context.settingsDataStore.edit { prefs ->
            resetDayIfNeeded(prefs, today)
            val count = (prefs[keyDailyChatCount] ?: 0).coerceAtLeast(0)
            val claimed = prefs[keyDailyChatClaimed] == true
            when {
                claimed -> errorMsg = "Hadiah Misi 15 Pesan Chat sudah diklaim hari ini."
                count < DiamondEconomy.DAILY_CHAT_TARGET -> errorMsg =
                    "Kirim ${DiamondEconomy.DAILY_CHAT_TARGET - count} pesan lagi untuk mengklaim hadiah ini."
                else -> {
                    prefs[keyDailyChatClaimed] = true
                    val cur = (prefs[keyDiamondBalance] ?: 0).coerceAtLeast(0)
                    prefs[keyDiamondBalance] = cur + DiamondEconomy.REWARD_DAILY_CHAT_15
                }
            }
        }
        return if (errorMsg != null) {
            Result.failure(IllegalStateException(errorMsg))
        } else {
            Result.success(DiamondEconomy.REWARD_DAILY_CHAT_15)
        }
    }

    suspend fun claimDailyExportMission(): Result<Int> {
        val today = DiamondEconomy.todayDateKey()
        var errorMsg: String? = null
        context.settingsDataStore.edit { prefs ->
            resetDayIfNeeded(prefs, today)
            val done = prefs[keyDailyExportDone] == true
            val claimed = prefs[keyDailyExportClaimed] == true
            when {
                claimed -> errorMsg = "Hadiah Misi Export/Bagikan Karakter sudah diklaim hari ini."
                !done -> errorMsg = "Ekspor atau bagikan 1 file karakter (.velvet) terlebih dahulu."
                else -> {
                    prefs[keyDailyExportClaimed] = true
                    val cur = (prefs[keyDiamondBalance] ?: 0).coerceAtLeast(0)
                    prefs[keyDiamondBalance] = cur + DiamondEconomy.REWARD_DAILY_EXPORT
                }
            }
        }
        return if (errorMsg != null) {
            Result.failure(IllegalStateException(errorMsg))
        } else {
            Result.success(DiamondEconomy.REWARD_DAILY_EXPORT)
        }
    }

    suspend fun redeemDiamondCode(rawCode: String): Result<Int> {
        val normalized = rawCode.trim().uppercase(Locale.US)
        if (normalized.isEmpty()) {
            return Result.failure(IllegalArgumentException("Masukkan kode redeem terlebih dahulu."))
        }

        val reward = DiamondEconomy.REDEEM_CODES[normalized]
            ?: return Result.failure(IllegalArgumentException("Kode redeem tidak valid atau sudah kedaluwarsa."))

        var alreadyUsed = false
        context.settingsDataStore.edit { prefs ->
            val used = prefs[keyRedeemedCodes].orEmpty()
            if (normalized in used) {
                alreadyUsed = true
            } else {
                prefs[keyRedeemedCodes] = used + normalized
                val cur = (prefs[keyDiamondBalance] ?: 0).coerceAtLeast(0)
                prefs[keyDiamondBalance] = cur + reward
            }
        }

        return if (alreadyUsed) {
            Result.failure(IllegalStateException("Kode \"$normalized\" sudah pernah dipakai sebelumnya."))
        } else {
            Result.success(reward)
        }
    }
}
