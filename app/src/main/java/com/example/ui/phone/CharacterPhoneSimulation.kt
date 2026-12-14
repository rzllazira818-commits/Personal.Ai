package com.example.ui.phone

import com.example.data.local.CharacterEntity
import com.example.data.preferences.DiamondEconomy
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

data class PhoneAppointmentItem(
    val id: String = UUID.randomUUID().toString(),
    val partnerName: String,
    val venue: String,
    val targetHour: Int,
    val targetMinute: Int,
    val targetEpochMs: Long,
    val topic: String,
    val durationMinutes: Int = 90,
    val alibiReason: String = "",
    val isSecretEcho: Boolean = false,
    val isResolved: Boolean = false,
    val triggeredInChat: Boolean = false
) {
    val targetTimeLabel: String
        get() = String.format(Locale.US, "%02d:%02d", targetHour.coerceIn(0, 23), targetMinute.coerceIn(0, 59))

    val endEpochMs: Long
        get() = targetEpochMs + (durationMinutes * 60_000L)

    fun isOngoingAt(virtualNowMs: Long): Boolean =
        !isResolved && virtualNowMs in targetEpochMs until endEpochMs

    fun isPastAt(virtualNowMs: Long): Boolean =
        virtualNowMs >= endEpochMs

    fun isUpcomingAt(virtualNowMs: Long): Boolean =
        !isResolved && virtualNowMs < targetEpochMs
}

data class PhoneSyncEligibility(
    val canSyncFree: Boolean,
    val couponsRemaining: Int,
    val cooldownRemainingMs: Long,
    val requiresDiamondConfirmation: Boolean,
    val reasonMessage: String
)

object PhoneSyncPolicy {
    fun evaluate(
        lastPhoneSyncAt: Long,
        dailyCouponsRemaining: Int,
        nowMs: Long = System.currentTimeMillis()
    ): PhoneSyncEligibility {
        val cooldownRemaining = if (lastPhoneSyncAt > 0L) {
            ((lastPhoneSyncAt + DiamondEconomy.PHONE_SYNC_COOLDOWN_MILLIS) - nowMs).coerceAtLeast(0L)
        } else {
            0L
        }
        val coupons = dailyCouponsRemaining.coerceIn(0, DiamondEconomy.DAILY_FREE_PHONE_SYNC_COUPONS)
        val canFree = cooldownRemaining <= 0L && coupons > 0
        val reason = when {
            coupons <= 0 ->
                "Kupon sinkronisasi gratis harian sudah habis (0/${DiamondEconomy.DAILY_FREE_PHONE_SYNC_COUPONS}). Gunakan ${DiamondEconomy.COST_FORCE_PHONE_SYNC} Diamond untuk sinkronkan sekarang?"
            cooldownRemaining > 0L -> {
                val mins = ((cooldownRemaining + 59_999L) / 60_000L).coerceAtLeast(1L)
                "Sinkronisasi HP masih dalam jeda $mins menit lagi (sisa kupon hari ini: $coupons/${DiamondEconomy.DAILY_FREE_PHONE_SYNC_COUPONS}). Gunakan ${DiamondEconomy.COST_FORCE_PHONE_SYNC} Diamond untuk paksa sinkronkan sekarang?"
            }
            else -> "Kupon sinkronisasi gratis tersedia ($coupons/${DiamondEconomy.DAILY_FREE_PHONE_SYNC_COUPONS})."
        }
        return PhoneSyncEligibility(
            canSyncFree = canFree,
            couponsRemaining = coupons,
            cooldownRemainingMs = cooldownRemaining,
            requiresDiamondConfirmation = !canFree,
            reasonMessage = reason
        )
    }
}

object VirtualClockHelper {
    val WIB_TIME_ZONE: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")
    private val indonesiaLocale = Locale("id", "ID")

    fun computeVirtualNowMs(
        virtualClockOffsetMs: Long,
        realNowMs: Long = System.currentTimeMillis()
    ): Long = realNowMs + virtualClockOffsetMs

