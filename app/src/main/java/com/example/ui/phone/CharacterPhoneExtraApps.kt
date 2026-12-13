package com.example.ui.phone

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import java.io.File
import kotlin.math.abs

@Composable
fun ExtraPhoneAppContent(
    appId: PhoneAppId,
    phoneData: CharacterPhoneData,
    selectedPhotoPath: String?,
    onSelectPhoto: (String) -> Unit,
    onClosePhoto: () -> Unit
) {
    when (appId) {
        PhoneAppId.MUSIC,
        PhoneAppId.PODCAST,
        PhoneAppId.FM -> AudioStreamingAppView(appId, phoneData)

        PhoneAppId.VOICE_MEMO -> VoiceMemoAppView(phoneData)

        PhoneAppId.GROUP_CHAT,
        PhoneAppId.MM_CHAT,
        PhoneAppId.IF_LINE -> SocialChatRoomsView(appId, phoneData)

        PhoneAppId.INSTAGRAM,
        PhoneAppId.SOCIAL -> SocialFeedAppView(appId, phoneData, onSelectPhoto)

        PhoneAppId.CARD_ALBUM,
        PhoneAppId.ALBUM,
        PhoneAppId.MEMORY_ROLL,
        PhoneAppId.LIFE_SNAPSHOT -> PhotoCollectionAppView(
            appId = appId,
            phoneData = phoneData,
            selectedPhotoPath = selectedPhotoPath,
            onSelectPhoto = onSelectPhoto,
            onClosePhoto = onClosePhoto
        )

        PhoneAppId.CALENDAR,
        PhoneAppId.DAYS_MATTER -> CalendarDaysAppView(appId, phoneData)

        PhoneAppId.MOOD_DIARY -> MoodDiaryAppView(phoneData)
        PhoneAppId.WISHLIST,
        PhoneAppId.SECOND_HAND -> ShoppingWishlistAppView(appId, phoneData)

        PhoneAppId.HEART_STOCK -> HeartStockAppView(phoneData)
        PhoneAppId.HEALTH -> HealthAppView(phoneData)
        PhoneAppId.GEMINI -> GeminiHistoryAppView(phoneData)
        PhoneAppId.LOVE_RECEIPTS -> LoveReceiptsAppView(phoneData)
        PhoneAppId.DRAW_TOGETHER -> DrawTogetherAppView(phoneData)
        PhoneAppId.ISLAND -> IslandEscapeAppView(phoneData)
        PhoneAppId.ONLY_YOU,
        PhoneAppId.CONFESSIONS_100,
        PhoneAppId.HEART_TO_HEART -> RomanceConfessionsAppView(appId, phoneData)

        PhoneAppId.OUR_FISH -> OurFishAppView(phoneData)
        PhoneAppId.ELSEWHEN,
        PhoneAppId.AFTER_HOURS -> NightThoughtsAppView(appId, phoneData)

        PhoneAppId.READING_NOTES -> ReadingNotesAppView(phoneData)
        PhoneAppId.FILE_MANAGER -> FileManagerAppView(phoneData)
        PhoneAppId.MAILBOX -> MailboxAppView(phoneData)
        PhoneAppId.DEBATE_ARENA -> DebateArenaAppView(phoneData)

        else -> MoodDiaryAppView(phoneData)
    }
}

