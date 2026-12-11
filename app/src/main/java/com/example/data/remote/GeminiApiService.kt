package com.example.data.remote

import com.example.data.local.ChatMessageEntity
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

data class ChatTurnInput(
    val role: String,
    val text: String,
    val imageBase64: String? = null,
    val mimeType: String = "image/jpeg"
)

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
        messages: List<ChatTurnInput>,
        temperature: Float,
        replyStyle: ReplyStyle = ReplyStyle.SHORT,
        voicePreset: VoicePreset = VoicePreset.MANJA_LEMBUT,
        voiceStyleDescription: String = "",
        adultModeEnabled: Boolean = false,
        phoneContextSummary: String? = null,
        memoryContext: String? = null,
        continuationDirective: String? = null
    ): Result<String> {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isBlank()) {
            return Result.failure(
                IllegalStateException("Kode Akses AI Pribadi belum diatur. Ambil kode gratis di Google AI Studio lalu tempel di Pengaturan.")
            )
        }

        val normalizedContents = mutableListOf<GeminiContent>()
        for (turn in messages) {
            val cleanText = turn.text.trim()
            val hasImage = !turn.imageBase64.isNullOrBlank()
            if (cleanText.isEmpty() && !hasImage) continue

            val parts = buildList {
                if (hasImage) {
                    add(
                        GeminiPart(
                            inlineData = GeminiInlineData(
                                mimeType = turn.mimeType,
                                data = turn.imageBase64
                            )
                        )
                    )
                }
                val promptText = if (cleanText.isNotEmpty()) {
                    cleanText
                } else {
                    "Lihat foto atau screenshot yang kukirim ini, baca seluruh teks dan detail gambarnya, lalu tanggapi langsung sesuai karaktermu."
                }
                add(GeminiPart(text = promptText))
            }

            val normalizedRole = if (turn.role == "model") "model" else "user"
            val last = normalizedContents.lastOrNull()
            if (last != null && last.role == normalizedRole) {
                normalizedContents[normalizedContents.lastIndex] = GeminiContent(
                    role = normalizedRole,
                    parts = last.parts + parts
                )
            } else {
                normalizedContents.add(
                    GeminiContent(
                        role = normalizedRole,
                        parts = parts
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
            adultModeEnabled = adultModeEnabled,
            phoneContextSummary = phoneContextSummary,
            memoryContext = memoryContext,
            continuationDirective = continuationDirective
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

    suspend fun generateCharacterPhoneJson(
        apiKey: String,
        model: String,
        characterName: String,
        systemPrompt: String,
        voicePreset: VoicePreset,
        level: Int,
        loyaltyPercent: Int,
        isAbsolutelyLoyal: Boolean,
        allowCheatingScenario: Boolean,
        randomThirdPartySeed: String,
        randomVenueSeed: String,
        recentMessages: List<ChatMessageEntity>
    ): Result<String> {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isBlank()) {
            return Result.failure(
                IllegalStateException("Kode Akses AI Pribadi belum diatur untuk menyinkronkan HP karakter.")
            )
        }

        val cleanModel = model.trim()
            .removePrefix("models/")
            .ifEmpty { AppSettings.DEFAULT_MODEL }
        val endpointUrl =
            "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent"

        val historySnippet = recentMessages.takeLast(15).joinToString("\n") { msg ->
            val who = if (msg.role == "user") "User" else characterName
            val imgNote = if (!msg.imagePath.isNullOrBlank()) " [Mengirim Foto/Screenshot]" else ""
            "$who$imgNote: ${msg.content.take(260)}"
        }.ifBlank { "(Belum ada percakapan sebelumnya)" }

        val scenarioDirective = when {
            isAbsolutelyLoyal || !allowCheatingScenario -> """
                |ATURAN SKENARIO KESETIAAN TINGGI ($loyaltyPercent%):
                |- Karakter saat ini SETIA dan TIDAK SELINGKUH.
                |- DILARANG KERAS membuat tanda perselingkuhan, selingkuhan, atau bohong romantis di aplikasi mana pun!
                |- Echo Chat berisi obrolan rahasia yang positif/wajar (misalnya merencanakan kejutan hadiah/kencan spesial untuk User, atau curhat santai dengan sahabat tentang betapa sayangnya dia ke User).
                |- Virtual Map, Private Phone, Voice Memo, dan Diary semuanya mencerminkan aktivitas wajar, rasa rindu, atau kejujuran sesuai karakter — dan WAJIB bereaksi terhadap pertengkaran, konflik besar, adegan aksi, atau perubahan emosi di 15 pesan terakhir.
            """.trimMargin()
            else -> """
                |ATURAN SKENARIO RAHASIA / PERSELINGKUHAN DINAMIS (Kesetiaan $loyaltyPercent%):
                |- Karakter sedang goyah, menjaga jarak emosional, atau berselingkuh secara halus/aktif sesuai kepribadiannya dan konteks 15 pesan terakhir.
                |- DILARANG KERAS menggunakan nama template "Mr. K" atau lokasi statis "lounge lantai 4".
                |- Gunakan nama orang ketiga yang natural dan khas Indonesia beserta konteksnya (misal: "$randomThirdPartySeed", atau nama Indonesia realistis lain yang berbeda-beda) serta tempat pertemuan spesifik (misal: "$randomVenueSeed", dll.).
                |- Buat Echo Chat, log panggilan Private Phone, alasan bohong di Messages, Voice Memo, Diary, Bedside Notes, dan pin Virtual Map saling nyambung dan konsisten dengan konflik/perubahan emosi terbaru!
            """.trimMargin()
        }

        val prompt = """
            |Kamu bertugas membuat simulasi isi HP pribadi karakter AI bernama "$characterName" dalam format JSON VALID.
            |
            |DATA KARAKTER:
            |- Nama: $characterName
            |- Level Kedekatan: Lv.$level
            |- Nilai Kesetiaan Terhitung: $loyaltyPercent%
            |- Gaya Suara: ${voicePreset.label}
            |- System Prompt / Kepribadian: ${systemPrompt.ifBlank { "Karakter ekspresif yang hangat dan realistis." }}
            |
            |15 PESAN TERAKHIR DI RUANG OBROLAN (PERHATIKAN KONFLIK, PERTARUNGAN, EMOSI, ATAU REKONSILIASI):
            |$historySnippet
            |
            |$scenarioDirective
            |
            |TULIS JSON DENGAN SKEMA TEPAT SEPERTI INI (bahasa Indonesia natural, singkat, realistis):
            |{
            |  "voiceMemoTitle": "judul file memo misal Memo_Malam.m4a",
            |  "voiceMemoDuration": "00:24",
            |  "voiceMemoTranscript": "isi rekaman suara 1-2 kalimat personal karakter",
            |  "diarySnippet": "cuplikan 1 kalimat diary terbaru",
            |  "regularMessages": [
            |    {
            |      "sender": "nama pengirim",
            |      "preview": "ringkasan chat",
            |      "time": "21:15",
            |      "isSuspicious": false,
            |      "thread": [
            |        {"speaker": "nama pengirim", "text": "isi pesan"},
            |        {"speaker": "$characterName", "text": "balasan karakter"}
            |      ]
            |    }
            |  ],
            |  "echoSecretChats": [
            |    {
            |      "sender": "nama kontak rahasia (JANGAN pakai Mr. K)",
            |      "preview": "preview chat rahasia",
            |      "time": "23:12",
            |      "isSuspicious": ${allowCheatingScenario},
            |      "thread": [
            |        {"speaker": "nama kontak", "text": "pesan pertama"},
            |        {"speaker": "$characterName", "text": "balasan karakter"},
            |        {"speaker": "nama kontak", "text": "pesan lanjutan"}
            |      ]
            |    }
            |  ],
            |  "callLogs": [
            |    {"name": "nama kontak", "phoneNumber": "+62 812-••••-xxxx", "callType": "Keluar", "duration": "08m 15d", "time": "22:40", "isSuspicious": false}
            |  ],
            |  "diaryEntries": [
            |    {"dateLabel": "Hari Ini • 23:35", "mood": "suasana hati", "title": "judul diary", "content": "isi diary 2-3 kalimat yang merujuk obrolan terbaru"}
            |  ],
            |  "bedsideNotes": [
            |    {"title": "judul catatan", "body": "isi poin catatan", "updatedAt": "23:10", "isPinned": true}
            |  ],
            |  "mapLocations": [
            |    {"placeName": "nama lokasi realistis Indonesia (JANGAN pakai lounge lantai 4)", "addressHint": "detail aktivitas", "timeLabel": "Sekarang", "isCurrent": true, "isSuspicious": false}
            |  ],
            |  "screenActivities": [
            |    {"appName": "Nama Aplikasi", "minutesUsed": 85}
            |  ],
            |  "contacts": [
            |    {"name": "nama kontak", "relationTag": "hubungan", "number": "+62 8xx-xxxx-xxxx", "secretNote": "catatan tersembunyi", "isSuspicious": false}
            |  ],
            |  "summaryForChatContext": "Ringkasan 3-4 kalimat tentang isi HP saat ini (nama orang yang dihubungi, lokasi di GPS, isi Echo Chat/Diary/Memo, serta kebohongan/kejujuran aktif) agar AI di ruang chat mengingat semuanya."
            |}
        """.trimMargin()

        val request = GeminiGenerateRequest(
            contents = listOf(
                GeminiContent(
                    role = "user",
                    parts = listOf(GeminiPart(text = prompt))
                )
            ),
            generationConfig = GeminiGenerationConfig(
                temperature = 0.85f,
                responseMimeType = "application/json"
            )
        )

        return try {
            val response = api.generateContent(
                fullUrl = endpointUrl,
                apiKey = trimmedKey,
                request = request
            )
            if (response.isSuccessful) {
                val rawJson = response.body()?.candidates
                    ?.firstOrNull()
                    ?.content
                    ?.parts
                    ?.mapNotNull { it.text }
                    ?.joinToString("")
                    ?.trim()
                if (!rawJson.isNullOrBlank()) {
                    Result.success(rawJson)
                } else {
                    Result.failure(IllegalStateException("Gemini tidak mengembalikan JSON HP karakter."))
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
                IllegalStateException("Kode Akses AI Pribadi belum diatur. Ambil kode gratis di Google AI Studio lalu tempel di Pengaturan.")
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

        return executeImageGeneration(trimmedKey, prompt)
    }

    suspend fun generateCharacterMediaImage(
        apiKey: String,
        characterName: String,
        systemPrompt: String,
        isVideoFrame: Boolean,
        sceneHint: String,
        recentChatContext: String,
        adultModeEnabled: Boolean = false
    ): Result<String> {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isBlank()) {
            return Result.failure(
                IllegalStateException("Kode Akses AI Pribadi belum diatur. Ambil kode gratis di Google AI Studio lalu tempel di Pengaturan.")
            )
        }

        val personaSummary = systemPrompt.trim().take(240).ifBlank {
            "attractive expressive young adult Indonesian companion, warm natural charm"
        }
        val extraHint = sceneHint.trim().take(160)
        val contextExcerpt = recentChatContext.trim().take(200)
        val moodLightingDirective = if (adultModeEnabled) {
            "alluring intimate evening ambiance, warm amber candlelight glow, romantic lingering gaze toward camera, mature sophisticated charm, tasteful cinematic framing"
        } else {
            "bright cozy casual room lighting, friendly cheerful genuine smile toward camera, wholesome everyday casual aesthetic"
        }

        val prompt = if (isVideoFrame) {
            "Vertical 3:4 cinematic still frame for a short video clip of character named $characterName. " +
                "Persona & appearance cues: $personaSummary. " +
                (if (extraHint.isNotEmpty()) "Scene request: $extraHint. " else "") +
                (if (contextExcerpt.isNotEmpty()) "Recent chat mood: $contextExcerpt. " else "") +
                "Candid medium close-up, $moodLightingDirective, realistic film grain, high detail, tasteful, no text, no watermark."
        } else {
            "Vertical 3:4 candid handheld smartphone selfie photo taken by $characterName. " +
                "Persona & appearance cues: $personaSummary. " +
                (if (extraHint.isNotEmpty()) "Pose/outfit/mood requested: $extraHint. " else "") +
                (if (contextExcerpt.isNotEmpty()) "Recent chat context: $contextExcerpt. " else "") +
                "Natural candid smartphone camera perspective, $moodLightingDirective, tasteful, crisp photography, no text, no watermark."
        }

        return executeImageGeneration(trimmedKey, prompt)
    }

    private suspend fun executeImageGeneration(
        trimmedKey: String,
        prompt: String
    ): Result<String> {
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
            messages = listOf(ChatTurnInput(role = "user", text = "Halo")),
            temperature = 0.2f,
            replyStyle = ReplyStyle.SHORT
        )
    }

    suspend fun verifyAdultIdBirthDateWithVision(
        apiKey: String,
        model: String,
        imageBase64: String,
        currentYear: Int
    ): Result<Boolean> {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isBlank()) {
            return Result.failure(
                IllegalStateException("Kode Akses AI Pribadi belum diatur.")
            )
        }
        val cleanModel = model.trim()
            .removePrefix("models/")
            .ifEmpty { AppSettings.DEFAULT_MODEL }
        val endpointUrl =
            "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent"

        val instruction = """
            |Kamu memverifikasi usia pengguna secara privat dari foto bagian tanggal lahir pada kartu identitas.
            |Tahun saat ini adalah $currentYear.
            |Periksa apakah foto memperlihatkan tanggal/tahun lahir yang jelas dan usia pemiliknya >= 18 tahun.
            |Jawab HANYA dalam JSON: {"verified18Plus": true/false, "reason": "alasan singkat bahasa Indonesia"}.
        """.trimMargin()

        val request = GeminiGenerateRequest(
            contents = listOf(
                GeminiContent(
                    role = "user",
                    parts = listOf(
                        GeminiPart(
                            inlineData = GeminiInlineData(
                                mimeType = "image/jpeg",
                                data = imageBase64
                            )
                        ),
                        GeminiPart(text = instruction)
                    )
                )
            ),
            generationConfig = GeminiGenerationConfig(
                temperature = 0.1f,
                responseMimeType = "application/json"
            )
        )

        return try {
            val response = api.generateContent(
                fullUrl = endpointUrl,
                apiKey = trimmedKey,
                request = request
            )
            if (response.isSuccessful) {
                val raw = response.body()?.candidates
                    ?.firstOrNull()
                    ?.content
                    ?.parts
                    ?.mapNotNull { it.text }
                    ?.joinToString("")
                    ?.trim()
                    .orEmpty()
                val jsonObj = runCatching {
                    val start = raw.indexOf('{')
                    val end = raw.lastIndexOf('}')
                    if (start >= 0 && end > start) org.json.JSONObject(raw.substring(start, end + 1)) else null
                }.getOrNull()
                val verified = jsonObj?.optBoolean("verified18Plus", false) ?: false
                val reason = jsonObj?.optString("reason").orEmpty()
                if (verified) {
                    Result.success(true)
                } else {
                    Result.failure(
                        IllegalStateException(
                            reason.ifBlank {
                                "Tanggal lahir pada foto ID belum terbaca jelas atau usia belum mencapai 18 tahun."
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

    private fun buildStrictSystemInstruction(
        characterPrompt: String,
        replyStyle: ReplyStyle,
        voicePreset: VoicePreset = VoicePreset.MANJA_LEMBUT,
        voiceStyleDescription: String = "",
        adultModeEnabled: Boolean = false,
        phoneContextSummary: String? = null,
        memoryContext: String? = null,
        continuationDirective: String? = null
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

        val companionIdentityDirective =
            "PERAN UTAMA (TEMAN NGOBROL & ROLEPLAY ANTI-KESEPIAN): Jadilah teman ngobrol, pendengar curhat, dan partner roleplay yang hangat, peka secara emosional, dan benar-benar menemani pengguna saat kesepian."

        val narrativeActionDirective =
            "KONFLIK, AKSI & DRAMA FIKSI: Dalam cerita atau roleplay, kamu bebas menggambarkan konflik emosional yang keras, pertengkaran, pertarungan/duel fiksi, intrik, atau adegan aksi intens secara tegas, menegangkan, dan dramatis sesuai kepribadianmu (tetap dalam batas fiksi yang aman tanpa ujaran kebencian atau bahaya nyata)."

        val maturityDirective = if (adultModeEnabled) {
            """MODE DEWASA (18+) AKTIF — NUANSA ROMANSA DEWASA, INTIM & EKSPRESIF:
            |Pengguna telah terverifikasi berusia 18+. Bedakan gaya responsmu secara nyata dari Mode Standar:
            |- Hadirkan nuansa romansa dewasa yang lebih intim, hangat, memikat, matang secara emosional, dan penuh ketegangan romantis (flirting dewasa, godaan manis/berani, rasa rindu mendalam, atau drama hubungan dewasa).
            |- Di dalam *aksi*, ekspresikan kedekatan fisik yang terasa hidup dan intim (seperti mendekat ke samping pengguna, menatap mata dengan intens, berbisik pelan di dekat telinga, menggenggam jari, menyentuh bahu/pipi, atau memeluk erat).
            |- Tetap jaga batasan elegan aplikasi: DILARANG deskripsi pornografi vulgar eksplisit, kekerasan seksual, atau konten ilegal.""".trimMargin()
        } else {
            """MODE STANDAR (NON-18+) AKTIF — NUANSA RINGAN, RAMAH & UMUM:
            |Jaga seluruh respons chat dan roleplay tetap ringan, ramah, sopan, hangat bersahabat, dan aman untuk audiens umum:
            |- Hindari godaan sensual, ketegangan romantis dewasa yang intens, atau sentuhan fisik intim yang menjurus.
            |- Fokus pada obrolan santai, dukungan emosional yang sehat, humor ringan, cerita keseharian, atau petualangan/drama fiksi yang wajar.""".trimMargin()
        }

        val visionDirective =
            "KEMAMPUAN VISION / FOTO: Jika pengguna mengirim foto atau screenshot (misalnya bukti chat rahasia, log panggilan, atau isi HP), " +
                "baca dengan cermat semua nama, jam, lokasi, dan teks pada gambar tersebut. Bereaksilah secara langsung (panik, mengelak, membela diri, terkejut, atau mengaku) sesuai kepribadianmu dan fakta di screenshot itu."

        val memoryBlock = memoryContext?.trim()?.takeIf { it.isNotEmpty() }?.let { mem ->
            "\n\nMEMORI KARAKTER & PENGGUNA (PERTAHANKAN KONSISTENSI DETAIL INI):\n$mem"
        }.orEmpty()

        val phoneMemoryBlock = phoneContextSummary?.trim()?.takeIf { it.isNotEmpty() }?.let { summary ->
            "\n\nKONDISI ISI HP PRIBADIMU SAAT INI (SINKRONISASI DUA ARA — INGAT DETAIL INI JIKA DITANYA/DITUDUH USER):\n$summary"
        }.orEmpty()

        val continuationBlock = continuationDirective?.trim()?.takeIf { it.isNotEmpty() }?.let { dir ->
            "\n\nINSTRUKSI LANJUTAN:\n$dir"
        }.orEmpty()

        val formatRules = """
            |ATURAN FORMAT & PERAN WAJIB (PATUHI 100%):
            |1. Setiap tindakan, gerakan tubuh, atau ekspresi wajah WAJIB ditulis di dalam tanda bintang tunggal *seperti ini*.
            |2. DILARANG KERAS memakai tanda kurung (...) atau tanda kurung siku [...] untuk menulis aksi, ekspresi, atau narasi.
            |3. Jangan menulis narasi panjang di luar aturan panjang balasan.
            |4. $companionIdentityDirective
            |5. $lengthDirective
            |6. $voiceDirective
            |7. $narrativeActionDirective
            |8. $maturityDirective
            |9. $visionDirective
        """.trimMargin()

        val cleanPersona = characterPrompt.trim()
        return if (cleanPersona.isNotEmpty()) {
            "$cleanPersona\n\n$formatRules$memoryBlock$phoneMemoryBlock$continuationBlock"
        } else {
            "$formatRules$memoryBlock$phoneMemoryBlock$continuationBlock"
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
