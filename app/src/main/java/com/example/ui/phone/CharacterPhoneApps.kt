package com.example.ui.phone

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CallMissed
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CharacterEntity
import coil.compose.AsyncImage
import coil.request.ImageRequest
import java.io.File

@Composable
fun PhoneAppDetailContent(
    appId: PhoneAppId,
    character: CharacterEntity,
    phoneData: CharacterPhoneData,
    economyState: CharacterPhoneEconomyState?,
    selectedMessageIndex: Int?,
    selectedPhotoPath: String?,
    onBack: () -> Unit,
    onOpenApp: (PhoneAppId) -> Unit,
    onSelectMessageThread: (Int) -> Unit,
    onSelectPhoto: (String) -> Unit,
    onCompleteWorkMission: (String, Int) -> Unit,
    onTriggerCharacterWork: () -> Unit,
    onUpgradeUserJob: () -> Unit,
    onUpgradeCharacterJob: (Boolean) -> Unit,
    onBuyShopItem: (String) -> Unit,
    onGiveGiftItem: (String) -> Unit,
    onMarryWithDowry: () -> Unit,
    onRequestJointWallet: () -> Unit,
    onSharedTransfer: (JointTransferAction, Long) -> Unit,
    onApplyBankLoan: (String) -> Unit,
    onPayBankLoan: (String, Boolean, Boolean) -> Unit,
    onTriggerLoyaltyAction: (PhoneLoyaltyAction) -> Unit,
    onDeleteMessageThread: (Boolean, Int) -> Unit,
    onRequestClearMessages: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeEconomy = economyState ?: remember(character.id) {
        CharacterPhoneEconomyEngine.fromEntityOrInit(character, null)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xE60B1120))
    ) {
        // In-Phone App Top Bar
        Surface(
            color = Color(0xCC111827),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("phone_app_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Kembali ke layar HP",
                        tint = Color.White
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = appId.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Text(
                        text = "HP Pribadi ${phoneData.characterName} • ${CharacterPhoneEconomyEngine.formatRupiah(activeEconomy.userWalletRp)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF94A3B8)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when (appId) {
                PhoneAppId.ECONOMY_BANK -> EconomyBankAppView(
                    character = character,
                    phoneData = phoneData,
                    economy = activeEconomy,
                    onTriggerCharacterWork = onTriggerCharacterWork,
                    onUpgradeCharacterJob = onUpgradeCharacterJob,
                    onMarryWithDowry = onMarryWithDowry,
                    onRequestJointWallet = onRequestJointWallet,
                    onSharedTransfer = onSharedTransfer,
                    onApplyBankLoan = onApplyBankLoan,
                    onPayBankLoan = onPayBankLoan,
                    onOpenWorkMissions = { onOpenApp(PhoneAppId.WORK_MISSIONS) },
                    onOpenShop = { onOpenApp(PhoneAppId.SECOND_HAND) }
                )
                PhoneAppId.WORK_MISSIONS -> WorkMissionsAppView(
                    character = character,
                    economy = activeEconomy,
                    onCompleteMission = onCompleteWorkMission,
                    onUpgradeUserJob = onUpgradeUserJob,
                    onOpenShop = { onOpenApp(PhoneAppId.SECOND_HAND) }
                )
                PhoneAppId.SECOND_HAND -> InteractivePhoneShopAppView(
                    character = character,
                    phoneData = phoneData,
                    economy = activeEconomy,
                    onBuyItem = onBuyShopItem,
                    onGiveGift = onGiveGiftItem,
                    onOpenWorkMissions = { onOpenApp(PhoneAppId.WORK_MISSIONS) }
                )
                PhoneAppId.MESSAGES -> MessagesAppView(
                    characterName = phoneData.characterName,
                    items = phoneData.regularMessages,
                    pendingAppointments = activeEconomy.pendingAppointments.filter { !it.isResolved && !it.isSecretEcho },
                    selectedIndex = selectedMessageIndex,
                    isSecret = false,
                    onSelectThread = onSelectMessageThread,
                    onDeleteThread = { idx -> onDeleteMessageThread(false, idx) },
                    onClearAll = { onRequestClearMessages(false) }
                )
                PhoneAppId.ECHO_CHAT -> MessagesAppView(
                    characterName = phoneData.characterName,
                    items = phoneData.echoSecretChats,
                    pendingAppointments = activeEconomy.pendingAppointments.filter { !it.isResolved && it.isSecretEcho },
                    selectedIndex = selectedMessageIndex,
                    isSecret = true,
                    onSelectThread = onSelectMessageThread,
                    onDeleteThread = { idx -> onDeleteMessageThread(true, idx) },
                    onClearAll = { onRequestClearMessages(true) }
                )
                PhoneAppId.PRIVATE_ALBUM -> PrivateAlbumAppView(
                    items = phoneData.albumItems,
                    selectedPhotoPath = selectedPhotoPath,
                    onSelectPhoto = onSelectPhoto,
                    onClosePhoto = onBack
                )
                PhoneAppId.PRIVATE_PHONE -> PrivatePhoneAppView(phoneData.callLogs)
                PhoneAppId.DIARY -> DiaryAppView(phoneData.diaryEntries)
                PhoneAppId.BEDSIDE_NOTES -> BedsideNotesAppView(phoneData.bedsideNotes)
                PhoneAppId.VIRTUAL_MAP -> VirtualMapAppView(phoneData.mapLocations)
                PhoneAppId.SCREEN_ACTIVITY -> ScreenActivityAppView(
                    characterName = phoneData.characterName,
                    usages = phoneData.screenActivities,
                    loyaltyPercent = phoneData.loyaltyPercent,
                    loyaltyStatus = phoneData.loyaltyStatus,
                    isAbsolutelyLoyal = phoneData.isAbsolutelyLoyal,
                    loyaltyModifier = activeEconomy.loyaltyModifier,
                    onTriggerLoyaltyAction = onTriggerLoyaltyAction
                )
                PhoneAppId.CONTACTS -> ContactsAppView(phoneData.contacts)
                else -> ExtraPhoneAppContent(
                    appId = appId,
                    phoneData = phoneData,
                    selectedPhotoPath = selectedPhotoPath,
                    onSelectPhoto = onSelectPhoto,
                    onClosePhoto = onBack
                )
            }
        }
    }
}