@Composable
private fun AudioStreamingAppView(
    appId: PhoneAppId,
    phoneData: CharacterPhoneData
) {
    val name = phoneData.characterName
    val isHighLoyalty = phoneData.loyaltyPercent >= 55
    val tracks = remember(appId, name, isHighLoyalty) {
        when (appId) {
            PhoneAppId.MUSIC -> listOf(
                Triple("Midnight Reverie (Lo-Fi)", "$name's Night Mix 🎧", "03:42"),
                Triple(
                    if (isHighLoyalty) "Always Thinking of You" else "Tangled Thoughts",
                    "Favorite Repeat 💖",
                    "04:10"
                ),
                Triple("Rainy Jakarta Drive", "Chill & Cozy ☕", "02:58"),
                Triple("Velvet Moonbeams", "Sleep Playlist 🌙", "03:25")
            )
            PhoneAppId.PODCAST -> listOf(
                Triple("Episode 14: Bahasa Cinta & Kedekatan", "Curhat Malam Podcast 🎙️", "24:15"),
                Triple("Episode 09: Menjaga Kepercayaan", "Tentang Kita Radio 💫", "18:40"),
                Triple("Episode 03: Kopi, Hujan & Kenangan", "Santai Bareng $name ☕", "31:05")
            )
            else -> listOf(
                Triple("88.4 FM • Velvet Late Night", "Live Acoustic Ballads 📻", "LIVE"),
                Triple("99.1 FM • City Pop Jakarta", "Nostalgia 90s Vibe ✨", "LIVE"),
                Triple("102.7 FM • Lo-Fi Study & Chill", "Ambient Beats 🌙", "LIVE")
            )
        }
    }
    var playingIdx by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = Color(0xCC1E1B4B),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, Color(0x66A78BFA)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x44F472B6)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Headphones, contentDescription = null, tint = Color(0xFFF472B6))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPlaying) "Sedang Diputar" else "Dijeda",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFF472B6)
                    )
                    Text(
                        text = tracks[playingIdx].first,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = tracks[playingIdx].second,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD5E1)
                    )
                }
                IconButton(
                    onClick = { isPlaying = !isPlaying },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF472B6))
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Putar/Jeda",
                        tint = Color(0xFF090D16)
                    )
                }
            }
        }

        tracks.forEachIndexed { idx, (title, sub, dur) ->
            val active = playingIdx == idx
            Surface(
                onClick = {
                    playingIdx = idx
                    isPlaying = true
                },
                color = if (active) Color(0xCC1E293B) else Color(0xCC111827),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (active) Color(0x8838BDF8) else Color.White.copy(alpha = 0.08f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleSmall, color = Color.White)
                        Text(sub, style = MaterialTheme.typography.bodySmall, color = Color(0xFF94A3B8))
                    }
                    Text(
                        text = dur,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) Color(0xFF38BDF8) else Color(0xFF94A3B8)
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceMemoAppView(phoneData: CharacterPhoneData) {
    val memos = listOf(
        Triple(phoneData.voiceMemoTitle, phoneData.voiceMemoDuration, phoneData.voiceMemoTranscript),
        Triple("Curhat_Tengah_Malam.m4a", "00:34", "Kadang aku suka senyum sendiri tiap baca pesanmu tadi... jangan lupa istirahat ya 💕"),
        Triple("Ide_Kejutan_Kita.m4a", "00:18", "Minggu depan pengen ajak jalan bareng lagi ke tempat yang tenang ☕✨")
    )
    var playingIdx by remember { mutableStateOf<Int?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        memos.forEachIndexed { idx, (title, dur, transcript) ->
            val playing = playingIdx == idx
            Surface(
                onClick = { playingIdx = if (playing) null else idx },
                color = Color(0xCC161F33),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, if (playing) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.1f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF38BDF8)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Putar memo",
                                tint = Color(0xFF060A14)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.titleSmall, color = Color.White)
                            Text("Durasi $dur • ${if (playing) "Memutar..." else "Ketuk untuk baca & putar"}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF38BDF8))
                        }
                    }
                    Text("\"$transcript\"", style = MaterialTheme.typography.bodySmall, color = Color(0xFFE2E8F0))
                }
            }
        }
    }
}

