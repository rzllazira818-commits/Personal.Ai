package com.example.ui.shop

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Add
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
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
                    IconButton(
                        onClick = viewModel::syncSupabaseBalance,
                        enabled = !uiState.isSyncingSupabase,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("shop_sync_supabase_button")
                    ) {
                        if (uiState.isSyncingSupabase) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.CloudDone,
                                contentDescription = "Sinkronkan saldo Supabase",
                                tint = Color(0xFF38BDF8)
                            )
                        }
                    }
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
                                            Color(0xFFFBBF24)
                                        } else {
                                            Color(0xFF38BDF8)
                                        }
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = if (uiState.isOwnerAccount || uiState.isVipUnlocked) {
                                                Color(0xFFFBBF24)
                                            } else {
                                                Color(0xFF38BDF8)
                                            },
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (uiState.isOwnerAccount) {
                                                "OWNER"
                                            } else if (uiState.isVipUnlocked) {
                                                "VIP"
                                            } else {
                                                "MEMBER"
                                            },
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = Color.White
                                        )
                                    }
                                }
                            }

                            if (uiState.userAccountId.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "ID: ${uiState.userAccountId}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFBAE6FD)
                                    )
                                    IconButton(
                                        onClick = {
                                            clipboardManager.setText(AnnotatedString(uiState.userAccountId))
                                            viewModel.notifyCopiedAccountId(uiState.userAccountId)
                                        },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = "Salin ID",
                                            tint = Color(0xFFBAE6FD),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Daily Missions Card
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
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = Color(0xFFFBBF24)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Misi Harian VelvetChat",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        Text(
                            text = "Selesaikan misi harian sederhana untuk mendapatkan Diamond gratis setiap hari.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            MissionRowItem(
                                title = "Login Harian",
                                subtitle = "Buka dan gunakan aplikasi VelvetChat hari ini",
                                reward = DiamondEconomy.REWARD_DAILY_LOGIN,
                                isReady = true,
                                isClaimed = uiState.dailyLoginClaimed,
                                onClaim = viewModel::claimDailyLogin,
                                testTagName = "claim_daily_login_button"
                            )

                            MissionRowItem(
                                title = "15 Pesan Chat",
                                subtitle = "Kirim minimal 15 chat hari ini (${uiState.dailyChatCount}/${uiState.chatTarget})",
                                reward = DiamondEconomy.REWARD_DAILY_CHAT_15,
                                isReady = uiState.dailyChatCount >= uiState.chatTarget,
                                isClaimed = uiState.dailyChatClaimed,
                                onClaim = viewModel::claimDailyChat15,
                                testTagName = "claim_daily_chat_button",
                                progress = uiState.dailyChatCount.toFloat() / uiState.chatTarget.toFloat()
                            )

                            MissionRowItem(
                                title = "Export / Bagikan Karakter",
                                subtitle = "Simpan atau bagikan karakter favoritmu hari ini",
                                reward = DiamondEconomy.REWARD_DAILY_EXPORT,
                                isReady = uiState.dailyExportDone,
                                isClaimed = uiState.dailyExportClaimed,
                                onClaim = viewModel::claimDailyExport,
                                testTagName = "claim_daily_export_button"
                            )
                        }
                    }
                }

                // Top-Up Packages Card (Trakteer -> Supabase)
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
                            text = "Pilih paket lalu kirim dukungan Cendol melalui Trakteer: 3 Cendol (300💎), 9 Cendol (900💎), 15 Cendol (1.600💎). Saldo otomatis bertambah di Supabase (public.saldo_pengguna) melalui Webhook saat ID Akun VelvetChat Anda dicantumkan di pesan dukungan!",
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
                                            text = "ID Akun untuk Pesan Trakteer",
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
                                        onClick = { viewModel.openTopUpDialog(pack) },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        modifier = Modifier.testTag("topup_package_${pack.id}")
                                    ) {
                                        Text("${pack.cendolCount} Cendol • Bayar")
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = "Buka petunjuk bayar Trakteer",
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Refresh Supabase Balance Button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Sudah bayar di Trakteer?",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = viewModel::syncSupabaseBalance,
                                enabled = !uiState.isSyncingSupabase,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("refresh_supabase_balance_btn")
                            ) {
                                if (uiState.isSyncingSupabase) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onSecondary
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Mengecek…", style = MaterialTheme.typography.labelMedium)
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Cek / Refresh Saldo Supabase", style = MaterialTheme.typography.labelMedium)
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
                                modifier = Modifier
                                    .height(56.dp)
                                    .testTag("redeem_code_button")
                            ) {
                                if (uiState.isRedeeming) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Text("Klaim")
                                }
                            }
                        }

                        AnimatedVisibility(visible = uiState.redeemMessage != null) {
                            uiState.redeemMessage?.let { msg ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (uiState.isRedeemSuccess) Color(0x1F34D399) else Color(0x26EF4444),
                                    border = BorderStroke(
                                        1.dp,
                                        if (uiState.isRedeemSuccess) Color(0xFF34D399) else Color(0xFFEF4444)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (uiState.isRedeemSuccess) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = if (uiState.isRedeemSuccess) Color(0xFF34D399) else Color(0xFFEF4444),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = msg,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (uiState.isRedeemSuccess) Color(0xFFD1FAE5) else Color(0xFFFEE2E2)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Flexible Create Gift Code Card (Buat Kode Gift)
                CreateGiftCodeCard(
                    amountInput = uiState.customGiftAmountInput,
                    selectedNominal = uiState.selectedGiftNominal,
                    giftQuota = uiState.giftQuota,
                    customCodeInput = uiState.customGiftCodeInput,
                    diamondBalance = uiState.diamondBalance,
                    totalCost = uiState.totalGiftCost,
                    canAfford = uiState.canAffordGift,
                    isCreatingGift = uiState.isCreatingGift,
                    giftCodes = uiState.giftCodes,
                    onAmountInputChange = viewModel::onCustomGiftAmountChange,
                    onSelectNominal = viewModel::selectGiftNominal,
                    onQuotaChange = viewModel::onGiftQuotaChange,
                    onQuotaInputChange = viewModel::onGiftQuotaInputChange,
                    onCustomCodeChange = viewModel::onCustomGiftCodeChange,
                    onCreateGift = viewModel::createGiftCode,
                    onCopyCode = { code ->
                        clipboardManager.setText(AnnotatedString(code))
                        viewModel.notifyCopiedGiftCode(code)
                    },
                    onShareCode = { gift ->
                        val shareText = "Hadiah ${gift.amount} Diamond VelvetChat untukmu! (Kuota: ${gift.quota} orang). Masukkan kode: ${gift.code} di menu Toko Diamond -> Kode Redeem."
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

    // Top-Up Confirmation Modal Dialog
    uiState.selectedTopUpPackage?.let { pack ->
        TopUpConfirmationDialog(
            pack = pack,
            userAccountId = uiState.userAccountId,
            isSyncingSupabase = uiState.isSyncingSupabase,
            onDismiss = viewModel::dismissTopUpDialog,
            onOpenTrakteer = {
                runCatching {
                    context.startActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse(DiamondEconomy.EXTERNAL_TOPUP_URL)
                        )
                    )
                }
            },
            onSyncSupabase = viewModel::syncSupabaseBalance,
            onCopyAccountId = { id ->
                clipboardManager.setText(AnnotatedString(id))
                viewModel.notifyCopiedAccountId(id)
            }
        )
    }
}

@Composable
private fun TopUpConfirmationDialog(
    pack: DiamondEconomy.TopUpPackage,
    userAccountId: String,
    isSyncingSupabase: Boolean,
    onDismiss: () -> Unit,
    onOpenTrakteer: () -> Unit,
    onSyncSupabase: () -> Unit,
    onCopyAccountId: (String) -> Unit
) {
    // Auto-copy account ID when dialog opens
    LaunchedEffect(pack) {
        if (userAccountId.isNotBlank()) {
            onCopyAccountId(userAccountId)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Surface(
                shape = CircleShape,
                color = Color(0x2638BDF8),
                modifier = Modifier.size(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Diamond,
                        contentDescription = null,
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        },
        title = {
            Text(
                text = "Top Up via Trakteer",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Package summary badge
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, Color(0x4438BDF8)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = pack.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF38BDF8)
                            )
                            Text(
                                text = "${pack.cendolCount} Cendol (${pack.priceLabel})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        pack.badge?.let { b ->
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = b,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                // Account ID Box (Auto-copied)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0x1E38BDF8),
                    border = BorderStroke(1.dp, Color(0x6638BDF8)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "ID Akun VelvetChat Kamu (Tersalin):",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFBAE6FD)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = userAccountId.ifBlank { "Belum login" },
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                                ),
                                color = Color.White
                            )
                            OutlinedButton(
                                onClick = { onCopyAccountId(userAccountId) },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Salin Ulang",
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Salin", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                // Important Warning Guide
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0x1AFBBF24),
                    border = BorderStroke(1.dp, Color(0x55FBBF24)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "⚠️ Langkah Pengisian:",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFFFBBF24)
                        )
                        Text(
                            text = "1. ID akun Anda sudah otomatis disalin.\n2. Tekan tombol Buka Halaman Trakteer di bawah.\n3. Pilih ${pack.cendolCount} Cendol di Trakteer.\n4. TEMPEL / PASTE ID akun Anda di kolom Pesan Dukungan Trakteer.\n5. Selesaikan pembayaran, lalu kembali ke sini dan tekan Cek Saldo Supabase.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFEF3C7)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onOpenTrakteer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("open_trakteer_button")
            ) {
                Text("Buka Halaman Trakteer")
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onDismiss) {
                    Text("Tutup")
                }
                OutlinedButton(
                    onClick = onSyncSupabase,
                    enabled = !isSyncingSupabase,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (isSyncingSupabase) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cek Saldo")
                    }
                }
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateGiftCodeCard(
    amountInput: String,
    selectedNominal: Int,
    giftQuota: Int,
    customCodeInput: String,
    diamondBalance: Int,
    totalCost: Int,
    canAfford: Boolean,
    isCreatingGift: Boolean,
    giftCodes: List<GiftCodeEntity>,
    onAmountInputChange: (String) -> Unit,
    onSelectNominal: (Int) -> Unit,
    onQuotaChange: (Int) -> Unit,
    onQuotaInputChange: (String) -> Unit,
    onCustomCodeChange: (String) -> Unit,
    onCreateGift: () -> Unit,
    onCopyCode: (String) -> Unit,
    onShareCode: (GiftCodeEntity) -> Unit
) {
    val amountPerPerson = amountInput.toIntOrNull()?.coerceAtLeast(1) ?: selectedNominal

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.CardGiftcard,
                    contentDescription = null,
                    tint = Color(0xFFF472B6)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Buat Kode Gift Fleksibel",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            Text(
                text = "Bagikan Diamond ke teman atau komunitas. Tentukan jumlah Diamond per orang, kuota penerima, dan kode unik sendiri.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Section 1: Nominal Diamond per Orang
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "1. Jumlah Diamond per Penerima",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = onAmountInputChange,
                    label = { Text("Ketik Jumlah Diamond") },
                    placeholder = { Text("Contoh: 25, 75, 150") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Diamond,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = {
                        Text(
                            text = "💎",
                            modifier = Modifier.padding(end = 12.dp)
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gift_amount_per_person_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pilihan cepat:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    DiamondEconomy.GIFT_NOMINAL_OPTIONS.forEach { nominal ->
                        val isSelected = selectedNominal == nominal && amountInput == nominal.toString()
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectNominal(nominal) },
                            label = { Text("$nominal 💎") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            modifier = Modifier.testTag("gift_nominal_$nominal")
                        )
                    }
                }
            }

            // Section 2: Kuota Penerima
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "2. Kuota Penerima (Berapa Orang)",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = { onQuotaChange(giftQuota - 1) },
                        enabled = giftQuota > 1,
                        modifier = Modifier
                            .size(44.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "Kurang kuota",
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    OutlinedTextField(
                        value = giftQuota.toString(),
                        onValueChange = onQuotaInputChange,
                        label = { Text("Kuota Orang") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next
                        ),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("gift_quota_input")
                    )

                    IconButton(
                        onClick = { onQuotaChange(giftQuota + 1) },
                        enabled = giftQuota < 1000,
                        modifier = Modifier
                            .size(44.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Tambah kuota",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Quick Quota Chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(1, 3, 5, 10).forEach { q ->
                        FilterChip(
                            selected = giftQuota == q,
                            onClick = { onQuotaChange(q) },
                            label = { Text("$q Orang") },
                            modifier = Modifier.testTag("quick_quota_$q")
                        )
                    }
                }
            }

            // Section 3: Cost Calculation Summary Box
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0x1E38BDF8),
                border = BorderStroke(1.dp, Color(0x4438BDF8)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Rincian Biaya Pembuatan Kode Gift:",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFFBAE6FD)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$amountPerPerson 💎 × $giftQuota orang penerima",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White
                        )
                        Text(
                            text = "= $totalCost 💎",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF38BDF8)
                        )
                    }
                    Text(
                        text = "Setiap akun hanya dapat mengklaim 1 kali. Kode otomatis kedaluwarsa setelah 7 hari.",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF94A3B8)
                    )
                }
            }

            // Section 4: Kode Kustom (Opsional)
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

            // Submit Button
            Button(
                onClick = onCreateGift,
                enabled = canAfford && !isCreatingGift && amountPerPerson > 0,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("create_gift_code_button")
            ) {
                if (isCreatingGift) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.CardGiftcard,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (!canAfford) {
                            "Saldo Kurang (Butuh $totalCost 💎, Saldo $diamondBalance 💎)"
                        } else if (customCodeInput.isNotBlank()) {
                            "Buat Kode: ${customCodeInput.uppercase()} ($totalCost 💎)"
                        } else {
                            "Buat Kode Gift Acak ($totalCost 💎)"
                        }
                    )
                }
            }

            // Section 5: History List
            if (giftCodes.isNotEmpty()) {
                Text(
                    text = "Riwayat Kode Gift Dibuat (${giftCodes.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val now = System.currentTimeMillis()
                    giftCodes.take(15).forEach { gift ->
                        val isQuotaExhausted = gift.claimedCount >= gift.quota || gift.isRedeemed
                        val isExpired = !isQuotaExhausted && now > gift.expiresAt
                        val statusText = when {
                            isQuotaExhausted -> "Kuota Habis (${gift.claimedCount}/${gift.quota} orang)"
                            isExpired -> "Kedaluwarsa (${gift.claimedCount}/${gift.quota} orang)"
                            else -> "Aktif (${gift.quota - gift.claimedCount}/${gift.quota} kuota tersisa) s/d ${DiamondEconomy.formatExpiryDate(gift.expiresAt)}"
                        }
                        val statusColor = when {
                            isQuotaExhausted -> MaterialTheme.colorScheme.onSurfaceVariant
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
                                        text = "${gift.code} • ${gift.amount} 💎 / orang",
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
                                        enabled = !isQuotaExhausted && !isExpired,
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
