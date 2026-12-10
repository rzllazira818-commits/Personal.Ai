package com.example.ui.phone

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.ui.chat.VoiceTtsManager
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CharacterPhoneScreen(
    viewModel: CharacterPhoneViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val voiceManager = remember(context) { VoiceTtsManager(context) }
    val speakingId by voiceManager.speakingMessageId.collectAsStateWithLifecycle()
    val isVoiceMemoPlaying = speakingId == VOICE_MEMO_UTTERANCE_ID

    DisposableEffect(voiceManager) {
        onDispose { voiceManager.release() }
    }

    BackHandler(enabled = uiState.activeApp != null) {
        viewModel.navigateBackInPhone()
    }

    val character = uiState.character
    val phoneData = uiState.phoneData
    val wallpaperFile = remember(character?.wallpaperPath, character?.avatarPath) {
        val candidate = character?.wallpaperPath ?: character?.avatarPath
        candidate?.takeIf { it.isNotBlank() && File(it).exists() }?.let { File(it) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF060A14))
    ) {
        // Blurred Character Wallpaper
        if (wallpaperFile != null) {
            val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier
                    .fillMaxSize()
                    .blur(18.dp)
            } else {
                Modifier.fillMaxSize()
            }
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(wallpaperFile)
                    .crossfade(true)
                    .build(),
                contentDescription = "Wallpaper HP ${character?.name ?: ""}",
                contentScale = ContentScale.Crop,
                modifier = blurMod
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xB8070B14),
                                Color(0x88070B14),
                                Color(0xCC070B14)
                            )
                        )
                    )
            )
        }

        if (character == null || phoneData == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Box
        }

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Simulated Phone OS Status Bar + Exit to Chat + Refresh AI Sync Button
                PhoneTopStatusBar(
                    characterName = character.name,
                    batteryPercent = phoneData.batteryPercent,
                    signalLabel = phoneData.signalLabel,
                    isSyncing = uiState.isSyncing,
                    onRefreshPhone = viewModel::refreshPhoneWithAi,
                    onExitPhone = onNavigateBack
                )

                AnimatedVisibility(visible = uiState.isSyncing) {
                    Surface(
                        color = Color(0x990F172A),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0x6638BDF8)),
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .testTag("phone_syncing_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF38BDF8)
                            )
                            Text(
                                text = "Menyinkronkan isi HP ${character.name} dengan riwayat obrolan…",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFE2E8F0)
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = !uiState.isSyncing && uiState.syncError != null) {
                    uiState.syncError?.let { err ->
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .widthIn(max = 600.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .testTag("phone_sync_error_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = viewModel::refreshPhoneWithAi,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "Ulangi",
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                                TextButton(
                                    onClick = viewModel::dismissSyncError,
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "Tutup",
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    }
                }

                val activeApp = uiState.activeApp
                if (activeApp != null) {
                    PhoneAppDetailContent(
                        appId = activeApp,
                        phoneData = phoneData,
                        selectedMessageIndex = uiState.selectedMessageIndex,
                        selectedPhotoPath = uiState.selectedPhotoPath,
                        onBack = {
                            if (!viewModel.navigateBackInPhone()) {
                                onNavigateBack()
                            }
                        },
                        onSelectMessageThread = viewModel::openMessageThread,
                        onSelectPhoto = viewModel::openPhotoPreview,
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .weight(1f)
                    )
                } else {
                    val pagerState = rememberPagerState(pageCount = { 3 })

                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .weight(1f)
                            .testTag("character_phone_pager")
                    ) { page ->
                        when (page) {
                            0 -> PhoneHomePageOne(
                                phoneData = phoneData,
                                isVoiceMemoPlaying = isVoiceMemoPlaying,
                                onToggleVoiceMemo = {
                                    if (isVoiceMemoPlaying) {
                                        voiceManager.stop()
                                    } else {
                                        voiceManager.speakDialogue(
                                            messageId = VOICE_MEMO_UTTERANCE_ID,
                                            rawContent = phoneData.voiceMemoTranscript,
                                            pitch = character.voicePitch,
                                            speed = character.voiceSpeed
                                        )
                                    }
                                },
                                onOpenApp = viewModel::openApp
                            )
                            1 -> PhoneHomePageTwo(
                                phoneData = phoneData,
                                onOpenApp = viewModel::openApp
                            )
                            else -> PhoneHomePageThree(
                                phoneData = phoneData,
                                onOpenApp = viewModel::openApp
                            )
                        }
                    }

                    // Page Indicator Dots (3 Pages)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        repeat(3) { idx ->
                            val isSelected = pagerState.currentPage == idx
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected) 9.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) Color.White else Color.White.copy(alpha = 0.35f)
                                    )
                            )
                        }
                    }

                    // Bottom Glassmorphism Dock
                    PhoneBottomDock(
                        onOpenApp = viewModel::openApp,
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PhoneTopStatusBar(
    characterName: String,
    batteryPercent: Int,
    signalLabel: String,
    isSyncing: Boolean,
    onRefreshPhone: () -> Unit,
    onExitPhone: () -> Unit
) {
    val timeNow = remember {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            IconButton(
                onClick = onExitPhone,
                modifier = Modifier.testTag("close_character_phone_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Kembali ke obrolan",
                    tint = Color.White
                )
            }
            Column {
                Text(
                    text = "HP Pribadi $characterName",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$timeNow • $signalLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFCBD5E1)
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0x660F172A),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SignalCellularAlt,
                        contentDescription = null,
                        tint = Color(0xFF34D399),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.BatteryChargingFull,
                        contentDescription = null,
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "$batteryPercent%",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }

            IconButton(
                onClick = onRefreshPhone,
                enabled = !isSyncing,
                modifier = Modifier.testTag("refresh_character_phone_button")
            ) {
                if (isSyncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color(0xFF38BDF8)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Segarkan dan sinkronkan ulang isi HP",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun PhoneHomePageOne(
    phoneData: CharacterPhoneData,
    isVoiceMemoPlaying: Boolean,
    onToggleVoiceMemo: () -> Unit,
    onOpenApp: (PhoneAppId) -> Unit
) {
    val dateLabel = remember {
        SimpleDateFormat("EEEE, d MMM", Locale("id", "ID")).format(Date())
    }
    val clockLabel = remember {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Clock + Loyalty Widget
        Surface(
            color = Color(0x990F172A),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AccessTime,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFCBD5E1)
                        )
                    }
                    Text(
                        text = clockLabel,
                        style = MaterialTheme.typography.displayMedium,
                        color = Color.White
                    )
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (phoneData.loyaltyPercent >= 55) Color(0x2B34D399) else Color(0x2BF472B6),
                    border = BorderStroke(
                        1.dp,
                        if (phoneData.loyaltyPercent >= 55) Color(0x7734D399) else Color(0x77F472B6)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = "Kesetiaan",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFCBD5E1)
                        )
                        Text(
                            text = "${phoneData.loyaltyPercent}%",
                            style = MaterialTheme.typography.titleLarge,
                            color = if (phoneData.loyaltyPercent >= 55) Color(0xFF34D399) else Color(0xFFF472B6)
                        )
                    }
                }
            }
        }

        // Playable Voice Memo Widget
        Surface(
            onClick = onToggleVoiceMemo,
            color = Color(0x990F172A),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, Color(0x5538BDF8)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("phone_voice_memo_widget")
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF38BDF8)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isVoiceMemoPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = "Putar memo suara",
                        tint = Color(0xFF060A14)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Voice Memo • ${phoneData.voiceMemoDuration}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF38BDF8)
                        )
                    }
                    Text(
                        text = phoneData.voiceMemoTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = phoneData.voiceMemoTranscript,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD5E1),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // First 4 App Icons on Page 1
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            PhoneAppIconTile(
                appId = PhoneAppId.MESSAGES,
                icon = Icons.Rounded.ChatBubble,
                color = Color(0xFF38BDF8),
                badgeCount = phoneData.badgeCountFor(PhoneAppId.MESSAGES),
                onClick = { onOpenApp(PhoneAppId.MESSAGES) },
                modifier = Modifier.weight(1f)
            )
            PhoneAppIconTile(
                appId = PhoneAppId.ECHO_CHAT,
                icon = Icons.Rounded.Lock,
                color = Color(0xFFF472B6),
                badgeCount = phoneData.badgeCountFor(PhoneAppId.ECHO_CHAT),
                onClick = { onOpenApp(PhoneAppId.ECHO_CHAT) },
                modifier = Modifier.weight(1f)
            )
            PhoneAppIconTile(
                appId = PhoneAppId.PRIVATE_ALBUM,
                icon = Icons.Rounded.PhotoLibrary,
                color = Color(0xFFA78BFA),
                badgeCount = phoneData.badgeCountFor(PhoneAppId.PRIVATE_ALBUM),
                onClick = { onOpenApp(PhoneAppId.PRIVATE_ALBUM) },
                modifier = Modifier.weight(1f)
            )
            PhoneAppIconTile(
                appId = PhoneAppId.PRIVATE_PHONE,
                icon = Icons.Rounded.Call,
                color = Color(0xFF34D399),
                badgeCount = phoneData.badgeCountFor(PhoneAppId.PRIVATE_PHONE),
                onClick = { onOpenApp(PhoneAppId.PRIVATE_PHONE) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PhoneHomePageTwo(
    phoneData: CharacterPhoneData,
    onOpenApp: (PhoneAppId) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Diary Snippet Widget
        Surface(
            onClick = { onOpenApp(PhoneAppId.DIARY) },
            color = Color(0x990F172A),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, Color(0x66A78BFA)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("phone_diary_widget")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = null,
                        tint = Color(0xFFA78BFA),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Cuplikan Diary Terbaru",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFA78BFA)
                    )
                }
                Text(
                    text = phoneData.diarySnippet,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Remaining Apps on Page 2
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            PhoneAppIconTile(
                appId = PhoneAppId.DIARY,
                icon = Icons.AutoMirrored.Rounded.MenuBook,
                color = Color(0xFFA78BFA),
                onClick = { onOpenApp(PhoneAppId.DIARY) },
                modifier = Modifier.weight(1f)
            )
            PhoneAppIconTile(
                appId = PhoneAppId.BEDSIDE_NOTES,
                icon = Icons.Rounded.EditNote,
                color = Color(0xFFFBBF24),
                onClick = { onOpenApp(PhoneAppId.BEDSIDE_NOTES) },
                modifier = Modifier.weight(1f)
            )
            PhoneAppIconTile(
                appId = PhoneAppId.VIRTUAL_MAP,
                icon = Icons.Rounded.Map,
                color = Color(0xFF34D399),
                onClick = { onOpenApp(PhoneAppId.VIRTUAL_MAP) },
                modifier = Modifier.weight(1f)
            )
            PhoneAppIconTile(
                appId = PhoneAppId.SCREEN_ACTIVITY,
                icon = Icons.Rounded.QueryStats,
                color = Color(0xFF38BDF8),
                onClick = { onOpenApp(PhoneAppId.SCREEN_ACTIVITY) },
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start
        ) {
            PhoneAppIconTile(
                appId = PhoneAppId.CONTACTS,
                icon = Icons.Rounded.Contacts,
                color = Color(0xFFFB7185),
                onClick = { onOpenApp(PhoneAppId.CONTACTS) },
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.weight(3f))
        }
    }
}

@Composable
private fun PhoneHomePageThree(
    phoneData: CharacterPhoneData,
    onOpenApp: (PhoneAppId) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = Color(0x990F172A),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Ringkasan Aktivitas & Jejak",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Text(
                    text = "Status saat ini: ${phoneData.loyaltyStatus}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (phoneData.loyaltyPercent >= 55) Color(0xFF34D399) else Color(0xFFF472B6)
                )
                Text(
                    text = "Lokasi terakhir: ${phoneData.mapLocations.firstOrNull()?.placeName ?: "-"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFCBD5E1)
                )
            }
        }

        Surface(
            onClick = { onOpenApp(PhoneAppId.SCREEN_ACTIVITY) },
            color = Color(0x990F172A),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, Color(0x5538BDF8)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Buka Screen Activity", style = MaterialTheme.typography.titleSmall, color = Color(0xFF38BDF8))
                Text(
                    text = "Pantau aplikasi mana yang paling sering dibuka larut malam.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFCBD5E1)
                )
            }
        }

        Surface(
            onClick = { onOpenApp(PhoneAppId.VIRTUAL_MAP) },
            color = Color(0x990F172A),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, Color(0x5534D399)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Buka Virtual Map / GPS", style = MaterialTheme.typography.titleSmall, color = Color(0xFF34D399))
                Text(
                    text = "Cek koordinat lokasi terakhir dan riwayat persinggahan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFCBD5E1)
                )
            }
        }
    }
}

