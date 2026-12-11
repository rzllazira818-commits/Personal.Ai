package com.example.data.remote

import java.io.IOException
import java.net.URI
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

data class ServerAuthResponse(
    val token: String,
    val account: ServerAccountSnapshot
)

data class ServerRedeemResponse(
    val code: String,
    val reward: Int,
    val account: ServerAccountSnapshot
)

data class ServerGiftResponse(
    val code: String,
    val amount: Int,
    val expiresAt: Long,
    val account: ServerAccountSnapshot
)

data class ServerSpendResponse(
    val freeForVip: Boolean,
    val costPaid: Int,
    val balance: Int,
    val unlimited: Boolean,
    val account: ServerAccountSnapshot
)

data class ServerMissionResponse(
    val reward: Int,
    val account: ServerAccountSnapshot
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

    suspend fun registerAccount(
        baseUrl: String,
        email: String?,
        username: String?,
        password: String,
        displayName: String?
    ): Result<ServerAuthResponse> = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            if (!email.isNullOrBlank()) put("email", email.trim())
            if (!username.isNullOrBlank()) put("username", username.trim())
            put("password", password)
            if (!displayName.isNullOrBlank()) put("displayName", displayName.trim())
        }
        postJson(baseUrl, "/api/auth/register", body, bearerToken = null).mapCatching { json ->
            val token = json.optString("token").trim()
            val accountJson = json.optJSONObject("account")
                ?: throw IllegalStateException(json.optString("error", "Respons akun server tidak lengkap."))
            if (token.isEmpty()) throw IllegalStateException("Token sesi tidak tersedia dari server.")
            ServerAuthResponse(token = token, account = parseAccount(accountJson))
        }
    }

    suspend fun loginWithPassword(
        baseUrl: String,
        identifier: String,
        password: String
    ): Result<ServerAuthResponse> = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("identifier", identifier.trim())
            put("password", password)
        }
        postJson(baseUrl, "/api/auth/login", body, bearerToken = null).mapCatching { json ->
            val token = json.optString("token").trim()
            val accountJson = json.optJSONObject("account")
                ?: throw IllegalStateException(json.optString("error", "Respons akun server tidak lengkap."))
            if (token.isEmpty()) throw IllegalStateException("Token sesi tidak tersedia dari server.")
            ServerAuthResponse(token = token, account = parseAccount(accountJson))
        }
    }

    suspend fun loginWithGoogleIdToken(
        baseUrl: String,
        idToken: String
    ): Result<ServerAuthResponse> = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("idToken", idToken.trim())
        }
        postJson(baseUrl, "/api/auth/google", body, bearerToken = null).mapCatching { json ->
            val token = json.optString("token").trim()
            val accountJson = json.optJSONObject("account")
                ?: throw IllegalStateException(json.optString("error", "Respons akun server tidak lengkap."))
            if (token.isEmpty()) throw IllegalStateException("Token sesi tidak tersedia dari server.")
            ServerAuthResponse(token = token, account = parseAccount(accountJson))
        }
    }

    suspend fun fetchAccountState(
        baseUrl: String,
        token: String
    ): Result<ServerAccountSnapshot> = withContext(Dispatchers.IO) {
        getJson(baseUrl, "/api/account/state", bearerToken = token).mapCatching { json ->
            val accountJson = json.optJSONObject("account")
                ?: throw IllegalStateException("Data akun tidak ditemukan.")
            parseAccount(accountJson)
        }
    }

    suspend fun redeemCode(
        baseUrl: String,
        token: String,
        code: String
    ): Result<ServerRedeemResponse> = withContext(Dispatchers.IO) {
        val body = JSONObject().apply { put("code", code.trim()) }
        postJson(baseUrl, "/api/account/redeem", body, bearerToken = token).mapCatching { json ->
            val accountJson = json.optJSONObject("account")
                ?: throw IllegalStateException("Respons server tidak lengkap.")
            ServerRedeemResponse(
                code = json.optString("code"),
                reward = json.optInt("reward", 0),
                account = parseAccount(accountJson)
            )
        }
    }

    suspend fun createGiftCode(
        baseUrl: String,
        token: String,
        amount: Int
    ): Result<ServerGiftResponse> = withContext(Dispatchers.IO) {
        val body = JSONObject().apply { put("amount", amount) }
        postJson(baseUrl, "/api/account/gift", body, bearerToken = token).mapCatching { json ->
            val giftJson = json.optJSONObject("gift")
                ?: throw IllegalStateException("Data kode gift dari server tidak lengkap.")
            val accountJson = json.optJSONObject("account")
                ?: throw IllegalStateException("Data akun dari server tidak lengkap.")
            ServerGiftResponse(
                code = giftJson.optString("code"),
                amount = giftJson.optInt("amount", amount),
                expiresAt = giftJson.optLong("expiresAt", System.currentTimeMillis()),
                account = parseAccount(accountJson)
            )
        }
    }

    suspend fun spendOrUnlockItem(
        baseUrl: String,
        token: String,
        amount: Int,
        itemKey: String?,
        actionLabel: String
    ): Result<ServerSpendResponse> = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("amount", amount)
            if (!itemKey.isNullOrBlank()) put("itemKey", itemKey)
            put("actionLabel", actionLabel)
        }
        postJson(baseUrl, "/api/account/spend", body, bearerToken = token).mapCatching { json ->
            val accountJson = json.optJSONObject("account")
                ?: throw IllegalStateException("Data akun dari server tidak lengkap.")
            ServerSpendResponse(
                freeForVip = json.optBoolean("freeForVip", false),
                costPaid = json.optInt("costPaid", amount),
                balance = json.optInt("balance", 0),
                unlimited = json.optBoolean("unlimited", false),
                account = parseAccount(accountJson)
            )
        }
    }

    suspend fun claimMission(
        baseUrl: String,
        token: String,
        missionType: String
    ): Result<ServerMissionResponse> = withContext(Dispatchers.IO) {
        val body = JSONObject().apply { put("missionType", missionType) }
        postJson(baseUrl, "/api/account/mission", body, bearerToken = token).mapCatching { json ->
            val accountJson = json.optJSONObject("account")
                ?: throw IllegalStateException("Data akun dari server tidak lengkap.")
            ServerMissionResponse(
                reward = json.optInt("reward", 0),
                account = parseAccount(accountJson)
            )
        }
    }

    private fun resolveValidatedUrl(baseUrl: String, path: String): String {
        val cleanBase = baseUrl.trim().trimEnd('/')
        if (cleanBase.isEmpty()) {
            throw IllegalArgumentException("URL server akun belum diatur.")
        }
        val uri = URI(cleanBase)
        val scheme = uri.scheme?.lowercase().orEmpty()
        val host = uri.host?.lowercase().orEmpty()
        val isLocalLoopback = host == "10.0.2.2" || host == "127.0.0.1" || host == "localhost"
        if (scheme != "https" && !(scheme == "http" && isLocalLoopback)) {
            throw IllegalArgumentException("URL server harus memakai HTTPS (kecuali localhost / 10.0.2.2).")
        }
        return "$cleanBase$path"
    }

    private fun getJson(
        baseUrl: String,
        path: String,
        bearerToken: String?
    ): Result<JSONObject> = runCatching {
        val fullUrl = resolveValidatedUrl(baseUrl, path)
        val reqBuilder = Request.Builder().url(fullUrl).get()
        if (!bearerToken.isNullOrBlank()) {
            reqBuilder.header("Authorization", "Bearer ${bearerToken.trim()}")
        }
        executeRequest(reqBuilder.build(), baseUrl)
    }

    private fun postJson(
        baseUrl: String,
        path: String,
        body: JSONObject,
        bearerToken: String?
    ): Result<JSONObject> = runCatching {
        val fullUrl = resolveValidatedUrl(baseUrl, path)
        val reqBuilder = Request.Builder()
            .url(fullUrl)
            .post(body.toString().toRequestBody(jsonMediaType))
        if (!bearerToken.isNullOrBlank()) {
            reqBuilder.header("Authorization", "Bearer ${bearerToken.trim()}")
        }
        executeRequest(reqBuilder.build(), baseUrl)
    }

    private fun executeRequest(request: Request, baseUrl: String): JSONObject {
        val response = try {
            client.newCall(request).execute()
        } catch (e: IOException) {
            throw BackendApiException(
                statusCode = 0,
                code = "NETWORK_ERROR",
                message = "Tidak dapat terhubung ke server akun ($baseUrl). Periksa URL server atau koneksi internet."
            )
        }

        return response.use { resp ->
            val raw = resp.body?.string().orEmpty().trim()
            if (resp.code in 300..399) {
                throw BackendApiException(
                    statusCode = resp.code,
                    code = "REDIRECT_ERROR",
                    message = "Server dialihkan (HTTP ${resp.code}). Pastikan URL backend mengarah langsung ke API Node.js, bukan web proxy."
                )
            }

            if (raw.startsWith("<") || (!raw.startsWith("{") && !raw.startsWith("["))) {
                throw BackendApiException(
                    statusCode = resp.code,
                    code = "INVALID_RESPONSE_FORMAT",
                    message = "Server mengembalikan format non-JSON (HTTP ${resp.code}). Periksa apakah URL backend di Pengaturan sudah tepat."
                )
            }

            val parsed = runCatching { JSONObject(raw) }.getOrNull()
                ?: throw BackendApiException(
                    statusCode = resp.code,
                    code = "MALFORMED_JSON",
                    message = "Respon server tidak dapat dibaca sebagai format JSON."
                )

            val isOk = parsed.optBoolean("ok", resp.isSuccessful)
            if (!resp.isSuccessful || !isOk) {
                val errCode = parsed.optString("code").ifBlank { "HTTP_${resp.code}" }
                val errMsg = parsed.optString("error").ifBlank {
                    "Permintaan server gagal (HTTP ${resp.code})."
                }
                throw BackendApiException(resp.code, errCode, errMsg)
            }
            parsed
        }
    }

    private fun parseAccount(json: JSONObject): ServerAccountSnapshot {
        val ownedSet = mutableSetOf<String>()
        val ownedArr = json.optJSONArray("ownedItems")
        if (ownedArr != null) {
            for (i in 0 until ownedArr.length()) {
                val v = ownedArr.optString(i).trim()
                if (v.isNotEmpty()) ownedSet.add(v)
            }
        }

        val redeemedSet = mutableSetOf<String>()
        val redeemedArr = json.optJSONArray("redeemedCodes")
        if (redeemedArr != null) {
            for (i in 0 until redeemedArr.length()) {
                val v = redeemedArr.optString(i).trim()
                if (v.isNotEmpty()) redeemedSet.add(v)
            }
        }

        val historyArr = json.optJSONArray("history") ?: JSONArray()
        val historyList = parseHistoryArray(historyArr)

        val missionsJson = json.optJSONObject("dailyMissions") ?: JSONObject()
        val missions = ServerDailyMissions(
            dateKey = missionsJson.optString("dateKey"),
            loginClaimed = missionsJson.optBoolean("loginClaimed", false),
            chatClaimed = missionsJson.optBoolean("chatClaimed", false),
            exportClaimed = missionsJson.optBoolean("exportClaimed", false)
        )

        return ServerAccountSnapshot(
            accountId = json.optString("accountId").trim(),
            username = json.optString("username").trim().takeIf { it.isNotEmpty() },
            email = json.optString("email").trim().takeIf { it.isNotEmpty() },
            displayName = json.optString("displayName").trim().takeIf { it.isNotEmpty() },
            photoUrl = json.optString("photoUrl").trim().takeIf { it.isNotEmpty() },
            authProvider = json.optString("authProvider").trim().ifBlank { "local" },
            balance = json.optInt("balance", 0).coerceAtLeast(0),
            vipOwner = json.optBoolean("vipOwner", false),
            unlimitedDiamonds = json.optBoolean("unlimitedDiamonds", false),
            featuresUnlocked = json.optBoolean("featuresUnlocked", false),
            adultModePurchased = json.optBoolean("adultModePurchased", false),
            adultModeExpiresAtMillis = json.optLong("adultModeExpiresAtMillis", 0L),
            ownedItems = ownedSet,
            redeemedCodes = redeemedSet,
            history = historyList,
            dailyMissions = missions,
            rawHistoryJson = historyArr.toString()
        )
    }

    companion object {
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
