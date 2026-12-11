package com.example.data.memory

import com.example.data.local.CharacterEntity
import com.example.data.local.CharacterMemoryItemEntity
import com.example.data.local.CharacterMemoryProfileEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.MemoryCategory
import com.example.data.local.MemoryScope
import com.example.data.local.VoicePreset
import java.util.UUID

data class MemoryExtractionResult(
    val updatedCharacterProfile: CharacterMemoryProfileEntity?,
    val updatedMeProfile: CharacterMemoryProfileEntity?,
    val newArchiveItems: List<CharacterMemoryItemEntity>
)

object MemoryExtractor {

    fun defaultEmptyProfile(
        characterId: String,
        scope: MemoryScope,
        character: CharacterEntity? = null,
        userName: String = ""
    ): CharacterMemoryProfileEntity {
        val now = System.currentTimeMillis()
        return if (scope == MemoryScope.CHARACTER && character != null) {
            val voice = VoicePreset.fromStored(character.voicePreset)
            CharacterMemoryProfileEntity(
                id = "${characterId}_${scope.name}",
                characterId = characterId,
                scope = scope.name,
                nickname = character.name,
                corePersonality = character.systemPrompt.trim().take(240),
                communicationStyle = buildString {
                    append(voice.label)
                    if (character.voiceStyleDescription.isNotBlank()) {
                        append(" — ")
                        append(character.voiceStyleDescription.trim().take(140))
                    }
                },
                updatedAt = now
            )
        } else {
            CharacterMemoryProfileEntity(
                id = "${characterId}_${scope.name}",
                characterId = characterId,
                scope = scope.name,
                nickname = userName.takeIf { it.isNotBlank() && it != "Pengguna Velvet" }.orEmpty(),
                updatedAt = now
            )
        }
    }

