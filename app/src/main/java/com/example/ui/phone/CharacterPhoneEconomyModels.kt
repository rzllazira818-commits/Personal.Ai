package com.example.ui.phone

import com.example.data.local.CharacterEntity
import com.example.data.local.CharacterGender
import com.example.data.local.CharacterPhoneEconomyEntity
import com.example.data.local.VoicePreset
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong
import org.json.JSONArray
import org.json.JSONObject

enum class FinancialPersonality {
    MATRE_GLAMOUR,
    HANGAT_SEDERHANA,
    DINGIN_TEGAS,
    CERIA_BOROS,
    BIJAK_HEMAT
}

data class CharacterFinancialProfile(
    val personality: FinancialPersonality,
    val gender: CharacterGender,
    val jobTitle: String,
    val jobActivityDescription: String,
    val shiftIncomeRp: Long,
    val initialCharacterWalletRp: Long,
    val initialUserWalletRp: Long,
    val dowryAmountRp: Long,
    val minLoyaltyForJointWallet: Int,
    val jointWalletWilling: Boolean,
    val loanWillingMinLoyalty: Int,
    val allowHighRiskLoans: Boolean
)

data class WorkMissionSpec(
    val id: String,
    val title: String,
    val description: String,
    val rewardRp: Long,
    val cooldownMs: Long,
    val minJobsRequired: Int,
    val challengeQuestion: String,
    val challengeOptions: List<String>,
    val correctOptionIndex: Int
)

enum class ShopItemTier {
    MURAH_SIMPEL,
    ROMANTIS_HANGAT,
    ESTETIK_KOLEKSI,
    MEWAH_PREMIUM,
    MISTERI_PRELOVED
}

data class PhoneShopItem(
    val id: String,
    val name: String,
    val categoryLabel: String,
    val sellerType: String, // "Second-hand" or "Toko Online"
    val priceRp: Long,
    val tier: ShopItemTier,
    val description: String
)

data class InventoryGiftItem(
    val itemId: String,
    val name: String,
    val sellerType: String,
    val priceRp: Long,
    val tier: ShopItemTier,
    val quantity: Int
)

data class BankLoanOffer(
    val id: String,
    val title: String,
    val principalRp: Long,
    val interestPercent: Int,
    val totalInstallments: Int,
    val isHighRisk: Boolean,
    val summary: String
) {
    val totalPayableRp: Long
        get() = principalRp + ((principalRp * interestPercent) / 100L)

    val installmentAmountRp: Long
        get() = ((totalPayableRp + totalInstallments - 1) / totalInstallments)
}

data class BankLoanRecord(
    val id: String,
    val title: String,
    val principalRp: Long,
    val interestPercent: Int,
    val totalPayableRp: Long,
    val remainingPayableRp: Long,
    val installmentAmountRp: Long,
    val paidInstallments: Int,
    val totalInstallments: Int,
    val createdAt: Long
) {
    val isPaidOff: Boolean
        get() = remainingPayableRp <= 0L
}

data class EconomyTransactionItem(
    val id: String,
    val title: String,
    val amountText: String,
    val actorLabel: String,
    val isPositive: Boolean,
    val timestamp: Long
)

data class CharacterPhoneEconomyState(
    val characterId: String,
    val profile: CharacterFinancialProfile,
    val userWalletRp: Long,
    val characterWalletRp: Long,
    val jointWalletRp: Long,
    val isMarried: Boolean,
    val isJointWalletEnabled: Boolean,
    val dowryCompleted: Boolean,
    val dowryAmountRp: Long,
    val loyaltyModifier: Int,
    val characterJobTitle: String,
    val characterLastWorkAt: Long,
    val characterLastActivityNote: String,
    val userCompletedJobsCount: Int,
    val missionCooldowns: Map<String, Long>,
    val inventory: List<InventoryGiftItem>,
    val loans: List<BankLoanRecord>,
    val ledger: List<EconomyTransactionItem>,
    val lastReactionMessage: String
)

data class GiftEvaluationResult(
    val loyaltyDelta: Int,
    val reactionMessage: String,
    val isPositive: Boolean
)

enum class JointTransferAction {
    DEPOSIT_TO_JOINT,
    WITHDRAW_FROM_JOINT,
    SEND_TO_CHARACTER,
    ASK_FROM_CHARACTER
}

object CharacterPhoneEconomyEngine {

    private val rupiahLocale = Locale("id", "ID")

    fun formatRupiah(amount: Long): String {
        val fmt = NumberFormat.getNumberInstance(rupiahLocale)
        val absVal = abs(amount)
        val formatted = fmt.format(absVal).replace(',', '.')
        return if (amount < 0) "-Rp $formatted" else "Rp $formatted"
    }

