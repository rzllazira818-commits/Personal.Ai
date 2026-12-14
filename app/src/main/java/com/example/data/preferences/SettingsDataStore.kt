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
import com.example.BuildConfig
import com.example.data.remote.ServerHistoryEntry
import com.example.data.remote.VelvetBackendApi
import java.security.MessageDigest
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
    const val COST_CORE_MEMORY = 120
    const val COST_SKIP_COOLDOWN = 15
    const val COST_FORCE_PHONE_SYNC = 20

    const val PHONE_SYNC_COOLDOWN_MINUTES = 30L
    const val PHONE_SYNC_COOLDOWN_MILLIS = PHONE_SYNC_COOLDOWN_MINUTES * 60L * 1000L
    const val DAILY_FREE_PHONE_SYNC_COUPONS = 5

    const val MAX_SESSION_ENERGY = 15
    const val ENERGY_COOLDOWN_MINUTES = 30L
    const val ENERGY_COOLDOWN_MILLIS = ENERGY_COOLDOWN_MINUTES * 60L * 1000L

    const val GIFT_EXPIRY_DAYS = 7L
    const val GIFT_EXPIRY_MILLIS = GIFT_EXPIRY_DAYS * 24L * 60L * 60L * 1000L
    val GIFT_NOMINAL_OPTIONS = listOf(25, 50, 100)

    const val ADULT_MODE_DURATION_DAYS = 30L
    const val ADULT_MODE_DURATION_MILLIS = ADULT_MODE_DURATION_DAYS * 24L * 60L * 60L * 1000L
    const val OWNER_DEVELOPER_DIAMONDS = 999_999

    const val REWARD_DAILY_LOGIN = 1
    const val REWARD_DAILY_CHAT_15 = 2
    const val DAILY_CHAT_TARGET = 15
    const val REWARD_DAILY_EXPORT = 1

    const val GOOGLE_AI_STUDIO_KEY_URL = "https://aistudio.google.com/app/apikey"
    const val EXTERNAL_TOPUP_URL = "https://trakteer.id/lazira11/gift"
    val SUPABASE_URL: String
        get() = BuildConfig.SUPABASE_URL.trim().trimEnd('/').ifBlank {
            "https://xnsohvlefwysrmvjfruf.supabase.co"
        }
    val SUPABASE_ANON_KEY: String
        get() = BuildConfig.SUPABASE_ANON_KEY.trim().ifBlank {
            "sb_publishable_YXjIpOWEF0BoZ4eD2ogh_Q_SVOxIY5M"
        }
    val SUPABASE_WEBHOOK_URL: String
        get() = "$SUPABASE_URL/functions/v1/trakteer-webhook"

    const val ACTIVE_REDEEM_PERIOD = "2026-W50"
    const val ACTIVE_PERIOD_REF_DATE = "2026-12-11"
    const val ACTIVE_PERIOD_EXPIRES_LABEL = "18 Des 2026"
    // 2026-12-18 23:59:59 UTC
    const val ACTIVE_PERIOD_EXPIRES_AT_MILLIS = 1_797_638_399_000L
    // 2026-12-06 23:59:59 UTC (end of 2026-W49)
    private const val PREV_PERIOD_EXPIRES_AT_MILLIS = 1_796_601_599_000L

    data class TopUpPackage(
        val id: String,
        val priceLabel: String,
        val cendolCount: Int,
        val diamonds: Int,
        val title: String,
        val badge: String? = null
    )

    val TOP_UP_PACKAGES = listOf(
        TopUpPackage(
            id = "pack_1",
            priceLabel = "Rp 15.000",
            cendolCount = 3,
            diamonds = 300,
            title = "300 Diamond",
            badge = "Hemat"
        ),
        TopUpPackage(
            id = "pack_3",
            priceLabel = "Rp 45.000",
            cendolCount = 9,
            diamonds = 900,
            title = "900 Diamond",
            badge = "Populer"
        ),
        TopUpPackage(
            id = "pack_5",
            priceLabel = "Rp 75.000",
            cendolCount = 15,
            diamonds = 1600,
            title = "1.600 Diamond",
            badge = "Terbaik"
        )
    )

    data class PeriodRedeemCode(
        val code: String,
        val reward: Int,
        val periodId: String,
        val expiresAtMillis: Long
    )

    val PERIOD_REDEEM_CODES: Map<String, PeriodRedeemCode> = mapOf(
        // Active period 2026-W50 (ref 2026-12-11, expires 2026-12-18)
        "DIAMOND240" to PeriodRedeemCode("DIAMOND240", 240, ACTIVE_REDEEM_PERIOD, ACTIVE_PERIOD_EXPIRES_AT_MILLIS),
        "DIAMOND820" to PeriodRedeemCode("DIAMOND820", 820, ACTIVE_REDEEM_PERIOD, ACTIVE_PERIOD_EXPIRES_AT_MILLIS),
        "DIAMOND1500" to PeriodRedeemCode("DIAMOND1500", 1500, ACTIVE_REDEEM_PERIOD, ACTIVE_PERIOD_EXPIRES_AT_MILLIS),
        "VELVETTEST100" to PeriodRedeemCode("VELVETTEST100", 100, ACTIVE_REDEEM_PERIOD, ACTIVE_PERIOD_EXPIRES_AT_MILLIS),
        // Expired legacy period codes (2026-W49 and older)
        "VELVETSTART" to PeriodRedeemCode("VELVETSTART", 150, "2026-W49", PREV_PERIOD_EXPIRES_AT_MILLIS),
        "VELVET100" to PeriodRedeemCode("VELVET100", 100, "2026-W49", PREV_PERIOD_EXPIRES_AT_MILLIS),
        "VELVET240" to PeriodRedeemCode("VELVET240", 240, "2026-W49", PREV_PERIOD_EXPIRES_AT_MILLIS),
        "VELVET820" to PeriodRedeemCode("VELVET820", 820, "2026-W49", PREV_PERIOD_EXPIRES_AT_MILLIS),
        "VELVET1500" to PeriodRedeemCode("VELVET1500", 1500, "2026-W49", PREV_PERIOD_EXPIRES_AT_MILLIS),
        "VELVET2026W49" to PeriodRedeemCode("VELVET2026W49", 100, "2026-W49", PREV_PERIOD_EXPIRES_AT_MILLIS),
        "DIAMOND100W49" to PeriodRedeemCode("DIAMOND100W49", 100, "2026-W49", PREV_PERIOD_EXPIRES_AT_MILLIS)
    )

    sealed interface RedeemOutcome {
        data class DiamondsAdded(val code: String, val reward: Int, val newBalance: Int) : RedeemOutcome
    }

    fun todayDateKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun todayWibDateKey(nowMs: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = java.util.TimeZone.getTimeZone("Asia/Jakarta")
        return sdf.format(Date(nowMs))
    }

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
    val proactiveFollowUpEnabled: Boolean = true,
    val ageVerified18Plus: Boolean = false,
    val adultModeEnabled: Boolean = false,
    val adultModePurchased: Boolean = false,
    val adultModeExpiresAtMillis: Long = 0L,
    val isVipUnlocked: Boolean = false,
    val isOwnerBypass: Boolean = false,
    val diamondBalance: Int = 0,
    val sessionEnergyRemaining: Int = DiamondEconomy.MAX_SESSION_ENERGY,
    val energyCooldownUntilMillis: Long = 0L,
    val dailyLoginClaimedToday: Boolean = false,
    val dailyChatCountToday: Int = 0,
    val dailyChatClaimedToday: Boolean = false,
    val dailyExportDoneToday: Boolean = false,
    val dailyExportClaimedToday: Boolean = false,
    val redeemedCodes: Set<String> = emptySet(),
    val userName: String = "Pengguna Velvet",
    val userBio: String = "Mencari teman ngobrol hangat & cerita roleplay seru.",
    val userAvatarPath: String? = null,
    val userAccountId: String = "VC-104829",
    val googleEmail: String? = null,
    val googleUid: String? = null,
    val googlePhotoUrl: String? = null,
    val isGoogleSignedIn: Boolean = false,
    val authToken: String? = null,
    val supabaseRefreshToken: String? = null,
    val supabaseAuthUserId: String? = null,
    val authProvider: String = "local",
    val accountUsername: String? = null,
    val accountEmail: String? = null,
    val ownedServerItems: Set<String> = emptySet(),
    val serverHistory: List<ServerHistoryEntry> = emptyList(),
    val dailyPhoneSyncCouponsRemaining: Int = DiamondEconomy.DAILY_FREE_PHONE_SYNC_COUPONS
) {
    val isAccountSignedIn: Boolean
        get() = !authToken.isNullOrBlank() || isGoogleSignedIn

    val isBackendSynced: Boolean
        get() = !authToken.isNullOrBlank() && !authToken.startsWith("owner_token_local")

    val isOwnerGoogleAccount: Boolean
        get() = isGoogleSignedIn && googleEmail.equals(OWNER_EMAIL, ignoreCase = true)

    val isOwnerAccount: Boolean
        get() = isOwnerBypass || isVipUnlocked || isOwnerGoogleAccount ||
                (isAccountSignedIn && accountEmail.equals(OWNER_EMAIL, ignoreCase = true)) ||
                userAccountId.equals(OWNER_ACCOUNT_ID, ignoreCase = true)

    val hasActiveAdultAccess: Boolean
        get() = isOwnerAccount || isVipUnlocked || (adultModePurchased && adultModeExpiresAtMillis > System.currentTimeMillis())

    val hasPermanentAdultAccess: Boolean
        get() = isOwnerAccount || isVipUnlocked

    val isEnergyCooldownActive: Boolean
        get() = !isOwnerAccount && !isVipUnlocked && energyCooldownUntilMillis > System.currentTimeMillis() && sessionEnergyRemaining <= 0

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
        const val OWNER_SECRET_PIN = "rzl.lazira818@gmail.com"
        const val OWNER_ACCOUNT_ID = "VC-275918"
        const val OWNER_EMAIL = "rzl.lazira818@gmail.com"
        const val ADULT_VERIFICATION_CODE = "VELVET18OK"
        val AVAILABLE_MODELS = listOf(MODEL_FLASH_LITE)
    }
}