    fun extractFromRecentTurn(
        character: CharacterEntity,
        userName: String,
        userText: String,
        modelText: String?,
        existingCharProfile: CharacterMemoryProfileEntity?,
        existingMeProfile: CharacterMemoryProfileEntity?,
        existingItems: List<CharacterMemoryItemEntity>
    ): MemoryExtractionResult {
        val now = System.currentTimeMillis()
        val charId = character.id
        var charProfile = existingCharProfile ?: defaultEmptyProfile(charId, MemoryScope.CHARACTER, character, userName)
        var charChanged = existingCharProfile == null

        if (charProfile.nickname.isBlank()) {
            charProfile = charProfile.copy(nickname = character.name, updatedAt = now)
            charChanged = true
        }
        if (charProfile.corePersonality.isBlank() && character.systemPrompt.isNotBlank()) {
            charProfile = charProfile.copy(
                corePersonality = character.systemPrompt.trim().take(240),
                updatedAt = now
            )
            charChanged = true
        }
        if (charProfile.communicationStyle.isBlank()) {
            val voice = VoicePreset.fromStored(character.voicePreset)
            charProfile = charProfile.copy(
                communicationStyle = listOf(voice.label, character.voiceStyleDescription.trim())
                    .filter { it.isNotBlank() }
                    .joinToString(" — ")
                    .take(160),
                updatedAt = now
            )
            charChanged = true
        }

        var meProfile = existingMeProfile ?: defaultEmptyProfile(charId, MemoryScope.ME, null, userName)
        var meChanged = existingMeProfile == null
        val cleanUser = userText.trim()

        if (cleanUser.isNotBlank()) {
            // Nickname detection
            extractFirstMatch(
                cleanUser,
                listOf(
                    Regex("""(?:panggil\s+aku|namaku|nama\s+ku|nama\s+saya|call\s+me)\s+([A-Za-zÀ-ÿ0-9_-]{2,24})""", RegexOption.IGNORE_CASE)
                )
            )?.let { found ->
                if (meProfile.nickname != found) {
                    meProfile = meProfile.copy(nickname = found, updatedAt = now)
                    meChanged = true
                }
            }

            // Age detection
            extractFirstMatch(
                cleanUser,
                listOf(
                    Regex("""(?:umurku|usia\s*ku|umorku|usiaku|umur\s+saya|aku\s+berumur)\s+(\d{1,2})\s*(?:tahun|thn)?""", RegexOption.IGNORE_CASE),
                    Regex("""aku\s+(\d{1,2})\s+tahun""", RegexOption.IGNORE_CASE)
                )
            )?.let { ageDigits ->
                val formatted = "$ageDigits tahun"
                if (meProfile.age != formatted) {
                    meProfile = meProfile.copy(age = formatted, updatedAt = now)
                    meChanged = true
                }
            }

            // Gender detection
            val lower = cleanUser.lowercase()
            val detectedGender = when {
                Regex("""\b(aku\s+cowok|aku\s+pria|aku\s+laki-laki|saya\s+pria)\b""").containsMatchIn(lower) -> "Laki-laki"
                Regex("""\b(aku\s+cewek|aku\s+wanita|aku\s+perempuan|saya\s+wanita)\b""").containsMatchIn(lower) -> "Perempuan"
                else -> null
            }
            if (detectedGender != null && meProfile.gender != detectedGender) {
                meProfile = meProfile.copy(gender = detectedGender, updatedAt = now)
                meChanged = true
            }

            // Likes detection
            extractPhraseAfter(
                cleanUser,
                listOf("aku suka ", "saya suka ", "favoritku ", "hobi ku ", "hobiku ")
            )?.let { likeVal ->
                val merged = mergeCommaValues(meProfile.likes, likeVal)
                if (merged != meProfile.likes) {
                    meProfile = meProfile.copy(likes = merged, updatedAt = now)
                    meChanged = true
                }
            }

            // Dislikes detection
            extractPhraseAfter(
                cleanUser,
                listOf("aku benci ", "aku ga suka ", "aku gak suka ", "aku tidak suka ", "saya tidak suka ")
            )?.let { dislikeVal ->
                val merged = mergeCommaValues(meProfile.dislikes, dislikeVal)
                if (merged != meProfile.dislikes) {
                    meProfile = meProfile.copy(dislikes = merged, updatedAt = now)
                    meChanged = true
                }
            }

            // Origin / Location detection
            extractPhraseAfter(
                cleanUser,
                listOf("aku berasal dari ", "asalku dari ", "aku orang ")
            )?.let { originVal ->
                if (meProfile.origin != originVal) {
                    meProfile = meProfile.copy(origin = originVal, updatedAt = now)
                    meChanged = true
                }
            }

            extractPhraseAfter(
                cleanUser,
                listOf("aku lagi di ", "aku sedang di ", "aku tinggal di ", "posisiku di ")
            )?.let { locVal ->
                if (meProfile.currentLocation != locVal) {
                    meProfile = meProfile.copy(currentLocation = locVal, updatedAt = now)
                    meChanged = true
                }
            }

            // Identity / Job detection
            extractPhraseAfter(
                cleanUser,
                listOf("pekerjaanku ", "aku kerja sebagai ", "aku seorang ", "profesiku ")
            )?.let { idVal ->
                if (meProfile.identity != idVal) {
                    meProfile = meProfile.copy(identity = idVal, updatedAt = now)
                    meChanged = true
                }
            }

            // Goals & concerns detection
            extractPhraseAfter(
                cleanUser,
                listOf("tujuanku ", "impianku ", "mimpiku ", "cita-citaku ", "targetku ")
            )?.let { goalVal ->
                if (meProfile.longTermGoals != goalVal) {
                    meProfile = meProfile.copy(longTermGoals = goalVal, updatedAt = now)
                    meChanged = true
                }
            }

            extractPhraseAfter(
                cleanUser,
                listOf("aku khawatir ", "aku takut ", "aku lagi stres ", "aku bingung soal ", "masalahku ")
            )?.let { concernVal ->
                if (meProfile.currentConcerns != concernVal) {
                    meProfile = meProfile.copy(currentConcerns = concernVal, updatedAt = now)
                    meChanged = true
                }
            }
        }

        // Archive extraction
        val existingNormalized = existingItems.map { normalizeKey(it.content) }.toMutableSet()
        val newItems = mutableListOf<CharacterMemoryItemEntity>()

        fun tryAddItem(category: MemoryCategory, rawText: String) {
            val trimmed = rawText.trim().take(200)
            if (trimmed.length < 8) return
            val key = normalizeKey(trimmed)
            if (key in existingNormalized) return
            existingNormalized.add(key)
            newItems.add(
                CharacterMemoryItemEntity(
                    id = UUID.randomUUID().toString(),
                    characterId = charId,
                    category = category.name,
                    content = trimmed,
                    isCore = false,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        val userLower = cleanUser.lowercase()
        val modelClean = modelText?.trim().orEmpty()
        val modelLower = modelClean.lowercase()

        // Kesepakatan & Tugas / Janji
        val agreementKeywords = listOf(
            "janji", "sepakat", "deal", "besok kita", "nanti malam", "tolong ingatkan",
            "jangan lupa", "kita ketemu", "kencan", "mulai sekarang kita", "komitmen"
        )
        if (agreementKeywords.any { it in userLower }) {
            tryAddItem(MemoryCategory.KESEPAKATAN_JANJI, "User: ${cleanUser.take(150)}")
        } else if (agreementKeywords.any { it in modelLower }) {
            tryAddItem(MemoryCategory.KESEPAKATAN_JANJI, "${character.name}: ${stripAsteriskActions(modelClean).take(150)}")
        }

        // Peristiwa Penting
        val importantKeywords = listOf(
            "sayang kamu", "cinta kamu", "jadian", "putus", "maafkan", "selingkuh",
            "rahasia", "menikah", "tunangan", "ulang tahun", "kecelakaan", "menangis",
            "berantem", "bertengkar", "peluk", "kejutan", "hadiah", "resmi"
        )
        if (importantKeywords.any { it in userLower }) {
            tryAddItem(MemoryCategory.PERISTIWA_PENTING, "Momen penting dari User: ${cleanUser.take(150)}")
        } else if (importantKeywords.any { it in modelLower } && modelClean.isNotBlank()) {
            tryAddItem(
                MemoryCategory.PERISTIWA_PENTING,
                "Momen bersama ${character.name}: ${stripAsteriskActions(modelClean).take(150)}"
            )
        }

        // Sedang Apa / Kondisi
        val conditionKeywords = listOf(
            "lagi di ", "sedang di ", "lagi makan", "lagi kerja", "lagi capek", "lagi sakit",
            "lagi sedih", "lagi senang", "kesepian", "lembur", "hujan", "mau tidur", "baru bangun"
        )
        if (conditionKeywords.any { it in userLower }) {
            tryAddItem(MemoryCategory.SEDANG_APA, "Kondisi User: ${cleanUser.take(140)}")
        } else if (modelClean.isNotBlank() && existingItems.none { it.category == MemoryCategory.SEDANG_APA.name && (now - it.updatedAt) < 120_000L }) {
            val latestSummary = stripAsteriskActions(modelClean).take(140)
            if (latestSummary.length >= 16 && (conditionKeywords.any { it in modelLower } || existingItems.isEmpty())) {
                tryAddItem(MemoryCategory.SEDANG_APA, "Situasi ${character.name}: $latestSummary")
            }
        }

        return MemoryExtractionResult(
            updatedCharacterProfile = if (charChanged) charProfile else null,
            updatedMeProfile = if (meChanged) meProfile else null,
            newArchiveItems = newItems
        )
    }

    fun extractBatchFromMessages(
        character: CharacterEntity,
        userName: String,
        messages: List<ChatMessageEntity>,
        existingCharProfile: CharacterMemoryProfileEntity?,
        existingMeProfile: CharacterMemoryProfileEntity?,
        existingItems: List<CharacterMemoryItemEntity>
    ): MemoryExtractionResult {
        var curChar = existingCharProfile
        var curMe = existingMeProfile
        val accumulated = existingItems.toMutableList()
        val addedItems = mutableListOf<CharacterMemoryItemEntity>()
        var charChanged = false
        var meChanged = false

        val recent = messages.takeLast(24)
        var i = 0
        while (i < recent.size) {
            val msg = recent[i]
            if (msg.role == "user") {
                val nextModel = recent.getOrNull(i + 1)?.takeIf { it.role == "model" }
                val res = extractFromRecentTurn(
                    character = character,
                    userName = userName,
                    userText = msg.content,
                    modelText = nextModel?.content,
                    existingCharProfile = curChar,
                    existingMeProfile = curMe,
                    existingItems = accumulated
                )
                if (res.updatedCharacterProfile != null) {
                    curChar = res.updatedCharacterProfile
                    charChanged = true
                }
                if (res.updatedMeProfile != null) {
                    curMe = res.updatedMeProfile
                    meChanged = true
                }
                if (res.newArchiveItems.isNotEmpty()) {
                    accumulated.addAll(res.newArchiveItems)
                    addedItems.addAll(res.newArchiveItems)
                }
                if (nextModel != null) i += 2 else i += 1
            } else {
                i += 1
            }
        }

        if (curChar == null) {
            curChar = defaultEmptyProfile(character.id, MemoryScope.CHARACTER, character, userName)
            charChanged = true
        }
        if (curMe == null) {
            curMe = defaultEmptyProfile(character.id, MemoryScope.ME, null, userName)
            meChanged = true
        }

        return MemoryExtractionResult(
            updatedCharacterProfile = if (charChanged) curChar else null,
            updatedMeProfile = if (meChanged) curMe else null,
            newArchiveItems = addedItems
        )
    }

    fun buildMemoryPromptBlock(
        characterName: String,
        profiles: List<CharacterMemoryProfileEntity>,
        items: List<CharacterMemoryItemEntity>
    ): String? {
        val charProfile = profiles.firstOrNull { it.scope == MemoryScope.CHARACTER.name }
        val meProfile = profiles.firstOrNull { it.scope == MemoryScope.ME.name }
        val coreItems = items.filter { it.isCore }
        val recentArchive = items.filter { !it.isCore }.take(10)

        val charLines = formatProfileLines(charProfile)
        val meLines = formatProfileLines(meProfile)

        if (coreItems.isEmpty() && charLines.isEmpty() && meLines.isEmpty() && recentArchive.isEmpty()) {
            return null
        }

        return buildString {
            if (coreItems.isNotEmpty()) {
                appendLine("[INGATAN INTI / PRIORITAS TINGGI - WAJIB SELALU DIINGAT & DIJAGA KONSISTENSINYA]:")
                coreItems.forEach { item ->
                    val cat = MemoryCategory.fromStored(item.category).label
                    appendLine("- [$cat] ${item.content}")
                }
                appendLine()
            }
            if (charLines.isNotEmpty()) {
                appendLine("[MEMORI PROFIL KARAKTER ($characterName)]:")
                charLines.forEach { appendLine("- $it") }
                appendLine()
            }
            if (meLines.isNotEmpty()) {
                appendLine("[MEMORI PROFIL PENGGUNA (ME)]:")
                meLines.forEach { appendLine("- $it") }
                appendLine()
            }
            if (recentArchive.isNotEmpty()) {
                appendLine("[ARSIP MEMORI PERCAKAPAN]:")
                recentArchive.forEach { item ->
                    val cat = MemoryCategory.fromStored(item.category).label
                    appendLine("- [$cat] ${item.content}")
                }
            }
        }.trim().takeIf { it.isNotBlank() }
    }

    private fun formatProfileLines(profile: CharacterMemoryProfileEntity?): List<String> {
        if (profile == null) return emptyList()
        return buildList {
            if (profile.nickname.isNotBlank()) add("Nama Panggilan: ${profile.nickname}")
            if (profile.age.isNotBlank()) add("Usia: ${profile.age}")
            if (profile.gender.isNotBlank()) add("Jenis Kelamin: ${profile.gender}")
            if (profile.corePersonality.isNotBlank()) add("Kepribadian Inti: ${profile.corePersonality}")
            if (profile.likes.isNotBlank()) add("Kesukaan: ${profile.likes}")
            if (profile.dislikes.isNotBlank()) add("Ketidaksukaan: ${profile.dislikes}")
            if (profile.identity.isNotBlank()) add("Identitas: ${profile.identity}")
            if (profile.origin.isNotBlank()) add("Asal: ${profile.origin}")
            if (profile.currentLocation.isNotBlank()) add("Lokasi Saat Ini: ${profile.currentLocation}")
            if (profile.communicationStyle.isNotBlank()) add("Gaya Komunikasi: ${profile.communicationStyle}")
            if (profile.longTermGoals.isNotBlank()) add("Tujuan Jangka Panjang: ${profile.longTermGoals}")
            if (profile.currentConcerns.isNotBlank()) add("Kekhawatiran Saat Ini: ${profile.currentConcerns}")
        }
    }

    private fun extractFirstMatch(text: String, regexes: List<Regex>): String? {
        for (r in regexes) {
            val match = r.find(text) ?: continue
            val value = match.groupValues.getOrNull(1)?.trim()
            if (!value.isNullOrBlank()) return value
        }
        return null
    }

    private fun extractPhraseAfter(text: String, prefixes: List<String>): String? {
        val lower = text.lowercase()
        for (prefix in prefixes) {
            val idx = lower.indexOf(prefix)
            if (idx >= 0) {
                val tail = text.substring(idx + prefix.length)
                    .split('.', ',', '!', '?', '\n')
                    .firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (tail.length in 2..60) return tail
            }
        }
        return null
    }

    private fun mergeCommaValues(existing: String, addition: String): String {
        val parts = existing.split(',')
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toMutableList()
        if (parts.none { it.equals(addition.trim(), ignoreCase = true) }) {
            parts.add(addition.trim())
        }
        return parts.take(6).joinToString(", ")
    }

    private fun stripAsteriskActions(raw: String): String {
        return raw.replace(Regex("""\*[^*]+\*"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun normalizeKey(text: String): String {
        return text.lowercase()
            .replace(Regex("[^a-z0-9]"), "")
            .take(80)
    }
}