@Composable
private fun MessagesAppView(
    characterName: String,
    items: List<PhoneMessageItem>,
    pendingAppointments: List<PhoneAppointmentItem>,
    selectedIndex: Int?,
    isSecret: Boolean,
    onSelectThread: (Int) -> Unit,
    onDeleteThread: (Int) -> Unit,
    onClearAll: () -> Unit
) {
    if (selectedIndex != null && selectedIndex in items.indices) {
        val thread = items[selectedIndex]
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = if (isSecret) Color(0x2EF472B6) else Color(0x2938BDF8),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isSecret) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = Color(0xFFF472B6),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = "${thread.sender} • ${thread.time}",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { onDeleteThread(selectedIndex) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("phone_msg_detail_delete_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Hapus percakapan ini",
                            tint = Color(0xFFFCA5A5)
                        )
                    }
                }
            }

            thread.fullThread.forEach { (speaker, msg) ->
                val isSelf = speaker.equals(characterName, ignoreCase = true) ||
                    speaker.equals("Saya", ignoreCase = true) ||
                    speaker.equals("Aku", ignoreCase = true)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isSelf) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        color = if (isSelf) Color(0xFF1E3A5F) else Color(0xFF1E293B),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isSecret && !isSelf) Color(0x55F472B6) else Color.White.copy(alpha = 0.1f)
                        ),
                        modifier = Modifier.fillMaxWidth(0.84f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = speaker,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSecret) Color(0xFFF472B6) else Color(0xFF38BDF8)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (isSecret) "Echo Chat (${items.size})" else "Pesan (${items.size})",
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFFCBD5E1)
            )
            if (items.isNotEmpty()) {
                TextButton(
                    onClick = onClearAll,
                    modifier = Modifier.testTag("phone_messages_clear_all_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = Color(0xFFFCA5A5),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Bersihkan Riwayat",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFFCA5A5)
                    )
                }
            }
        }

        if (isSecret) {
            Surface(
                color = Color(0x26F472B6),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0x66F472B6)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = Color(0xFFF472B6),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Echo Chat (Ruang Privasi): Ketuk percakapan untuk membaca detail atau tekan ikon sampah untuk menghapus manual.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFBCFE8)
                    )
                }
            }
        }

        if (pendingAppointments.isNotEmpty()) {
            Surface(
                color = Color(0x26FBBF24),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0x66FBBF24)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = Color(0xFFFDE047),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Janji Tersimpan (${pendingAppointments.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFFDE047)
                        )
                    }
                    pendingAppointments.forEach { appt ->
                        val place = if (appt.venue.isNotBlank()) " • ${appt.venue}" else ""
                        Text(
                            text = "• ${appt.targetTimeLabel} WIB dengan ${appt.partnerName}$place",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFEF08A),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (items.isEmpty()) {
            Surface(
                color = Color(0x88161F33),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isSecret) {
                        "Belum ada percakapan di Echo Chat. Tekan Sinkronkan ke HP jika ingin mengisi percakapan baru."
                    } else {
                        "Belum ada pesan tersimpan. Tekan Sinkronkan ke HP atau lanjutkan obrolan."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF94A3B8),
                    modifier = Modifier.padding(16.dp)
                )
            }
        }

        items.forEachIndexed { idx, item ->
            Surface(
                onClick = { onSelectThread(idx) },
                color = Color(0xCC161F33),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    1.dp,
                    if (item.isSuspicious) Color(0x77F472B6) else Color.White.copy(alpha = 0.12f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("phone_msg_item_$idx")
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (item.isSuspicious) Color(0x33F472B6) else Color(0x3338BDF8)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (item.isSuspicious) Icons.Rounded.WarningAmber else Icons.Rounded.Person,
                            contentDescription = null,
                            tint = if (item.isSuspicious) Color(0xFFF472B6) else Color(0xFF38BDF8)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = item.sender,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = item.time,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF94A3B8)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = item.preview,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { onDeleteThread(idx) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("phone_msg_delete_$idx")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Hapus chat ${item.sender}",
                            tint = Color(0xFF94A3B8)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivateAlbumAppView(
    items: List<PhoneAlbumItem>,
    selectedPhotoPath: String?,
    onSelectPhoto: (String) -> Unit,
    onClosePhoto: () -> Unit
) {
    val context = LocalContext.current

    if (!selectedPhotoPath.isNullOrBlank()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(File(selectedPhotoPath))
                    .crossfade(true)
                    .build(),
                contentDescription = "Foto album pribadi",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
            IconButton(
                onClick = onClosePhoto,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .clip(CircleShape)
                    .background(Color(0x99000000))
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Tutup foto", tint = Color.White)
            }
        }
        return
    }

    if (items.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Belum ada foto di album pribadi karakter.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF94A3B8)
            )
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val rows = items.chunked(2)
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { item ->
                    Surface(
                        onClick = { item.imagePath?.let(onSelectPhoto) },
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xCC161F33),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(3f / 4f)
                            ) {
                                val file = item.imagePath?.takeIf { File(it).exists() }?.let { File(it) }
                                if (file != null) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(file)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = item.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color(0xFF1E293B)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFFF472B6))
                                    }
                                }
                                Surface(
                                    color = Color(0xB3090D16),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(6.dp)
                                ) {
                                    Text(
                                        text = item.tag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.caption,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF94A3B8),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun PrivatePhoneAppView(callLogs: List<PhoneCallLogItem>) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        callLogs.forEach { log ->
            Surface(
                color = Color(0xCC161F33),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    1.dp,
                    if (log.isSuspicious) Color(0x66F472B6) else Color.White.copy(alpha = 0.1f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val icon = when (log.callType) {
                        "Keluar" -> Icons.AutoMirrored.Rounded.CallMade
                        "Tak Terjawab" -> Icons.Rounded.CallMissed
                        else -> Icons.AutoMirrored.Rounded.CallReceived
                    }
                    val tint = when {
                        log.isSuspicious -> Color(0xFFF472B6)
                        log.callType == "Tak Terjawab" -> Color(0xFFF87171)
                        else -> Color(0xFF34D399)
                    }
                    Icon(imageVector = icon, contentDescription = log.callType, tint = tint)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = log.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White
                        )
                        Text(
                            text = "${log.phoneNumber} • ${log.callType} (${log.duration})",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF94A3B8)
                        )
                    }
                    Text(
                        text = log.time,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFCBD5E1)
                    )
                }
            }
        }
    }
}

