package com.example.ui.shop

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.example.data.local.GiftCodeEntity
import com.example.data.preferences.DiamondEconomy
import com.example.data.remote.ServerHistoryEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiamondShopScreen(
    viewModel: DiamondShopViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val clipboardManager = LocalClipboardManager.current

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Toko Diamond & Misi",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("shop_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                },
                actions = {
                    if (uiState.isBackendSynced) {
                        IconButton(
                            onClick = viewModel::syncServerState,
                            enabled = !uiState.isSyncingServer,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("shop_sync_server_button")
                        ) {
                            if (uiState.isSyncingServer) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Sinkronkan saldo dan riwayat server"
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Hero Balance Card
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, Color(0x6638BDF8)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF0E2942),
                                        Color(0xFF1A1638)
                                    )
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "Saldo Diamond Kamu",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color(0xFFBAE6FD)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.Diamond,
                                            contentDescription = null,
                                            tint = Color(0xFF38BDF8),
                                            modifier = Modifier.size(30.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (uiState.isOwnerAccount || uiState.isVipUnlocked) {
                                                "Unlimited (${DiamondEconomy.formatDiamonds(uiState.diamondBalance)})"
                                            } else {
                                                DiamondEconomy.formatDiamonds(uiState.diamondBalance)
                                            },
                                            style = if (uiState.isOwnerAccount || uiState.isVipUnlocked) {
                                                MaterialTheme.typography.headlineSmall.copy(
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                            } else {
                                                MaterialTheme.typography.headlineLarge.copy(
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                            },
                                            color = Color.White,
                                            modifier = Modifier.testTag("shop_diamond_balance")
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (uiState.isOwnerAccount || uiState.isVipUnlocked) {
                                        Color(0x33FBBF24)
                                    } else {
                                        Color(0x2638BDF8)
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (uiState.isOwnerAccount || uiState.isVipUnlocked) {
                                            Color(0x88FBBF24)
                                        } else {
                                            Color(0x5538BDF8)
                                        }
                                    )
                                ) {
                                    Text(
                                        text = if (uiState.isOwnerAccount || uiState.isVipUnlocked) {
                                            "VIP Pemilik Aktif\nSemua Item Gratis"
                                        } else {
                                            "Maks 4 💎 / hari\ndari Misi Gratis"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (uiState.isOwnerAccount || uiState.isVipUnlocked) {
                                            Color(0xFFFDE68A)
                                        } else {
                                            Color(0xFFE0F2FE)
                                        },
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                            }

                            Text(
                                text = if (uiState.isOwnerAccount || uiState.isVipUnlocked) {
                                    "Mode VIP Pemilik Aktif: Semua fitur, Mode 18+, dan item ber-Diamond terbuka gratis tanpa batas."
                                } else {
                                    "Tarif Fitur: Gacha 1x (30💎) • Pap Selfie (50💎) • HP Karakter (80💎) • Video Pendek (100💎) • Mode Dewasa 18+ / 30 Hari (120💎)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                    }
                }

                // Daily Missions Section
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CardGiftcard,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Misi Harian Gratis",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = "Selesaikan misi harian setiap hari untuk mengumpulkan Diamond gratis (total 4 Diamond/hari).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        MissionRowItem(
                            title = "Login Harian",
                            subtitle = "Masuk ke VelvetChat hari ini",
                            reward = DiamondEconomy.REWARD_DAILY_LOGIN,
                            isReady = !uiState.dailyLoginClaimed,
                            isClaimed = uiState.dailyLoginClaimed,
                            onClaim = viewModel::claimDailyLogin,
                            testTagName = "claim_daily_login_button"
                        )

                        MissionRowItem(
                            title = "Kirim 15 Pesan Chat",
                            subtitle = "Progres hari ini: ${uiState.dailyChatCount.coerceAtMost(uiState.chatTarget)}/${uiState.chatTarget} pesan",
                            progress = uiState.dailyChatCount.toFloat() / uiState.chatTarget.toFloat(),
                            reward = DiamondEconomy.REWARD_DAILY_CHAT_15,
                            isReady = uiState.dailyChatCount >= uiState.chatTarget && !uiState.dailyChatClaimed,
                            isClaimed = uiState.dailyChatClaimed,
                            onClaim = viewModel::claimDailyChat15,
                            testTagName = "claim_daily_chat_button"
                        )

                        MissionRowItem(
                            title = "Export / Bagikan 1 Karakter",
                            subtitle = if (uiState.dailyExportDone) "File .velvet sudah diekspor hari ini" else "Ekspor atau bagikan 1 karakter (.velvet)",
                            reward = DiamondEconomy.REWARD_DAILY_EXPORT,
                            isReady = uiState.dailyExportDone && !uiState.dailyExportClaimed,
                            isClaimed = uiState.dailyExportClaimed,
                            onClaim = viewModel::claimDailyExport,
                            testTagName = "claim_daily_export_button"
                        )
                    }
                }

                // Top-Up Packages Section
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.ShoppingBag,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Paket Top-Up Diamond",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        Text(
                            text = "Pilih paket lalu kirim dukungan Cendol langsung melalui Trakteer (1 Cendol = 80💎, 3 = 240💎, 9 = 820💎, 15 = 1.500💎). Sertakan ID Akun VelvetChat Anda di catatan dukungan, atau tukarkan Kode Redeem di bawah.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (uiState.userAccountId.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0x1E38BDF8),
                                border = BorderStroke(1.dp, Color(0x4438BDF8)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "ID Akun untuk Catatan Trakteer",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFBAE6FD)
                                        )
                                        Text(
                                            text = uiState.userAccountId,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = Color(0xFFE0F2FE)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            clipboardManager.setText(AnnotatedString(uiState.userAccountId))
                                            viewModel.notifyCopiedAccountId(uiState.userAccountId)
                                        },
                                        modifier = Modifier.testTag("copy_account_id_topup_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = "Salin ID Akun",
                                            tint = Color(0xFFBAE6FD),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        DiamondEconomy.TOP_UP_PACKAGES.forEach { pack ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, Color(0x4438BDF8)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = Color(0x2638BDF8),
                                            modifier = Modifier.size(42.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Diamond,
                                                    contentDescription = null,
                                                    tint = Color(0xFF38BDF8),
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "${pack.title} / ${pack.cendolCount} Cendol",
                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                )
                                                pack.badge?.let { badge ->
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = MaterialTheme.colorScheme.secondaryContainer
                                                    ) {
                                                        Text(
                                                            text = badge,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = "${pack.cendolCount} Cendol • ${pack.priceLabel}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    FilledTonalButton(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(
                                                        Intent.ACTION_VIEW,
                                                        Uri.parse(DiamondEconomy.EXTERNAL_TOPUP_URL)
                                                    )
                                                )
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        modifier = Modifier.testTag("topup_package_${pack.id}")
                                    ) {
                                        Text("${pack.cendolCount} Cendol • Bayar")
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = "Buka tautan bayar Trakteer",
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Redeem Code Card
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Redeem,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Kode Redeem Diamond",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        Text(
                            text = "Masukkan Kode Redeem atau Kode Gift (GIFT-...) untuk menambah saldo Diamond secara instan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0x1E38BDF8),
                            border = BorderStroke(1.dp, Color(0x4438BDF8))
                        ) {
                            Text(
                                text = "Periode Aktif ${DiamondEconomy.ACTIVE_REDEEM_PERIOD} • Berlaku s/d ${DiamondEconomy.ACTIVE_PERIOD_EXPIRES_LABEL}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFBAE6FD),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = uiState.redeemInput,
                                onValueChange = viewModel::onRedeemInputChange,
                                label = { Text("Kode Redeem") },
                                placeholder = { Text("Masukkan kode…") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Characters,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        focusManager.clearFocus()
                                        viewModel.redeemCode()
                                    }
                                ),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("redeem_code_input")
                            )

                            Button(
                                onClick = {
                                    focusManager.clearFocus()
                                    viewModel.redeemCode()
                                },
                                enabled = !uiState.isRedeeming,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("redeem_code_button")
                            ) {
                                Text("Redeem")
                            }
                        }

                        AnimatedVisibility(visible = uiState.redeemMessage != null) {
                            uiState.redeemMessage?.let { msg ->
                                val bg = if (uiState.isRedeemSuccess) {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.errorContainer
                                }
                                val fg = if (uiState.isRedeemSuccess) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onErrorContainer
                                }
                                Surface(
                                    color = bg,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (uiState.isRedeemSuccess) {
                                                Icons.Rounded.CheckCircle
                                            } else {
                                                Icons.Rounded.ErrorOutline
                                            },
                                            contentDescription = null,
                                            tint = fg,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = msg,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = fg
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Create Gift Code Card (Buat Kode Gift)
                CreateGiftCodeCard(
                    selectedNominal = uiState.selectedGiftNominal,
                    customCodeInput = uiState.customGiftCodeInput,
                    diamondBalance = uiState.diamondBalance,
                    isCreatingGift = uiState.isCreatingGift,
                    giftCodes = uiState.giftCodes,
                    onSelectNominal = viewModel::selectGiftNominal,
                    onCustomCodeChange = viewModel::onCustomGiftCodeChange,
                    onCreateGift = viewModel::createGiftCode,
                    onCopyCode = { code ->
                        clipboardManager.setText(AnnotatedString(code))
                        viewModel.notifyCopiedGiftCode(code)
                    },
                    onShareCode = { gift ->
                        val shareText = "Hadiah ${gift.amount} Diamond VelvetChat untukmu! Masukkan kode: ${gift.code} di menu Toko Diamond -> Kode Redeem (berlaku 7 hari)."
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        context.startActivity(
                            Intent.createChooser(shareIntent, "Bagikan Kode Gift ${gift.code}")
                        )
                    }
                )

                // Server Account Items & Top-Up / Redeem History Card
                ServerAccountHistoryCard(
                    isBackendSynced = uiState.isBackendSynced,
                    ownedItems = uiState.ownedServerItems,
                    history = uiState.serverHistory
                )

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun CreateGiftCodeCard(
    selectedNominal: Int,
    customCodeInput: String,
    diamondBalance: Int,
    isCreatingGift: Boolean,
    giftCodes: List<GiftCodeEntity>,
    onSelectNominal: (Int) -> Unit,
    onCustomCodeChange: (String) -> Unit,
    onCreateGift: () -> Unit,
    onCopyCode: (String) -> Unit,
    onShareCode: (GiftCodeEntity) -> Unit
) {
    val canAfford = diamondBalance >= selectedNominal

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.CardGiftcard,
                    contentDescription = null,
                    tint = Color(0xFFF472B6)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Buat Kode Gift",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            Text(
                text = "Bagikan Diamond milikmu ke teman. Tulis kode sendiri sesukamu atau biarkan kosong agar dibuat otomatis. Saldo terpotong langsung saat dibuat, berlaku 7 hari, dan hanya bisa diklaim 1 kali.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = "Pilih Jumlah Diamond",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DiamondEconomy.GIFT_NOMINAL_OPTIONS.forEach { nominal ->
                    val selected = selectedNominal == nominal
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectNominal(nominal) },
                        label = { Text("$nominal 💎") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("gift_nominal_$nominal")
                    )
                }
            }

            OutlinedTextField(
                value = customCodeInput,
                onValueChange = onCustomCodeChange,
                label = { Text("Tulis Kode Gift Sendiri (Opsional)") },
                placeholder = { Text("Misal: KADO-SPESIAL, VELVET50") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                supportingText = {
                    Text(
                        if (customCodeInput.isBlank()) {
                            "Kosongkan jika ingin kode acak otomatis (GIFT-XXXXX)."
                        } else {
                            "Kode kustom: ${customCodeInput.uppercase()}"
                        }
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_gift_code_input")
            )

            Button(
                onClick = onCreateGift,
                enabled = canAfford && !isCreatingGift,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("create_gift_code_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.CardGiftcard,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (!canAfford) {
                        "Saldo Kurang (Butuh $selectedNominal 💎)"
                    } else if (customCodeInput.isNotBlank()) {
                        "Buat Kode: ${customCodeInput.uppercase()} ($selectedNominal 💎)"
                    } else {
                        "Buat Kode Gift Acak ($selectedNominal 💎)"
                    }
                )
            }

            if (giftCodes.isNotEmpty()) {
                Text(
                    text = "Riwayat Kode Gift Dibuat (${giftCodes.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val now = System.currentTimeMillis()
                    giftCodes.take(10).forEach { gift ->
                        val isExpired = !gift.isRedeemed && now > gift.expiresAt
                        val statusText = when {
                            gift.isRedeemed -> "Sudah Diklaim"
                            isExpired -> "Kedaluwarsa"
                            else -> "Aktif s/d ${DiamondEconomy.formatExpiryDate(gift.expiresAt)}"
                        }
                        val statusColor = when {
                            gift.isRedeemed -> MaterialTheme.colorScheme.onSurfaceVariant
                            isExpired -> MaterialTheme.colorScheme.error
                            else -> Color(0xFF34D399)
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "${gift.code} • +${gift.amount} 💎",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = statusText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColor
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onCopyCode(gift.code) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("copy_gift_${gift.code}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = "Salin kode gift",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onShareCode(gift) },
                                        enabled = !gift.isRedeemed && !isExpired,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("share_gift_${gift.code}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Share,
                                            contentDescription = "Bagikan kode gift",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MissionRowItem(
    title: String,
    subtitle: String,
    reward: Int,
    isReady: Boolean,
    isClaimed: Boolean,
    onClaim: () -> Unit,
    testTagName: String,
    progress: Float? = null
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = when {
                isClaimed -> MaterialTheme.colorScheme.outlineVariant
                isReady -> Color(0x8838BDF8)
                else -> MaterialTheme.colorScheme.outline
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (progress != null) {
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        color = Color(0xFF38BDF8),
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Button(
                onClick = onClaim,
                enabled = isReady && !isClaimed,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isReady) Color(0xFF0284C7) else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = Color.White,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag(testTagName)
            ) {
                if (isClaimed) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Diklaim", style = MaterialTheme.typography.labelMedium)
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Diamond,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("+$reward", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ServerAccountHistoryCard(
    isBackendSynced: Boolean,
    ownedItems: Set<String>,
    history: List<ServerHistoryEntry>
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("shop_account_history_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = Color(0xFF38BDF8)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Item Akun & Riwayat Server",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isBackendSynced) Color(0x2634D399) else MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isBackendSynced) {
                            Icon(
                                imageVector = Icons.Rounded.CloudDone,
                                contentDescription = null,
                                tint = Color(0xFF34D399),
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Text(
                            text = if (isBackendSynced) "Tersinkron" else "Tamu Lokal",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isBackendSynced) Color(0xFF34D399) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (!isBackendSynced) {
                Text(
                    text = "Masuk ke akun VelvetChat atau Google di halaman Profil agar saldo Diamond, item akun, dan riwayat top-up/redeem tersimpan di server dan tidak hilang saat ganti perangkat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                if (ownedItems.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Inventory2,
                            contentDescription = null,
                            tint = Color(0xFFA78BFA),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Item Milik Akun (${ownedItems.size})",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ownedItems.sorted().forEach { itemKey ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0x26A78BFA),
                                border = BorderStroke(1.dp, Color(0x55A78BFA))
                            ) {
                                Text(
                                    text = formatOwnedItemLabel(itemKey),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFE9D5FF),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Riwayat Top-Up, Redeem & Transaksi",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (history.isEmpty()) {
                    Text(
                        text = "Belum ada catatan transaksi di server untuk akun ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val sdf = remember { SimpleDateFormat("dd MMM HH:mm", Locale("id", "ID")) }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        history.take(15).forEach { entry ->
                            val isCredit = entry.amount >= 0
                            val amountLabel = if (isCredit) {
                                "+${DiamondEconomy.formatDiamonds(entry.amount)} 💎"
                            } else {
                                "${DiamondEconomy.formatDiamonds(entry.amount)} 💎"
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = entry.title.ifBlank { entry.type },
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        val timeLabel = if (entry.timestamp > 0L) sdf.format(Date(entry.timestamp)) else "-"
                                        Text(
                                            text = "$timeLabel • Saldo: ${DiamondEconomy.formatDiamonds(entry.balanceAfter)} 💎",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = amountLabel,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (isCredit) Color(0xFF34D399) else Color(0xFFFBBF24)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatOwnedItemLabel(itemKey: String): String {
    return when {
        itemKey == "adult_mode_30d" -> "Mode Dewasa 18+ (30 Hari)"
        itemKey == "phone_unlock" -> "Akses HP Karakter"
        itemKey == "skip_cooldown" -> "Lewati Jeda Energi"
        itemKey.startsWith("pap_selfie:") -> "Pap Selfie Karakter"
        itemKey.startsWith("short_video:") -> "Video Pendek Karakter"
        itemKey.startsWith("gacha_card:") -> "Koleksi Gacha"
        itemKey.startsWith("core_memory:") -> "Slot Ingatan Inti"
        else -> itemKey
    }
}