    fun deriveProfile(character: CharacterEntity): CharacterFinancialProfile {
        val preset = VoicePreset.fromStored(character.voicePreset)
        val gender = preset.gender
        val promptLower = character.systemPrompt.lowercase()
        val seed = abs(character.id.hashCode() + character.name.hashCode())

        val isMatreOrGlamour = listOf(
            "matre", "mewah", "kaya", "glamor", "sosialita", "sultan", "ceo", "direktur",
            "model", "idol", "bintang", "elegan", "mahal", "materialistis", "serak sensual"
        ).any { promptLower.contains(it) } || preset == VoicePreset.SERAK_SENSUAL

        val isColdOrStrict = listOf(
            "dingin", "tsundere", "tegas", "ketat", "cuek", "misterius", "kurator", "pengacara", "detektif", "bos"
        ).any { promptLower.contains(it) } || preset == VoicePreset.DINGIN || preset == VoicePreset.COWOK_DINGIN

        val isWiseOrThrifty = listOf(
            "bijaksana", "dewasa", "keibuan", "dosen", "penulis", "sabar", "hemat", "tenang", "dokter"
        ).any { promptLower.contains(it) } || preset == VoicePreset.DEWASA_KEIBUAN || preset == VoicePreset.COWOK_DEWASA

        val isCheerfulOrSpontaneous = listOf(
            "ceria", "humoris", "musisi", "gitar", "energetik", "seru", "santai"
        ).any { promptLower.contains(it) } || preset == VoicePreset.CERIA || preset == VoicePreset.COWOK_CERIA

        val personality = when {
            isMatreOrGlamour -> FinancialPersonality.MATRE_GLAMOUR
            isColdOrStrict -> FinancialPersonality.DINGIN_TEGAS
            isWiseOrThrifty -> FinancialPersonality.BIJAK_HEMAT
            isCheerfulOrSpontaneous -> FinancialPersonality.CERIA_BOROS
            else -> FinancialPersonality.HANGAT_SEDERHANA
        }

        val (jobTitle, jobActivity, baseShiftPay) = when {
            promptLower.contains("idol") || promptLower.contains("penyanyi") ->
                Triple("Trainee Vocal & Endorsement", "Baru kelar latihan koreografi & pemotretan brand.", 195_000L)
            promptLower.contains("musisi") || promptLower.contains("gitar") ->
                Triple("Musisi Kafe & Live Session", "Selesai manggung akustik 2 jam di kafe Senopati.", 135_000L)
            promptLower.contains("dosen") || promptLower.contains("penulis") ->
                Triple("Dosen & Penulis Jurnal", "Mengoreksi riset mahasiswa & menyelesaikan artikel baru.", 235_000L)
            promptLower.contains("ceo") || promptLower.contains("direktur") || promptLower.contains("karismatik") ->
                Triple("Konsultan Strategi Bisnis", "Menutup rapat proyek klien eksekutif hari ini.", 290_000L)
            promptLower.contains("anime") || promptLower.contains("ilustrator") || promptLower.contains("kurator") ->
                Triple("Ilustrator & Kurator Galeri", "Menyelesaikan komisi ilustrasi klien eksklusif.", 185_000L)
            gender == CharacterGender.MALE && personality == FinancialPersonality.DINGIN_TEGAS ->
                Triple("Arsitek & Desainer Interior", "Mengawasi revisi cetak biru proyek apartemen.", 245_000L)
            gender == CharacterGender.FEMALE && personality == FinancialPersonality.MATRE_GLAMOUR ->
                Triple("Model Editorial & Lifestyle Creator", "Selesai sesi pemotretan studio & review parfum.", 260_000L)
            gender == CharacterGender.FEMALE && personality == FinancialPersonality.BIJAK_HEMAT ->
                Triple("Psikolog & Konselor Karier", "Menuntaskan 3 sesi konseling dengan penuh empati.", 210_000L)
            else -> when (personality) {
                FinancialPersonality.MATRE_GLAMOUR ->
                    Triple("Fashion Stylist & Influencer", "Selesai kurasi outfit klien & upload kampanye berbayar.", 240_000L)
                FinancialPersonality.DINGIN_TEGAS ->
                    Triple("Analis Keuangan Senior", "Merampungkan audit laporan kuartal tepat waktu.", 230_000L)
                FinancialPersonality.BIJAK_HEMAT ->
                    Triple("Editor Buku & Penulis Lepas", "Menyunting naskah novel terbaru di meja kerja.", 190_000L)
                FinancialPersonality.CERIA_BOROS ->
                    Triple("Host Livestream & Barista Spesial", "Ramai banget shift kafe hari ini plus banyak tips!", 140_000L)
                FinancialPersonality.HANGAT_SEDERHANA ->
                    Triple("Desainer Florist & Konten Kreatif", "Merangkai pesanan buket bunga & memotret katalog.", 160_000L)
            }
        }

        val shiftIncome = baseShiftPay + ((seed % 5) * 15_000L)
        val initialCharWallet = when (personality) {
            FinancialPersonality.MATRE_GLAMOUR -> 1_450_000L + ((seed % 6) * 150_000L)
            FinancialPersonality.DINGIN_TEGAS -> 1_200_000L + ((seed % 5) * 120_000L)
            FinancialPersonality.BIJAK_HEMAT -> 980_000L + ((seed % 5) * 100_000L)
            FinancialPersonality.CERIA_BOROS -> 420_000L + ((seed % 4) * 75_000L)
            FinancialPersonality.HANGAT_SEDERHANA -> 680_000L + ((seed % 4) * 80_000L)
        }

        val initialUserWallet = 120_000L + ((seed % 4) * 20_000L)

        // Mahar in Rupiah (gender-based rule: Female receives dowry from user; Male gives dowry to user)
        val dowryRp = when (gender) {
            CharacterGender.FEMALE -> when (personality) {
                FinancialPersonality.MATRE_GLAMOUR -> 3_000_000L
                FinancialPersonality.DINGIN_TEGAS -> 1_800_000L
                FinancialPersonality.BIJAK_HEMAT -> 1_000_000L
                FinancialPersonality.CERIA_BOROS -> 750_000L
                FinancialPersonality.HANGAT_SEDERHANA -> 600_000L
            }
            CharacterGender.MALE -> when (personality) {
                FinancialPersonality.MATRE_GLAMOUR -> 2_800_000L
                FinancialPersonality.DINGIN_TEGAS -> 2_000_000L
                FinancialPersonality.BIJAK_HEMAT -> 1_500_000L
                FinancialPersonality.CERIA_BOROS -> 900_000L
                FinancialPersonality.HANGAT_SEDERHANA -> 1_100_000L
            }
        }

        val (minJointLoyalty, jointWilling) = when (personality) {
            FinancialPersonality.MATRE_GLAMOUR -> 75 to false // Refuses unless high loyalty / special trust
            FinancialPersonality.DINGIN_TEGAS -> 68 to true
            FinancialPersonality.BIJAK_HEMAT -> 55 to true
            FinancialPersonality.CERIA_BOROS -> 45 to true
            FinancialPersonality.HANGAT_SEDERHANA -> 40 to true
        }

        val (loanMinLoyalty, allowRiskyLoan) = when (personality) {
            FinancialPersonality.BIJAK_HEMAT -> 65 to false
            FinancialPersonality.DINGIN_TEGAS -> 72 to false
            FinancialPersonality.MATRE_GLAMOUR -> 70 to true
            FinancialPersonality.CERIA_BOROS -> 45 to true
            FinancialPersonality.HANGAT_SEDERHANA -> 50 to false
        }

        return CharacterFinancialProfile(
            personality = personality,
            gender = gender,
            jobTitle = jobTitle,
            jobActivityDescription = jobActivity,
            shiftIncomeRp = shiftIncome,
            initialCharacterWalletRp = initialCharWallet,
            initialUserWalletRp = initialUserWallet,
            dowryAmountRp = dowryRp,
            minLoyaltyForJointWallet = minJointLoyalty,
            jointWalletWilling = jointWilling,
            loanWillingMinLoyalty = loanMinLoyalty,
            allowHighRiskLoans = allowRiskyLoan
        )
    }