@Composable
private fun SocialChatRoomsView(appId: PhoneAppId, phoneData: CharacterPhoneData) {
    val name = phoneData.characterName
    val rooms = when (appId) {
        PhoneAppId.GROUP_CHAT -> listOf(
            Triple("Grup Sahabat Velvet 🌸", "Nadia: Eh $name kapan nih traktir kopi lagi? 😂", "21:30"),
            Triple("Keluarga Besar Rumah 🏡", "Ibu: Jangan lupa makan malam ya $name ❤️", "19:15"),
            Triple("Komunitas Hobi Akhir Pekan ☕", "Raka: Minggu pagi jadi gowes?", "17:02")
        )
        PhoneAppId.MM_CHAT -> listOf(
            Triple("Kamu ⭐ (Disematkan)", phoneData.regularMessages.firstOrNull()?.preview ?: "Lagi nunggu balesan kamu nih 🥰", "Baru saja"),
            Triple("Salsa (Teman Dekat)", "Serius kalian makin deket aja nih?! Ikut seneng! ✨", "20:10")
        )
        else -> listOf(
            Triple("IF Line • Tim Alternatif", "Kalau waktu itu kita ketemu lebih awal, kira-kira bakal seru banget kan? 🌌", "22:05"),
            Triple("Catatan Balasan Cepat", "Simpan ide sapaan manis buat pagi besok 💌", "18:45")
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        rooms.forEach { (sender, msg, time) ->
            Surface(
                color = Color(0xCC161F33),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(sender, style = MaterialTheme.typography.titleSmall, color = Color.White)
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = Color(0xFFCBD5E1))
                    }
                    Text(time, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                }
            }
        }
    }
}

