package com.example.data.remote

import com.example.data.local.VoicePreset
import com.example.data.preferences.AppSettings
import com.example.data.preferences.ReplyStyle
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

    @POST
    suspend fun predictImage(
        @Url fullUrl: String,
        @Header("x-goog-api-key") apiKey: String,
        @Body request: ImagenPredictRequest
    ): Response<ImagenPredictResponse>
}

class GeminiApiService {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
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
        temperature: Float,
        replyStyle: ReplyStyle = ReplyStyle.SHORT,
        voicePreset: VoicePreset = VoicePreset.MANJA_LEMBUT,
        voiceStyleDescription: String = "",
        adultModeEnabled: Boolean = false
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
                val combined = (last.parts.firstOrNull()?.text.orEmpty()) + "\n\n" + cleanText
                normalizedContents[normalizedContents.lastIndex] = GeminiContent(
                    role = normalizedRole,
                    parts = listOf(GeminiPart(text = combined))
                )
            } else {
                normalizedContents.add(
                    GeminiContent(
                        role = normalizedRole,
                        parts = listOf(GeminiPart(text = cleanText))
                    )
                )
            }
        }

        if (normalizedContents.isEmpty()) {
            return Result.failure(IllegalArgumentException("Pesan tidak boleh kosong."))
        }

        val combinedSystemInstruction = buildStrictSystemInstruction(
            characterPrompt = systemPrompt,
            replyStyle = replyStyle,
            voicePreset = voicePreset,
            voiceStyleDescription = voiceStyleDescription,
            adultModeEnabled = adultModeEnabled
        )

        val request = GeminiGenerateRequest(
            systemInstruction = GeminiContent(
                role = null,
                parts = listOf(GeminiPart(text = combinedSystemInstruction))
            ),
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
                    ?.mapNotNull { it.text }
                    ?.joinToString("")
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
                Result.failure(IllegalStateException(buildServerErrorMessage(response, cleanModel)))
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapNetworkException(e), e))
        }
    }

    suspend fun generatePortraitImage(
        apiKey: String,
        description: String,
        styleLabel: String
    ): Result<String> {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isBlank()) {
            return Result.failure(
                IllegalStateException("Gemini API Key belum diatur. Buka Pengaturan untuk generate gambar AI.")
            )
        }
        val cleanDescription = description.trim()
        if (cleanDescription.isEmpty()) {
            return Result.failure(
                IllegalArgumentException("Deskripsi tampilan karakter tidak boleh kosong.")
            )
        }

        val styleDirective = when (styleLabel) {
            "Anime Ilustrasi" -> "high quality modern anime character illustration, crisp cel shading, expressive eyes"
            "Semi-Realistis" -> "semi-realistic digital painting portrait, detailed skin and hair lighting, artstation quality"
            "Fotorealistik" -> "photorealistic cinematic portrait photography, shallow depth of field, 85mm lens"
            else -> styleLabel
        }

        val prompt =
            "Vertical 3:4 character portrait, $styleDirective. Subject: $cleanDescription. " +
                "Atmospheric dark-mode moody studio background, high contrast rim lighting, centered upper body and face, no text, no watermark."

        val nativeImageModels = listOf(
            "gemini-3.1-flash-image-preview",
            "gemini-2.5-flash-image"
        )

        var lastError: Throwable? = null
        for (imageModel in nativeImageModels) {
            val endpoint =
                "https://generativelanguage.googleapis.com/v1beta/models/$imageModel:generateContent"
            val req = GeminiGenerateRequest(
                contents = listOf(
                    GeminiContent(
                        role = "user",
                        parts = listOf(GeminiPart(text = prompt))
                    )
                ),
                generationConfig = GeminiGenerationConfig(
                    responseModalities = listOf("TEXT", "IMAGE"),
                    imageConfig = GeminiImageConfig(aspectRatio = "3:4")
                )
            )

            try {
                val response = api.generateContent(
                    fullUrl = endpoint,
                    apiKey = trimmedKey,
                    request = req
                )
                if (response.isSuccessful) {
                    val base64 = response.body()?.candidates
                        ?.firstOrNull()
                        ?.content
                        ?.parts
                        ?.firstNotNullOfOrNull { it.inlineData?.data }
                    if (!base64.isNullOrBlank()) {
                        return Result.success(base64)
                    } else {
                        lastError = IllegalStateException("Model $imageModel tidak menghasilkan data gambar.")
                    }
                } else {
                    lastError = IllegalStateException(buildServerErrorMessage(response, imageModel))
                    if (response.code() in listOf(401, 403)) {
                        return Result.failure(lastError)
                    }
                }
            } catch (e: Exception) {
                lastError = IllegalStateException(mapNetworkException(e), e)
            }
        }

        // Fallback to Imagen 3 predict endpoint
        val imagenModel = "imagen-3.0-generate-002"
        val imagenUrl =
            "https://generativelanguage.googleapis.com/v1beta/models/$imagenModel:predict"
        try {
            val imagenResponse = api.predictImage(
                fullUrl = imagenUrl,
                apiKey = trimmedKey,
                request = ImagenPredictRequest(
                    instances = listOf(ImagenInstance(prompt = prompt)),
                    parameters = ImagenParameters(sampleCount = 1, aspectRatio = "3:4")
                )
            )
            if (imagenResponse.isSuccessful) {
                val base64 = imagenResponse.body()?.predictions
                    ?.firstOrNull()
                    ?.bytesBase64Encoded
                if (!base64.isNullOrBlank()) {
                    return Result.success(base64)
                }
            } else {
                val rawErr = imagenResponse.errorBody()?.string()?.trim().orEmpty()
                lastError = IllegalStateException(
                    "HTTP ${imagenResponse.code()} ($imagenModel): ${rawErr.ifBlank { "Gagal generate gambar." }}"
                )
            }
        } catch (e: Exception) {
            lastError = IllegalStateException(mapNetworkException(e), e)
        }

        return Result.failure(
            lastError ?: IllegalStateException("Gagal membuat gambar karakter.")
        )
    }

    suspend fun verifyApiKey(apiKey: String, model: String): Result<String> {
        return sendConversation(
            apiKey = apiKey,
            model = model,
            systemPrompt = "Jawab sangat singkat dalam satu kalimat: Halo, koneksi berhasil.",
            messages = listOf("user" to "Halo"),
            temperature = 0.2f,
            replyStyle = ReplyStyle.SHORT
        )
    }

    private fun buildStrictSystemInstruction(
        characterPrompt: String,
        replyStyle: ReplyStyle,
        voicePreset: VoicePreset = VoicePreset.MANJA_LEMBUT,
        voiceStyleDescription: String = "",
        adultModeEnabled: Boolean = false
    ): String {
        val lengthDirective = when (replyStyle) {
            ReplyStyle.SHORT ->
                "GAYA BALASAN (SINGKAT / CHAT SANTAI): Balas sangat ringkas dan natural seperti pesan chat WhatsApp. " +
                    "Batasi HANYA 1–2 kalimat dialog lisan yang hidup dan paling banyak 1 aksi pendek. Jangan bertele-tele."
            ReplyStyle.MEDIUM ->
                "GAYA BALASAN (SEDANG): Balas dengan 2–4 kalimat dialog yang ekspresif, disertai 1–2 aksi singkat."
            ReplyStyle.LONG ->
                "GAYA BALASAN (PANJANG / ROLEPLAY): Balas secara mendalam dan imersif dengan dialog serta deskripsi adegan roleplay yang kaya."
        }

        val cleanVoiceStyle = voiceStyleDescription.trim()
        val voiceDirective = buildString {
            append("KARAKTER SUARA & INTONASI (${voicePreset.label}): ${voicePreset.promptDirective}")
            if (cleanVoiceStyle.isNotEmpty()) {
                append(" Detail gaya bicara karakter: $cleanVoiceStyle")
            }
        }

        val maturityDirective = if (adultModeEnabled) {
            "MODE DEWASA (18+) AKTIF: Pengguna telah terverifikasi 18+. Kamu boleh merespons tema romansa dewasa, kedewasaan emosional, dan drama roleplay secara dewasa dan intens namun tetap sesuai karakter."
        } else {
            "MODE AMAN: Jaga percakapan tetap sopan, hangat, dan ramah."
        }

        val formatRules = """
            |ATURAN FORMAT WAJIB (PATUHI 100%):
            |1. Setiap tindakan, gerakan tubuh, atau ekspresi wajah WAJIB ditulis di dalam tanda bintang tunggal *seperti ini*.
            |2. DILARANG KERAS memakai tanda kurung (...) atau tanda kurung siku [...] untuk menulis aksi, ekspresi, atau narasi.
            |3. Jangan menulis narasi panjang di luar aturan panjang balasan.
            |4. $lengthDirective
            |5. $voiceDirective
            |6. $maturityDirective
        """.trimMargin()

        val cleanPersona = characterPrompt.trim()
        return if (cleanPersona.isNotEmpty()) {
            "$cleanPersona\n\n$formatRules"
        } else {
            formatRules
        }
    }

    private fun buildServerErrorMessage(
        response: Response<GeminiGenerateResponse>,
        modelName: String
    ): String {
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
        return "HTTP ${response.code()} ($modelName): $detail"
    }

    private fun mapNetworkException(e: Exception): String {
        return when {
            e.message?.contains("Unable to resolve host", ignoreCase = true) == true ->
                "Tidak dapat terhubung ke internet. Periksa koneksi jaringan Anda."
            e.message?.contains("timeout", ignoreCase = true) == true ->
                "Koneksi ke Gemini timeout. Silakan coba kirim ulang."
            else -> e.localizedMessage ?: "Terjadi kesalahan jaringan."
        }
    }
}