    fun getWorkMissionsForCharacter(character: CharacterEntity): List<WorkMissionSpec> {
        val seed = abs(character.id.hashCode())
        val codeSuffix = 100 + (seed % 899)
        return listOf(
            WorkMissionSpec(
                id = "work_courier",
                title = "Kurir Antar Paket Harian",
                description = "Antar paket tepat waktu. Verifikasi kode serah terima untuk menerima upah.",
                rewardRp = 28_000L,
                cooldownMs = 120_000L, // 2 menit
                minJobsRequired = 0,
                challengeQuestion = "Pilih kode resi paket prioritas yang valid untuk rute #VLT-$codeSuffix:",
                challengeOptions = listOf("VLT-$codeSuffix", "ERR-000", "XXX-999"),
                correctOptionIndex = 0
            ),
            WorkMissionSpec(
                id = "work_admin",
                title = "Admin CS Toko Online",
                description = "Balas komplain pelanggan dengan ramah agar toko mendapat rating bintang 5.",
                rewardRp = 52_000L,
                cooldownMs = 240_000L, // 4 menit
                minJobsRequired = 0,
                challengeQuestion = "Pembeli bertanya paket belum sampai. Balasan paling profesional adalah:",
                challengeOptions = listOf(
                    "Tunggu aja, bukan urusan kami.",
                    "Mohon maaf atas keterlambatannya Kak, kami bantu lacak resinya sekarang ya.",
                    "Cancel aja kalau nggak sabar."
                ),
                correctOptionIndex = 1
            ),
            WorkMissionSpec(
                id = "work_freelance",
                title = "Proyek Desain & Edit Konten",
                description = "Kerjakan revisi desain klien sesuai brief. Butuh ketelitian tinggi.",
                rewardRp = 95_000L,
                cooldownMs = 420_000L, // 7 menit
                minJobsRequired = 1,
                challengeQuestion = "Klien minta warna dominan hangat & elegan untuk poster makan malam. Pilih palet:",
                challengeOptions = listOf(
                    "Hijau Neon & Kuning Stabilo",
                    "Emas Hangat, Krem & Hitam Elegan",
                    "Abu-abu Polos Tanpa Teks"
                ),
                correctOptionIndex = 1
            ),
            WorkMissionSpec(
                id = "work_overtime",
                title = "Lembur Audit Proyek Eksklusif",
                description = "Tugas berat berisiko penalti jika salah hitung. Khusus pekerja berpengalaman.",
                rewardRp = 175_000L,
                cooldownMs = 720_000L, // 12 menit
                minJobsRequired = 2,
                challengeQuestion = "Hitung total bersih: Pendapatan Rp 250.000 dikurangi biaya admin Rp 35.000 =",
                challengeOptions = listOf("Rp 205.000", "Rp 225.000", "Rp 215.000"),
                correctOptionIndex = 2
            )
        )
    }

