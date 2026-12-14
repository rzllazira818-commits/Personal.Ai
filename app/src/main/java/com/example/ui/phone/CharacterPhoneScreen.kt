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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material.icons.rounded.Work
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

                AnimatedVisibility(visible = uiState.economyNotice != null) {
                    uiState.economyNotice?.let { notice ->
                        val isErr = uiState.economyNoticeIsError
                        Surface(
                            color = if (isErr) {
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.92f)
                            } else {
                                Color(0xE6064E3B)
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isErr) MaterialTheme.colorScheme.error else Color(0xFF34D399)
                            ),
                            modifier = Modifier
                                .widthIn(max = 600.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .testTag("phone_economy_notice_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = notice,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isErr) MaterialTheme.colorScheme.onErrorContainer else Color.White,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = viewModel::dismissEconomyNotice,
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "Tutup",
                                        color = if (isErr) MaterialTheme.colorScheme.onErrorContainer else Color(0xFFA7F3D0)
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
                        character = character,
                        phoneData = phoneData,
                        economyState = uiState.economyState,
                        selectedMessageIndex = uiState.selectedMessageIndex,
                        selectedPhotoPath = uiState.selectedPhotoPath,
                        onBack = {
                            if (!viewModel.navigateBackInPhone()) {
                                onNavigateBack()
                            }
                        },
                        onOpenApp = viewModel::openApp,
                        onSelectMessageThread = viewModel::openMessageThread,
                        onSelectPhoto = viewModel::openPhotoPreview,
                        onCompleteWorkMission = viewModel::completeWorkMission,
                        onTriggerCharacterWork = viewModel::triggerCharacterWork,
                        onUpgradeUserJob = viewModel::upgradeUserJobLevel,
                        onUpgradeCharacterJob = viewModel::upgradeCharacterJobLevel,
                        onBuyShopItem = viewModel::buyShopItem,
                        onGiveGiftItem = viewModel::giveGiftItem,
                        onMarryWithDowry = viewModel::marryWithDowry,
                        onRequestJointWallet = viewModel::requestJointWallet,
                        onSharedTransfer = viewModel::executeSharedTransfer,
                        onApplyBankLoan = viewModel::applyForBankLoan,
                        onPayBankLoan = viewModel::payBankLoan,
                        onTriggerLoyaltyAction = viewModel::triggerLoyaltyAction,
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
                                economyState = uiState.economyState,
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

                    // Bottom Glassmorphism Dock (matches user's 4-app dock + notification dots)
                    PhoneBottomDock(
                        phoneData = phoneData,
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

private data class PhoneAppTileSpec(
    val appId: PhoneAppId,
    val icon: ImageVector,
    val color: Color
)

@Composable
private fun PhoneAppGridSection(
    apps: List<PhoneAppTileSpec>,
    phoneData: CharacterPhoneData,
    onOpenApp: (PhoneAppId) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        apps.chunked(4).forEach { rowApps ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                rowApps.forEach { spec ->
                    PhoneAppIconTile(
                        appId = spec.appId,
                        icon = spec.icon,
                        color = spec.color,
                        badgeCount = phoneData.badgeCountFor(spec.appId),
                        onClick = { onOpenApp(spec.appId) },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(4 - rowApps.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun PhoneHomePageOne(
    phoneData: CharacterPhoneData,
    economyState: CharacterPhoneEconomyState?,
    isVoiceMemoPlaying: Boolean,
    onToggleVoiceMemo: () -> Unit,
    onOpenApp: (PhoneAppId) -> Unit
) {
    val pageOneApps = remember {
        listOf(
            PhoneAppTileSpec(PhoneAppId.ECONOMY_BANK, Icons.Rounded.AccountBalanceWallet, Color(0xFF34D399)),
            PhoneAppTileSpec(PhoneAppId.WORK_MISSIONS, Icons.Rounded.Work, Color(0xFF38BDF8)),
            PhoneAppTileSpec(PhoneAppId.SECOND_HAND, Icons.Rounded.Sell, Color(0xFFFACC15)),
            PhoneAppTileSpec(PhoneAppId.MUSIC, Icons.Rounded.MusicNote, Color(0xFFFB7185)),
            PhoneAppTileSpec(PhoneAppId.GROUP_CHAT, Icons.Rounded.Forum, Color(0xFFF472B6)),
            PhoneAppTileSpec(PhoneAppId.AFTER_HOURS, Icons.Rounded.Home, Color(0xFFFBBF24)),
            PhoneAppTileSpec(PhoneAppId.MEMORY_ROLL, Icons.Rounded.PhotoCamera, Color(0xFF38BDF8)),
            PhoneAppTileSpec(PhoneAppId.MM_CHAT, Icons.Rounded.AutoAwesome, Color(0xFFA78BFA)),
            PhoneAppTileSpec(PhoneAppId.CALENDAR, Icons.Rounded.CalendarMonth, Color(0xFF60A5FA)),
            PhoneAppTileSpec(PhoneAppId.MOOD_DIARY, Icons.Rounded.Mood, Color(0xFFF472B6)),
            PhoneAppTileSpec(PhoneAppId.WISHLIST, Icons.Rounded.CardGiftcard, Color(0xFFFDE047)),
            PhoneAppTileSpec(PhoneAppId.VOICE_MEMO, Icons.Rounded.Mic, Color(0xFFFB923C)),
            PhoneAppTileSpec(PhoneAppId.HEART_STOCK, Icons.Rounded.Favorite, Color(0xFFF43F5E)),
            PhoneAppTileSpec(PhoneAppId.GEMINI, Icons.Rounded.AutoAwesome, Color(0xFFF9A8D4)),
            PhoneAppTileSpec(PhoneAppId.DIARY, Icons.AutoMirrored.Rounded.MenuBook, Color(0xFFFDE68A)),
            PhoneAppTileSpec(PhoneAppId.CONFESSIONS_100, Icons.Rounded.Favorite, Color(0xFF93C5FD)),
            PhoneAppTileSpec(PhoneAppId.LIFE_SNAPSHOT, Icons.Rounded.CameraAlt, Color(0xFFFBBF24)),
            PhoneAppTileSpec(PhoneAppId.LOVE_RECEIPTS, Icons.Rounded.ReceiptLong, Color(0xFFC084FC)),
            PhoneAppTileSpec(PhoneAppId.DRAW_TOGETHER, Icons.Rounded.Palette, Color(0xFF34D399)),
            PhoneAppTileSpec(PhoneAppId.MESSAGES, Icons.Rounded.ChatBubble, Color(0xFF38BDF8))
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Compact Playable Voice Memo Strip
        Surface(
            onClick = onToggleVoiceMemo,
            color = Color(0x990F172A),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, Color(0x5538BDF8)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("phone_voice_memo_widget")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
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
                    Text(
                        text = "${phoneData.voiceMemoTitle} • ${phoneData.voiceMemoDuration}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF38BDF8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = phoneData.voiceMemoTranscript,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFE2E8F0),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    onClick = { onOpenApp(PhoneAppId.SCREEN_ACTIVITY) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (phoneData.loyaltyPercent >= 55) Color(0x2B34D399) else Color(0x2BF472B6),
                    modifier = Modifier.testTag("phone_loyalty_badge_page1")
                ) {
                    Text(
                        text = "${phoneData.loyaltyPercent}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (phoneData.loyaltyPercent >= 55) Color(0xFF34D399) else Color(0xFFF472B6),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Compact Per-Character Rupiah Wallet Strip
        if (economyState != null) {
            Surface(
                onClick = { onOpenApp(PhoneAppId.ECONOMY_BANK) },
                color = Color(0x99064E3B),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color(0x5534D399)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("phone_wallet_summary_strip")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val userLvBadge = if (economyState.userJobLevel >= CharacterPhoneEconomyEngine.MAX_JOB_LEVEL) "MAX" else "Lv.${economyState.userJobLevel}"
                    Text(
                        text = "Kamu ($userLvBadge): ${CharacterPhoneEconomyEngine.formatRupiah(economyState.userWalletRp)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFA7F3D0)
                    )
                    Text(
                        text = "${phoneData.characterName}: ${CharacterPhoneEconomyEngine.formatRupiah(economyState.characterWalletRp)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFFBCFE8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        PhoneAppGridSection(
            apps = pageOneApps,
            phoneData = phoneData,
            onOpenApp = onOpenApp
        )
    }
}

@Composable
private fun PhoneHomePageTwo(
    phoneData: CharacterPhoneData,
    onOpenApp: (PhoneAppId) -> Unit
) {
    val pageTwoApps = remember {
        listOf(
            PhoneAppTileSpec(PhoneAppId.PRIVATE_ALBUM, Icons.Rounded.PhotoLibrary, Color(0xFFF472B6)),
            PhoneAppTileSpec(PhoneAppId.ISLAND, Icons.Rounded.BeachAccess, Color(0xFF34D399)),
            PhoneAppTileSpec(PhoneAppId.BEDSIDE_NOTES, Icons.Rounded.EditNote, Color(0xFFE879F9)),
            PhoneAppTileSpec(PhoneAppId.ONLY_YOU, Icons.Rounded.Favorite, Color(0xFFFB7185)),
            PhoneAppTileSpec(PhoneAppId.OUR_FISH, Icons.Rounded.Spa, Color(0xFF38BDF8)),
            PhoneAppTileSpec(PhoneAppId.HEART_TO_HEART, Icons.Rounded.Whatshot, Color(0xFFF43F5E)),
            PhoneAppTileSpec(PhoneAppId.ELSEWHEN, Icons.AutoMirrored.Rounded.MenuBook, Color(0xFFFBBF24)),
            PhoneAppTileSpec(PhoneAppId.INSTAGRAM, Icons.Rounded.PhotoCamera, Color(0xFF34D399)),
            PhoneAppTileSpec(PhoneAppId.PRIVATE_PHONE, Icons.Rounded.Call, Color(0xFFFB923C)),
            PhoneAppTileSpec(PhoneAppId.HEALTH, Icons.Rounded.MonitorHeart, Color(0xFFF87171)),
            PhoneAppTileSpec(PhoneAppId.PODCAST, Icons.Rounded.Podcasts, Color(0xFFC084FC)),
            PhoneAppTileSpec(PhoneAppId.READING_NOTES, Icons.AutoMirrored.Rounded.MenuBook, Color(0xFFFACC15)),
            PhoneAppTileSpec(PhoneAppId.SOCIAL, Icons.Rounded.Public, Color(0xFFF97316)),
            PhoneAppTileSpec(PhoneAppId.IF_LINE, Icons.Rounded.AutoAwesome, Color(0xFFFDE047)),
            PhoneAppTileSpec(PhoneAppId.ECHO_CHAT, Icons.Rounded.Lock, Color(0xFFA78BFA)),
            PhoneAppTileSpec(PhoneAppId.FILE_MANAGER, Icons.Rounded.Folder, Color(0xFF60A5FA)),
            PhoneAppTileSpec(PhoneAppId.DAYS_MATTER, Icons.Rounded.Today, Color(0xFFE2E8F0)),
            PhoneAppTileSpec(PhoneAppId.SCREEN_ACTIVITY, Icons.Rounded.QueryStats, Color(0xFFC084FC)),
            PhoneAppTileSpec(PhoneAppId.MAILBOX, Icons.Rounded.Email, Color(0xFF38BDF8)),
            PhoneAppTileSpec(PhoneAppId.VIRTUAL_MAP, Icons.Rounded.Map, Color(0xFF4ADE80)),
            PhoneAppTileSpec(PhoneAppId.FM, Icons.Rounded.Radio, Color(0xFFFB7185))
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PhoneAppGridSection(
            apps = pageTwoApps,
            phoneData = phoneData,
            onOpenApp = onOpenApp
        )
    }
}

@Composable
private fun PhoneHomePageThree(
    phoneData: CharacterPhoneData,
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
        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                    onClick = { onOpenApp(PhoneAppId.SCREEN_ACTIVITY) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (phoneData.loyaltyPercent >= 55) Color(0x2B34D399) else Color(0x2BF472B6),
                    border = BorderStroke(
                        1.dp,
                        if (phoneData.loyaltyPercent >= 55) Color(0x7734D399) else Color(0x77F472B6)
                    ),
                    modifier = Modifier.testTag("phone_loyalty_badge_page3")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = "Kesetiaan • Atur",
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

        Surface(
            color = Color(0x990F172A),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                onClick = { onOpenApp(PhoneAppId.SCREEN_ACTIVITY) },
                color = Color(0x990F172A),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, Color(0x5538BDF8)),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Screen Activity", style = MaterialTheme.typography.titleSmall, color = Color(0xFF38BDF8))
                    Text(
                        text = "Cek penggunaan aplikasi",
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
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Virtual Map", style = MaterialTheme.typography.titleSmall, color = Color(0xFF34D399))
                    Text(
                        text = "Lacak lokasi GPS",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD5E1)
                    )
                }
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
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .testTag("phone_app_${appId.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0x88292524),
                border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
                modifier = Modifier.size(52.dp)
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
                        .size(16.dp)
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
        Spacer(modifier = Modifier.height(4.dp))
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
    phoneData: CharacterPhoneData,
    onOpenApp: (PhoneAppId) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0x881C1917),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val dockItems = listOf(
                PhoneAppTileSpec(PhoneAppId.CARD_ALBUM, Icons.Rounded.CollectionsBookmark, Color(0xFFF472B6)),
                PhoneAppTileSpec(PhoneAppId.ALBUM, Icons.Rounded.PhotoLibrary, Color(0xFFC084FC)),
                PhoneAppTileSpec(PhoneAppId.DEBATE_ARENA, Icons.Rounded.Balance, Color(0xFF38BDF8)),
                PhoneAppTileSpec(PhoneAppId.CONTACTS, Icons.Rounded.Contacts, Color(0xFF2DD4BF))
            )
            dockItems.forEach { spec ->
                val badge = phoneData.badgeCountFor(spec.appId)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenApp(spec.appId) }
                        .padding(vertical = 2.dp)
                        .testTag("phone_dock_${spec.appId.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0x88292524),
                            border = BorderStroke(1.dp, spec.color.copy(alpha = 0.45f)),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = spec.icon,
                                    contentDescription = spec.appId.title,
                                    tint = spec.color,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        if (badge > 0 || spec.appId != PhoneAppId.CARD_ALBUM) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFEF4444))
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = spec.appId.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private const val VOICE_MEMO_UTTERANCE_ID = -777L