@Composable
private fun DiaryAppView(entries: List<PhoneDiaryEntry>) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        entries.forEach { entry ->
            Surface(
                color = Color(0xCC161F33),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0x55A78BFA)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = entry.dateLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFA78BFA)
                        )
                        Text(
                            text = entry.mood,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFF472B6)
                        )
                    }
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Text(
                        text = entry.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFE2E8F0)
                    )
                }
            }
        }
    }
}

@Composable
private fun BedsideNotesAppView(notes: List<PhoneNoteItem>) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        notes.forEach { note ->
            Surface(
                color = Color(0xCC1E2436),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    1.dp,
                    if (note.isPinned) Color(0x77FBBF24) else Color.White.copy(alpha = 0.1f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = note.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color(0xFFFDE68A)
                        )
                        if (note.isPinned) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = "Disematkan",
                                tint = Color(0xFFFBBF24),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = note.body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFE2E8F0)
                    )
                    Text(
                        text = "Diperbarui ${note.updatedAt}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF94A3B8)
                    )
                }
            }
        }
    }
}

@Composable
private fun VirtualMapAppView(locations: List<PhoneMapLocation>) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Simulated GPS Radar Canvas
        Surface(
            color = Color(0xFF0A1424),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, Color(0x5534D399)),
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stepX = size.width / 6f
                    val stepY = size.height / 4f
                    val gridColor = Color(0x2238BDF8)
                    for (i in 1..5) {
                        drawLine(gridColor, Offset(stepX * i, 0f), Offset(stepX * i, size.height), 1.5f)
                    }
                    for (j in 1..3) {
                        drawLine(gridColor, Offset(0f, stepY * j), Offset(size.width, stepY * j), 1.5f)
                    }

                    val pts = locations.map { Offset(size.width * it.xFraction, size.height * it.yFraction) }
                    for (i in 0 until pts.size - 1) {
                        drawLine(
                            color = Color(0xAA38BDF8),
                            start = pts[i],
                            end = pts[i + 1],
                            strokeWidth = 4f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                        )
                    }

                    locations.forEachIndexed { idx, loc ->
                        val p = pts[idx]
                        val dotColor = if (loc.isSuspicious) Color(0xFFF472B6) else Color(0xFF34D399)
                        if (loc.isCurrent) {
                            drawCircle(dotColor.copy(alpha = 0.25f), radius = 34f, center = p)
                        }
                        drawCircle(dotColor, radius = if (loc.isCurrent) 14f else 9f, center = p)
                    }
                }

                Text(
                    text = "LIVE GPS TRACKER",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFF34D399),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                )
            }
        }

        locations.forEach { loc ->
            Surface(
                color = Color(0xCC161F33),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    1.dp,
                    if (loc.isSuspicious) Color(0x66F472B6) else Color.White.copy(alpha = 0.1f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = if (loc.isSuspicious) Color(0xFFF472B6) else Color(0xFF34D399)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = loc.placeName,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White
                        )
                        Text(
                            text = loc.addressHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF94A3B8)
                        )
                    }
                    Text(
                        text = loc.timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (loc.isCurrent) Color(0xFF34D399) else Color(0xFFCBD5E1)
                    )
                }
            }
        }
    }
}