    fun getShopCatalogForCharacter(character: CharacterEntity): List<PhoneShopItem> {
        val charName = character.name
        return listOf(
            PhoneShopItem(
                id = "item_keychain",
                name = "Gantungan Kunci Diskon",
                categoryLabel = "Aksesoris Murah",
                sellerType = "Second-hand",
                priceRp = 25_000L,
                tier = ShopItemTier.MURAH_SIMPEL,
                description = "Gantungan kunci bekas pajangan. Murah meriah, tapi karakter bergaya mewah bisa merasa diremehkan."
            ),
            PhoneShopItem(
                id = "item_coffee_croissant",
                name = "Kopi Susu & Croissant Hangat",
                categoryLabel = "Kuliner Santai",
                sellerType = "Toko Online",
                priceRp = 48_000L,
                tier = ShopItemTier.ROMANTIS_HANGAT,
                description = "Camilan hangat favorit buat menemani $charName saat capek kerja."
            ),
            PhoneShopItem(
                id = "item_mystery_box",
                name = "Kotak Misteri Preloved",
                categoryLabel = "Kejutan Acak",
                sellerType = "Second-hand",
                priceRp = 95_000L,
                tier = ShopItemTier.MISTERI_PRELOVED,
                description = "Isi barang bekas acak yang tidak terduga — bisa bikin senang atau bikin kesal tergantung selera $charName!"
            ),
            PhoneShopItem(
                id = "item_rose_bouquet",
                name = "Buket Mawar & Kartu Ucapan",
                categoryLabel = "Romantis",
                sellerType = "Toko Online",
                priceRp = 135_000L,
                tier = ShopItemTier.ROMANTIS_HANGAT,
                description = "Bunga segar bertuliskan pesan manis khusus untuk $charName."
            ),
            PhoneShopItem(
                id = "item_retro_headphone",
                name = "Headphone Retro Lo-Fi",
                categoryLabel = "Musik & Hobi",
                sellerType = "Second-hand",
                priceRp = 320_000L,
                tier = ShopItemTier.ESTETIK_KOLEKSI,
                description = "Headphone vintage terawat, cocok untuk teman dengar musik malam."
            ),
            PhoneShopItem(
                id = "item_analog_cam",
                name = "Kamera Analog Vintage",
                categoryLabel = "Estetik & Koleksi",
                sellerType = "Second-hand",
                priceRp = 450_000L,
                tier = ShopItemTier.ESTETIK_KOLEKSI,
                description = "Kamera film klasik kondisi mulus untuk mengabadikan momen berdua."
            ),
            PhoneShopItem(
                id = "item_niche_perfume",
                name = "Parfum Niche Velvet 50ml",
                categoryLabel = "Mewah & Elegan",
                sellerType = "Toko Online",
                priceRp = 780_000L,
                tier = ShopItemTier.MEWAH_PREMIUM,
                description = "Aroma elegan tahan lama yang sangat memikat selera berkelas."
            ),
            PhoneShopItem(
                id = "item_luxury_watch",
                name = "Jam Tangan Kulit Klasik",
                categoryLabel = "Hadiah Spesial",
                sellerType = "Toko Online",
                priceRp = 1_150_000L,
                tier = ShopItemTier.MEWAH_PREMIUM,
                description = "Jam tangan berdesain abadi. Cocok untuk pasangan yang serius."
            ),
            PhoneShopItem(
                id = "item_couple_ring",
                name = "Cincin Berlian Mini Couple",
                categoryLabel = "Komitmen Tertinggi",
                sellerType = "Toko Online",
                priceRp = 1_950_000L,
                tier = ShopItemTier.MEWAH_PREMIUM,
                description = "Simbol ikatan spesial dengan kilau elegan untuk $charName."
            )
        )
    }

