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
        recentMessages: List<ChatMessageEntity>,
        virtualTimeLabel: String = "",
        isLeftAlone: Boolean = false,
        leftAloneReason: String = "",
        loyaltyBehaviorDirective: String = "",
        pendingAppointmentsHint: String = "",
        existingHistoryHint: String = ""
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

        val timeContextBlock = virtualTimeLabel.trim().takeIf { it.isNotEmpty() }
            ?: "Waktu virtual HP karakter saat ini."

        val presenceBlock = if (isLeftAlone) {
            val cleanReason = leftAloneReason.ifBlank { "User sedang pergi/tidak di dekat karakter sementara" }
            "KARAKTER SEDANG SENDIRI / DITINGGAL SEMENTARA ($cleanReason). Buat pesan/catatan/aktivitas HP yang realistis sesuai suasana ketika sedang ditinggal."
        } else {
            "User sedang bersama / berdekatan dengan $characterName di dalam adegan."
        }

        val scenarioDirective = when {
            isAbsolutelyLoyal -> """
                |ATURAN SETIA MUTLAK & KESETIAAN ($loyaltyPercent%):
                |- Karakter ini memiliki sifat SETIA MUTLAK dan TIDAK AKAN PERNAH SELINGKUH.
                |- DILARANG KERAS membuat alibi mencurigakan, chat perselingkuhan, atau orang ketiga di Echo Chat maupun aplikasi mana pun (bahkan saat ditinggal sendiri atau jika kesetiaan turun).
                |- Jika kesetiaan turun, ada konflik, atau janji tertunda, tunjukkan hanya reaksi wajar sesuai sifatnya: ngambek, cemberut, bersikap dingin, curhat ke sahabat, atau menagih janji langsung ke User.
                |- $loyaltyBehaviorDirective
            """.trimMargin()
            !allowCheatingScenario -> """
                |ATURAN SKENARIO KESETIAAN ($loyaltyPercent% — NETRAL/DINAMIS):
                |- Karakter masih menjaga kesetiaan tanpa perselingkuhan eksplisit, namun respons dan isi HP wajib mengikuti tingkat kesetiaan saat ini:
                |- $loyaltyBehaviorDirective
                |- Echo Chat berisi obrolan pribadi, rencana, atau curhatan yang wajar dan nyambung dengan kondisi terbaru serta janji yang ada.
            """.trimMargin()
            else -> """
                |ATURAN SKENARIO NETRAL / DINAMIS ($loyaltyPercent% — RAWAN GOYAH / ADA KONFLIK):
                |- Karakter boleh menunjukkan reaksi realistis sesuai sifat dan skor kesetiaan ($loyaltyPercent%): curi-curi waktu, mencari alibi pergi ke suatu tempat/urusan, ngeles halus, bersikap dingin/ketus, atau menyembunyikan chat di Echo Chat.
                |- $loyaltyBehaviorDirective
                |- DILARANG KERAS menggunakan nama template "Mr. K" atau lokasi statis "lounge lantai 4".
                |- Gunakan nama orang ketiga yang natural dan khas Indonesia beserta konteksnya (misal: "$randomThirdPartySeed", atau nama Indonesia realistis lain yang berbeda-beda) serta tempat pertemuan spesifik (misal: "$randomVenueSeed", dll.).
                |- Buat Echo Chat, log panggilan Private Phone, pesan di Messages, Voice Memo, Diary, Bedside Notes, dan pin Virtual Map saling nyambung dan konsisten dengan jam virtual & status ditinggal!
            """.trimMargin()
        }

        val appointmentsBlock = pendingAppointmentsHint.trim().takeIf { it.isNotEmpty() }?.let {
            "\nJANJI / AGENDA TERSIMPAN DI HP (JANGAN HILANGKAN SEBELUM WAKTUNYA TIBA):\n$it"
        }.orEmpty()

        val existingBlock = existingHistoryHint.trim().takeIf { it.isNotEmpty() }?.let {
            "\nRIWAYAT SEBELUMNYA DI HP (TAMBAHKAN AKTIVITAS BARU PADA JAM SAAT INI TANPA MENGULANG PESAN LAMA):\n$it"
        }.orEmpty()

        val prompt = """
            |Kamu bertugas membuat pembaruan simulasi isi HP pribadi karakter AI bernama "$characterName" dalam format JSON VALID.
            |
            |WAKTU & KEADAAN DUNIA CERITA:
            |- Jam Virtual HP Karakter Saat Ini: $timeContextBlock
            |- Status Kebersamaan: $presenceBlock
            |- ATURAN KONSISTENSI WAKTU (KRUSIAL): Semua timestamp "time" pada pesan masuk/keluar, log panggilan, dan catatan harus bernilai SAMA ATAU LEBIH AWAL (<=) dari jam virtual saat ini ($timeContextBlock). Dilarang keras menulis jam di masa depan untuk riwayat pesan atau panggilan yang sudah lewat!
            |- ATURAN TARGET JANJI KE DEPAN: Jika ada pesan berisi ajakan/janji yang akan datang, waktu target janji harus logis terhadap jam sekarang ($timeContextBlock) (misal: jika pagi, target janji siang/sore/malam). Waktu pengiriman chat itu sendiri tetap jam saat ini ($timeContextBlock).
            |- BATASI KONTAK RAHASIA: Maksimal hanya 1 orang kontak rahasia (gunakan nama tetap: "$randomThirdPartySeed"). Dilarang menambah banyak kontak rahasia baru.
            |- VARIASI KEGIATAN & TEMPAT: Gunakan lokasi dan aktivitas menarik (misal: "$randomVenueSeed", pameran seni, kuliner khas, taman kota, rooftop bistro, atau bioskop). Jangan melulu tempat ngopi terus.
            |- ARAH & PERAN CHAT: Pastikan pengirim dan penerima jelas. Kontak rahasia mengajak/mengabari, dan $characterName menanggapi dengan waspada. Jangan terbalik peran.
            |- ATURAN LARANGAN META: Isi HP, chat, dan catatan adalah privasi dunia cerita; karakter DILARANG menyadari atau menyinggung bahwa User mengubah jam virtual, menekan tombol sinkronkan, atau mengintip HP.
            |
            |DATA KARAKTER:
            |- Nama: $characterName
            |- Level Kedekatan: Lv.$level
            |- Nilai Kesetiaan Terhitung: $loyaltyPercent%
            |- Gaya Suara: ${voicePreset.label}
            |- System Prompt / Kepribadian: ${systemPrompt.ifBlank { "Karakter ekspresif yang hangat dan realistis." }}
            |
            |15 PESAN TERAKHIR DI RUANG OBROLAN (PERHATIKAN KONFLIK, JANJI, WAKTU DITINGGAL, ATAU REKONSILIASI):
            |$historySnippet
            |$appointmentsBlock
            |$existingBlock
            |
            |$scenarioDirective
            |
            |TULIS JSON DENGAN SKEMA TEPAT SEPERTI INI (bahasa Indonesia natural, realistis, tanpa teks vulgar/eksplisit, gunakan jam yang konsisten dengan $timeContextBlock):
            |{
            |  "voiceMemoTitle": "judul file memo misal Memo_Pribadi.m4a",
            |  "voiceMemoDuration": "00:24",
            |  "voiceMemoTranscript": "isi rekaman suara 1-2 kalimat personal karakter",
            |  "diarySnippet": "cuplikan 1 kalimat diary terbaru",
            |  "regularMessages": [
            |    {
            |      "sender": "nama pengirim",
            |      "preview": "ringkasan chat terbaru",
            |      "time": "$timeContextBlock",
            |      "isSuspicious": false,
            |      "thread": [
            |        {"speaker": "nama pengirim", "text": "isi pesan"},
            |        {"speaker": "$characterName", "text": "balasan karakter"}
            |      ]
            |    }
            |  ],
            |  "echoSecretChats": [
            |    {
            |      "sender": "$randomThirdPartySeed (Terkunci)",
            |      "preview": "ringkasan chat rahasia (sebutkan janji yang masuk akal terhadap jam $timeContextBlock)",
            |      "time": "$timeContextBlock",
            |      "isSuspicious": ${allowCheatingScenario && !isAbsolutelyLoyal},
            |      "thread": [
            |        {"speaker": "${randomThirdPartySeed.substringBefore(" (")}", "text": "pesan dari orang ketiga"},
            |        {"speaker": "$characterName", "text": "balasan hati-hati dari karakter"},
            |        {"speaker": "${randomThirdPartySeed.substringBefore(" (")}", "text": "pesan konfirmasi"}
            |      ]
            |    }
            |  ],
            |  "callLogs": [
            |    {"name": "nama kontak", "phoneNumber": "+62 812-••••-xxxx", "callType": "Keluar", "duration": "06m 15d", "time": "$timeContextBlock", "isSuspicious": false}
            |  ],
            |  "diaryEntries": [
            |    {"dateLabel": "Hari Ini • $timeContextBlock", "mood": "suasana hati", "title": "judul diary", "content": "isi diary 2-3 kalimat yang merujuk obrolan & jam terbaru"}
            |  ],
            |  "bedsideNotes": [
            |    {"title": "judul catatan", "body": "isi poin catatan", "updatedAt": "$timeContextBlock", "isPinned": true}
            |  ],
            |  "mapLocations": [
            |    {"placeName": "$randomVenueSeed", "addressHint": "detail aktivitas", "timeLabel": "$timeContextBlock", "isCurrent": true, "isSuspicious": false}
            |  ],
            |  "screenActivities": [
            |    {"appName": "VelvetChat", "minutesUsed": 65}
            |  ],
            |  "contacts": [
            |    {"name": "nama kontak", "relationTag": "hubungan", "number": "+62 8xx-xxxx-xxxx", "secretNote": "catatan", "isSuspicious": false}
            |  ],
            |  "summaryForChatContext": "Ringkasan 3-4 kalimat tentang isi HP terbaru (jam virtual, janji/lokasi di GPS, isi Echo Chat/Pesan, serta sikap karakter) agar AI di ruang chat mengingat semuanya secara akurat."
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
            "gemini-3.1-flash-lite-image",
            "gemini-nano-banana-3",
            "gemini-omni-1.2-flash",
            "gemini-3.5-flash-lite"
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

        return Result.failure(
            IllegalStateException("Fitur media (Pap / Video) memerlukan billing/kuota aktif pada API key atau model sedang sibuk. Silakan gunakan obrolan teks yang tetap berjalan normal.")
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

        val emojiDirective =
            "PENGGUNAAN EMOJI DALAM OBROLAN: Gunakan emoji secara natural dan ekspresif di dalam dialog lisanmu sesuai emosi, nada suara, dan kepribadianmu " +
                "(misalnya 😊✨💕🤭😏🔥😤🥺🫶😎☕🌙 — jangan berlebihan, cukup 1–3 emoji yang pas per balasan agar obrolan terasa hidup seperti chat sungguhan). " +
                "Hindari menaruh emoji di dalam tanda bintang *aksi* kecuali benar-benar sesuai."

        val memoryBlock = memoryContext?.trim()?.takeIf { it.isNotEmpty() }?.let { mem ->
            "\n\nMEMORI KARAKTER & PENGGUNA (PERTAHANKAN KONSISTENSI DETAIL INI):\n$mem"
        }.orEmpty()

        val phoneMemoryBlock = phoneContextSummary?.trim()?.takeIf { it.isNotEmpty() }?.let { summary ->
            "\n\nKONDISI DUNIA CERITA, JAM VIRTUAL HP, KESETIAAN, JANJI & EKONOMI SAAT INI (PATUHI KONSISTENSI DETAIL INI & ATURAN LARANGAN META):\n$summary"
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
            |10. $emojiDirective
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
