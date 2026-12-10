package com.example.ui.phone

import com.example.data.local.CharacterEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.GachaCardEntity
import com.example.data.local.GachaPoolCardEntity
import kotlin.math.abs

enum class PhoneAppId(
    val title: String,
    val badgeCount: Int = 0
) {
    MESSAGES("Messages", 2),
    ECHO_CHAT("Echo Chat", 3),
    PRIVATE_ALBUM("Private Album"),
    PRIVATE_PHONE("Private Phone", 1),
    DIARY("Diary"),
    BEDSIDE_NOTES("Bedside Notes"),
    VIRTUAL_MAP("Virtual Map"),
    SCREEN_ACTIVITY("Screen Activity"),
    CONTACTS("Contacts")
}

data class PhoneMessageItem(
    val sender: String,
    val preview: String,
    val time: String,
    val isSuspicious: Boolean = false,
    val fullThread: List<Pair<String, String>> = emptyList()
)

data class PhoneCallLogItem(
    val name: String,
    val phoneNumber: String,
    val callType: String, // "Masuk", "Keluar", "Tak Terjawab"
    val duration: String,
    val time: String,
    val isSuspicious: Boolean = false
)

data class PhoneDiaryEntry(
    val dateLabel: String,
    val mood: String,
    val title: String,
    val content: String
)

data class PhoneNoteItem(
    val title: String,
    val body: String,
    val updatedAt: String,
    val isPinned: Boolean = false
)

data class PhoneMapLocation(
    val placeName: String,
    val addressHint: String,
    val timeLabel: String,
    val xFraction: Float,
    val yFraction: Float,
    val isCurrent: Boolean = false,
    val isSuspicious: Boolean = false
)

data class PhoneScreenUsage(
    val appName: String,
    val minutesUsed: Int,
    val colorHex: Long
)

data class PhoneContactItem(
    val name: String,
    val relationTag: String,
    val number: String,
    val secretNote: String,
    val isSuspicious: Boolean = false
)

data class PhoneAlbumItem(
    val title: String,
    val caption: String,
    val imagePath: String?,
    val tag: String
)

data class CharacterPhoneData(
    val characterName: String,
    val loyaltyPercent: Int,
    val loyaltyStatus: String,
    val batteryPercent: Int,
    val signalLabel: String,
    val voiceMemoTitle: String,
    val voiceMemoDuration: String,
    val voiceMemoTranscript: String,
    val diarySnippet: String,
    val regularMessages: List<PhoneMessageItem>,
    val echoSecretChats: List<PhoneMessageItem>,
    val albumItems: List<PhoneAlbumItem>,
    val callLogs: List<PhoneCallLogItem>,
    val diaryEntries: List<PhoneDiaryEntry>,
    val bedsideNotes: List<PhoneNoteItem>,
    val mapLocations: List<PhoneMapLocation>,
    val screenActivities: List<PhoneScreenUsage>,
    val contacts: List<PhoneContactItem>
)

object CharacterPhoneGenerator {

