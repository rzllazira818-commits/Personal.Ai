package com.example.data.remote

import android.net.Uri
import com.example.data.preferences.AppSettings
import com.example.data.preferences.DiamondEconomy
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class ServerHistoryEntry(
    val id: String,
    val type: String,
    val title: String,
    val amount: Int,
    val balanceAfter: Int,
    val reference: String?,
    val timestamp: Long
)

data class ServerDailyMissions(
    val dateKey: String,
    val loginClaimed: Boolean,
    val chatClaimed: Boolean,
    val exportClaimed: Boolean
)

data class ServerAccountSnapshot(
    val accountId: String,
    val username: String?,
    val email: String?,
    val displayName: String?,
    val photoUrl: String?,
    val authProvider: String,
    val balance: Int,
    val vipOwner: Boolean,
    val unlimitedDiamonds: Boolean,
    val featuresUnlocked: Boolean,
    val adultModePurchased: Boolean,
    val adultModeExpiresAtMillis: Long,
    val ownedItems: Set<String>,
    val redeemedCodes: Set<String>,
    val history: List<ServerHistoryEntry>,
    val dailyMissions: ServerDailyMissions,
    val rawHistoryJson: String
)

data class SupabaseAuthSession(
    val accessToken: String?,
    val refreshToken: String?,
    val authUserId: String,
    val email: String?,
    val velvetUserId: String,
    val username: String?,
    val displayName: String?,
    val emailConfirmationRequired: Boolean = false
)

data class SupabasePlayerProfile(
    val userId: String,
    val username: String,
    val namaTampilan: String
)

data class SupabaseCharacterRecord(
    val id: String,
    val name: String,
    val greeting: String,
    val systemPrompt: String,
    val isPublic: Boolean,
    val creatorId: String,
    val creatorName: String,
    val accentColorHex: Long = 0xFF38BDF8L,
    val voicePreset: String = "MANJA_LEMBUT",
    val updatedAt: String? = null
)

data class SupabaseSaldoResult(
    val userId: String,
    val diamonds: Int,
    val updatedAt: String?
)

class BackendApiException(
    val statusCode: Int,
    val code: String,
    override val message: String
) : IllegalStateException(message)