@Composable
private fun SocialFeedAppView(
    appId: PhoneAppId,
    phoneData: CharacterPhoneData,
    onSelectPhoto: (String) -> Unit
) {
    val context = LocalContext.current
    val name = phoneData.characterName
    val likedMap = remember { mutableStateMapOf<Int, Boolean>() }
    val posts = listOf(
        Triple(
            "Hari ini rasanya penuh banget sama senyuman 💕 Makasih udah selalu nemenin aku cerita ya! ✨ #VelvetLife",
            "2 jam lalu • Jakarta",
            phoneData.albumItems.firstOrNull()?.imagePath
        ),
        Triple(
            "Kopi sore dulu sebelum lanjut ngobrol panjang malam ini ☕🌙 Menurutmu enaknya bahas apa nih?",
            "Kemarin • Senopati",
            phoneData.albumItems.getOrNull(1)?.imagePath
        ),
        Triple(
            if (phoneData.loyaltyPercent >= 60) {
                "Nggak perlu cari yang sempurna, cukup yang bikin hati tenang tiap kali chat masuk 💖"
            } else {
                "Kadang pikiran suka melayang jauh kalau malam terlalu sepi... 🌧️"
            },
            "3 hari lalu",
            null
        )
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        posts.forEachIndexed { idx, (caption, meta, photoPath) ->
            val liked = likedMap[idx] == true
            Surface(
                color = Color(0xCC161F33),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("@${name.lowercase().replace(" ", "_")}", style = MaterialTheme.typography.titleSmall, color = Color(0xFFF472B6))
                        Text(meta, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                    }
                    if (!photoPath.isNullOrBlank() && File(photoPath).exists()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context).data(File(photoPath)).crossfade(true).build(),
                            contentDescription = caption,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1.4f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectPhoto(photoPath) }
                        )
                    }
                    Text(caption, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { likedMap[idx] = !liked }) {
                            Icon(
                                imageVector = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Suka",
                                tint = if (liked) Color(0xFFF472B6) else Color(0xFF94A3B8)
                            )
                        }
                        Text("${(24 + idx * 17) + if (liked) 1 else 0} suka • ${appId.title}", style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD5E1))
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoCollectionAppView(
    appId: PhoneAppId,
    phoneData: CharacterPhoneData,
    selectedPhotoPath: String?,
    onSelectPhoto: (String) -> Unit,
    onClosePhoto: () -> Unit
) {
    val context = LocalContext.current
    if (!selectedPhotoPath.isNullOrBlank()) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            AsyncImage(
                model = ImageRequest.Builder(context).data(File(selectedPhotoPath)).crossfade(true).build(),
                contentDescription = appId.title,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
            OutlinedButton(
                onClick = onClosePhoto,
                modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)
            ) {
                Text("Tutup", color = Color.White)
            }
        }
        return
    }

    val items = phoneData.albumItems
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "${appId.title} • ${items.size} Koleksi Kenangan",
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFFA78BFA)
        )
        if (items.isEmpty()) {
            Surface(
                color = Color(0xCC161F33),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Belum ada foto atau kartu tersimpan untuk ${phoneData.characterName}. Buka Gacha Kartu untuk menambah koleksi!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFCBD5E1),
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            items.chunked(2).forEach { row ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { item ->
                        Surface(
                            onClick = { item.imagePath?.let(onSelectPhoto) },
                            color = Color(0xCC161F33),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column {
                                val file = item.imagePath?.takeIf { File(it).exists() }?.let { File(it) }
                                if (file != null) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context).data(file).crossfade(true).build(),
                                        contentDescription = item.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxWidth().aspectRatio(3f / 4f)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().aspectRatio(3f / 4f).background(Color(0xFF1E293B)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFFF472B6))
                                    }
                                }
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text(item.title, style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(item.tag, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                                }
                            }
                        }
                    }
                    if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun CalendarDaysAppView(appId: PhoneAppId, phoneData: CharacterPhoneData) {
    val events = if (appId == PhoneAppId.DAYS_MATTER) {
        listOf(
            Triple("Hari Pertama Mengobrol", "Sudah bersama", "14 Hari 💖"),
            Triple("Kencan Virtual Berikutnya", "Akhir pekan ini", "3 Hari Lagi ✨"),
            Triple("Target Kedekatan Stellar", "Menuju Lv. 20", "Berlangsung 🌟")
        )
    } else {
        listOf(
            Triple("20:00 • Obrolan Santai Malam", "Waktu favorit bersama kamu", "Hari Ini"),
            Triple("16:30 • Beli Kopi & Camilan", "Rencana jalan sore", "Besok"),
            Triple("19:00 • Nonton Film Bareng", "Ditandai dengan ❤️", "Sabtu")
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        events.forEach { (title, sub, tag) ->
            Surface(
                color = Color(0xCC161F33),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0x5538BDF8)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleSmall, color = Color.White)
                        Text(sub, style = MaterialTheme.typography.bodySmall, color = Color(0xFF94A3B8))
                    }
                    Surface(color = Color(0x3338BDF8), shape = RoundedCornerShape(10.dp)) {
                        Text(tag, style = MaterialTheme.typography.labelMedium, color = Color(0xFF38BDF8), modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun MoodDiaryAppView(phoneData: CharacterPhoneData) {
    val moods = listOf(
        Triple("🥰 Bahagia & Manja", "Hari Ini", phoneData.diarySnippet),
        Triple("✨ Bersemangat", "Kemarin", "Senang banget bisa cerita banyak hal seru tanpa canggung."),
        Triple("🌙 Rindu Tenang", "2 Hari Lalu", "Mendengarkan musik malam sambil nunggu chat darimu masuk.")
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        moods.forEach { (mood, date, note) ->
            Surface(
                color = Color(0xCC161F33),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0x55F472B6)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(mood, style = MaterialTheme.typography.titleSmall, color = Color(0xFFF472B6))
                        Text(date, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                    }
                    Text(note, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun ShoppingWishlistAppView(appId: PhoneAppId, phoneData: CharacterPhoneData) {
    val initialItems = if (appId == PhoneAppId.WISHLIST) {
        listOf(
            "Kencan kopi malam di Senopati ☕",
            "Beli sweater kembar warna cream 🧥",
            "Foto Polaroid berdua & simpan di Album 📸",
            "Nonton film romantis sambil makan popcorn 🍿"
        )
    } else {
        listOf(
            "Kamera Analog Vintage • Rp 450.000 (Sold Out)",
            "Headphone Retro Lo-Fi • Rp 320.000",
            "Lampu Meja Bulan Estetik • Rp 145.000"
        )
    }
    val checked = remember { mutableStateMapOf<Int, Boolean>() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        initialItems.forEachIndexed { idx, label ->
            val isDone = checked[idx] ?: (idx == 0 && appId == PhoneAppId.WISHLIST)
            Surface(
                onClick = { checked[idx] = !isDone },
                color = Color(0xCC161F33),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (isDone) Color(0x7734D399) else Color.White.copy(alpha = 0.1f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (isDone) Color(0xFF34D399) else Color(0xFF94A3B8)
                    )
                    Text(label, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun HeartStockAppView(phoneData: CharacterPhoneData) {
    val pct = phoneData.loyaltyPercent
    val seed = abs(phoneData.characterName.hashCode()) % 15
    val points = remember(pct, seed) {
        listOf(0.45f, 0.52f, 0.48f, 0.65f, 0.61f, 0.78f, (pct / 100f).coerceIn(0.2f, 0.98f))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = Color(0xCC161F33),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, Color(0x66F472B6)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Indeks Saham Hati (${phoneData.characterName})", style = MaterialTheme.typography.labelMedium, color = Color(0xFF94A3B8))
                Text("${pct}.4% ▲ +${4 + seed}%", style = MaterialTheme.typography.headlineMedium, color = Color(0xFF34D399))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                ) {
                    val path = Path()
                    points.forEachIndexed { idx, value ->
                        val x = (idx.toFloat() / (points.size - 1)) * size.width
                        val y = size.height - (value * size.height * 0.85f) - 10f
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        color = Color(0xFFF472B6),
                        style = Stroke(width = 6f, cap = StrokeCap.Round)
                    )
                }
                Text("Sentimen: ${phoneData.loyaltyStatus}", style = MaterialTheme.typography.bodySmall, color = Color(0xFFFBCFE8))
            }
        }
    }
}

@Composable
private fun HealthAppView(phoneData: CharacterPhoneData) {
    val bpm = if (phoneData.loyaltyPercent >= 70) 86 else 98
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        listOf(
            Triple("Detak Jantung Saat Chat", "$bpm BPM 💓", "Berdebar tiap pesanmu masuk!"),
            Triple("Langkah Hari Ini", "6.420 Langkah 🚶", "Target harian 80% tercapai"),
            Triple("Kualitas Tidur", "7j 25m 🌙", "Mimpi indah & nyenyak")
        ).forEach { (title, valStr, desc) ->
            Surface(
                color = Color(0xCC161F33),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0x55FB7185)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(title, style = MaterialTheme.typography.labelMedium, color = Color(0xFF94A3B8))
                    Text(valStr, style = MaterialTheme.typography.titleLarge, color = Color(0xFFFB7185))
                    Text(desc, style = MaterialTheme.typography.bodySmall, color = Color(0xFFE2E8F0))
                }
            }
        }
    }
}

@Composable
private fun GeminiHistoryAppView(phoneData: CharacterPhoneData) {
    val queries = if (phoneData.loyaltyPercent < 50 && !phoneData.isAbsolutelyLoyal) {
        listOf(
            "Bagaimana cara menyikapi perasaan yang sedang bimbang?",
            "Rekomendasi kafe tenang di sekitar Senopati"
        )
    } else {
        listOf(
            "Ide kejutan manis yang bikin pasangan tersenyum hari ini ✨",
            "Resep minuman hangat favorit untuk dinikmati berdua ☕",
            "Kalimat perhatian sebelum tidur biar pasangan nyenyak 🌙"
        )
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Riwayat Pencarian AI ${phoneData.characterName}", style = MaterialTheme.typography.labelMedium, color = Color(0xFF38BDF8))
        queries.forEach { q ->
            Surface(
                color = Color(0xCC161F33),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color(0x5538BDF8)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFF38BDF8))
                    Text(q, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun LoveReceiptsAppView(phoneData: CharacterPhoneData) {
    val receipts = listOf(
        Triple("Kopi Susu & Croissant Berdua", "Rp 85.000", "Disimpan untuk kenangan pertama ☕"),
        Triple("Buket Bunga Mini", "Rp 120.000", "Untuk melihat senyummu 🌸"),
        Triple("Tiket Bioskop Malam", "Rp 110.000", "Kursi pojok favorit 🎬")
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        receipts.forEach { (item, price, note) ->
            Surface(
                color = Color(0xCC1E1B4B),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0x55A78BFA)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = Color(0xFFA78BFA))
                        Column {
                            Text(item, style = MaterialTheme.typography.titleSmall, color = Color.White)
                            Text(note, style = MaterialTheme.typography.bodySmall, color = Color(0xFFCBD5E1))
                        }
                    }
                    Text(price, style = MaterialTheme.typography.labelLarge, color = Color(0xFFFDE68A))
                }
            }
        }
    }
}

@Composable
private fun DrawTogetherAppView(phoneData: CharacterPhoneData) {
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Kanvas Doodle Berdua (${phoneData.characterName})", style = MaterialTheme.typography.titleSmall, color = Color.White)
            IconButton(onClick = { strokes.clear() }) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Bersihkan kanvas", tint = Color(0xFFF472B6))
            }
        }
        Surface(
            color = Color(0xFF0F172A),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, Color(0x66F472B6)),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { offset -> currentStroke = listOf(offset) },
                            onDrag = { change, _ ->
                                change.consume()
                                currentStroke = currentStroke + change.position
                            },
                            onDragEnd = {
                                if (currentStroke.isNotEmpty()) {
                                    strokes.add(currentStroke)
                                    currentStroke = emptyList()
                                }
                            }
                        )
                    }
            ) {
                (strokes + listOf(currentStroke)).forEach { pts ->
                    if (pts.size >= 2) {
                        val path = Path().apply {
                            moveTo(pts.first().x, pts.first().y)
                            pts.drop(1).forEach { lineTo(it.x, it.y) }
                        }
                        drawPath(path, color = Color(0xFFF472B6), style = Stroke(width = 8f, cap = StrokeCap.Round))
                    }
                }
            }
        }
        Text("Coret layar di atas untuk meninggalkan gambar kecil di HP ${phoneData.characterName} 🎨", style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
    }
}