    fun getBankLoanOffers(): List<BankLoanOffer> = listOf(
        BankLoanOffer(
            id = "loan_micro",
            title = "Pinjaman Rumah Tangga Ringan",
            principalRp = 500_000L,
            interestPercent = 10,
            totalInstallments = 5,
            isHighRisk = false,
            summary = "Bunga 10% • 5x cicilan @ Rp 110.000 (Total Rp 550.000)"
        ),
        BankLoanOffer(
            id = "loan_medium",
            title = "Kredit Modal & Kebutuhan Pasangan",
            principalRp = 1_500_000L,
            interestPercent = 15,
            totalInstallments = 5,
            isHighRisk = false,
            summary = "Bunga 15% • 5x cicilan @ Rp 345.000 (Total Rp 1.725.000)"
        ),
        BankLoanOffer(
            id = "loan_large",
            title = "Pinjaman Ekspres Limit Besar",
            principalRp = 3_000_000L,
            interestPercent = 20,
            totalInstallments = 6,
            isHighRisk = true,
            summary = "Bunga 20% • 6x cicilan @ Rp 600.000 (Total Rp 3.600.000)"
        )
    )

    fun evaluateGiftReaction(
        character: CharacterEntity,
        profile: CharacterFinancialProfile,
        currentLoyaltyPercent: Int,
        item: InventoryGiftItem
    ): GiftEvaluationResult {
        val name = character.name
        val personality = profile.personality

        return when (item.tier) {
            ShopItemTier.MURAH_SIMPEL -> when (personality) {
                FinancialPersonality.MATRE_GLAMOUR -> GiftEvaluationResult(
                    loyaltyDelta = -7,
                    reactionMessage = "$name melirik ${item.name} sebentar lalu menghela napas: \"Seriusan kamu cuma ngasih ginian? Aku kira kamu lebih niat... 😒\"",
                    isPositive = false
                )
                FinancialPersonality.DINGIN_TEGAS -> GiftEvaluationResult(
                    loyaltyDelta = -4,
                    reactionMessage = "$name menaruh ${item.name} di meja tanpa banyak ekspresi: \"Lain kali nggak usah beli barang beginian, terasa asal pilih aja. ❄️\"",
                    isPositive = false
                )
                FinancialPersonality.BIJAK_HEMAT -> GiftEvaluationResult(
                    loyaltyDelta = 2,
                    reactionMessage = "$name tersenyum kecil: \"Makasih ya, lucu juga kok. Yang penting kamu nggak boros. 😊\"",
                    isPositive = true
                )
                FinancialPersonality.CERIA_BOROS -> GiftEvaluationResult(
                    loyaltyDelta = 1,
                    reactionMessage = "$name tertawa kecil: \"Wkwk unik sih ${item.name}-nya, tapi besok traktir es kopi ya! 😄\"",
                    isPositive = true
                )
                FinancialPersonality.HANGAT_SEDERHANA -> GiftEvaluationResult(
                    loyaltyDelta = 3,
                    reactionMessage = "$name memeluk hadiah kecil itu hangat: \"Lucu banget! Aku suka kok apa pun yang kamu kasih 💖\"",
                    isPositive = true
                )
            }

            ShopItemTier.MISTERI_PRELOVED -> {
                val rollPositive = (abs(name.hashCode() + item.itemId.hashCode() + currentLoyaltyPercent) % 10) >= 4
                if (personality == FinancialPersonality.MATRE_GLAMOUR || (!rollPositive && personality != FinancialPersonality.HANGAT_SEDERHANA)) {
                    GiftEvaluationResult(
                        loyaltyDelta = -5,
                        reactionMessage = "$name membuka Kotak Misteri dan wajahnya langsung muram: \"Isinya barang bekas yang aneh... duh agak ilfeel sih jujur. 😬\"",
                        isPositive = false
                    )
                } else {
                    GiftEvaluationResult(
                        loyaltyDelta = 5,
                        reactionMessage = "$name berseru kaget lalu tertawa senang: \"Eh ternyata isi kotak misterinya pas banget sama seleraku! ✨\"",
                        isPositive = true
                    )
                }
            }

            ShopItemTier.ROMANTIS_HANGAT -> when (personality) {
                FinancialPersonality.MATRE_GLAMOUR -> if (item.priceRp < 100_000L) {
                    GiftEvaluationResult(
                        loyaltyDelta = 2,
                        reactionMessage = "$name menerima ${item.name} dengan anggun: \"Lumayan manis sih, makasih udah inget aku 😉\"",
                        isPositive = true
                    )
                } else {
                    GiftEvaluationResult(
                        loyaltyDelta = 5,
                        reactionMessage = "$name tersenyum puas: \"Cantik banget! Kelihatan kalau kamu mulai paham caranya memanjakan aku 💋✨\"",
                        isPositive = true
                    )
                }
                FinancialPersonality.DINGIN_TEGAS -> GiftEvaluationResult(
                    loyaltyDelta = 5,
                    reactionMessage = "$name sempat terdiam sebelum tersenyum tipis: \"Hmm... makasih. Kamu ternyata cukup perhatian juga ya. ✨\"",
                    isPositive = true
                )
                else -> GiftEvaluationResult(
                    loyaltyDelta = 6,
                    reactionMessage = "$name langsung tersenyum cerah: \"Ya ampun manis banget! Beneran bikin hariku jadi hangat hari ini 🥰💕\"",
                    isPositive = true
                )
            }

            ShopItemTier.ESTETIK_KOLEKSI -> when (personality) {
                FinancialPersonality.BIJAK_HEMAT -> GiftEvaluationResult(
                    loyaltyDelta = 6,
                    reactionMessage = "$name memandang ${item.name} dengan kagum: \"Pilihan yang berkelas dan penuh kenangan. Aku simpan baik-baik ya! 📸✨\"",
                    isPositive = true
                )
                FinancialPersonality.DINGIN_TEGAS -> GiftEvaluationResult(
                    loyaltyDelta = 7,
                    reactionMessage = "$name memegangnya dengan hati-hati: \"Kualitasnya bagus. Jujur aku sangat menghargai selera pilihanmu kali ini. 🖤\"",
                    isPositive = true
                )
                FinancialPersonality.MATRE_GLAMOUR -> GiftEvaluationResult(
                    loyaltyDelta = 3,
                    reactionMessage = "$name tersenyum tipis: \"Estetik juga sih, boleh lah buat properti foto. Makasih ya 📷\"",
                    isPositive = true
                )
                else -> GiftEvaluationResult(
                    loyaltyDelta = 7,
                    reactionMessage = "$name tampak sangat antusias: \"Wah keren banget!! Nanti kita pakai bareng ya 😍🎶\"",
                    isPositive = true
                )
            }

            ShopItemTier.MEWAH_PREMIUM -> when (personality) {
                FinancialPersonality.BIJAK_HEMAT -> if (currentLoyaltyPercent < 60) {
                    GiftEvaluationResult(
                        loyaltyDelta = -2,
                        reactionMessage = "$name mengernyit khawatir: \"Ini mahal banget loh... aku senang niatmu, tapi aku nggak mau kamu boros atau memaksakan diri. 😔\"",
                        isPositive = false
                    )
                } else {
                    GiftEvaluationResult(
                        loyaltyDelta = 8,
                        reactionMessage = "$name menggenggam tanganmu lembut: \"Hadiah seistimewa ini bakal kujaga seumur hidup, makasih sudah tulus berjuang buat kita ❤️\"",
                        isPositive = true
                    )
                }
                FinancialPersonality.MATRE_GLAMOUR -> GiftEvaluationResult(
                    loyaltyDelta = 11,
                    reactionMessage = "$name matanya langsung berbinar bahagia: \"OMG! Ini beneran buat aku?! Kamu emang paling ngerti kelas dan seleraku!! 💖✨\"",
                    isPositive = true
                )
                else -> GiftEvaluationResult(
                    loyaltyDelta = 9,
                    reactionMessage = "$name terharu dan sangat tersentuh: \"Ini terlalu indah... makasih banyak udah ngasih hadiah luar biasa ini! 🥺💕\"",
                    isPositive = true
                )
            }
        }
    }