@Composable
private fun PhoneAppIconTile(
    appId: PhoneAppId,
    icon: ImageVector,
    color: Color,
    badgeCount: Int = 0,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp)
            .testTag("phone_app_${appId.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = color.copy(alpha = 0.22f),
                border = BorderStroke(1.dp, color.copy(alpha = 0.55f)),
                modifier = Modifier.size(54.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = appId.title,
                        tint = color,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFEF4444)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeCount.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = appId.title,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PhoneBottomDock(
    onOpenApp: (PhoneAppId) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0x99111827),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val dockItems = listOf(
                Triple(PhoneAppId.PRIVATE_PHONE, Icons.Rounded.Call, Color(0xFF34D399)),
                Triple(PhoneAppId.MESSAGES, Icons.Rounded.ChatBubble, Color(0xFF38BDF8)),
                Triple(PhoneAppId.ECHO_CHAT, Icons.Rounded.Lock, Color(0xFFF472B6)),
                Triple(PhoneAppId.PRIVATE_ALBUM, Icons.Rounded.PhotoLibrary, Color(0xFFA78BFA))
            )
            dockItems.forEach { (appId, icon, tint) ->
                Surface(
                    onClick = { onOpenApp(appId) },
                    shape = RoundedCornerShape(14.dp),
                    color = tint.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, tint.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("phone_dock_${appId.name.lowercase()}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = appId.title,
                            tint = tint,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

private const val VOICE_MEMO_UTTERANCE_ID = -777L
