package com.example.ui.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Key
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.CharacterEntity
import com.example.data.repository.CharacterSummary
import com.example.ui.components.AdultVerificationDialog
import com.example.ui.components.CharacterAvatar
import com.example.ui.components.DiamondBalancePill
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onCreateCharacter: () -> Unit,
    onEditCharacter: (String) -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDiamondShop: () -> Unit,
    onShareJsonUri: (android.net.Uri, String) -> Unit,
    onOpenCreator: (creatorId: String, creatorName: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingExportCharacter by remember { mutableStateOf<CharacterEntity?>(null) }
    var pendingDeleteCharacter by remember { mutableStateOf<CharacterEntity?>(null) }
    var ageGateDismissedThisSession by remember { mutableStateOf(false) }
    var showAdultVerifyDialog by remember { mutableStateOf(false) }
    var showVipDialog by remember { mutableStateOf(false) }
    var showOwnerPinDialog by remember { mutableStateOf(false) }
    var ownerPinInput by remember { mutableStateOf("") }
    var ownerPinError by remember { mutableStateOf<String?>(null) }
    var logoTapCount by remember { mutableIntStateOf(0) }
    var lastLogoTapMs by remember { mutableLongStateOf(0L) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importCharacter(uri)
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val target = pendingExportCharacter
        pendingExportCharacter = null
        if (uri != null && target != null) {
            viewModel.exportCharacterToUri(target.id, uri)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is HomeEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is HomeEvent.LaunchShareJson -> onShareJsonUri(event.uri, event.characterName)
                is HomeEvent.OpenCharacterChat -> onOpenChat(event.characterId)
                is HomeEvent.OwnerVipActivated -> {
                    showOwnerPinDialog = false
                    showVipDialog = false
                    showAdultVerifyDialog = false
                    ownerPinInput = ""
                    ownerPinError = null
                }
            }
        }
    }

    val primaryGlow = MaterialTheme.colorScheme.primary
    val secondaryGlow = MaterialTheme.colorScheme.secondary

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            if (uiState.characters.isNotEmpty() || uiState.searchQuery.isNotBlank()) {
                ExtendedFloatingActionButton(
                    onClick = onCreateCharacter,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text("Karakter Baru") },
                    modifier = Modifier.testTag("create_character_fab")
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primaryGlow.copy(alpha = 0.14f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.15f, size.height * 0.06f),
                            radius = size.width * 0.75f
                        )
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                secondaryGlow.copy(alpha = 0.10f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.9f, size.height * 0.25f),
                            radius = size.width * 0.65f
                        )
                    )
                }
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(12.dp))

                // Top Studio Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "VelvetChat",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        val now = System.currentTimeMillis()
                                        logoTapCount = if (now - lastLogoTapMs <= 3500L) {
                                            logoTapCount + 1
                                        } else {
                                            1
                                        }
                                        lastLogoTapMs = now
                                        if (logoTapCount >= 5) {
                                            logoTapCount = 0
                                            ownerPinInput = ""
                                            ownerPinError = null
                                            showOwnerPinDialog = true
                                        }
                                    }
                                    .testTag("velvetchat_logo_title")
                            )

                            VipStatusBadgePill(
                                isVipUnlocked = uiState.isVipUnlocked,
                                isOwnerBypass = uiState.isOwnerBypass,
                                onClick = { showVipDialog = true }
                            )
                        }
                        Text(
                            text = "Teman ngobrol, curhat & roleplay anti-kesepian",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DiamondBalancePill(
                                balance = uiState.diamondBalance,
                                claimableCount = uiState.claimableDailyCount,
                                onClick = onOpenDiamondShop,
                                testTagName = "home_diamond_pill"
                            )
                            ApiKeyStatusPill(
                                isConfigured = uiState.isApiKeyConfigured,
                                modelName = uiState.modelName,
                                onClick = onOpenSettings
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    FilledTonalButton(
                        onClick = {
                            importLauncher.launch(
                                arrayOf("application/json", "application/octet-stream", "text/plain", "*/*")
                            )
                        },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.primary
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("import_json_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileDownload,
                            contentDescription = "Impor karakter (.velvet)",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Impor", style = MaterialTheme.typography.labelLarge)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                AnimatedVisibility(
                    visible = uiState.characters.isNotEmpty() || uiState.searchQuery.isNotBlank()
                ) {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = viewModel::onSearchQueryChange,
                        placeholder = {
                            Text(
                                "Cari karakter atau kepribadian…",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Cari karakter"
                            )
                        },
                        trailingIcon = {
                            if (uiState.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Hapus pencarian"
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .testTag("search_characters_input")
                    )
                }

                if (!uiState.isLoading && uiState.characters.isEmpty()) {
                    if (uiState.searchQuery.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "Tidak ada karakter yang cocok",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Coba kata kunci lain atau buat karakter baru.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        EmptyCharactersStudio(
                            onCreateCharacter = onCreateCharacter,
                            onImportJson = {
                                importLauncher.launch(
                                    arrayOf("application/json", "text/plain", "*/*")
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                } else {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        val columns = if (maxWidth >= 640.dp) 2 else 1
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(columns),
                            contentPadding = PaddingValues(bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(
                                items = uiState.characters,
                                key = { it.character.id }
                            ) { summary ->
                                CharacterCard(
                                    summary = summary,
                                    fallbackCreatorId = uiState.currentUserAccountId,
                                    fallbackCreatorName = uiState.currentUserCreatorLabel,
                                    onClick = { onOpenChat(summary.character.id) },
                                    onOpenCreator = onOpenCreator,
                                    onEdit = { onEditCharacter(summary.character.id) },
                                    onExportFile = {
                                        pendingExportCharacter = summary.character
                                        val safeName = summary.character.name
                                            .lowercase()
                                            .replace(Regex("[^a-z0-9]+"), "_")
                                            .trim('_')
                                            .ifBlank { "karakter" }
                                        exportLauncher.launch("${safeName}.velvet")
                                    },
                                    onShareFile = {
                                        viewModel.shareCharacterJson(summary.character.id)
                                    },
                                    onDelete = {
                                        pendingDeleteCharacter = summary.character
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteCharacter?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteCharacter = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    "Hapus Karakter?",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    "Karakter \"${target.name}\" beserta seluruh riwayat obrolannya akan dihapus permanen dari penyimpanan lokal.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteCharacter(target.id, target.name)
                        pendingDeleteCharacter = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_character_button")
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteCharacter = null }) {
                    Text("Batal")
                }
            }
        )
    }

    // First-Launch Welcome & Optional 18+ Verification Notice
    if (!uiState.isLoading && !uiState.ageVerified18Plus && !ageGateDismissedThisSession && !showAdultVerifyDialog) {
        AlertDialog(
            onDismissRequest = { ageGateDismissedThisSession = true },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = "Selamat Datang di VelvetChat",
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "VelvetChat adalah teman ngobrol, tempat curhat, dan partner roleplay harian untuk menemanimu saat kesepian—mulai dari obrolan santai hingga cerita drama dan aksi fiksi.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Mode Dewasa (18+) bersifat opsional dan tetap terkunci verifikasi usia. Anda bisa langsung mulai menggunakan Mode Aman.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { ageGateDismissedThisSession = true },
                    modifier = Modifier.testTag("dismiss_age_18_button")
                ) {
                    Text("Mulai Mode Aman")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        ageGateDismissedThisSession = true
                        viewModel.clearAdultVerifyError()
                        showAdultVerifyDialog = true
                    },
                    modifier = Modifier.testTag("confirm_age_18_button")
                ) {
                    Text("Verifikasi 18+")
                }
            }
        )
    }

    if (showAdultVerifyDialog) {
        AdultVerificationDialog(
            isAgeVerified18Plus = uiState.ageVerified18Plus,
            hasPermanentAdultAccess = uiState.isVipUnlocked || uiState.isOwnerBypass || uiState.adultModePurchased,
            isOwnerOrVip = uiState.isVipUnlocked || uiState.isOwnerBypass,
            adultModeExpiresAtMillis = uiState.adultModeExpiresAtMillis,
            diamondBalance = uiState.diamondBalance,
            isApiKeyConfigured = uiState.isApiKeyConfigured,
            isCheckingIdPhoto = uiState.isCheckingIdPhoto,
            externalError = uiState.adultVerifyError,
            onVerifyAgeSuccess = { viewModel.confirmAge18Plus() },
            onCheckIdPhotoWithAi = { uri -> viewModel.verifyIdPhotoWithAi(uri) },
            onPurchaseAdultModeWithDiamonds = {
                viewModel.purchaseAndEnableAdultMode {
                    showAdultVerifyDialog = false
                }
            },
            onVerifyOwnerPin = { pin -> viewModel.verifyOwnerPin(pin) },
            onOpenDiamondShop = onOpenDiamondShop,
            onDismiss = {
                viewModel.clearAdultVerifyError()
                showAdultVerifyDialog = false
            }
        )
    }

    // VIP Status Dialog
    if (showVipDialog) {
        AlertDialog(
            onDismissRequest = { showVipDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WorkspacePremium,
                    contentDescription = null,
                    tint = if (uiState.isVipUnlocked) Color(0xFFFBBF24) else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            },
            title = {
                Text(
                    text = if (uiState.isVipUnlocked) {
                        if (uiState.isOwnerBypass) "Status Owner / Developer Permanen" else "Status VIP Aktif"
                    } else {
                        "Keanggotaan VelvetChat VIP"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (uiState.isVipUnlocked) {
                        Surface(
                            color = Color(0x26FBBF24),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0x66FBBF24)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (uiState.isOwnerBypass) {
                                    "Owner / Developer Permanen • Mode Dewasa (18+) Terbuka Tanpa Verifikasi & Diamond Pengujian 999.999 💎"
                                } else {
                                    "Aktif Permanen • Mode 18+ Tanpa Batas & Semua Fitur Terbuka Gratis"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFFDE68A),
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        Text(
                            text = "Pengguna standar sudah dapat menikmati HP Pribadi Karakter, Suara Custom, dan Gacha Kartu secara gratis.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Keuntungan VIP Permanen:\n• Badge Emas VIP Eksklusif\n• Mode Dewasa (18+) tanpa batas\n• Akses penuh semua tema roleplay",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showVipDialog = false }) {
                    Text("Tutup")
                }
            }
        )
    }

    // Secret Developer Verification Dialog (5x tap on VelvetChat title)
    if (showOwnerPinDialog) {
        AlertDialog(
            onDismissRequest = {
                ownerPinInput = ""
                ownerPinError = null
                showOwnerPinDialog = false
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WorkspacePremium,
                    contentDescription = null,
                    tint = Color(0xFFFBBF24),
                    modifier = Modifier.size(30.dp)
                )
            },
            title = {
                Text("Verifikasi Developer", style = MaterialTheme.typography.titleLarge)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Masukkan kredensial verifikasi pengelola untuk mengaktifkan mode akses penuh.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = ownerPinInput,
                        onValueChange = {
                            ownerPinInput = it
                            ownerPinError = null
                        },
                        label = { Text("Kredensial / PIN") },
                        placeholder = { Text("Masukkan kredensial") },
                        singleLine = true,
                        isError = ownerPinError != null,
                        supportingText = ownerPinError?.let { err -> { Text(err) } },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("owner_pin_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val ok = viewModel.verifyOwnerPin(ownerPinInput)
                        if (ok) {
                            ownerPinInput = ""
                            ownerPinError = null
                            showOwnerPinDialog = false
                        } else {
                            ownerPinError = "Kredensial tidak cocok."
                        }
                    },
                    modifier = Modifier.testTag("owner_pin_confirm_button")
                ) {
                    Text("Verifikasi")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        ownerPinInput = ""
                        ownerPinError = null
                        showOwnerPinDialog = false
                    }
                ) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun VipStatusBadgePill(
    isVipUnlocked: Boolean,
    isOwnerBypass: Boolean,
    onClick: () -> Unit
) {
    val bgColor = if (isVipUnlocked) Color(0x33FBBF24) else MaterialTheme.colorScheme.surfaceContainerHigh
    val borderColor = if (isVipUnlocked) Color(0xAAFBbf24) else MaterialTheme.colorScheme.outline
    val contentColor = if (isVipUnlocked) Color(0xFFFDE68A) else MaterialTheme.colorScheme.onSurfaceVariant
    val label = when {
        isVipUnlocked && isOwnerBypass -> "OWNER / DEV"
        isVipUnlocked -> "VIP"
        else -> "FREE"
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.testTag("home_vip_badge_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.WorkspacePremium,
                contentDescription = "Status VIP",
                tint = if (isVipUnlocked) Color(0xFFFBBF24) else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = contentColor
            )
        }
    }
}

@Composable
private fun ApiKeyStatusPill(
    isConfigured: Boolean,
    modelName: String,
    onClick: () -> Unit
) {
    val dotColor = if (isConfigured) {
        MaterialTheme.colorScheme.tertiary
    } else {
        MaterialTheme.colorScheme.error
    }
    val label = if (isConfigured) {
        "AI Pribadi Aktif"
    } else {
        "Atur Kode AI"
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = if (isConfigured) {
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
            }
        ),
        modifier = Modifier.testTag("home_api_status_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun CharacterCard(
    summary: CharacterSummary,
    fallbackCreatorId: String,
    fallbackCreatorName: String,
    onClick: () -> Unit,
    onOpenCreator: (creatorId: String, creatorName: String) -> Unit,
    onEdit: () -> Unit,
    onExportFile: () -> Unit,
    onShareFile: () -> Unit,
    onDelete: () -> Unit
) {
    val character = summary.character
    var menuExpanded by remember { mutableStateOf(false) }
    val accent = remember(character.accentColorHex) { Color(character.accentColorHex) }
    val timeText = remember(summary.lastActivityAt) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(summary.lastActivityAt))
    }
    val resolvedCreatorId = character.creatorId.ifBlank { fallbackCreatorId }
    val resolvedCreatorName = character.creatorName
        .ifBlank { fallbackCreatorName }
        .ifBlank { resolvedCreatorId }
        .removePrefix("@")
        .ifBlank { "kreator" }

    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("character_card_${character.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 14.dp, bottom = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CharacterAvatar(
                name = character.name,
                avatarPath = character.avatarPath,
                accentColorHex = character.accentColorHex,
                size = 56.dp
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = character.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                val preview = summary.lastMessage?.takeIf { it.isNotBlank() }
                    ?: character.systemPrompt.takeIf { it.isNotBlank() }
                    ?: "Ketuk untuk mulai mengobrol…"

                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accent.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChatBubbleOutline,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${summary.messageCount} pesan",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = "Lv.${character.level}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }

                    if (character.systemPrompt.isNotBlank()) {
                        Text(
                            text = character.systemPrompt.lineSequence().firstOrNull().orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Surface(
                    onClick = { onOpenCreator(resolvedCreatorId, resolvedCreatorName) },
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.testTag("character_creator_link_${character.id}")
                ) {
                    Text(
                        text = "Dibuat oleh: @$resolvedCreatorName",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("character_menu_${character.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Menu opsi ${character.name}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    DropdownMenuItem(
                        text = { Text("Edit Profil") },
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Ekspor ke File (.velvet)") },
                        leadingIcon = { Icon(Icons.Rounded.FileUpload, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onExportFile()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Bagikan Karakter (.velvet)") },
                        leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onShareFile()
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                "Hapus Karakter",
                                color = MaterialTheme.colorScheme.error
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyCharactersStudio(
    onCreateCharacter: () -> Unit,
    onImportJson: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(24.dp))
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline,
                    shape = RoundedCornerShape(24.dp)
                )
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_characters),
                contentDescription = "Ilustrasi studio karakter AI",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Teman Ngobrol & Curhat di Saat Sepi",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Bangun teman AI yang hangat dan responsif untuk menemanimu lewat obrolan harian, curhat, cerita drama, hingga petualangan aksi fiksi. Semua tersimpan aman secara offline di perangkat.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 420.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.widthIn(max = 420.dp)
        ) {
            Button(
                onClick = onCreateCharacter,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("empty_create_character_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Buat Karakter")
            }

            OutlinedButton(
                onClick = onImportJson,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("empty_import_json_button")
            ) {
                Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Impor (.velvet)")
            }
        }
    }
}