    fun evaluateJointWalletRequest(
        character: CharacterEntity,
        profile: CharacterFinancialProfile,
        currentLoyaltyPercent: Int
    ): Pair<Boolean, String> {
        val name = character.name
        return when {
            !profile.jointWalletWilling && currentLoyaltyPercent < profile.minLoyaltyForJointWallet ->
                false to "$name menolak gabung dompet: \"Keuanganku biar aku pegang sendiri dulu. Buktikan dulu kesetiaanmu minimal ${profile.minLoyaltyForJointWallet}% ya!\""
            currentLoyaltyPercent < profile.minLoyaltyForJointWallet ->
                false to "$name masih ragu menggabungkan dompet: \"Aku butuh rasa percaya yang lebih kuat dulu (minimal kesetiaan ${profile.minLoyaltyForJointWallet}%).\""
            else ->
                true to "$name setuju membuka Dompet Gabungan! \"Sekarang keuangan kita dikelola bersama dengan saling percaya 💕\""
        }
    }

    fun evaluateLoanRequest(
        character: CharacterEntity,
        profile: CharacterFinancialProfile,
        currentLoyaltyPercent: Int,
        activeLoans: List<BankLoanRecord>,
        offer: BankLoanOffer
    ): Pair<Boolean, String> {
        val name = character.name
        val unpaidLoans = activeLoans.filter { !it.isPaidOff }
        if (unpaidLoans.size >= 2) {
            return false to "$name menolak tanda tangan pinjaman: \"Kita masih punya ${unpaidLoans.size} cicilan aktif! Lunasi dulu sebelum ambil utang baru.\""
        }
        if (offer.isHighRisk && !profile.allowHighRiskLoans) {
            return false to "$name tidak menyetujui pinjaman limit besar: \"Bunganya terlalu berat (20%). Pilih pinjaman yang lebih aman aja!\""
        }
        if (currentLoyaltyPercent < profile.loanWillingMinLoyalty) {
            return false to "$name menolak pengajuan kredit bank bersama: \"Aku belum yakin ambil risiko utang bareng kalau kesetiaan kita masih di bawah ${profile.loanWillingMinLoyalty}%.\""
        }
        return true to "$name menyetujui pengajuan ${offer.title}! Dana ${formatRupiah(offer.principalRp)} cair dan cicilan tercatat resmi."
    }