class VelvetBackendApi(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun supabaseSignUp(
        email: String,
        password: String,
        username: String,
        displayName: String,
        preferredUserId: String,
        supabaseUrl: String = DiamondEconomy.SUPABASE_URL,
        anonKey: String = DiamondEconomy.SUPABASE_ANON_KEY
    ): Result<SupabaseAuthSession> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = cleanSupabaseUrl(supabaseUrl)
            val cleanEmail = email.trim()
            val cleanUsername = username.trim().removePrefix("@")
            val cleanDisplayName = displayName.trim().ifBlank { cleanUsername }
            val body = JSONObject().apply {
                put("email", cleanEmail)
                put("password", password)
                put(
                    "data",
                    JSONObject().apply {
                        put("velvet_user_id", preferredUserId.trim())
                        put("username", cleanUsername)
                        put("nama_tampilan", cleanDisplayName)
                    }
                )
            }
            val request = Request.Builder()
                .url("$cleanUrl/auth/v1/signup")
                .header("apikey", anonKey)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()

            val json = executeSupabaseObject(request)
            parseAuthResponse(
                json = json,
                fallbackEmail = cleanEmail,
                fallbackUsername = cleanUsername,
                fallbackDisplayName = cleanDisplayName,
                fallbackUserId = preferredUserId
            )
        }
    }

    suspend fun supabaseSignInWithPassword(
        email: String,
        password: String,
        supabaseUrl: String = DiamondEconomy.SUPABASE_URL,
        anonKey: String = DiamondEconomy.SUPABASE_ANON_KEY
    ): Result<SupabaseAuthSession> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = cleanSupabaseUrl(supabaseUrl)
            val cleanEmail = email.trim()
            val body = JSONObject().apply {
                put("email", cleanEmail)
                put("password", password)
            }
            val request = Request.Builder()
                .url("$cleanUrl/auth/v1/token?grant_type=password")
                .header("apikey", anonKey)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()

            val json = executeSupabaseObject(request)
            val session = parseAuthResponse(
                json = json,
                fallbackEmail = cleanEmail,
                fallbackUsername = null,
                fallbackDisplayName = null,
                fallbackUserId = null
            )
            if (session.accessToken.isNullOrBlank()) {
                throw BackendApiException(401, "NO_TOKEN", "Sesi login tidak diterima dari Supabase.")
            }
            session
        }
    }

    suspend fun supabaseSignInWithGoogleIdToken(
        idToken: String,
        supabaseUrl: String = DiamondEconomy.SUPABASE_URL,
        anonKey: String = DiamondEconomy.SUPABASE_ANON_KEY
    ): Result<SupabaseAuthSession> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = cleanSupabaseUrl(supabaseUrl)
            val body = JSONObject().apply {
                put("provider", "google")
                put("id_token", idToken.trim())
            }
            val request = Request.Builder()
                .url("$cleanUrl/auth/v1/token?grant_type=id_token")
                .header("apikey", anonKey)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()

            val json = executeSupabaseObject(request)
            val session = parseAuthResponse(
                json = json,
                fallbackEmail = null,
                fallbackUsername = null,
                fallbackDisplayName = null,
                fallbackUserId = null
            )
            if (session.accessToken.isNullOrBlank()) {
                throw BackendApiException(401, "NO_TOKEN", "Sesi login Google tidak diterima dari Supabase.")
            }
            session
        }
    }

    suspend fun supabaseRefreshSession(
        refreshToken: String,
        supabaseUrl: String = DiamondEconomy.SUPABASE_URL,
        anonKey: String = DiamondEconomy.SUPABASE_ANON_KEY
    ): Result<SupabaseAuthSession> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = cleanSupabaseUrl(supabaseUrl)
            val body = JSONObject().apply {
                put("refresh_token", refreshToken.trim())
            }
            val request = Request.Builder()
                .url("$cleanUrl/auth/v1/token?grant_type=refresh_token")
                .header("apikey", anonKey)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()

            val json = executeSupabaseObject(request)
            parseAuthResponse(
                json = json,
                fallbackEmail = null,
                fallbackUsername = null,
                fallbackDisplayName = null,
                fallbackUserId = null
            )
        }
    }

    suspend fun supabaseSignOut(
        accessToken: String,
        supabaseUrl: String = DiamondEconomy.SUPABASE_URL,
        anonKey: String = DiamondEconomy.SUPABASE_ANON_KEY
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = cleanSupabaseUrl(supabaseUrl)
            val request = Request.Builder()
                .url("$cleanUrl/auth/v1/logout")
                .header("apikey", anonKey)
                .header("Authorization", "Bearer ${accessToken.trim()}")
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().close()
        }
    }

    suspend fun isUsernameTaken(
        username: String,
        excludeUserId: String? = null,
        accessToken: String? = null,
        supabaseUrl: String = DiamondEconomy.SUPABASE_URL,
        anonKey: String = DiamondEconomy.SUPABASE_ANON_KEY
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = cleanSupabaseUrl(supabaseUrl)
            val cleanUsername = username.trim().removePrefix("@")
            val encoded = Uri.encode(cleanUsername)
            val bearer = accessToken?.takeIf { it.isNotBlank() } ?: anonKey
            val request = Request.Builder()
                .url("$cleanUrl/rest/v1/profil_pengguna?username=ilike.$encoded&select=user_id,username&limit=1")
                .header("apikey", anonKey)
                .header("Authorization", "Bearer $bearer")
                .header("Accept", "application/json")
                .get()
                .build()

            val arr = executeSupabaseArray(request)
            if (arr.length() == 0) {
                false
            } else {
                val existingId = arr.getJSONObject(0).optString("user_id").trim()
                excludeUserId.isNullOrBlank() || !existingId.equals(excludeUserId.trim(), ignoreCase = true)
            }
        }
    }

    suspend fun upsertUserProfile(
        accessToken: String,
        userId: String,
        username: String,
        namaTampilan: String,
        supabaseUrl: String = DiamondEconomy.SUPABASE_URL,
        anonKey: String = DiamondEconomy.SUPABASE_ANON_KEY
    ): Result<SupabasePlayerProfile> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = cleanSupabaseUrl(supabaseUrl)
            val cleanUserId = userId.trim()
            val cleanUsername = username.trim().removePrefix("@")
            val cleanDisplay = namaTampilan.trim().ifBlank { cleanUsername }

            // Strictly save only public profile columns (never email or password).
            val body = JSONObject().apply {
                put("user_id", cleanUserId)
                put("username", cleanUsername)
                put("nama_tampilan", cleanDisplay)
            }
            val request = Request.Builder()
                .url("$cleanUrl/rest/v1/profil_pengguna?on_conflict=user_id")
                .header("apikey", anonKey)
                .header("Authorization", "Bearer ${accessToken.trim()}")
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .header("Prefer", "resolution=merge-duplicates,return=representation")
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()

            val arr = executeSupabaseArray(request)
            if (arr.length() > 0) {
                parsePlayerProfile(arr.getJSONObject(0))
            } else {
                SupabasePlayerProfile(
                    userId = cleanUserId,
                    username = cleanUsername,
                    namaTampilan = cleanDisplay
                )
            }
        }
    }

    suspend fun fetchUserProfileById(
        userId: String,
        accessToken: String? = null,
        supabaseUrl: String = DiamondEconomy.SUPABASE_URL,
        anonKey: String = DiamondEconomy.SUPABASE_ANON_KEY
    ): Result<SupabasePlayerProfile?> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = cleanSupabaseUrl(supabaseUrl)
            val encodedId = Uri.encode(userId.trim())
            val bearer = accessToken?.takeIf { it.isNotBlank() } ?: anonKey
            val request = Request.Builder()
                .url("$cleanUrl/rest/v1/profil_pengguna?user_id=eq.$encodedId&select=user_id,username,nama_tampilan&limit=1")
                .header("apikey", anonKey)
                .header("Authorization", "Bearer $bearer")
                .header("Accept", "application/json")
                .get()
                .build()

            val arr = executeSupabaseArray(request)
            if (arr.length() == 0) null else parsePlayerProfile(arr.getJSONObject(0))
        }
    }

    suspend fun fetchUserProfileByUsername(
        username: String,
        accessToken: String? = null,
        supabaseUrl: String = DiamondEconomy.SUPABASE_URL,
        anonKey: String = DiamondEconomy.SUPABASE_ANON_KEY
    ): Result<SupabasePlayerProfile?> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = cleanSupabaseUrl(supabaseUrl)
            val cleanUsername = username.trim().removePrefix("@")
            val encoded = Uri.encode(cleanUsername)
            val bearer = accessToken?.takeIf { it.isNotBlank() } ?: anonKey
            val request = Request.Builder()
                .url("$cleanUrl/rest/v1/profil_pengguna?username=ilike.$encoded&select=user_id,username,nama_tampilan&limit=1")
                .header("apikey", anonKey)
                .header("Authorization", "Bearer $bearer")
                .header("Accept", "application/json")
                .get()
                .build()

            val arr = executeSupabaseArray(request)
            if (arr.length() == 0) null else parsePlayerProfile(arr.getJSONObject(0))
        }
    }

    suspend fun searchPlayers(
        query: String,
        accessToken: String? = null,
        supabaseUrl: String = DiamondEconomy.SUPABASE_URL,
        anonKey: String = DiamondEconomy.SUPABASE_ANON_KEY
    ): Result<List<SupabasePlayerProfile>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = cleanSupabaseUrl(supabaseUrl)
            val sanitized = query.trim()
                .removePrefix("@")
                .replace(Regex("[*,()\"]"), "")
                .trim()
            val bearer = accessToken?.takeIf { it.isNotBlank() } ?: anonKey
            val targetUrl = if (sanitized.isEmpty()) {
                "$cleanUrl/rest/v1/profil_pengguna?select=user_id,username,nama_tampilan&order=username.asc&limit=30"
            } else {
                val pattern = Uri.encode("*$sanitized*")
                "$cleanUrl/rest/v1/profil_pengguna?or=(username.ilike.$pattern,nama_tampilan.ilike.$pattern)&select=user_id,username,nama_tampilan&limit=30"
            }

            val request = Request.Builder()
                .url(targetUrl)
                .header("apikey", anonKey)
                .header("Authorization", "Bearer $bearer")
                .header("Accept", "application/json")
                .get()
                .build()

            val arr = executeSupabaseArray(request)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(parsePlayerProfile(obj))
                }
            }
        }
    }

    suspend fun upsertSupabaseCharacter(
        accessToken: String,
        record: SupabaseCharacterRecord,
        supabaseUrl: String = DiamondEconomy.SUPABASE_URL,
        anonKey: String = DiamondEconomy.SUPABASE_ANON_KEY
    ): Result<SupabaseCharacterRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = cleanSupabaseUrl(supabaseUrl)
            val payload = JSONObject().apply {
                put("id", record.id)
                put("name", record.name)
                put("greeting", record.greeting)
                put("system_prompt", record.systemPrompt)
                put("is_public", record.isPublic)
                put("creator_id", record.creatorId)
                put("creator_name", record.creatorName.removePrefix("@"))
                put("accent_color_hex", record.accentColorHex)
                put("voice_preset", record.voicePreset)
            }

            var lastError: Throwable? = null
            // Adapt cleanly if Supabase schema omits optional columns or uses Indonesian column aliases
            for (attempt in 0 until 8) {
                val request = Request.Builder()
                    .url("$cleanUrl/rest/v1/karakter?on_conflict=id")
                    .header("apikey", anonKey)
                    .header("Authorization", "Bearer ${accessToken.trim()}")
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .header("Prefer", "resolution=merge-duplicates,return=representation")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()

                try {
                    val arr = executeSupabaseArray(request)
                    return@runCatching if (arr.length() > 0) {
                        parseCharacterRecord(arr.getJSONObject(0))
                    } else {
                        record
                    }
                } catch (e: BackendApiException) {
                    lastError = e
                    val missingCol = extractMissingColumnName(e.message)
                    if (missingCol != null && payload.has(missingCol)) {
                        payload.remove(missingCol)
                        when (missingCol) {
                            "name" -> if (!payload.has("nama")) payload.put("nama", record.name)
                            "system_prompt" -> if (!payload.has("deskripsi")) payload.put("deskripsi", record.systemPrompt)
                            "greeting" -> if (!payload.has("sapaan")) payload.put("sapaan", record.greeting)
                        }
                        continue
                    }
                    throw e
                }
            }
            throw (lastError ?: IllegalStateException("Gagal menyimpan karakter ke Supabase."))
        }
    }

    suspend fun fetchCharactersByCreator(
        creatorId: String,
        creatorUsername: String? = null,
        onlyPublic: Boolean = true,
        accessToken: String? = null,
        supabaseUrl: String = DiamondEconomy.SUPABASE_URL,
        anonKey: String = DiamondEconomy.SUPABASE_ANON_KEY
    ): Result<List<SupabaseCharacterRecord>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = cleanSupabaseUrl(supabaseUrl)
            val bearer = accessToken?.takeIf { it.isNotBlank() } ?: anonKey

            val results = mutableListOf<SupabaseCharacterRecord>()
            if (creatorId.isNotBlank()) {
                results.addAll(
                    queryKarakterWithOptionalPublicFilter(
                        cleanUrl = cleanUrl,
                        anonKey = anonKey,
                        bearer = bearer,
                        filterParam = "creator_id=eq.${Uri.encode(creatorId.trim())}",
                        onlyPublic = onlyPublic
                    )
                )
            }

            val cleanUsername = creatorUsername?.trim()?.removePrefix("@").orEmpty()
            if (results.isEmpty() && cleanUsername.isNotBlank()) {
                results.addAll(
                    queryKarakterWithOptionalPublicFilter(
                        cleanUrl = cleanUrl,
                        anonKey = anonKey,
                        bearer = bearer,
                        filterParam = "creator_name=ilike.${Uri.encode(cleanUsername)}",
                        onlyPublic = onlyPublic
                    )
                )
            }

            results.distinctBy { it.id }
        }
    }

    private fun queryKarakterWithOptionalPublicFilter(
        cleanUrl: String,
        anonKey: String,
        bearer: String,
        filterParam: String,
        onlyPublic: Boolean
    ): List<SupabaseCharacterRecord> {
        val primaryUrl = buildString {
            append("$cleanUrl/rest/v1/karakter?$filterParam")
            if (onlyPublic) append("&is_public=eq.true")
            append("&select=*&limit=50")
        }
        val req = Request.Builder()
            .url(primaryUrl)
            .header("apikey", anonKey)
            .header("Authorization", "Bearer $bearer")
            .header("Accept", "application/json")
            .get()
            .build()

        val arr = try {
            executeSupabaseArray(req)
        } catch (e: BackendApiException) {
            if (onlyPublic && (e.message.contains("is_public", ignoreCase = true) || e.code == "42703")) {
                val fallbackReq = Request.Builder()
                    .url("$cleanUrl/rest/v1/karakter?$filterParam&select=*&limit=50")
                    .header("apikey", anonKey)
                    .header("Authorization", "Bearer $bearer")
                    .header("Accept", "application/json")
                    .get()
                    .build()
                executeSupabaseArray(fallbackReq)
            } else {
                throw e
            }
        }

        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(parseCharacterRecord(obj))
            }
        }
    }

    suspend fun fetchSupabaseSaldo(
        userId: String,
        accessToken: String? = null,
        supabaseUrl: String = DiamondEconomy.SUPABASE_URL,
        anonKey: String = DiamondEconomy.SUPABASE_ANON_KEY
    ): Result<SupabaseSaldoResult?> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = cleanSupabaseUrl(supabaseUrl)
            val encodedUserId = Uri.encode(userId.trim())
            val bearer = accessToken?.takeIf { it.isNotBlank() } ?: anonKey
            val targetUrl = "$cleanUrl/rest/v1/saldo_pengguna?user_id=eq.$encodedUserId&select=*"
            val request = Request.Builder()
                .url(targetUrl)
                .header("apikey", anonKey)
                .header("Authorization", "Bearer $bearer")
                .header("Accept", "application/json")
                .get()
                .build()

            val arr = executeSupabaseArray(request)
            if (arr.length() == 0) {
                null
            } else {
                parseSupabaseSaldoObject(arr.getJSONObject(0), fallbackUserId = userId.trim(), fallbackDiamonds = 0)
            }
        }
    }

    suspend fun upsertSupabaseSaldo(
        userId: String,
        diamonds: Int,
        accessToken: String? = null,
        supabaseUrl: String = DiamondEconomy.SUPABASE_URL,
        anonKey: String = DiamondEconomy.SUPABASE_ANON_KEY
    ): Result<SupabaseSaldoResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = cleanSupabaseUrl(supabaseUrl)
            val cleanUserId = userId.trim()
            val bounded = diamonds.coerceAtLeast(0)
            val bearer = accessToken?.takeIf { it.isNotBlank() } ?: anonKey

            val upsertPayload = JSONObject().apply {
                put("user_id", cleanUserId)
                put("diamonds", bounded)
                put("berlian", bounded)
            }

            // 1. Primary path: PostgREST merge-duplicates upsert on user_id
            var upsertFailure: BackendApiException? = null
            for (attempt in 0 until 3) {
                val request = Request.Builder()
                    .url("$cleanUrl/rest/v1/saldo_pengguna?on_conflict=user_id")
                    .header("apikey", anonKey)
                    .header("Authorization", "Bearer $bearer")
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .header("Prefer", "resolution=merge-duplicates,return=representation")
                    .post(upsertPayload.toString().toRequestBody(jsonMediaType))
                    .build()

                try {
                    val arr = executeSupabaseArray(request)
                    if (arr.length() > 0) {
                        return@runCatching parseSupabaseSaldoObject(
                            arr.getJSONObject(0),
                            fallbackUserId = cleanUserId,
                            fallbackDiamonds = bounded
                        )
                    }
                    return@runCatching SupabaseSaldoResult(cleanUserId, bounded, null)
                } catch (e: BackendApiException) {
                    val missingCol = extractMissingColumnName(e.message)
                    if (missingCol != null && upsertPayload.has(missingCol) && missingCol != "user_id") {
                        upsertPayload.remove(missingCol)
                        continue
                    }
                    if (e.code == "NETWORK_ERROR" || e.statusCode == 0 || e.statusCode == 401) {
                        throw e
                    }
                    upsertFailure = e
                    break
                }
            }

            // 2. Fallback when on_conflict constraint is missing (42P10) or RLS separates INSERT/UPDATE:
            // check existing row first, then PATCH if present or plain POST if absent.
            val existingRow = fetchSupabaseSaldo(
                userId = cleanUserId,
                accessToken = accessToken,
                supabaseUrl = supabaseUrl,
                anonKey = anonKey
            ).getOrElse { throw (upsertFailure ?: it) }

            if (existingRow != null) {
                return@runCatching patchSupabaseSaldoRow(
                    cleanUrl = cleanUrl,
                    cleanUserId = cleanUserId,
                    bounded = bounded,
                    bearer = bearer,
                    anonKey = anonKey
                )
            } else {
                val insertPayload = JSONObject().apply {
                    put("user_id", cleanUserId)
                    put("diamonds", bounded)
                    put("berlian", bounded)
                }
                for (attempt in 0 until 3) {
                    val insertReq = Request.Builder()
                        .url("$cleanUrl/rest/v1/saldo_pengguna")
                        .header("apikey", anonKey)
                        .header("Authorization", "Bearer $bearer")
                        .header("Content-Type", "application/json")
                        .header("Accept", "application/json")
                        .header("Prefer", "return=representation")
                        .post(insertPayload.toString().toRequestBody(jsonMediaType))
                        .build()
                    try {
                        val arr = executeSupabaseArray(insertReq)
                        if (arr.length() > 0) {
                            return@runCatching parseSupabaseSaldoObject(
                                arr.getJSONObject(0),
                                fallbackUserId = cleanUserId,
                                fallbackDiamonds = bounded
                            )
                        }
                        return@runCatching SupabaseSaldoResult(cleanUserId, bounded, null)
                    } catch (e: BackendApiException) {
                        val missingCol = extractMissingColumnName(e.message)
                        if (missingCol != null && insertPayload.has(missingCol) && missingCol != "user_id") {
                            insertPayload.remove(missingCol)
                            continue
                        }
                        if (e.code == "23505" || e.statusCode == 409) {
                            return@runCatching patchSupabaseSaldoRow(
                                cleanUrl = cleanUrl,
                                cleanUserId = cleanUserId,
                                bounded = bounded,
                                bearer = bearer,
                                anonKey = anonKey
                            )
                        }
                        throw e
                    }
                }
            }

            throw (upsertFailure ?: IllegalStateException("Gagal menyinkronkan saldo ke Supabase."))
        }
    }

    private fun patchSupabaseSaldoRow(
        cleanUrl: String,
        cleanUserId: String,
        bounded: Int,
        bearer: String,
        anonKey: String
    ): SupabaseSaldoResult {
        val patchPayload = JSONObject().apply {
            put("diamonds", bounded)
            put("berlian", bounded)
        }
        val encodedUserId = Uri.encode(cleanUserId)
        var lastErr: Throwable? = null
        for (attempt in 0 until 3) {
            val patchReq = Request.Builder()
                .url("$cleanUrl/rest/v1/saldo_pengguna?user_id=eq.$encodedUserId")
                .header("apikey", anonKey)
                .header("Authorization", "Bearer $bearer")
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .header("Prefer", "return=representation")
                .patch(patchPayload.toString().toRequestBody(jsonMediaType))
                .build()
            try {
                val arr = executeSupabaseArray(patchReq)
                if (arr.length() > 0) {
                    return parseSupabaseSaldoObject(
                        arr.getJSONObject(0),
                        fallbackUserId = cleanUserId,
                        fallbackDiamonds = bounded
                    )
                }
                return SupabaseSaldoResult(cleanUserId, bounded, null)
            } catch (e: BackendApiException) {
                lastErr = e
                val missingCol = extractMissingColumnName(e.message)
                if (missingCol != null && patchPayload.has(missingCol)) {
                    patchPayload.remove(missingCol)
                    continue
                }
                throw e
            }
        }
        throw (lastErr ?: IllegalStateException("Gagal memperbarui baris saldo di Supabase."))
    }

    private fun parseSupabaseSaldoObject(
        obj: JSONObject,
        fallbackUserId: String,
        fallbackDiamonds: Int
    ): SupabaseSaldoResult {
        val hasDiamonds = obj.has("diamonds") && !obj.isNull("diamonds")
        val hasBerlian = obj.has("berlian") && !obj.isNull("berlian")
        val resolvedDiamonds = when {
            hasDiamonds && hasBerlian -> maxOf(
                obj.optInt("diamonds", 0).coerceAtLeast(0),
                obj.optInt("berlian", 0).coerceAtLeast(0)
            )
            hasDiamonds -> obj.optInt("diamonds", fallbackDiamonds).coerceAtLeast(0)
            hasBerlian -> obj.optInt("berlian", fallbackDiamonds).coerceAtLeast(0)
            else -> fallbackDiamonds.coerceAtLeast(0)
        }
        return SupabaseSaldoResult(
            userId = obj.optString("user_id", fallbackUserId).ifBlank { fallbackUserId },
            diamonds = resolvedDiamonds,
            updatedAt = obj.optString("updated_at").takeIf { it.isNotBlank() }
        )
    }

    private fun parseAuthResponse(
        json: JSONObject,
        fallbackEmail: String?,
        fallbackUsername: String?,
        fallbackDisplayName: String?,
        fallbackUserId: String?
    ): SupabaseAuthSession {
        val accessToken = json.optString("access_token").trim().takeIf { it.isNotEmpty() }
        val refreshToken = json.optString("refresh_token").trim().takeIf { it.isNotEmpty() }
        val userObj = json.optJSONObject("user") ?: json
        val authUserId = userObj.optString("id").trim()
        val email = userObj.optString("email").trim().takeIf { it.isNotEmpty() } ?: fallbackEmail
        val meta = userObj.optJSONObject("user_metadata") ?: JSONObject()

        val metaVelvetId = meta.optString("velvet_user_id").trim().takeIf { it.isNotEmpty() }
        val resolvedVelvetId = when {
            email.equals(AppSettings.OWNER_EMAIL, ignoreCase = true) -> AppSettings.OWNER_ACCOUNT_ID
            !metaVelvetId.isNullOrBlank() -> metaVelvetId
            !fallbackUserId.isNullOrBlank() -> fallbackUserId.trim()
            authUserId.isNotEmpty() -> deriveVelvetUserId(authUserId, email)
            else -> fallbackUserId ?: "VC-104829"
        }

        val resolvedUsername = meta.optString("username").trim().takeIf { it.isNotEmpty() } ?: fallbackUsername
        val resolvedDisplay = meta.optString("nama_tampilan").trim().takeIf { it.isNotEmpty() }
            ?: meta.optString("full_name").trim().takeIf { it.isNotEmpty() }
            ?: meta.optString("name").trim().takeIf { it.isNotEmpty() }
            ?: fallbackDisplayName

        return SupabaseAuthSession(
            accessToken = accessToken,
            refreshToken = refreshToken,
            authUserId = authUserId,
            email = email,
            velvetUserId = resolvedVelvetId,
            username = resolvedUsername,
            displayName = resolvedDisplay,
            emailConfirmationRequired = accessToken == null
        )
    }

    private fun parsePlayerProfile(obj: JSONObject): SupabasePlayerProfile {
        val userId = obj.optString("user_id").trim()
        val username = obj.optString("username").trim().removePrefix("@")
        val display = obj.optString("nama_tampilan").trim().ifBlank { username.ifBlank { userId } }
        return SupabasePlayerProfile(
            userId = userId,
            username = username,
            namaTampilan = display
        )
    }

    private fun parseCharacterRecord(obj: JSONObject): SupabaseCharacterRecord {
        val id = obj.optString("id").trim()
        val name = obj.optString("name").trim().ifBlank { obj.optString("nama").trim() }.ifBlank { "Karakter" }
        val greeting = obj.optString("greeting").trim()
            .ifBlank { obj.optString("sapaan").trim() }
            .ifBlank { obj.optString("tagline").trim() }
        val prompt = obj.optString("system_prompt").trim()
            .ifBlank { obj.optString("deskripsi").trim() }
            .ifBlank { obj.optString("description").trim() }
        val isPublic = if (obj.has("is_public")) obj.optBoolean("is_public", true) else true
        val creatorId = obj.optString("creator_id").trim()
        val creatorName = obj.optString("creator_name").trim().removePrefix("@")
        val accent = if (obj.has("accent_color_hex")) obj.optLong("accent_color_hex", 0xFF38BDF8L) else 0xFF38BDF8L
        val voicePreset = obj.optString("voice_preset").trim().ifBlank { "MANJA_LEMBUT" }
        val updatedAt = obj.optString("updated_at").trim().takeIf { it.isNotEmpty() }
        return SupabaseCharacterRecord(
            id = id,
            name = name,
            greeting = greeting,
            systemPrompt = prompt,
            isPublic = isPublic,
            creatorId = creatorId,
            creatorName = creatorName,
            accentColorHex = accent,
            voicePreset = voicePreset,
            updatedAt = updatedAt
        )
    }

    private fun cleanSupabaseUrl(raw: String): String {
        val clean = raw.trim().trimEnd('/')
        require(clean.startsWith("https://", ignoreCase = true)) {
            "URL Supabase harus menggunakan HTTPS."
        }
        return clean
    }

    private fun executeSupabaseObject(request: Request): JSONObject {
        val (statusCode, raw) = performRequest(request)
        val parsed = runCatching { JSONObject(raw) }.getOrNull()
        if (statusCode !in 200..299) {
            throw buildSupabaseException(statusCode, raw, parsed)
        }
        return parsed ?: throw BackendApiException(
            statusCode = statusCode,
            code = "MALFORMED_JSON",
            message = "Respon Supabase tidak dapat dibaca."
        )
    }

    private fun executeSupabaseArray(request: Request): JSONArray {
        val (statusCode, raw) = performRequest(request)
        if (statusCode !in 200..299) {
            val parsedObj = runCatching { JSONObject(raw) }.getOrNull()
            throw buildSupabaseException(statusCode, raw, parsedObj)
        }
        if (raw.isBlank()) return JSONArray()
        return if (raw.startsWith("[")) {
            JSONArray(raw)
        } else {
            val obj = runCatching { JSONObject(raw) }.getOrNull()
            if (obj != null) JSONArray().put(obj) else JSONArray()
        }
    }

    private fun performRequest(request: Request): Pair<Int, String> {
        val response = try {
            client.newCall(request).execute()
        } catch (e: IOException) {
            throw BackendApiException(
                statusCode = 0,
                code = "NETWORK_ERROR",
                message = "Tidak dapat terhubung ke Supabase. Periksa koneksi internet Anda."
            )
        }
        return response.use { resp ->
            resp.code to (resp.body?.string().orEmpty().trim())
        }
    }

    private fun buildSupabaseException(
        statusCode: Int,
        rawBody: String,
        parsed: JSONObject?
    ): BackendApiException {
        val errCode = parsed?.optString("code").orEmpty()
            .ifBlank { parsed?.optString("error_code").orEmpty() }
            .ifBlank { "HTTP_$statusCode" }
        val rawMsg = parsed?.optString("msg").orEmpty()
            .ifBlank { parsed?.optString("error_description").orEmpty() }
            .ifBlank { parsed?.optString("message").orEmpty() }
            .ifBlank { parsed?.optString("error").orEmpty() }
            .ifBlank { rawBody.ifBlank { "Permintaan Supabase gagal (HTTP $statusCode)." } }

        val friendly = translateSupabaseError(errCode, rawMsg, statusCode)
        return BackendApiException(statusCode, errCode, friendly)
    }

    private fun translateSupabaseError(code: String, rawMsg: String, statusCode: Int): String {
        val lower = rawMsg.lowercase(Locale.US)
        return when {
            code == "23505" || lower.contains("duplicate key") || lower.contains("already exists") ->
                if (lower.contains("username")) {
                    "Username tersebut sudah digunakan. Silakan pilih username lain."
                } else {
                    "Data akun atau username sudah terdaftar."
                }
            lower.contains("user already registered") || lower.contains("already been registered") ->
                "Email sudah terdaftar. Silakan masuk dengan akun Anda."
            lower.contains("invalid login credentials") ->
                "Email atau kata sandi salah."
            lower.contains("email not confirmed") ->
                "Email belum dikonfirmasi. Buka email Anda lalu klik tautan verifikasi."
            lower.contains("password should be at least") ->
                "Kata sandi minimal 6 karakter."
            lower.contains("unable to validate email") || lower.contains("invalid email") ->
                "Format email tidak valid."
            code == "42501" || lower.contains("permission denied") || lower.contains("row-level security") ->
                "Akses ditolak ($statusCode): silakan masuk ke akun VelvetChat atau periksa izin tabel Supabase."
            else -> rawMsg
        }
    }

    private fun extractMissingColumnName(message: String): String? {
        val patterns = listOf(
            Regex("Could not find the '([^']+)' column", RegexOption.IGNORE_CASE),
            Regex("column \"([^\"]+)\" of relation", RegexOption.IGNORE_CASE),
            Regex("column [a-zA-Z0-9_]+\\.([a-zA-Z0-9_]+) does not exist", RegexOption.IGNORE_CASE),
            Regex("column \"([^\"]+)\" does not exist", RegexOption.IGNORE_CASE)
        )
        for (regex in patterns) {
            val found = regex.find(message)?.groupValues?.getOrNull(1)?.trim()
            if (!found.isNullOrBlank()) return found
        }
        return null
    }

    companion object {
        fun deriveVelvetUserId(authUserId: String, email: String?): String {
            if (email != null && email.trim().equals(AppSettings.OWNER_EMAIL, ignoreCase = true)) {
                return AppSettings.OWNER_ACCOUNT_ID
            }
            val seed = "${authUserId.trim()}:${email?.trim()?.lowercase(Locale.US).orEmpty()}"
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

        fun parseHistoryJson(rawJson: String): List<ServerHistoryEntry> {
            if (rawJson.isBlank()) return emptyList()
            val arr = runCatching { JSONArray(rawJson) }.getOrNull() ?: return emptyList()
            return parseHistoryArray(arr)
        }

        private fun parseHistoryArray(arr: JSONArray): List<ServerHistoryEntry> {
            val result = ArrayList<ServerHistoryEntry>(arr.length())
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                result.add(
                    ServerHistoryEntry(
                        id = item.optString("id"),
                        type = item.optString("type"),
                        title = item.optString("title"),
                        amount = item.optInt("amount", 0),
                        balanceAfter = item.optInt("balanceAfter", 0),
                        reference = item.optString("reference").trim().takeIf { it.isNotEmpty() },
                        timestamp = item.optLong("timestamp", 0L)
                    )
                )
            }
            return result
        }
    }
}