class SessionEnergyCooldownException(val remainingMillis: Long) :
    IllegalStateException("Energi obrolan sesi habis. Tunggu jeda 30 menit atau lewati dengan 15 Diamond.")

data class LocalSaldoSnapshot(
    val userAccountId: String,
    val diamondBalance: Int,
    val pendingDelta: Int,
    val lastSyncedSupabaseSaldo: Int,
    val lastSyncedAccountId: String?,
    val authToken: String?,
    val isOwnerOrVip: Boolean
)

class SettingsDataStore(private val context: Context) {
    private val keyApiKey = stringPreferencesKey("gemini_api_key")
    private val keyModelName = stringPreferencesKey("gemini_model_name")
    private val keyTemperature = floatPreferencesKey("gemini_temperature")
    private val keyReplyStyle = stringPreferencesKey("reply_style")
    private val keyAutoVoice = booleanPreferencesKey("auto_voice_enabled")
    private val keyProactiveFollowUp = booleanPreferencesKey("proactive_follow_up_enabled")
    private val keyAgeVerified = booleanPreferencesKey("age_verified_18_plus")
    private val keyAdultMode = booleanPreferencesKey("adult_mode_enabled")
    private val keyAdultModePurchased = booleanPreferencesKey("adult_mode_purchased")
    private val keyAdultModeExpiresAt = longPreferencesKey("adult_mode_expires_at")
    private val keyVipUnlocked = booleanPreferencesKey("vip_unlocked")
    private val keyOwnerBypass = booleanPreferencesKey("owner_bypass")

    private val keyDiamondBalance = intPreferencesKey("diamond_balance")
    private val keySessionEnergy = intPreferencesKey("session_energy_remaining")
    private val keyEnergyCooldownUntil = longPreferencesKey("energy_cooldown_until_millis")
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
    private val keyGuestAccountId = stringPreferencesKey("guest_local_account_id")
    private val keyGoogleSignedIn = booleanPreferencesKey("google_signed_in")
    private val keyGoogleUid = stringPreferencesKey("google_account_uid")
    private val keyGoogleEmail = stringPreferencesKey("google_account_email")
    private val keyGooglePhotoUrl = stringPreferencesKey("google_account_photo_url")
    private val keyAuthToken = stringPreferencesKey("velvet_auth_token")
    private val keySupabaseRefreshToken = stringPreferencesKey("velvet_supabase_refresh_token")
    private val keySupabaseAuthUserId = stringPreferencesKey("velvet_supabase_auth_user_id")
    private val keyAuthProvider = stringPreferencesKey("velvet_auth_provider")
    private val keyAccountUsername = stringPreferencesKey("velvet_account_username")
    private val keyAccountEmail = stringPreferencesKey("velvet_account_email")
    private val keyOwnedServerItems = stringSetPreferencesKey("velvet_owned_server_items")
    private val keyDiamondHistoryJson = stringPreferencesKey("velvet_diamond_history_json")
    private val keyLastSyncedSupabaseSaldo = intPreferencesKey("velvet_last_synced_supabase_saldo")
    private val keyPendingDiamondDelta = intPreferencesKey("velvet_pending_diamond_delta")
    private val keyLastSyncedAccountId = stringPreferencesKey("velvet_last_synced_saldo_account_id")
    private val keyDailyPhoneSyncDate = stringPreferencesKey("velvet_daily_phone_sync_date")
    private val keyDailyPhoneSyncCoupons = intPreferencesKey("velvet_daily_phone_sync_coupons")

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
        val todayWib = DiamondEconomy.todayWibDateKey()
        val isSamePhoneSyncDay = prefs[keyDailyPhoneSyncDate] == todayWib
        val phoneSyncCoupons = if (isSamePhoneSyncDay) {
            (prefs[keyDailyPhoneSyncCoupons] ?: DiamondEconomy.DAILY_FREE_PHONE_SYNC_COUPONS)
                .coerceIn(0, DiamondEconomy.DAILY_FREE_PHONE_SYNC_COUPONS)
        } else {
            DiamondEconomy.DAILY_FREE_PHONE_SYNC_COUPONS
        }