    fun evaluateCharacterTransferRequest(
        character: CharacterEntity,
        profile: CharacterFinancialProfile,
        currentLoyaltyPercent: Int,
        characterWalletRp: Long,
        amountRp: Long
    ): Pair<Boolean, String> {
        val name = character.name
        if (characterWalletRp < amountRp) {
            return false to "Saldo $name saat ini baru ${formatRupiah(characterWalletRp)}, belum cukup untuk transfer ${formatRupiah(amountRp)}."
        }
        return when (profile.personality) {
            FinancialPersonality.MATRE_GLAMOUR -> if (currentLoyaltyPercent < 75) {
                false to "$name menolak kirim uang: \"Enak aja minta transfer ke aku, seharusnya kamu yang manjain aku dong 😏\""
            } else {
                true to "$name mentransfer ${formatRupiah(amountRp)} ke dompetmu: \"Khusus buat kamu aja ya kali ini 💕\""
            }
            FinancialPersonality.DINGIN_TEGAS -> if (currentLoyaltyPercent < 60) {
                false to "$name menolak: \"Kelola dulu hasil kerjamu sendiri. Jangan gampang minta transfer.\""
            } else {
                true to "$name mentransfer ${formatRupiah(amountRp)}: \"Pakai seperlunya, jangan boros.\""
            }
            else -> true to "$name dengan senang hati mentransfer ${formatRupiah(amountRp)} untuk membantu kebutuhanmu 💖"
        }
    }

    fun fromEntityOrInit(
        character: CharacterEntity,
        entity: CharacterPhoneEconomyEntity?
    ): CharacterPhoneEconomyState {
        val profile = deriveProfile(character)
        if (entity == null) {
            return CharacterPhoneEconomyState(
                characterId = character.id,
                profile = profile,
                userWalletRp = profile.initialUserWalletRp,
                characterWalletRp = profile.initialCharacterWalletRp,
                jointWalletRp = 0L,
                isMarried = false,
                isJointWalletEnabled = false,
                dowryCompleted = false,
                dowryAmountRp = profile.dowryAmountRp,
                loyaltyModifier = 0,
                characterJobTitle = profile.jobTitle,
                characterLastWorkAt = 0L,
                characterLastActivityNote = profile.jobActivityDescription,
                userCompletedJobsCount = 0,
                missionCooldowns = emptyMap(),
                inventory = emptyList(),
                loans = emptyList(),
                ledger = listOf(
                    EconomyTransactionItem(
                        id = "init_user",
                        title = "Saldo Awal Dompet HP ${character.name}",
                        amountText = "+${formatRupiah(profile.initialUserWalletRp)}",
                        actorLabel = "Dompet Kamu",
                        isPositive = true,
                        timestamp = System.currentTimeMillis()
                    )
                ),
                lastReactionMessage = "${character.name} bekerja sebagai ${profile.jobTitle}."
            )
        }

        return CharacterPhoneEconomyState(
            characterId = character.id,
            profile = profile,
            userWalletRp = entity.userWalletRp,
            characterWalletRp = entity.characterWalletRp,
            jointWalletRp = entity.jointWalletRp,
            isMarried = entity.isMarried,
            isJointWalletEnabled = entity.isJointWalletEnabled,
            dowryCompleted = entity.dowryCompleted,
            dowryAmountRp = if (entity.dowryAmountRp > 0L) entity.dowryAmountRp else profile.dowryAmountRp,
            loyaltyModifier = entity.loyaltyModifier,
            characterJobTitle = entity.characterJobTitle.ifBlank { profile.jobTitle },
            characterLastWorkAt = entity.characterLastWorkAt,
            characterLastActivityNote = entity.characterLastActivityNote.ifBlank { profile.jobActivityDescription },
            userCompletedJobsCount = entity.userCompletedJobsCount,
            missionCooldowns = parseCooldowns(entity.missionCooldownsJson),
            inventory = parseInventory(entity.inventoryJson),
            loans = parseLoans(entity.loansJson),
            ledger = parseLedger(entity.ledgerJson),
            lastReactionMessage = entity.lastReactionMessage
        )
    }