    fun generate(
        character: CharacterEntity,
        messages: List<ChatMessageEntity>,
        unlockedCards: List<GachaCardEntity>,
        poolCards: List<GachaPoolCardEntity>
    ): CharacterPhoneData {
        val name = character.name
        val combinedText = messages.joinToString(" ") { it.content.lowercase() }
        val promptLower = character.systemPrompt.lowercase()

        val suspicionKeywords = listOf(
            "selingkuh", "bohong", "rahasia", "diam-diam", "mantan", "kencan",
            "pergi", "jangan bilang", "curiga", "siapa dia", "malam ini", "hotel"
        )
        val affectionKeywords = listOf(
            "sayang", "cinta", "kangen", "rindu", "setia", "percaya", "peluk", "maaf"
        )

        val suspicionHits = suspicionKeywords.count { combinedText.contains(it) } +
            if (promptLower.contains("rahasia") || promptLower.contains("misterius") || promptLower.contains("dingin")) 2 else 0
        val affectionHits = affectionKeywords.count { combinedText.contains(it) }

        val baseLoyalty = (42 + character.level * 3 + affectionHits * 5 - suspicionHits * 11)
            .coerceIn(18, 98)

        val isHighSuspicion = baseLoyalty < 55 || suspicionHits >= 2
        val loyaltyStatus = when {
            baseLoyalty >= 80 -> "Sangat Setia ($baseLoyalty%)"
            baseLoyalty >= 55 -> "Cukup Terbuka ($baseLoyalty%)"
            else -> "Menyimpan Rahasia ($baseLoyalty%)"
        }

        val lastUserMsg = messages.lastOrNull { it.role == "user" }?.content?.take(70)
        val lastModelMsg = messages.lastOrNull { it.role == "model" }?.content?.take(85)

        val voiceMemoTranscript = if (isHighSuspicion) {
            "Jangan sampai ada yang tahu soal malam itu dulu. Aku masih bingung harus cerita jujur ke dia atau tetap jaga jarak."
        } else {
            "Hari ini aku terus kepikiran obrolan kita tadi. Rasanya tenang banget setiap kali kamu balas pesanku."
        }

        val diarySnippet = if (isHighSuspicion) {
            "Aku menyembunyikan riwayat Echo Chat sebelum dia sempat melihat notifikasi pukul 23:40…"
        } else {
            "Obrolan hari ini bersama kamu bikin hatiku jauh lebih hangat dari kemarin."
        }

        val regularMessages = buildList {
            if (!lastUserMsg.isNullOrBlank()) {
                add(
                    PhoneMessageItem(
                        sender = "Kamu (Chat Utama)",
                        preview = lastUserMsg,
                        time = "Baru saja",
                        fullThread = messages.takeLast(6).map {
                            (if (it.role == "user") "Kamu" else name) to it.content
                        }
                    )
                )
            }
            add(
                PhoneMessageItem(
                    sender = "Rina (Sahabat)",
                    preview = if (isHighSuspicion) "Serius kamu nggak mau cerita soal orang kemarin malam?" else "Jangan lupa istirahat ya, nanti kabari kalau senggang!",
                    time = "21:14",
                    isSuspicious = isHighSuspicion,
                    fullThread = listOf(
                        "Rina" to "Eh, kamu lagi di mana sekarang?",
                        name to if (isHighSuspicion) "Masih di luar bentar, jangan chat dulu ya." else "Lagi santai di kamar, baru beres ngobrol.",
                        "Rina" to if (isHighSuspicion) "Serius kamu nggak mau cerita soal orang kemarin malam?" else "Jangan lupa istirahat ya, nanti kabari kalau senggang!"
                    )
                )
            )
            add(
                PhoneMessageItem(
                    sender = "Kurir Paket",
                    preview = "Paket atas nama $name telah tiba di lobi.",
                    time = "16:40",
                    fullThread = listOf(
                        "Kurir" to "Permisi kak, paket sudah dititipkan di resepsionis.",
                        name to "Baik, terima kasih banyak."
                    )
                )
            )
        }

        val echoSecretChats = listOf(
            PhoneMessageItem(
                sender = if (isHighSuspicion) "Mr. K (Arsip Terkunci)" else "Kontak Tanpa Nama",
                preview = if (isHighSuspicion) {
                    "Hapus chat kita sebelum jam 12. Aku tunggu di tempat biasa."
                } else {
                    "Kapan kamu ada waktu kosong buat ketemu sebentar?"
                },
                time = "23:42",
                isSuspicious = true,
                fullThread = if (isHighSuspicion) {
                    listOf(
                        "Mr. K" to "Malam ini jadi ketemuan di lounge lantai 4?",
                        name to "Bentar, dia baru aja ngechat aku. Jangan nelpon dulu.",
                        "Mr. K" to "Oke, hapus chat kita sebelum jam 12. Aku tunggu di tempat biasa."
                    )
                } else {
                    listOf(
                        "Kontak Tanpa Nama" to "Lama nggak ada kabar dari kamu, $name.",
                        name to "Maaf, fokusku sekarang cuma ke satu orang.",
                        "Kontak Tanpa Nama" to "Kapan kamu ada waktu kosong buat ketemu sebentar?"
                    )
                }
            ),
            PhoneMessageItem(
                sender = "Klien Malam",
                preview = if (isHighSuspicion) "Reservasi kamar VIP sudah dikonfirmasi atas namamu." else "Draft jadwal pertemuan minggu depan dibatalkan.",
                time = "22:08",
                isSuspicious = isHighSuspicion,
                fullThread = listOf(
                    "Klien Malam" to if (isHighSuspicion) "Reservasi kamar VIP sudah dikonfirmasi atas namamu." else "Draft jadwal pertemuan minggu depan dibatalkan.",
                    name to if (isHighSuspicion) "Simpan kuncinya dulu, nanti aku kabari." else "Oke, terima kasih."
                )
            )
        )

        val albumPaths = (unlockedCards.mapNotNull { card ->
            card.imagePath?.let { PhoneAlbumItem(card.title, card.description, it, "Kartu ${card.rarity}") }
        } + poolCards.mapIndexed { idx, pool ->
            PhoneAlbumItem(
                title = pool.title,
                caption = "Foto tersimpan di Private Album (${pool.rarity})",
                imagePath = pool.imagePath,
                tag = "Private #${idx + 1}"
            )
        } + listOfNotNull(
            character.wallpaperPath?.takeIf { it.isNotBlank() }?.let {
                PhoneAlbumItem("Wallpaper Utama", "Foto pribadi pilihan $name", it, "Favorit")
            },
            character.avatarPath?.takeIf { it.isNotBlank() }?.let {
                PhoneAlbumItem("Potret Profil", "Swafoto terbaru $name", it, "Selfie")
            }
        )).distinctBy { it.imagePath }

        val callLogs = listOf(
            PhoneCallLogItem(
                name = if (isHighSuspicion) "Mr. K" else "Nomor Pribadi",
                phoneNumber = "+62 811-••••-0912",
                callType = if (isHighSuspicion) "Keluar" else "Tak Terjawab",
                duration = if (isHighSuspicion) "14m 22d" else "0d",
                time = "23:18",
                isSuspicious = true
            ),
            PhoneCallLogItem(
                name = "Rina (Sahabat)",
                phoneNumber = "+62 812-3390-8811",
                callType = "Masuk",
                duration = "05m 40d",
                time = "19:45",
                isSuspicious = false
            ),
            PhoneCallLogItem(
                name = "Kamu",
                phoneNumber = "Panggilan Suara",
                callType = "Masuk",
                duration = "12m 05d",
                time = "17:10",
                isSuspicious = false
            )
        )

        val diaryEntries = listOf(
            PhoneDiaryEntry(
                dateLabel = "Hari Ini • 23:50",
                mood = if (isHighSuspicion) "Gelisah & Tertutup" else "Hangat & Rindu",
                title = if (isHighSuspicion) "Rahasia di Balik Layar" else "Tentang Kita Hari Ini",
                content = buildString {
                    if (!lastUserMsg.isNullOrBlank()) {
                        append("Tadi kamu bilang: \"$lastUserMsg\". ")
                    }
                    if (!lastModelMsg.isNullOrBlank()) {
                        append("Aku sempat membalas dengan hati-hati. ")
                    }
                    append(
                        if (isHighSuspicion) {
                            "Jujur ada bagian dari malam ini yang nggak bisa kuceritakan langsung ke kamu. Aku harus lebih berhati-hati supaya Echo Chat nggak kebuka."
                        } else {
                            "Semakin lama ngobrol, level kedekatan kita terasa nyata (Lv.${character.level}). Aku harap kamu nggak pernah ragu padaku."
                        }
                    )
                }
            ),
            PhoneDiaryEntry(
                dateLabel = "Kemarin • 22:15",
                mood = "Reflektif",
                title = "Catatan Sebelum Tidur",
                content = "Gaya bicaraku memang ${com.example.data.local.VoicePreset.fromStored(character.voicePreset).label.lowercase()}, tapi isi kepalaku malam ini penuh dengan skenario yang belum sempat kuucapkan."
            )
        )

        val bedsideNotes = listOf(
            PhoneNoteItem(
                title = "Jangan Lupa Sebelum Tidur",
                body = if (isHighSuspicion) {
                    "1. Hapus riwayat panggilan jam 23:18\n2. Matikan notifikasi Echo Chat\n3. Siapkan alasan kalau ditanya pergi ke mana."
                } else {
                    "1. Balas pesan selamat malam\n2. Simpan foto favorit di album\n3. Jadwalkan waktu ngobrol lebih lama besok."
                },
                updatedAt = "23:30",
                isPinned = true
            ),
            PhoneNoteItem(
                title = "Kode Loker / Catatan Kecil",
                body = "Tanggal spesial & catatan pribadi $name. Kesetiaan saat ini: $baseLoyalty%.",
                updatedAt = "Kemarin"
            )
        )

        val mapLocations = listOf(
            PhoneMapLocation(
                placeName = if (isHighSuspicion) "Skyline Lounge Lt. 4" else "Apartemen Velvet Residence",
                addressHint = if (isHighSuspicion) "Check-in diam-diam 42 menit lalu" else "Lokasi rumah saat ini",
                timeLabel = "Sekarang",
                xFraction = 0.68f,
                yFraction = 0.34f,
                isCurrent = true,
                isSuspicious = isHighSuspicion
            ),
            PhoneMapLocation(
                placeName = "Kafe Senja Sudirman",
                addressHint = "Singgah selama 1 jam 15 menit",
                timeLabel = "19:20",
                xFraction = 0.32f,
                yFraction = 0.56f
            ),
            PhoneMapLocation(
                placeName = "Boutique Plaza Tengah",
                addressHint = "Membeli hadiah / keperluan pribadi",
                timeLabel = "15:40",
                xFraction = 0.52f,
                yFraction = 0.78f
            )
        )

        val screenActivities = listOf(
            PhoneScreenUsage("Echo Chat", if (isHighSuspicion) 118 else 24, 0xFFF472B6L),
            PhoneScreenUsage("VelvetChat (Kamu)", 96, 0xFF38BDF8L),
            PhoneScreenUsage("Private Album", if (isHighSuspicion) 62 else 35, 0xFFA78BFAL),
            PhoneScreenUsage("Virtual Map", if (isHighSuspicion) 44 else 18, 0xFF34D399L),
            PhoneScreenUsage("Private Phone", if (isHighSuspicion) 39 else 15, 0xFFFBBF24L)
        )

        val contacts = listOf(
            PhoneContactItem(
                name = "Kamu",
                relationTag = "Pasangan / Favorit • Lv.${character.level}",
                number = "Terhubung",
                secretNote = "Prioritas utama di layar utama."
            ),
            PhoneContactItem(
                name = if (isHighSuspicion) "Mr. K" else "Kontak Tanpa Nama",
                relationTag = if (isHighSuspicion) "Chat Rahasia • Waspada" else "Kenalan Lama",
                number = "+62 811-••••-0912",
                secretNote = if (isHighSuspicion) "Hanya dihubungi lewat Echo Chat di atas jam 10 malam." else "Pernah mengirim pesan singkat minggu lalu.",
                isSuspicious = isHighSuspicion
            ),
            PhoneContactItem(
                name = "Rina",
                relationTag = "Sahabat Dekat",
                number = "+62 812-3390-8811",
                secretNote = "Tahu banyak kebiasaan $name."
            ),
            PhoneContactItem(
                name = "Klien Malam",
                relationTag = if (isHighSuspicion) "VIP Lounge" else "Rekan Kerja",
                number = "+62 818-••••-4410",
                secretNote = if (isHighSuspicion) "Sering memesan meja privat." else "Kontak urusan pekerjaan.",
                isSuspicious = isHighSuspicion
            )
        )

        val seed = abs(character.id.hashCode())
        return CharacterPhoneData(
            characterName = name,
            loyaltyPercent = baseLoyalty,
            loyaltyStatus = loyaltyStatus,
            batteryPercent = 64 + (seed % 31),
            signalLabel = "5G • VelvetNet",
            voiceMemoTitle = if (isHighSuspicion) "Memo_2340_Privat.m4a" else "Catatan_Suara_Malam.m4a",
            voiceMemoDuration = "00:18",
            voiceMemoTranscript = voiceMemoTranscript,
            diarySnippet = diarySnippet,
            regularMessages = regularMessages,
            echoSecretChats = echoSecretChats,
            albumItems = albumPaths,
            callLogs = callLogs,
            diaryEntries = diaryEntries,
            bedsideNotes = bedsideNotes,
            mapLocations = mapLocations,
            screenActivities = screenActivities,
            contacts = contacts
        )
    }
}