@Composable
private fun IslandEscapeAppView(phoneData: CharacterPhoneData) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = Color(0xCC064E3B),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, Color(0x6634D399)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("🏝️ Pulau Rahasia Berdua", style = MaterialTheme.typography.titleMedium, color = Color(0xFF34D399))
                Text("Tempat tenang khayalan ${phoneData.characterName} jauh dari keramaian kota. Angin pantai, suara ombak, dan obrolan hangat berdua.", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                Text("Cuaca Hari Ini: Cerah Senja 27°C 🌅", style = MaterialTheme.typography.labelMedium, color = Color(0xFFA7F3D0))
            }
        }
    }
}

@Composable
private fun RomanceConfessionsAppView(appId: PhoneAppId, phoneData: CharacterPhoneData) {
    val lines = listOf(
        "#01 • Hal yang paling kusuka darimu adalah caramu mendengarkan saat aku capek 💖",
        "#02 • Aku selalu menunggu notifikasi pesanmu lebih dari siapa pun ✨",
        "#03 • Kalau lagi sendiri, suaramu yang paling ingin kudengar 🌙",
        "#04 • Makasih udah hadir dan bikin hariku terasa lebih hangat 🥰"
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("${appId.title} • Dari ${phoneData.characterName}", style = MaterialTheme.typography.labelMedium, color = Color(0xFFF472B6))
        lines.forEach { text ->
            Surface(
                color = Color(0xCC161F33),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0x55F472B6)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text, style = MaterialTheme.typography.bodyMedium, color = Color.White, modifier = Modifier.padding(16.dp))
            }
        }
    }
}