    fun toEntity(state: CharacterPhoneEconomyState): CharacterPhoneEconomyEntity {
        return CharacterPhoneEconomyEntity(
            characterId = state.characterId,
            userWalletRp = state.userWalletRp,
            characterWalletRp = state.characterWalletRp,
            jointWalletRp = state.jointWalletRp,
            isMarried = state.isMarried,
            isJointWalletEnabled = state.isJointWalletEnabled,
            dowryCompleted = state.dowryCompleted,
            dowryAmountRp = state.dowryAmountRp,
            loyaltyModifier = state.loyaltyModifier.coerceIn(-35, 35),
            characterJobTitle = state.characterJobTitle,
            characterLastWorkAt = state.characterLastWorkAt,
            characterLastActivityNote = state.characterLastActivityNote,
            userCompletedJobsCount = state.userCompletedJobsCount,
            missionCooldownsJson = serializeCooldowns(state.missionCooldowns),
            inventoryJson = serializeInventory(state.inventory),
            loansJson = serializeLoans(state.loans),
            ledgerJson = serializeLedger(state.ledger),
            lastReactionMessage = state.lastReactionMessage,
            updatedAt = System.currentTimeMillis()
        )
    }

    private fun parseCooldowns(json: String): Map<String, Long> = runCatching {
        val obj = JSONObject(json)
        buildMap {
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                put(k, obj.optLong(k, 0L))
            }
        }
    }.getOrDefault(emptyMap())

    private fun serializeCooldowns(map: Map<String, Long>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    private fun parseInventory(json: String): List<InventoryGiftItem> = runCatching {
        val arr = JSONArray(json)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val qty = obj.optInt("quantity", 0)
                if (qty <= 0) continue
                val tier = runCatching {
                    ShopItemTier.valueOf(obj.optString("tier", ShopItemTier.ROMANTIS_HANGAT.name))
                }.getOrDefault(ShopItemTier.ROMANTIS_HANGAT)
                add(
                    InventoryGiftItem(
                        itemId = obj.optString("itemId"),
                        name = obj.optString("name"),
                        sellerType = obj.optString("sellerType", "Toko Online"),
                        priceRp = obj.optLong("priceRp", 0L),
                        tier = tier,
                        quantity = qty
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    private fun serializeInventory(items: List<InventoryGiftItem>): String {
        val arr = JSONArray()
        items.filter { it.quantity > 0 }.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("itemId", item.itemId)
                    put("name", item.name)
                    put("sellerType", item.sellerType)
                    put("priceRp", item.priceRp)
                    put("tier", item.tier.name)
                    put("quantity", item.quantity)
                }
            )
        }
        return arr.toString()
    }

    private fun parseLoans(json: String): List<BankLoanRecord> = runCatching {
        val arr = JSONArray(json)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(
                    BankLoanRecord(
                        id = obj.optString("id"),
                        title = obj.optString("title"),
                        principalRp = obj.optLong("principalRp", 0L),
                        interestPercent = obj.optInt("interestPercent", 10),
                        totalPayableRp = obj.optLong("totalPayableRp", 0L),
                        remainingPayableRp = obj.optLong("remainingPayableRp", 0L),
                        installmentAmountRp = obj.optLong("installmentAmountRp", 0L),
                        paidInstallments = obj.optInt("paidInstallments", 0),
                        totalInstallments = obj.optInt("totalInstallments", 1),
                        createdAt = obj.optLong("createdAt", 0L)
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    private fun serializeLoans(loans: List<BankLoanRecord>): String {
        val arr = JSONArray()
        loans.forEach { loan ->
            arr.put(
                JSONObject().apply {
                    put("id", loan.id)
                    put("title", loan.title)
                    put("principalRp", loan.principalRp)
                    put("interestPercent", loan.interestPercent)
                    put("totalPayableRp", loan.totalPayableRp)
                    put("remainingPayableRp", loan.remainingPayableRp)
                    put("installmentAmountRp", loan.installmentAmountRp)
                    put("paidInstallments", loan.paidInstallments)
                    put("totalInstallments", loan.totalInstallments)
                    put("createdAt", loan.createdAt)
                }
            )
        }
        return arr.toString()
    }

    private fun parseLedger(json: String): List<EconomyTransactionItem> = runCatching {
        val arr = JSONArray(json)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(
                    EconomyTransactionItem(
                        id = obj.optString("id"),
                        title = obj.optString("title"),
                        amountText = obj.optString("amountText"),
                        actorLabel = obj.optString("actorLabel"),
                        isPositive = obj.optBoolean("isPositive", true),
                        timestamp = obj.optLong("timestamp", 0L)
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    private fun serializeLedger(items: List<EconomyTransactionItem>): String {
        val arr = JSONArray()
        items.take(25).forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("amountText", item.amountText)
                    put("actorLabel", item.actorLabel)
                    put("isPositive", item.isPositive)
                    put("timestamp", item.timestamp)
                }
            )
        }
        return arr.toString()
    }
}