        val now = System.currentTimeMillis()
        val googleSignedIn = prefs[keyGoogleSignedIn] ?: false
        val googleEmail = prefs[keyGoogleEmail]?.takeIf { it.isNotBlank() }
        val googleUid = prefs[keyGoogleUid]?.takeIf { it.isNotBlank() }
        val googlePhotoUrl = prefs[keyGooglePhotoUrl]?.takeIf { it.isNotBlank() }

        val ownerBypass = isOwnerPrefs(prefs)
        val vipUnlocked = (prefs[keyVipUnlocked] ?: false) || ownerBypass
        val expiresAtMillis = prefs[keyAdultModeExpiresAt] ?: 0L
        val has30DayPass = expiresAtMillis > now
        val hasAdultPass = ownerBypass || vipUnlocked || has30DayPass
        val effectiveAdultEnabled = if (ownerBypass) {
            prefs[keyAdultMode] ?: true
        } else {
            (prefs[keyAdultMode] ?: false) && hasAdultPass
        }

        val hasVipOrOwnerPrivilege = ownerBypass || vipUnlocked
        val rawCooldownUntil = prefs[keyEnergyCooldownUntil] ?: 0L
        val rawEnergy = prefs[keySessionEnergy] ?: DiamondEconomy.MAX_SESSION_ENERGY
        val effectiveEnergy: Int
        val effectiveCooldownUntil: Long
        if (hasVipOrOwnerPrivilege) {
            effectiveEnergy = DiamondEconomy.MAX_SESSION_ENERGY
            effectiveCooldownUntil = 0L
        } else if (rawCooldownUntil in 1L..now) {
            effectiveEnergy = DiamondEconomy.MAX_SESSION_ENERGY
            effectiveCooldownUntil = 0L
        } else {
            effectiveEnergy = rawEnergy.coerceIn(0, DiamondEconomy.MAX_SESSION_ENERGY)
            effectiveCooldownUntil = rawCooldownUntil
        }

        val storedDiamonds = (prefs[keyDiamondBalance] ?: 0).coerceAtLeast(0)
        val effectiveDiamonds = if (hasVipOrOwnerPrivilege) {
            maxOf(storedDiamonds, DiamondEconomy.OWNER_DEVELOPER_DIAMONDS)
        } else {
            storedDiamonds
        }

        val guestFallbackId = prefs[keyGuestAccountId]?.takeIf {
            it.isNotBlank() && !it.equals(AppSettings.OWNER_ACCOUNT_ID, ignoreCase = true)
        } ?: "VC-104829"
        val rawAccountId = prefs[keyUserAccountId]?.takeIf { it.isNotBlank() }
        val nonOwnerId = if (rawAccountId != null && !rawAccountId.equals(AppSettings.OWNER_ACCOUNT_ID, ignoreCase = true)) {
            rawAccountId
        } else {
            guestFallbackId
        }

        val authToken = prefs[keyAuthToken]?.takeIf { it.isNotBlank() }
        val supabaseRefreshToken = prefs[keySupabaseRefreshToken]?.takeIf { it.isNotBlank() }
        val supabaseAuthUserId = prefs[keySupabaseAuthUserId]?.takeIf { it.isNotBlank() }
        val authProvider = prefs[keyAuthProvider]?.takeIf { it.isNotBlank() } ?: if (googleSignedIn) "google" else "local"
        val accountUsername = prefs[keyAccountUsername]?.takeIf { it.isNotBlank() }
        val accountEmail = prefs[keyAccountEmail]?.takeIf { it.isNotBlank() } ?: googleEmail
        val ownedServerItems = prefs[keyOwnedServerItems].orEmpty()
        val serverHistory = VelvetBackendApi.parseHistoryJson(prefs[keyDiamondHistoryJson].orEmpty())