@Composable
private fun OurFishAppView(phoneData: CharacterPhoneData) {
    var happiness by remember { mutableIntStateOf(78) }
    var fedCount by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = Color(0xCC0C4A6E),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, Color(0x6638BDF8)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🐠 Akuarium Peliharaan Berdua", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text("Ikan Nemo & Bubbles • Dirawat bersama ${phoneData.characterName}", style = MaterialTheme.typography.bodySmall, color = Color(0xFFBAE6FD))
                LinearProgressIndicator(
                    progress = { happiness / 100f },
                    color = Color(0xFF38BDF8),
                    trackColor = Color(0xFF082F49),
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape)
                )
                Text("Kebahagiaan Ikan: $happiness% (Sudah diberi makan $fedCount kali)", style = MaterialTheme.typography.labelMedium, color = Color(0xFF7DD3FC))
                Button(
                    onClick = {
                        happiness = (happiness + 6).coerceAtMost(100)
                        fedCount += 1
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8), contentColor = Color(0xFF082F49))
                ) {
                    Icon(Icons.Rounded.Restaurant, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Beri Makan Ikan")
                }
            }
        }
    }
}

@Composable
private fun NightThoughtsAppView(appId: PhoneAppId, phoneData: CharacterPhoneData) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            color = Color(0xCC1E1B4B),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, Color(0x66A78BFA)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${appId.title} • Jam 00:45", style = MaterialTheme.typography.titleSmall, color = Color(0xFFA78BFA))
                Text("Kalau malam sudah larut dan kamu belum tidur, aku paling suka membayangkan kita duduk berdua di balkon sambil cerita hal random sampai ketiduran. 🌙✨", style = MaterialTheme.typography.bodyMedium, color = Color.White)
            }
        }
    }
}