    fun formatTimeHHmm(epochMs: Long): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.US)
        sdf.timeZone = WIB_TIME_ZONE
        return sdf.format(Date(epochMs))
    }

    fun formatDateLabel(epochMs: Long): String {
        val sdf = SimpleDateFormat("EEEE, d MMM yyyy", indonesiaLocale)
        sdf.timeZone = WIB_TIME_ZONE
        return sdf.format(Date(epochMs))
    }

    fun formatShortDateLabel(epochMs: Long): String {
        val sdf = SimpleDateFormat("EEEE, d MMM", indonesiaLocale)
        sdf.timeZone = WIB_TIME_ZONE
        return sdf.format(Date(epochMs))
    }

    fun getHourAndMinute(epochMs: Long): Pair<Int, Int> {
        val cal = Calendar.getInstance(WIB_TIME_ZONE)
        cal.timeInMillis = epochMs
        return cal.get(Calendar.HOUR_OF_DAY) to cal.get(Calendar.MINUTE)
    }

    fun getTimeOfDayLabel(epochMs: Long): String {
        val (hour, _) = getHourAndMinute(epochMs)
        return when (hour) {
            in 4..10 -> "Pagi"
            in 11..14 -> "Siang"
            in 15..17 -> "Sore"
            in 18..21 -> "Malam"
            else -> "Larut Malam"
        }
    }

    fun shiftOffsetHours(currentOffsetMs: Long, addHours: Int): Long {
        return currentOffsetMs + (addHours * 3_600_000L)
    }

    fun shiftOffsetMinutes(currentOffsetMs: Long, addMinutes: Int): Long {
        return currentOffsetMs + (addMinutes * 60_000L)
    }

    fun computeOffsetForHourMinute(
        targetHour: Int,
        targetMinute: Int,
        currentOffsetMs: Long,
        realNowMs: Long = System.currentTimeMillis()
    ): Long {
        val virtualNow = computeVirtualNowMs(currentOffsetMs, realNowMs)
        val cal = Calendar.getInstance(WIB_TIME_ZONE).apply {
            timeInMillis = virtualNow
            set(Calendar.HOUR_OF_DAY, targetHour.coerceIn(0, 23))
            set(Calendar.MINUTE, targetMinute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis - realNowMs
    }

    fun computeTargetEpochOnSameOrNextDay(
        targetHour: Int,
        targetMinute: Int,
        referenceVirtualMs: Long
    ): Long {
        val cal = Calendar.getInstance(WIB_TIME_ZONE).apply {
            timeInMillis = referenceVirtualMs
            set(Calendar.HOUR_OF_DAY, targetHour.coerceIn(0, 23))
            set(Calendar.MINUTE, targetMinute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis < referenceVirtualMs - (2 * 3_600_000L)) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }
}

object LoyaltyTierPolicy {

    fun tierLabelAndDirective(
        loyaltyPercent: Int,
        isAbsolutelyLoyal: Boolean
    ): Pair<String, String> {
        val clamped = loyaltyPercent.coerceIn(10, 100)
        val baseDirective = when {
            clamped >= 80 ->
                "80%–100% (Hangat & Manis): Bersikaplah hangat, manis, penyayang, responsif, dan terbuka kepada pengguna."
            clamped >= 51 ->
                "51%–79% (Normal / Santai & Mulai Peka): Bersikaplah normal dan santai, tetapi mulai peka terhadap janji yang sudah dibuat serta berapa lama kamu ditinggal sendirian."
            clamped >= 45 ->
                "45%–50% (Agak Jutek Tapi Peduli): Bicaralah agak jutek atau sedikit ketus sesekali, namun tetap tunjukkan kepedulian dan perhatian ke pengguna."
            clamped >= 30 ->
                "30%–44% (Jutek, Ketus & Menyindir): Bersikaplah jutek, ketus, lebih sensitif, dan sering menagih perhatian atau menyindir soal janji/waktu yang terabaikan."
            clamped >= 11 ->
                "11%–29% (Dingin, Datar & Defensif): Bersikaplah dingin, datar, defensif, dan menjaga jarak emosional; JANGAN bersikap manis berlebihan."
            else ->
                "10% (Mentok Bawah — Paling Dingin & Acuh Maksimal): Bersikaplah paling dingin, kecewa berat, dan acuh tak acuh maksimal sesuai kepribadianmu; hindari kemesraan."
        }
        val loyaltyRule = if (isAbsolutelyLoyal) {
            "ATURAN SETIA MUTLAK: Karakter ini memiliki sifat SETIA MUTLAK. Jika ditinggal sendiri, saat waktu janji tiba, atau jika kesetiaan turun, DILARANG keras membuat alibi mencurigakan, bohong selingkuh, atau orang ketiga! Cukup bereaksi sesuai sifatnya (misalnya ngambek, cemberut, bersikap dingin, atau menagih janji langsung ke pengguna)."
        } else {
            "ATURAN NETRAL / DINAMIS: Jika ada janji di Echo Chat/Pesan, saat waktu janji tiba, atau ketika ditinggal sendirian, kamu BOLEH bereaksi secara realistis sesuai sifat dan skor kesetiaan $clamped% (seperti curi-curi waktu, mencari alibi pergi ke suatu tempat/urusan, ngeles halus, atau meminta maaf)."
        }
        return baseDirective to loyaltyRule
    }
}

object LeftAloneDetector {
    private val leaveKeywords = listOf(
        "mandi dulu", "mau mandi", "pergi mandi", "ku mandi",
        "pergi kerja", "berangkat kerja", "mau kerja", "masuk kerja", "ngantor",
        "keluar sebentar", "keluar bentar", "ke luar sebentar", "pergi sebentar", "pergi dulu",
        "tinggal sebentar", "tinggal dulu", "kuliah dulu", "rapat dulu", "meeting dulu",
        "tidur dulu", "ketemuan sama teman", "ke warung", "beli makan di luar"
    )
    private val returnKeywords = listOf(
        "udah pulang", "sudah pulang", "aku pulang", "baru pulang",
        "selesai mandi", "udah mandi", "kelar mandi", "beres mandi",
        "aku balik", "udah balik", "aku kembali", "sudah kembali",
        "nyampe rumah", "sampai rumah", "udah kelar", "selesai kerja",
        "di sebelahmu", "datang lagi", "udah di sini", "sini peluk"
    )
    private val companionKeywords = listOf(
        "ajak kamu", "ikut aku", "bareng kamu", "sama kamu", "pergi berdua", "kita pergi"
    )

    fun detectTransition(
        userText: String,
        currentIsLeftAlone: Boolean,
        currentReason: String
    ): Pair<Boolean, String> {
        val lower = userText.trim().lowercase()
        if (lower.isEmpty()) return currentIsLeftAlone to currentReason

        if (returnKeywords.any { lower.contains(it) }) {
            return false to ""
        }
        if (companionKeywords.any { lower.contains(it) }) {
            return false to ""
        }
        val matchedLeave = leaveKeywords.firstOrNull { lower.contains(it) }
        if (matchedLeave != null) {
            val cleanReason = when {
                matchedLeave.contains("mandi") -> "Pengguna sedang mandi"
                matchedLeave.contains("kerja") || matchedLeave.contains("ngantor") -> "Pengguna sedang pergi kerja"
                matchedLeave.contains("rapat") || matchedLeave.contains("meeting") -> "Pengguna sedang rapat/sibuk kerja"
                matchedLeave.contains("kuliah") -> "Pengguna sedang kuliah"
                matchedLeave.contains("tidur") -> "Pengguna sedang beristirahat/tidur"
                else -> "Pengguna sedang keluar sebentar tanpa mengajak karakter"
            }
            return true to cleanReason
        }
        return currentIsLeftAlone to currentReason
    }
}

object PhoneAppointmentStorage {
    private val timeRegex = Regex("""\b([01]?\d|2[0-3])[:.]([0-5]\d)\b""")

    fun parseJson(json: String): List<PhoneAppointmentItem> = runCatching {
        val arr = JSONArray(json)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(
                    PhoneAppointmentItem(
                        id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                        partnerName = obj.optString("partnerName").ifBlank { "Kontak" },
                        venue = obj.optString("venue"),
                        targetHour = obj.optInt("targetHour", 20),
                        targetMinute = obj.optInt("targetMinute", 0),
                        targetEpochMs = obj.optLong("targetEpochMs", 0L),
                        topic = obj.optString("topic"),
                        durationMinutes = obj.optInt("durationMinutes", 90),
                        alibiReason = obj.optString("alibiReason"),
                        isSecretEcho = obj.optBoolean("isSecretEcho", false),
                        isResolved = obj.optBoolean("isResolved", false),
                        triggeredInChat = obj.optBoolean("triggeredInChat", false)
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    fun toJson(items: List<PhoneAppointmentItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("partnerName", item.partnerName)
                    put("venue", item.venue)
                    put("targetHour", item.targetHour)
                    put("targetMinute", item.targetMinute)
                    put("targetEpochMs", item.targetEpochMs)
                    put("topic", item.topic)
                    put("durationMinutes", item.durationMinutes)
                    put("alibiReason", item.alibiReason)
                    put("isSecretEcho", item.isSecretEcho)
                    put("isResolved", item.isResolved)
                    put("triggeredInChat", item.triggeredInChat)
                }
            )
        }
        return arr.toString()
    }

    fun extractHourMinute(text: String): Pair<Int, Int>? {
        val match = timeRegex.find(text) ?: return null
        val h = match.groupValues[1].toIntOrNull() ?: return null
        val m = match.groupValues[2].toIntOrNull() ?: return null
        return h.coerceIn(0, 23) to m.coerceIn(0, 59)
    }

    fun mergePersistentAppointments(
        existing: List<PhoneAppointmentItem>,
        phoneData: CharacterPhoneData,
        virtualNowMs: Long,
        characterName: String
    ): List<PhoneAppointmentItem> {
        val result = existing.toMutableList()
        val appointmentKeywords = listOf(
            "janji", "ketemu", "mampir", "datang", "tunggu", "jemput", "makan", "ngopi", "ke sana", "pameran", "reservasi", "nonton"
        )

        fun tryAddFromMessages(items: List<PhoneMessageItem>, isSecret: Boolean) {
            items.forEach { msg ->
                val fullBody = (listOf(msg.preview) + msg.fullThread.map { it.second }).joinToString(" ")
                val lower = fullBody.lowercase()
                val looksLikePromise = appointmentKeywords.any { lower.contains(it) } || (isSecret && msg.isSuspicious)
                if (!looksLikePromise) return@forEach

                // Only extract appointment if text actually mentions an explicit time
                val extractedHm = extractHourMinute(fullBody) ?: return@forEach
                val (hour, minute) = extractedHm
                val rawPartner = msg.sender.ifBlank { characterName }
                val cleanPartner = rawPartner
                    .replace("(Terkunci)", "")
                    .replace("(Echo)", "")
                    .replace("(Arsip Pribadi)", "")
                    .replace("(Rencana Kejutan)", "")
                    .trim()
                val partner = cleanPartner.ifBlank { "Kontak" }

                val alreadyExists = result.any {
                    it.partnerName.equals(partner, ignoreCase = true) &&
                        it.targetHour == hour &&
                        it.targetMinute == minute &&
                        !it.isResolved
                }
                if (!alreadyExists) {
                    val targetEpoch = VirtualClockHelper.computeTargetEpochOnSameOrNextDay(
                        targetHour = hour,
                        targetMinute = minute,
                        referenceVirtualMs = virtualNowMs
                    )
                    val venueHint = phoneData.mapLocations.firstOrNull {
                        fullBody.contains(it.placeName, ignoreCase = true)
                    }?.placeName ?: if (isSecret && msg.isSuspicious) {
                        phoneData.mapLocations.firstOrNull { it.isSuspicious }?.placeName.orEmpty()
                    } else ""

                    val alibi = if (isSecret) {
                        CharacterPhoneGenerator.computeAlibiForTime(hour, venueHint.ifBlank { "tempat pertemuan" })
                    } else ""

                    result.add(
                        PhoneAppointmentItem(
                            partnerName = partner,
                            venue = venueHint,
                            targetHour = hour,
                            targetMinute = minute,
                            targetEpochMs = targetEpoch,
                            topic = msg.preview.take(120),
                            durationMinutes = 90,
                            alibiReason = alibi,
                            isSecretEcho = isSecret,
                            isResolved = false,
                            triggeredInChat = false
                        )
                    )
                }
            }
        }

        tryAddFromMessages(phoneData.echoSecretChats, isSecret = true)
        tryAddFromMessages(phoneData.regularMessages, isSecret = false)
        return result.takeLast(12)
    }

    fun findDueAppointments(
        appointments: List<PhoneAppointmentItem>,
        virtualNowMs: Long
    ): List<PhoneAppointmentItem> {
        return appointments.filter { appt ->
            !appt.isResolved && virtualNowMs >= appt.targetEpochMs && virtualNowMs < appt.endEpochMs
        }
    }

    fun findOngoingAppointments(
        appointments: List<PhoneAppointmentItem>,
        virtualNowMs: Long
    ): List<PhoneAppointmentItem> {
        return appointments.filter { it.isOngoingAt(virtualNowMs) }
    }

    fun findCompletedAppointments(
        appointments: List<PhoneAppointmentItem>,
        virtualNowMs: Long
    ): List<PhoneAppointmentItem> {
        return appointments.filter { !it.isResolved && it.isPastAt(virtualNowMs) }
    }
}

object ChatPhoneBridgeHelper {

    fun buildSimulationContextBlock(
        character: CharacterEntity,
        loyaltyProfile: LoyaltyProfile,
        virtualNowMs: Long,
        isLeftAlone: Boolean,
        leftAloneReason: String,
        appointments: List<PhoneAppointmentItem>,
        phoneData: CharacterPhoneData?,
        consecutiveWorkShiftsWithoutChat: Int = 0,
        lastWorkShiftTitle: String = "",
        pendingWorkReturnNote: String = ""
    ): String {
        val timeHHmm = VirtualClockHelper.formatTimeHHmm(virtualNowMs)
        val dateLabel = VirtualClockHelper.formatDateLabel(virtualNowMs)
        val period = VirtualClockHelper.getTimeOfDayLabel(virtualNowMs)
        val (tierDirective, loyaltyBehaviorRule) = LoyaltyTierPolicy.tierLabelAndDirective(
            loyaltyPercent = loyaltyProfile.percent,
            isAbsolutelyLoyal = loyaltyProfile.isAbsolutelyLoyal
        )
        val ongoingAppointments = PhoneAppointmentStorage.findOngoingAppointments(appointments, virtualNowMs)
        val dueAppointments = PhoneAppointmentStorage.findDueAppointments(appointments, virtualNowMs)
        val upcomingAppointments = appointments.filter { !it.isResolved && virtualNowMs < it.targetEpochMs }

        return buildString {
            appendLine("[JAM VIRTUAL DUNIA CERITA]: Sekarang pukul $timeHHmm WIB ($period) • $dateLabel.")
            if (pendingWorkReturnNote.isNotBlank()) {
                appendLine("[STATUS KEBERSAMAAN & KEPULANGAN KERJA]: $pendingWorkReturnNote. Sambut dan respons seolah-olah pengguna BARU SAJA PULANG KERJA menemuimu saat ini secara natural sesuai sifat dan skor kesetiaanmu (${loyaltyProfile.percent}%). Jika hanya 1 shift, sambut hangat atau tanyakan lelah tidaknya; jika sudah beberapa shift berturut-turut tanpa pulang/kabar, tunjukkan rasa kesepian, kangen, cemberut, atau sindiran sesuai tingkat kesetiaanmu.")
            } else if (isLeftAlone) {
                val reason = leftAloneReason.ifBlank { "Pengguna tidak berada di dekat karakter sementara" }
                val workStreakHint = if (consecutiveWorkShiftsWithoutChat >= 2) {
                    " Pengguna sudah bekerja $consecutiveWorkShiftsWithoutChat shift berturut-turut${if (lastWorkShiftTitle.isNotBlank()) " (terakhir: $lastWorkShiftTitle)" else ""} tanpa pulang ke obrolan, sehingga kamu merasa semakin kesepian dan terabaikan."
                } else if (consecutiveWorkShiftsWithoutChat == 1) {
                    " Pengguna sedang bekerja di luar (${lastWorkShiftTitle.ifBlank { "shift kerja" }}) dan belum pulang."
                } else {
                    ""
                }
                appendLine("[STATUS KEBERSAMAAN]: KARAKTER SEDANG SENDIRI / DITINGGAL SEMENTARA ($reason).$workStreakHint Gambarkan suasana jarak jauh atau aktivitasmu sendiri secara alami tanpa menghapus atau menulis ulang pesan sebelumnya.")
                if (reason.lowercase().contains("tidur")) {
                    appendLine("[KONDISI PENGGUNA]: PENGGUNA SEDANG TIDUR/BERISTIRAHAT. Pengguna tidak bisa diajak bicara langsung atau merespons dialog di dalam adegan sampai bangun. Karakter hanya bisa berbisik lembut, memandangi pengguna tidur, mengirim pesan pelan, atau beraktivitas sendiri secara diam-diam tanpa ada balasan langsung dari pengguna.")
                }
            } else {
                appendLine("[STATUS KEBERSAMAAN]: Pengguna sedang bersama / dekat dengan ${character.name} di dalam adegan.")
            }

            appendLine("[TINGKAT KESETIAAN & GAYA BICARA (${loyaltyProfile.percent}%)]: $tierDirective")
            appendLine(loyaltyBehaviorRule)

            if (ongoingAppointments.isNotEmpty()) {
                val ongoing = ongoingAppointments.first()
                val venueStr = if (ongoing.venue.isNotBlank()) " di ${ongoing.venue}" else ""
                val alibiStr = if (ongoing.alibiReason.isNotBlank()) " (Alibi/alasan ke pengguna: \"${ongoing.alibiReason}\")" else ""
                val endHHmm = VirtualClockHelper.formatTimeHHmm(ongoing.endEpochMs)
                appendLine("[STATUS KEBERADAAN KARAKTER SAAT INI ($timeHHmm WIB)]:")
                appendLine("- Karakter saat ini SEDANG BERADA DI LUAR$venueStr untuk urusan/janjinya yang dimulai jam ${ongoing.targetTimeLabel} (berlangsung hingga $endHHmm WIB).$alibiStr")
                appendLine("- ATURAN CEGAH PULANG PREMATUR: Jam virtual saat ini ($timeHHmm) MASIH DALAM WAKTU KEGIATAN TERSEBUT. Karakter DILARANG KERAS tiba-tiba sudah berada di rumah/kamar seolah-olah sudah selesai, kecuali pengguna sengaja memajukan jam virtual melewati $endHHmm WIB!")
            }

            if (dueAppointments.isNotEmpty()) {
                appendLine("[JANJI / AGENDA YANG WAKTUNYA SUDAH TIBA SAAT INI ($timeHHmm WIB)]:")
                dueAppointments.forEach { appt ->
                    val kind = if (appt.isSecretEcho) "Echo Chat" else "Pesan"
                    val place = if (appt.venue.isNotBlank()) " di ${appt.venue}" else ""
                    val alibiHint = if (appt.isSecretEcho && appt.alibiReason.isNotBlank()) " (Gunakan alibi: \"${appt.alibiReason}\")" else ""
                    appendLine("- ($kind jam ${appt.targetTimeLabel}) Dengan ${appt.partnerName}$place: \"${appt.topic}\".$alibiHint -> WAJIB disinggung atau direspons di obrolan sekarang (misalnya pamit mau berangkat, ada tamu/teman yang mau ke sini, atau menagih janji sesuai sifat & kesetiaanmu)!")
                }
            }
            if (upcomingAppointments.isNotEmpty()) {
                appendLine("[JANJI / AGENDA MENDATANG DI HP (TERSIMPAN PERSISTEN)]:")
                upcomingAppointments.forEach { appt ->
                    val kind = if (appt.isSecretEcho) "Echo Chat" else "Pesan"
                    val place = if (appt.venue.isNotBlank()) " di ${appt.venue}" else ""
                    appendLine("- ($kind jam ${appt.targetTimeLabel}) Dengan ${appt.partnerName}$place: \"${appt.topic}\".")
                }
            }

            if (phoneData != null) {
                val lastRegular = phoneData.regularMessages.lastOrNull()
                val lastEcho = phoneData.echoSecretChats.lastOrNull()
                if (lastRegular != null || lastEcho != null) {
                    appendLine("[KETERKAITAN HP & OBROLAN TERBARU]:")
                    if (lastRegular != null) {
                        appendLine("- Pesan terakhir (${lastRegular.time}) dengan ${lastRegular.sender}: \"${lastRegular.preview}\"")
                    }
                    if (lastEcho != null) {
                        appendLine("- Echo Chat terakhir (${lastEcho.time}) dengan ${lastEcho.sender}: \"${lastEcho.preview}\"")
                    }
                }
            }

            append(
                "[ATURAN LARANGAN META — WAJIB 100%]: Perlakukan jam $timeHHmm WIB sebagai waktu alami cerita, pekerjaan pengguna sebagai jam kerja nyata, dan isi HP sebagai privasimu sendiri. DILARANG KERAS menyadari, bertanya, menyinggung, atau berkomentar bahwa pengguna mengubah jam virtual, menekan tombol kerja di HP, menekan sinkronkan, memakai kupon/berlian, atau membuka/mengintip HP milikmu."
            )
        }.trim()
    }

    fun detectChatTriggeredPhoneMessage(
        characterName: String,
        userText: String,
        modelText: String,
        virtualNowMs: Long,
        loyaltyProfile: LoyaltyProfile,
        characterId: String = "",
        voicePreset: com.example.data.local.VoicePreset = com.example.data.local.VoicePreset.MANJA_LEMBUT
    ): Pair<Boolean, PhoneMessageItem?> {
        val combined = "$userText $modelText".lowercase()
        val timeHHmm = VirtualClockHelper.formatTimeHHmm(virtualNowMs)
        val hasPhoneCue = listOf(
            "cek hp", "lihat hp", "buka hp", "layar hp", "balas pesan", "ngetik",
            "chat masuk", "notifikasi", "bunyi pesan", "telepon", " echo", "pesan masuk"
        ).any { combined.contains(it) }
        val hasAppointmentCue = listOf(
            "janji", "ketemu", "mampir", "tamu", "jemput", "berangkat", "keluar sebentar"
        ).any { combined.contains(it) }

        if (!hasPhoneCue && !hasAppointmentCue) return false to null

        val extractedHm = PhoneAppointmentStorage.extractHourMinute("$userText $modelText")
        val targetTimeText = extractedHm?.let {
            String.format(Locale.US, "%02d:%02d", it.first, it.second)
        } ?: timeHHmm

        val cleanExcerpt = modelText
            .replace(Regex("""\*[^*]+\*"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .ifBlank { userText.trim() }
            .take(120)

        // Secret Echo message is only triggered if explicitly referring to Echo / secret third-party
        val isExplicitSecretCue = combined.contains("echo") || combined.contains("chat rahasia") || combined.contains("pesan rahasia")
        val isSecret = !loyaltyProfile.isAbsolutelyLoyal && loyaltyProfile.allowCheatingScenario && isExplicitSecretCue

        val partner = if (isSecret) {
            val contact = CharacterPhoneGenerator.getPrimarySecretContact(characterId, characterName, voicePreset)
            contact.substringBefore(" (")
        } else {
            "Kamu"
        }

        val previewText = if (hasAppointmentCue) {
            "Agenda jam $targetTimeText: $cleanExcerpt"
        } else {
            cleanExcerpt
        }

        val item = PhoneMessageItem(
            sender = if (isSecret) "$partner (Echo)" else "Kamu (Chat Utama)",
            preview = previewText,
            time = timeHHmm,
            isSuspicious = isSecret,
            fullThread = buildList {
                if (userText.isNotBlank()) add("Kamu" to userText.take(140))
                if (modelText.isNotBlank()) add(characterName to modelText.take(180))
            }
        )
        return isSecret to item
    }

    fun buildPhoneActivityChatNarrative(
        characterName: String,
        virtualNowMs: Long,
        newRegularCount: Int,
        newEchoCount: Int,
        latestRegular: PhoneMessageItem?,
        latestEcho: PhoneMessageItem?,
        isLeftAlone: Boolean,
        loyaltyProfile: LoyaltyProfile
    ): String {
        val timeLabel = VirtualClockHelper.formatTimeHHmm(virtualNowMs)
        val hasEchoUpdate = newEchoCount > 0 && latestEcho != null
        val targetSpeaker = when {
            hasEchoUpdate && !loyaltyProfile.isAbsolutelyLoyal -> latestEcho?.sender
            latestRegular != null -> latestRegular.sender
            else -> null
        }

        val reactionSnippet = when {
            isLeftAlone && loyaltyProfile.isAbsolutelyLoyal ->
                "*Melirik layar ponsel di sampingnya pukul $timeLabel WIB sambil mengetik pelan dengan raut agak cemberut menunggumu kembali.*"
            isLeftAlone && !loyaltyProfile.isAbsolutelyLoyal && hasEchoUpdate ->
                "*Saat sendirian pukul $timeLabel WIB, layar ponselnya menyala oleh pesan baru dari ${targetSpeaker ?: "kontak"}; jarinya mengetik balasan cepat sebelum menaruh ponselnya lagi.*"
            hasEchoUpdate && !loyaltyProfile.isAbsolutelyLoyal ->
                "*Menunduk menatap layar ponselnya pukul $timeLabel WIB, membaca pesan singkat lalu mengetik balasan dengan ekspresi terjaga.*"
            else ->
                "*Mengambil ponselnya sebentar pukul $timeLabel WIB, membaca notifikasi pesan yang masuk lalu mengetik balasan singkat.*"
        }
        return reactionSnippet
    }
}