        AppSettings(
            apiKey = prefs[keyApiKey].orEmpty(),
            modelName = validModel,
            temperature = prefs[keyTemperature] ?: AppSettings.DEFAULT_TEMPERATURE,
            replyStyle = ReplyStyle.fromStored(prefs[keyReplyStyle]),
            autoVoiceEnabled = prefs[keyAutoVoice] ?: false,
            proactiveFollowUpEnabled = prefs[keyProactiveFollowUp] ?: true,
            ageVerified18Plus = (prefs[keyAgeVerified] ?: false) || ownerBypass,
            adultModeEnabled = effectiveAdultEnabled,
            adultModePurchased = has30DayPass || ownerBypass,
            adultModeExpiresAtMillis = if (has30DayPass) expiresAtMillis else 0L,
            isVipUnlocked = vipUnlocked,
            isOwnerBypass = ownerBypass,
            diamondBalance = effectiveDiamonds,
            sessionEnergyRemaining = effectiveEnergy,
            energyCooldownUntilMillis = effectiveCooldownUntil,
            dailyLoginClaimedToday = if (isSameDay) (prefs[keyDailyLoginClaimed] ?: false) else false,
            dailyChatCountToday = if (isSameDay) (prefs[keyDailyChatCount] ?: 0).coerceAtLeast(0) else 0,
            dailyChatClaimedToday = if (isSameDay) (prefs[keyDailyChatClaimed] ?: false) else false,
            dailyExportDoneToday = if (isSameDay) (prefs[keyDailyExportDone] ?: false) else false,
            dailyExportClaimedToday = if (isSameDay) (prefs[keyDailyExportClaimed] ?: false) else false,
            redeemedCodes = prefs[keyRedeemedCodes].orEmpty(),
            userName = prefs[keyUserName]?.takeIf { it.isNotBlank() } ?: "Pengguna Velvet",
            userBio = keyBioOrDefault(prefs),
            userAvatarPath = prefs[keyUserAvatarPath],
            userAccountId = if (ownerBypass) AppSettings.OWNER_ACCOUNT_ID else nonOwnerId,
            googleEmail = googleEmail,
            googleUid = googleUid,
            googlePhotoUrl = googlePhotoUrl,
            isGoogleSignedIn = googleSignedIn && googleEmail != null,
            authToken = authToken,
            supabaseRefreshToken = supabaseRefreshToken,
            supabaseAuthUserId = supabaseAuthUserId,
            authProvider = authProvider,
            accountUsername = accountUsername,
            accountEmail = accountEmail,
            ownedServerItems = ownedServerItems,
            serverHistory = serverHistory,
            dailyPhoneSyncCouponsRemaining = phoneSyncCoupons
        )
    }

    private fun keyBioOrDefault(prefs: Preferences): String =
        prefs[keyUserBio] ?: "Mencari teman ngobrol hangat & cerita roleplay seru."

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

    suspend fun saveProactiveFollowUpEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[keyProactiveFollowUp] = enabled
        }
    }

    private fun generateNonOwnerAccountId(): String {
        var randomNum: Int
        do {
            randomNum = kotlin.random.Random.nextInt(100000, 999999)
        } while ("VC-$randomNum".equals(AppSettings.OWNER_ACCOUNT_ID, ignoreCase = true))
        return "VC-$randomNum"
    }

    private fun deriveGoogleAccountId(uid: String, email: String): String {
        if (email.trim().equals(AppSettings.OWNER_EMAIL, ignoreCase = true)) {
            return AppSettings.OWNER_ACCOUNT_ID
        }
        val seed = "${uid.trim()}:${email.trim().lowercase(Locale.US)}"
        val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(Charsets.UTF_8))
        val rawInt = ((digest[0].toInt() and 0x7F) shl 24) or
            ((digest[1].toInt() and 0xFF) shl 16) or
            ((digest[2].toInt() and 0xFF) shl 8) or
            (digest[3].toInt() and 0xFF)
        var num = 100000 + (rawInt % 900000)
        if ("VC-$num".equals(AppSettings.OWNER_ACCOUNT_ID, ignoreCase = true)) {
            num = if (num >= 999999) 100000 else num + 1
        }
        return "VC-$num"
    }

    private fun isOwnerPrefs(prefs: Preferences): Boolean {
        val pinBypass = prefs[keyOwnerBypass] == true
        val vipUnlocked = prefs[keyVipUnlocked] == true
        val googleSignedIn = prefs[keyGoogleSignedIn] == true
        val googleEmail = prefs[keyGoogleEmail]?.trim().orEmpty()
        val hasToken = prefs[keyAuthToken]?.isNotBlank() == true
        val accountEmail = prefs[keyAccountEmail]?.trim().orEmpty()
        val accountId = prefs[keyUserAccountId]?.trim().orEmpty()
        val isOwnerGoogle = googleSignedIn && googleEmail.equals(AppSettings.OWNER_EMAIL, ignoreCase = true)
        val isOwnerAccount = (hasToken || isOwnerGoogle) && accountEmail.equals(AppSettings.OWNER_EMAIL, ignoreCase = true)
        val isOwnerId = accountId.equals(AppSettings.OWNER_ACCOUNT_ID, ignoreCase = true)
        return pinBypass || vipUnlocked || isOwnerGoogle || isOwnerAccount || isOwnerId
    }

    private fun ensureGuestAccountId(prefs: androidx.datastore.preferences.core.MutablePreferences): String {
        val existingGuest = prefs[keyGuestAccountId]?.trim().orEmpty()
        if (existingGuest.isNotBlank() && !existingGuest.equals(AppSettings.OWNER_ACCOUNT_ID, ignoreCase = true)) {
            return existingGuest
        }
        val existingUser = prefs[keyUserAccountId]?.trim().orEmpty()
        val resolved = if (
            existingUser.isNotBlank() &&
            !existingUser.equals(AppSettings.OWNER_ACCOUNT_ID, ignoreCase = true)
        ) {
            existingUser
        } else {
            generateNonOwnerAccountId()
        }
        prefs[keyGuestAccountId] = resolved
        return resolved
    }

    suspend fun ensureUserAccountId() {
        context.settingsDataStore.edit { prefs ->
            val guestId = ensureGuestAccountId(prefs)
            if (isOwnerPrefs(prefs)) {
                prefs[keyUserAccountId] = AppSettings.OWNER_ACCOUNT_ID
                prefs[keySessionEnergy] = DiamondEconomy.MAX_SESSION_ENERGY
                prefs[keyEnergyCooldownUntil] = 0L
            } else {
                val current = prefs[keyUserAccountId]?.trim().orEmpty()
                if (current.isBlank() || current.equals(AppSettings.OWNER_ACCOUNT_ID, ignoreCase = true)) {
                    prefs[keyUserAccountId] = guestId
                }
            }
        }
    }

    suspend fun syncOwnerByAccountIdIfMatched() {
        context.settingsDataStore.edit { prefs ->
            syncOwnerPrefsIfMatched(prefs)
        }
    }

    private fun syncOwnerPrefsIfMatched(prefs: androidx.datastore.preferences.core.MutablePreferences) {
        val guestId = ensureGuestAccountId(prefs)
        if (isOwnerPrefs(prefs)) {
            prefs[keyUserAccountId] = AppSettings.OWNER_ACCOUNT_ID
            prefs[keySessionEnergy] = DiamondEconomy.MAX_SESSION_ENERGY
            prefs[keyEnergyCooldownUntil] = 0L
        } else if (prefs[keyUserAccountId].equals(AppSettings.OWNER_ACCOUNT_ID, ignoreCase = true)) {
            prefs[keyUserAccountId] = guestId
        }
    }

    suspend fun saveGoogleSignInSession(
        uid: String,
        email: String,
        displayName: String?,
        photoUrl: String?
    ): Boolean {
        val cleanEmail = email.trim()
        val cleanUid = uid.trim()
        val isOwnerGoogle = cleanEmail.equals(AppSettings.OWNER_EMAIL, ignoreCase = true)

        context.settingsDataStore.edit { prefs ->
            ensureGuestAccountId(prefs)
            prefs[keyGoogleSignedIn] = true
            prefs[keyGoogleUid] = cleanUid
            prefs[keyGoogleEmail] = cleanEmail
            if (photoUrl.isNullOrBlank()) {
                prefs.remove(keyGooglePhotoUrl)
            } else {
                prefs[keyGooglePhotoUrl] = photoUrl.trim()
            }

            val currentName = prefs[keyUserName]?.trim().orEmpty()
            if (!displayName.isNullOrBlank() && (currentName.isEmpty() || currentName == "Pengguna Velvet")) {
                prefs[keyUserName] = displayName.trim().take(32)
            }

            prefs[keyUserAccountId] = deriveGoogleAccountId(cleanUid, cleanEmail)

            if (isOwnerGoogle) {
                prefs[keyVipUnlocked] = true
                prefs[keyAdultModePurchased] = true
                prefs[keyAgeVerified] = true
                if (prefs[keyAdultMode] == null) {
                    prefs[keyAdultMode] = true
                }
                val currentBal = (prefs[keyDiamondBalance] ?: 0).coerceAtLeast(0)
                if (currentBal < DiamondEconomy.OWNER_DEVELOPER_DIAMONDS) {
                    prefs[keyDiamondBalance] = DiamondEconomy.OWNER_DEVELOPER_DIAMONDS
                }
                prefs[keySessionEnergy] = DiamondEconomy.MAX_SESSION_ENERGY
                prefs[keyEnergyCooldownUntil] = 0L
            } else {
                // Ordinary user account must never inherit Owner/VIP flags
                prefs[keyOwnerBypass] = false
                prefs[keyVipUnlocked] = false
                val now = System.currentTimeMillis()
                val has30DayPass = (prefs[keyAdultModeExpiresAt] ?: 0L) > now
                if (!has30DayPass) {
                    prefs[keyAdultMode] = false
                    prefs[keyAdultModePurchased] = false
                }
            }
        }
        return isOwnerGoogle
    }

    suspend fun saveSupabaseAuthSession(
        accessToken: String,
        refreshToken: String?,
        authUserId: String,
        velvetUserId: String,
        email: String?,
        username: String?,
        displayName: String?,
        authProvider: String = "supabase",
        photoUrl: String? = null,
        remoteSaldo: Int? = null
    ) {
        val cleanEmail = email?.trim()?.takeIf { it.isNotEmpty() }
        val cleanUsername = username?.trim()?.removePrefix("@")?.takeIf { it.isNotEmpty() }
        val cleanDisplay = displayName?.trim()?.takeIf { it.isNotEmpty() }
        val isOwner = cleanEmail.equals(AppSettings.OWNER_EMAIL, ignoreCase = true) ||
            velvetUserId.equals(AppSettings.OWNER_ACCOUNT_ID, ignoreCase = true)

        context.settingsDataStore.edit { prefs ->
            ensureGuestAccountId(prefs)
            val prevAccountId = prefs[keyUserAccountId]
            val resolvedAccountId = if (isOwner) AppSettings.OWNER_ACCOUNT_ID else velvetUserId.trim()
            val accountChanged = !prevAccountId.isNullOrBlank() &&
                !prevAccountId.equals(resolvedAccountId, ignoreCase = true)

            prefs[keyAuthToken] = accessToken.trim()
            if (!refreshToken.isNullOrBlank()) {
                prefs[keySupabaseRefreshToken] = refreshToken.trim()
            } else {
                prefs.remove(keySupabaseRefreshToken)
            }
            if (authUserId.isNotBlank()) {
                prefs[keySupabaseAuthUserId] = authUserId.trim()
            }
            prefs[keyAuthProvider] = authProvider
            prefs[keyUserAccountId] = resolvedAccountId

            if (cleanEmail != null) {
                prefs[keyAccountEmail] = cleanEmail
            } else {
                prefs.remove(keyAccountEmail)
            }
            if (cleanUsername != null) {
                prefs[keyAccountUsername] = cleanUsername
            } else {
                prefs.remove(keyAccountUsername)
            }

            if (authProvider.equals("google", ignoreCase = true) && cleanEmail != null) {
                prefs[keyGoogleSignedIn] = true
                prefs[keyGoogleEmail] = cleanEmail
                if (!photoUrl.isNullOrBlank()) {
                    prefs[keyGooglePhotoUrl] = photoUrl.trim()
                }
            } else {
                prefs[keyGoogleSignedIn] = false
                prefs.remove(keyGoogleUid)
                prefs.remove(keyGoogleEmail)
                prefs.remove(keyGooglePhotoUrl)
            }

            val resolvedName = cleanDisplay ?: cleanUsername
            if (!resolvedName.isNullOrBlank()) {
                prefs[keyUserName] = resolvedName.take(32)
            }

            if (accountChanged && remoteSaldo == null) {
                prefs[keyDiamondBalance] = 0
                prefs[keyPendingDiamondDelta] = 0
                prefs[keyLastSyncedSupabaseSaldo] = -1
                prefs.remove(keyLastSyncedAccountId)
            }

            if (isOwner) {
                prefs[keyOwnerBypass] = true
                prefs[keyVipUnlocked] = true
                prefs[keyAdultModePurchased] = true
                prefs[keyAgeVerified] = true
                if (prefs[keyAdultMode] == null) {
                    prefs[keyAdultMode] = true
                }
                val baseBal = remoteSaldo ?: (prefs[keyDiamondBalance] ?: 0)
                val targetBal = maxOf(baseBal, DiamondEconomy.OWNER_DEVELOPER_DIAMONDS)
                prefs[keyDiamondBalance] = targetBal
                if (remoteSaldo != null) {
                    prefs[keyLastSyncedSupabaseSaldo] = targetBal
                    prefs[keyPendingDiamondDelta] = 0
                    prefs[keyLastSyncedAccountId] = resolvedAccountId
                }
                prefs[keySessionEnergy] = DiamondEconomy.MAX_SESSION_ENERGY
                prefs[keyEnergyCooldownUntil] = 0L
            } else {
                prefs[keyOwnerBypass] = false
                prefs[keyVipUnlocked] = false
                if (remoteSaldo != null) {
                    val boundedRemote = remoteSaldo.coerceAtLeast(0)
                    prefs[keyDiamondBalance] = boundedRemote
                    prefs[keyLastSyncedSupabaseSaldo] = boundedRemote
                    prefs[keyPendingDiamondDelta] = 0
                    prefs[keyLastSyncedAccountId] = resolvedAccountId
                }
                val now = System.currentTimeMillis()
                val has30DayPass = (prefs[keyAdultModeExpiresAt] ?: 0L) > now
                if (!has30DayPass) {
                    prefs[keyAdultMode] = false
                    prefs[keyAdultModePurchased] = false
                }
            }
        }
    }

    suspend fun updateSupabaseProfileFields(
        username: String?,
        displayName: String?,
        velvetUserId: String? = null
    ) {
        context.settingsDataStore.edit { prefs ->
            val cleanUsername = username?.trim()?.removePrefix("@")?.takeIf { it.isNotEmpty() }
            val cleanDisplay = displayName?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanUsername != null) {
                prefs[keyAccountUsername] = cleanUsername
            }
            if (cleanDisplay != null) {
                prefs[keyUserName] = cleanDisplay.take(32)
            }
            if (!velvetUserId.isNullOrBlank()) {
                prefs[keyUserAccountId] = velvetUserId.trim()
                syncOwnerPrefsIfMatched(prefs)
            }
        }
    }

    suspend fun clearGoogleSignInSession() {
        clearAccountSession()
    }

    suspend fun clearAccountSession() {
        context.settingsDataStore.edit { prefs ->
            val guestId = ensureGuestAccountId(prefs)
            prefs[keyGoogleSignedIn] = false
            prefs.remove(keyGoogleUid)
            prefs.remove(keyGoogleEmail)
            prefs.remove(keyGooglePhotoUrl)
            prefs.remove(keyAuthToken)
            prefs.remove(keySupabaseRefreshToken)
            prefs.remove(keySupabaseAuthUserId)
            prefs.remove(keyAuthProvider)
            prefs.remove(keyAccountUsername)
            prefs.remove(keyAccountEmail)
            prefs.remove(keyOwnedServerItems)
            prefs.remove(keyDiamondHistoryJson)
            prefs[keyRedeemedCodes] = emptySet()
            prefs[keyDiamondBalance] = 0
            prefs[keyPendingDiamondDelta] = 0
            prefs[keyLastSyncedSupabaseSaldo] = -1
            prefs.remove(keyLastSyncedAccountId)
            prefs[keyOwnerBypass] = false
            prefs[keyVipUnlocked] = false
            prefs[keyAdultMode] = false
            prefs[keyAdultModePurchased] = false
            prefs[keyAdultModeExpiresAt] = 0L
            prefs[keyUserAccountId] = guestId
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
            syncOwnerPrefsIfMatched(prefs)
            val vip = prefs[keyVipUnlocked] ?: false
            val owner = isOwnerPrefs(prefs)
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
            syncOwnerPrefsIfMatched(prefs)
            val vip = prefs[keyVipUnlocked] ?: false
            val owner = isOwnerPrefs(prefs)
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
            syncOwnerPrefsIfMatched(prefs)
            val vip = prefs[keyVipUnlocked] ?: false
            val owner = isOwnerPrefs(prefs)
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
                prefs[keyPendingDiamondDelta] = (prefs[keyPendingDiamondDelta] ?: 0) - DiamondEconomy.COST_ADULT_MODE_30_DAYS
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
            ensureGuestAccountId(prefs)
            if (!prefs[keyLastSyncedAccountId].equals(AppSettings.OWNER_ACCOUNT_ID, ignoreCase = true)) {
                prefs[keyLastSyncedSupabaseSaldo] = -1
                prefs[keyPendingDiamondDelta] = 0
                prefs.remove(keyLastSyncedAccountId)
            }
            prefs[keyUserAccountId] = AppSettings.OWNER_ACCOUNT_ID
            prefs[keyVipUnlocked] = true
            prefs[keyOwnerBypass] = true
            prefs[keyAdultModePurchased] = true
            prefs[keyAgeVerified] = true
            prefs[keyAdultMode] = true
            val currentBal = (prefs[keyDiamondBalance] ?: 0).coerceAtLeast(0)
            if (currentBal < DiamondEconomy.OWNER_DEVELOPER_DIAMONDS) {
                prefs[keyDiamondBalance] = DiamondEconomy.OWNER_DEVELOPER_DIAMONDS
            }
            prefs[keySessionEnergy] = DiamondEconomy.MAX_SESSION_ENERGY
            prefs[keyEnergyCooldownUntil] = 0L
        }
    }

    suspend fun clearApiKey() {
        context.settingsDataStore.edit { prefs ->
            prefs.remove(keyApiKey)
        }
    }

    suspend fun addDiamonds(amount: Int): Int {
        if (amount <= 0) return getSettingsOnce().diamondBalance
        var updated = 0
        context.settingsDataStore.edit { prefs ->
            val current = (prefs[keyDiamondBalance] ?: 0).coerceAtLeast(0)
            updated = current + amount
            prefs[keyDiamondBalance] = updated
            prefs[keyPendingDiamondDelta] = (prefs[keyPendingDiamondDelta] ?: 0) + amount
            syncOwnerPrefsIfMatched(prefs)
            if (isOwnerPrefs(prefs)) {
                updated = maxOf(updated, DiamondEconomy.OWNER_DEVELOPER_DIAMONDS)
            }
        }
        return updated
    }

    suspend fun getLocalSaldoSnapshot(): LocalSaldoSnapshot {
        val prefs = context.settingsDataStore.data.first()
        val ownerBypass = isOwnerPrefs(prefs)
        val vipUnlocked = (prefs[keyVipUnlocked] ?: false) || ownerBypass
        val hasPrivilege = ownerBypass || vipUnlocked

        val guestFallbackId = prefs[keyGuestAccountId]?.takeIf {
            it.isNotBlank() && !it.equals(AppSettings.OWNER_ACCOUNT_ID, ignoreCase = true)
        } ?: "VC-104829"
        val rawAccountId = prefs[keyUserAccountId]?.takeIf { it.isNotBlank() }
        val resolvedAccountId = if (ownerBypass) {
            AppSettings.OWNER_ACCOUNT_ID
        } else if (rawAccountId != null && !rawAccountId.equals(AppSettings.OWNER_ACCOUNT_ID, ignoreCase = true)) {
            rawAccountId
        } else {
            guestFallbackId
        }

        val storedDiamonds = (prefs[keyDiamondBalance] ?: 0).coerceAtLeast(0)
        val effectiveDiamonds = if (hasPrivilege) {
            maxOf(storedDiamonds, DiamondEconomy.OWNER_DEVELOPER_DIAMONDS)
        } else {
            storedDiamonds
        }

        return LocalSaldoSnapshot(
            userAccountId = resolvedAccountId,
            diamondBalance = effectiveDiamonds,
            pendingDelta = prefs[keyPendingDiamondDelta] ?: 0,
            lastSyncedSupabaseSaldo = prefs[keyLastSyncedSupabaseSaldo] ?: -1,
            lastSyncedAccountId = prefs[keyLastSyncedAccountId]?.takeIf { it.isNotBlank() },
            authToken = prefs[keyAuthToken]?.takeIf { it.isNotBlank() },
            isOwnerOrVip = hasPrivilege
        )
    }

    suspend fun commitReconciledSupabaseSaldo(
        accountId: String,
        remoteAuthoritativeBalance: Int,
        appliedDelta: Int
    ): Int {
        val cleanAccountId = accountId.trim()
        var committedBalance = remoteAuthoritativeBalance.coerceAtLeast(0)
        context.settingsDataStore.edit { prefs ->
            syncOwnerPrefsIfMatched(prefs)
            val isOwnerOrVip = isOwnerPrefs(prefs) || (prefs[keyVipUnlocked] == true)
            val currentAccountId = if (isOwnerPrefs(prefs)) {
                AppSettings.OWNER_ACCOUNT_ID
            } else {
                prefs[keyUserAccountId]?.takeIf { it.isNotBlank() }
                    ?: prefs[keyGuestAccountId]?.takeIf { it.isNotBlank() }
                    ?: "VC-104829"
            }

            // Do not overwrite if user switched account while network request was in flight
            if (!currentAccountId.equals(cleanAccountId, ignoreCase = true)) {
                val existing = (prefs[keyDiamondBalance] ?: 0).coerceAtLeast(0)
                committedBalance = if (isOwnerOrVip) {
                    maxOf(existing, DiamondEconomy.OWNER_DEVELOPER_DIAMONDS)
                } else {
                    existing
                }
                return@edit
            }

            val remainingPending = (prefs[keyPendingDiamondDelta] ?: 0) - appliedDelta
            val nextLocal = SaldoSyncCalculator.computeCommittedLocalSaldo(
                remoteAuthoritativeBalance = remoteAuthoritativeBalance,
                remainingPendingDelta = remainingPending,
                isOwnerOrVip = isOwnerOrVip
            )
            prefs[keyDiamondBalance] = nextLocal
            prefs[keyLastSyncedSupabaseSaldo] = remoteAuthoritativeBalance.coerceAtLeast(0)
            prefs[keyPendingDiamondDelta] = remainingPending
            prefs[keyLastSyncedAccountId] = currentAccountId
            committedBalance = nextLocal
        }
        return committedBalance
    }

    suspend fun recordOwnedItem(itemKey: String) {
        val clean = itemKey.trim()
        if (clean.isBlank()) return
        context.settingsDataStore.edit { prefs ->
            val current = prefs[keyOwnedServerItems].orEmpty().toMutableSet()
            if (!current.contains(clean)) {
                current.add(clean)
                prefs[keyOwnedServerItems] = current
            }
        }
    }

    suspend fun spendDiamonds(
        amount: Int,
        actionLabel: String,
        itemKey: String? = null
    ): Result<Int> {
        val cleanKey = itemKey?.trim()?.takeIf { it.isNotBlank() }
        if (amount <= 0 && cleanKey.isNullOrBlank()) return Result.success(getSettingsOnce().diamondBalance)
        var newBalance = 0
        var insufficient = false
        var currentBalance = 0

        context.settingsDataStore.edit { prefs ->
            syncOwnerPrefsIfMatched(prefs)
            if (cleanKey != null) {
                val currentOwned = prefs[keyOwnedServerItems].orEmpty().toMutableSet()
                currentOwned.add(cleanKey)
                prefs[keyOwnedServerItems] = currentOwned
            }
            if (isOwnerPrefs(prefs) || (prefs[keyVipUnlocked] == true)) {
                newBalance = maxOf(prefs[keyDiamondBalance] ?: 0, DiamondEconomy.OWNER_DEVELOPER_DIAMONDS)
                return@edit
            }
            currentBalance = (prefs[keyDiamondBalance] ?: 0).coerceAtLeast(0)
            if (currentBalance < amount) {
                insufficient = true
            } else {
                newBalance = currentBalance - amount
                prefs[keyDiamondBalance] = newBalance
                if (amount > 0) {
                    prefs[keyPendingDiamondDelta] = (prefs[keyPendingDiamondDelta] ?: 0) - amount
                }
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

    suspend fun consumeSessionEnergyOrFail(): Result<Int> {
        val now = System.currentTimeMillis()
        var blockedMillis = 0L
        var remainingAfter = DiamondEconomy.MAX_SESSION_ENERGY

        context.settingsDataStore.edit { prefs ->
            syncOwnerPrefsIfMatched(prefs)
            if (isOwnerPrefs(prefs) || (prefs[keyVipUnlocked] == true)) {
                remainingAfter = DiamondEconomy.MAX_SESSION_ENERGY
                return@edit
            }

            val cooldownUntil = prefs[keyEnergyCooldownUntil] ?: 0L
            var currentEnergy = prefs[keySessionEnergy] ?: DiamondEconomy.MAX_SESSION_ENERGY

            if (cooldownUntil in 1L..now) {
                // Cooldown finished -> refill energy automatically
                currentEnergy = DiamondEconomy.MAX_SESSION_ENERGY
                prefs[keyEnergyCooldownUntil] = 0L
                prefs[keySessionEnergy] = currentEnergy
            } else if (cooldownUntil > now && currentEnergy <= 0) {
                blockedMillis = cooldownUntil - now
                return@edit
            }

            if (currentEnergy <= 0) {
                val until = now + DiamondEconomy.ENERGY_COOLDOWN_MILLIS
                prefs[keyEnergyCooldownUntil] = until
                prefs[keySessionEnergy] = 0
                blockedMillis = until - now
                return@edit
            }

            val next = (currentEnergy - 1).coerceAtLeast(0)
            prefs[keySessionEnergy] = next
            remainingAfter = next
            if (next == 0) {
                prefs[keyEnergyCooldownUntil] = now + DiamondEconomy.ENERGY_COOLDOWN_MILLIS
            }
        }

        return if (blockedMillis > 0L) {
            Result.failure(SessionEnergyCooldownException(blockedMillis))
        } else {
            Result.success(remainingAfter)
        }
    }

    suspend fun skipEnergyCooldownWithDiamonds(): Result<Int> {
        var insufficientBalance = false
        var currentBalance = 0
        var finalBalance = 0

        context.settingsDataStore.edit { prefs ->
            syncOwnerPrefsIfMatched(prefs)
            if (isOwnerPrefs(prefs) || (prefs[keyVipUnlocked] == true)) {
                prefs[keySessionEnergy] = DiamondEconomy.MAX_SESSION_ENERGY
                prefs[keyEnergyCooldownUntil] = 0L
                finalBalance = maxOf(prefs[keyDiamondBalance] ?: 0, DiamondEconomy.OWNER_DEVELOPER_DIAMONDS)
                return@edit
            }

            currentBalance = (prefs[keyDiamondBalance] ?: 0).coerceAtLeast(0)
            if (currentBalance < DiamondEconomy.COST_SKIP_COOLDOWN) {
                insufficientBalance = true
            } else {
                finalBalance = currentBalance - DiamondEconomy.COST_SKIP_COOLDOWN
                prefs[keyDiamondBalance] = finalBalance
                prefs[keyPendingDiamondDelta] = (prefs[keyPendingDiamondDelta] ?: 0) - DiamondEconomy.COST_SKIP_COOLDOWN
                prefs[keySessionEnergy] = DiamondEconomy.MAX_SESSION_ENERGY
                prefs[keyEnergyCooldownUntil] = 0L
            }
        }

        return if (insufficientBalance) {
            Result.failure(
                IllegalStateException(
                    "Diamond tidak cukup untuk Lewati jeda energi (butuh ${DiamondEconomy.COST_SKIP_COOLDOWN} Diamond, saldo kamu $currentBalance Diamond)."
                )
            )
        } else {
            Result.success(finalBalance)
        }
    }

    suspend fun resetSessionEnergyAfterPaidSkip() {
        context.settingsDataStore.edit { prefs ->
            prefs[keySessionEnergy] = DiamondEconomy.MAX_SESSION_ENERGY
            prefs[keyEnergyCooldownUntil] = 0L
        }
    }

    suspend fun addRewardedEnergy(amount: Int = 15): Int {
        var resultEnergy = DiamondEconomy.MAX_SESSION_ENERGY
        context.settingsDataStore.edit { prefs ->
            syncOwnerPrefsIfMatched(prefs)
            if (isOwnerPrefs(prefs) || (prefs[keyVipUnlocked] == true)) {
                prefs[keySessionEnergy] = DiamondEconomy.MAX_SESSION_ENERGY
                prefs[keyEnergyCooldownUntil] = 0L
                resultEnergy = DiamondEconomy.MAX_SESSION_ENERGY
                return@edit
            }
            val current = prefs[keySessionEnergy] ?: DiamondEconomy.MAX_SESSION_ENERGY
            val updated = (current + amount).coerceAtLeast(0)
            prefs[keySessionEnergy] = updated
            if (updated > 0) {
                prefs[keyEnergyCooldownUntil] = 0L
            }
            resultEnergy = updated
        }
        return resultEnergy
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
                prefs[keyPendingDiamondDelta] = (prefs[keyPendingDiamondDelta] ?: 0) + DiamondEconomy.REWARD_DAILY_LOGIN
                syncOwnerPrefsIfMatched(prefs)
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
                    prefs[keyPendingDiamondDelta] = (prefs[keyPendingDiamondDelta] ?: 0) + DiamondEconomy.REWARD_DAILY_CHAT_15
                    syncOwnerPrefsIfMatched(prefs)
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
                    prefs[keyPendingDiamondDelta] = (prefs[keyPendingDiamondDelta] ?: 0) + DiamondEconomy.REWARD_DAILY_EXPORT
                    syncOwnerPrefsIfMatched(prefs)
                }
            }
        }
        return if (errorMsg != null) {
            Result.failure(IllegalStateException(errorMsg))
        } else {
            Result.success(DiamondEconomy.REWARD_DAILY_EXPORT)
        }
    }

    suspend fun redeemDiamondCode(rawCode: String): Result<DiamondEconomy.RedeemOutcome> {
        val normalized = rawCode.trim().uppercase(Locale.US)
        if (normalized.isEmpty()) {
            return Result.failure(IllegalArgumentException("Masukkan kode redeem terlebih dahulu."))
        }

        val entry = DiamondEconomy.PERIOD_REDEEM_CODES[normalized]
            ?: return Result.failure(IllegalArgumentException("Kode redeem \"$normalized\" tidak ditemukan atau tidak valid."))

        val now = System.currentTimeMillis()
        if (entry.periodId != DiamondEconomy.ACTIVE_REDEEM_PERIOD || now > entry.expiresAtMillis) {
            return Result.failure(
                IllegalStateException(
                    "Kode redeem \"$normalized\" (periode ${entry.periodId}) sudah kedaluwarsa dan tidak berlaku pada periode aktif ${DiamondEconomy.ACTIVE_REDEEM_PERIOD}."
                )
            )
        }

        var alreadyUsed = false
        var updatedBalance = 0
        context.settingsDataStore.edit { prefs ->
            val used = prefs[keyRedeemedCodes].orEmpty()
            if (normalized in used) {
                alreadyUsed = true
            } else {
                prefs[keyRedeemedCodes] = used + normalized
                val cur = (prefs[keyDiamondBalance] ?: 0).coerceAtLeast(0)
                updatedBalance = cur + entry.reward
                prefs[keyDiamondBalance] = updatedBalance
                prefs[keyPendingDiamondDelta] = (prefs[keyPendingDiamondDelta] ?: 0) + entry.reward
                syncOwnerPrefsIfMatched(prefs)
                if (isOwnerPrefs(prefs)) {
                    updatedBalance = maxOf(updatedBalance, DiamondEconomy.OWNER_DEVELOPER_DIAMONDS)
                }
            }
        }

        return if (alreadyUsed) {
            Result.failure(IllegalStateException("Kode \"$normalized\" sudah pernah dipakai sebelumnya."))
        } else {
            Result.success(
                DiamondEconomy.RedeemOutcome.DiamondsAdded(
                    code = normalized,
                    reward = entry.reward,
                    newBalance = updatedBalance
                )
            )
        }
    }

    suspend fun consumeDailyPhoneSyncCoupon(): Boolean {
        val todayWib = DiamondEconomy.todayWibDateKey()
        var consumed = false
        context.settingsDataStore.edit { prefs ->
            val current = if (prefs[keyDailyPhoneSyncDate] == todayWib) {
                (prefs[keyDailyPhoneSyncCoupons] ?: DiamondEconomy.DAILY_FREE_PHONE_SYNC_COUPONS)
                    .coerceIn(0, DiamondEconomy.DAILY_FREE_PHONE_SYNC_COUPONS)
            } else {
                prefs[keyDailyPhoneSyncDate] = todayWib
                DiamondEconomy.DAILY_FREE_PHONE_SYNC_COUPONS
            }
            if (current > 0) {
                prefs[keyDailyPhoneSyncCoupons] = current - 1
                prefs[keyDailyPhoneSyncDate] = todayWib
                consumed = true
            }
        }
        return consumed
    }
}
