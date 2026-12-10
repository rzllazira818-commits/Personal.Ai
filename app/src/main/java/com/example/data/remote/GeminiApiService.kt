package com.example.data.remote

import com.example.data.preferences.AppSettings
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Url

interface GeminiRetrofitApi {
    @POST
    suspend fun generateContent(
        @Url fullUrl: String,
        @Header("x-goog-api-key") apiKey: String,
        @Body request: GeminiGenerateRequest
    ): Response<GeminiGenerateResponse>
}

class GeminiApiService {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
                redactHeader("x-goog-api-key")
            }
        )
        .build()

    private val api: GeminiRetrofitApi = Retrofit.Builder()
        .baseUrl("https://generativelanguage.googleapis.com/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(GeminiRetrofitApi::class.java)

    suspend fun sendConversation(
        apiKey: String,
        model: String,
        systemPrompt: String,
        messages: List<Pair<String, String>>,
        temperature: Float
    ): Result<String> {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isBlank()) {
            return Result.failure(
                IllegalStateException("Gemini API Key belum diatur. Buka Pengaturan untuk memasukkan API Key Anda.")
            )
        }

        // Merge consecutive turns with the same role to satisfy Gemini turn ordering
        val normalizedContents = mutableListOf<GeminiContent>()
        for ((role, text) in messages) {
            val cleanText = text.trim()
            if (cleanText.isEmpty()) continue
            val normalizedRole = if (role == "model") "model" else "user"
            val last = normalizedContents.lastOrNull()
            if (last != null && last.role == normalizedRole) {
                val combined = last.parts.first().text + "\n\n" + cleanText
                normalizedContents[normalizedContents.lastIndex] = GeminiContent(
                    role = normalizedRole,
                    parts = listOf(GeminiPart(combined))
                )
            } else {
                normalizedContents.add(
                    GeminiContent(
                        role = normalizedRole,
                        parts = listOf(GeminiPart(cleanText))
                    )
                )
            }
        }

        if (normalizedContents.isEmpty()) {
            return Result.failure(IllegalArgumentException("Pesan tidak boleh kosong."))
        }

        val systemInstruction = systemPrompt.trim().takeIf { it.isNotEmpty() }?.let {
            GeminiContent(role = null, parts = listOf(GeminiPart(it)))
        }

        val request = GeminiGenerateRequest(
            systemInstruction = systemInstruction,
            contents = normalizedContents,
            generationConfig = GeminiGenerationConfig(temperature = temperature)
        )

        val cleanModel = model.trim()
            .removePrefix("models/")
            .ifEmpty { AppSettings.DEFAULT_MODEL }
        val endpointUrl =
            "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent"

        return try {
            val response = api.generateContent(
                fullUrl = endpointUrl,
                apiKey = trimmedKey,
                request = request
            )
            if (response.isSuccessful) {
                val body = response.body()
                val replyText = body?.candidates
                    ?.firstOrNull()
                    ?.content
                    ?.parts
                    ?.joinToString("") { it.text }
                    ?.trim()
                if (!replyText.isNullOrEmpty()) {
                    Result.success(replyText)
                } else {
                    val finishReason = body?.candidates?.firstOrNull()?.finishReason
                    Result.failure(
                        IllegalStateException(
                            if (finishReason == "SAFETY") {
                                "Balasan diblokir oleh filter keamanan Gemini (finishReason: SAFETY)."
                            } else {
                                "Gemini tidak mengembalikan teks balasan (finishReason: ${finishReason ?: "UNKNOWN"})."
                            }
                        )
                    )
                }
            } else {
                val rawErrorBody = response.errorBody()?.string()?.trim().orEmpty()
                val parsedError = rawErrorBody.takeIf { it.isNotEmpty() }?.let {
                    runCatching {
                        moshi.adapter(GeminiGenerateResponse::class.java).fromJson(it)
                    }.getOrNull()
                }
                val serverMessage = parsedError?.error?.message?.trim()
                val serverStatus = parsedError?.error?.status?.trim()
                val detail = when {
                    !serverMessage.isNullOrBlank() && !serverStatus.isNullOrBlank() ->
                        "[$serverStatus] $serverMessage"
                    !serverMessage.isNullOrBlank() -> serverMessage
                    rawErrorBody.isNotBlank() -> rawErrorBody
                    else -> "Gagal menghubungi Gemini API."
                }
                Result.failure(
                    IllegalStateException("HTTP ${response.code()} ($cleanModel): $detail")
                )
            }
        } catch (e: Exception) {
            val message = when {
                e.message?.contains("Unable to resolve host", ignoreCase = true) == true ->
                    "Tidak dapat terhubung ke internet. Periksa koneksi jaringan Anda."
                e.message?.contains("timeout", ignoreCase = true) == true ->
                    "Koneksi ke Gemini timeout. Silakan coba kirim ulang."
                else -> e.localizedMessage ?: "Terjadi kesalahan jaringan."
            }
            Result.failure(IllegalStateException(message, e))
        }
    }

    suspend fun verifyApiKey(apiKey: String, model: String): Result<String> {
        return sendConversation(
            apiKey = apiKey,
            model = model,
            systemPrompt = "Jawab sangat singkat dalam satu kalimat: Halo, koneksi berhasil.",
            messages = listOf("user" to "Halo"),
            temperature = 0.2f
        )
    }
}