@Composable
private fun ReadingNotesAppView(phoneData: CharacterPhoneData) {
    val quotes = listOf(
        "\"Kedekatan sejati dibangun lewat perhatian kecil yang konsisten setiap hari.\"",
        "\"Dalam cerita yang panjang, orang yang mau bertahan mendengarkan adalah rumah terbaik.\""
    )
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        quotes.forEach { q ->
            Surface(color = Color(0xCC161F33), shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, Color(0x55FBBF24)), modifier = Modifier.fillMaxWidth()) {
                Text(q, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFFDE68A), modifier = Modifier.padding(16.dp))
            }
        }
    }
}

@Composable
private fun FileManagerAppView(phoneData: CharacterPhoneData) {
    val files = listOf(
        Triple("Surat_Cinta_Draft.txt", "12 KB • Hari ini", "Dokumen Pribadi"),
        Triple(phoneData.voiceMemoTitle, "1.4 MB • Baru saja", "Audio Memo"),
        Triple("Foto_Kenangan_Kita.zip", "18.2 MB • Kemarin", "Arsip Terkunci")
    )
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        files.forEach { (fname, size, folder) ->
            Surface(color = Color(0xCC161F33), shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.Folder, contentDescription = null, tint = Color(0xFF38BDF8))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(fname, style = MaterialTheme.typography.titleSmall, color = Color.White)
                        Text("$folder • $size", style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                    }
                }
            }
        }
    }
}

@Composable
private fun MailboxAppView(phoneData: CharacterPhoneData) {
    val mails = listOf(
        Triple("Konfirmasi Reservasi Makan Malam", "Resto Senja • 19:30", "Meja untuk 2 orang atas nama ${phoneData.characterName} sudah siap."),
        Triple("Voucher Hadiah VelvetStore", "Promo • Kemarin", "Diskon spesial buat beli kado pasanganmu!")
    )
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        mails.forEach { (sub, meta, body) ->
            Surface(color = Color(0xCC161F33), shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(sub, style = MaterialTheme.typography.titleSmall, color = Color.White)
                    Text(meta, style = MaterialTheme.typography.labelSmall, color = Color(0xFF38BDF8))
                    Text(body, style = MaterialTheme.typography.bodySmall, color = Color(0xFFCBD5E1))
                }
            }
        }
    }
}

@Composable
private fun DebateArenaAppView(phoneData: CharacterPhoneData) {
    var selectedSide by remember { mutableStateOf<String?>(null) }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(color = Color(0xCC161F33), shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, Color(0x66FBBF24)), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Topik Debat Seru Hari Ini ⚔️", style = MaterialTheme.typography.labelMedium, color = Color(0xFFFBBF24))
                Text("Bubur diaduk vs nggak diaduk — mana tim kamu & ${phoneData.characterName}?", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { selectedSide = "Tim Diaduk" }, modifier = Modifier.weight(1f)) {
                        Text("Tim Diaduk")
                    }
                    Button(onClick = { selectedSide = "Tim Nggak Diaduk" }, modifier = Modifier.weight(1f)) {
                        Text("Tim Nggak Diaduk")
                    }
                }
                if (selectedSide != null) {
                    Text("${phoneData.characterName}: \"Ooh kamu $selectedSide ya? Wkwk cocok sih, asal makannya bareng aku! 😋\"", style = MaterialTheme.typography.bodySmall, color = Color(0xFFFDE68A))
                }
            }
        }
    }
}