@Composable
private fun ScreenActivityAppView(
    characterName: String,
    usages: List<PhoneScreenUsage>,
    loyaltyPercent: Int,
    loyaltyStatus: String,
    isAbsolutelyLoyal: Boolean,
    loyaltyModifier: Int,
    onTriggerLoyaltyAction: (PhoneLoyaltyAction) -> Unit
) {
    val maxMinutes = usages.maxOfOrNull { it.minutesUsed }?.coerceAtLeast(1) ?: 1
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = Color(0xCC161F33),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Indeks Kesetiaan & Keterbukaan",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF94A3B8)
                    )
                    val modText = if (loyaltyModifier >= 0) "+$loyaltyModifier%" else "$loyaltyModifier%"
                    Text(
                        text = "Efek HP: $modText",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (loyaltyModifier >= 0) Color(0xFF34D399) else Color(0xFFFCA5A5)
                    )
                }
                Text(
                    text = loyaltyStatus,
                    style = MaterialTheme.typography.titleLarge,
                    color = if (loyaltyPercent >= 55) Color(0xFF34D399) else Color(0xFFF472B6)
                )
                LinearProgressIndicator(
                    progress = { loyaltyPercent / 100f },
                    color = if (loyaltyPercent >= 55) Color(0xFF34D399) else Color(0xFFF472B6),
                    trackColor = Color(0xFF1E293B),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                )
            }
        }

        // Interactive Loyalty Test / Adjustment Card
        Surface(
            color = Color(0xCC1E1B4B),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color(0x66F472B6)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("phone_loyalty_control_card")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Uji & Ubah Kesetiaan $characterName",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White
                )
                Text(
                    text = if (isAbsolutelyLoyal) {
                        "Karakter ini memiliki sifat Setia Mutlak di prompt-nya (minimal 90% & anti-selingkuh), namun tetap bereaksi terhadap sikapmu."
                    } else {
                        "Gunakan aksi di bawah untuk menurunkan atau memulihkan kesetiaan langsung dari layar HP. Di bawah 50%, statusnya menjadi Rawan Goyah dan Echo Chat rahasia bisa terbuka."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFCBD5E1)
                )
                PhoneLoyaltyAction.entries.forEach { action ->
                    val isNegative = action.delta < 0
                    if (isNegative) {
                        OutlinedButton(
                            onClick = { onTriggerLoyaltyAction(action) },
                            border = BorderStroke(1.dp, Color(0x66F87171)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("loyalty_action_${action.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = action.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFFCA5A5)
                                )
                                Text(
                                    text = action.deltaLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFFF87171)
                                )
                            }
                        }
                    } else {
                        Button(
                            onClick = { onTriggerLoyaltyAction(action) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("loyalty_action_${action.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = action.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White
                                )
                                Text(
                                    text = action.deltaLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFFA7F3D0)
                                )
                            }
                        }
                    }
                }
            }
        }

        usages.forEach { usage ->
            val accent = Color(usage.colorHex)
            Surface(
                color = Color(0xCC161F33),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = usage.appName,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White
                        )
                        Text(
                            text = "${usage.minutesUsed} menit",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent
                        )
                    }
                    LinearProgressIndicator(
                        progress = { usage.minutesUsed.toFloat() / maxMinutes.toFloat() },
                        color = accent,
                        trackColor = Color(0xFF0F172A),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
private fun ContactsAppView(contacts: List<PhoneContactItem>) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        contacts.forEach { contact ->
            Surface(
                color = Color(0xCC161F33),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    1.dp,
                    if (contact.isSuspicious) Color(0x66F472B6) else Color.White.copy(alpha = 0.1f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                if (contact.isSuspicious) Color(0x33F472B6) else Color(0x3338BDF8)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = contact.name.take(1).uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = contact.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White
                        )
                        Text(
                            text = "${contact.relationTag} • ${contact.number}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (contact.isSuspicious) Color(0xFFF472B6) else Color(0xFF38BDF8)
                        )
                        Text(
                            text = contact.secretNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1)
                        )
                    }
                }
            }
        }
    }
}
