package com.example.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.preferences.DiamondEconomy
import com.example.data.repository.CharacterSummary
import com.example.ui.components.AdultVerificationDialog
import com.example.ui.components.AiAccessGuideDialog
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfileScreen(
    viewModel: UserProfileViewModel,
    onOpenSettings: () -> Unit,
    onOpenDiamondShop: () -> Unit,
    onOpenChat: (String) -> Unit,
    onCreateCharacter: () -> Unit,
    onEditCharacter: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showDailyMissionsDialog by remember { mutableStateOf(false) }
    var showMyCardsDialog by remember { mutableStateOf(false) }
    var showAdultVerifyDialog by remember { mutableStateOf(false) }
    var showApiKeyGuideDialog by remember { mutableStateOf(false) }
    var showAccountAuthDialog by remember { mutableStateOf(false) }
    var showOwnerPinDialog by remember { mutableStateOf(false) }
    var ownerPinInput by remember { mutableStateOf("") }
    var ownerPinError by remember { mutableStateOf<String?>(null) }

    var logoTapCount by remember { mutableIntStateOf(0) }
    var lastLogoTapMs by remember { mutableLongStateOf(0L) }
    var selectedCharacterTab by remember { mutableIntStateOf(0) } // 0=Semua, 1=Publik, 2=Pribadi

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val publicCharacters = remember(uiState.characters) {
        uiState.characters.filter { it.character.isPublic }
    }
    val privateCharacters = remember(uiState.characters) {
        uiState.characters.filter { !it.character.isPublic }
    }
    val displayedCharacters = remember(uiState.characters, selectedCharacterTab) {
        when (selectedCharacterTab) {
            1 -> uiState.characters.filter { it.character.isPublic }
            2 -> uiState.characters.filter { !it.character.isPublic }
            else -> uiState.characters
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            val now = System.currentTimeMillis()
                            logoTapCount = if (now - lastLogoTapMs <= 3500L) logoTapCount + 1 else 1
                            lastLogoTapMs = now
                            if (logoTapCount >= 5) {
                                logoTapCount = 0
                                ownerPinInput = ""
                                ownerPinError = null
                                showOwnerPinDialog = true
                            }
                        }
                        .testTag("profile_velvet_title_tap")
                ) {
                    Text(
                        text = "VelvetChat",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text(
                            text = "Profil",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("profile_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Buka Pengaturan",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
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
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Header Profil Akun + Sinkronisasi Server & Login
                UserProfileHeaderCard(
                    uiState = uiState,
                    onEditClick = { showEditProfileDialog = true },
                    onCopyId = {
                        clipboardManager.setText(AnnotatedString(uiState.userAccountId))
                        viewModel.notifyMessage("ID akun ${uiState.userAccountId} disalin.")
                    },
                    onOpenAccountAuth = {
                        viewModel.clearAuthError()
                        showAccountAuthDialog = true
                    },
                    onSyncServer = { viewModel.syncAccountNow() },
                    onSignInGoogle = { viewModel.signInWithGoogle(context) },
                    onSignOutGoogle = { viewModel.signOutGoogle(context) }
                )

                // 2. Kotak Saldo Diamond & Tombol Aksi
                DiamondBalanceActionCard(
                    balance = uiState.diamondBalance,
                    claimableCount = uiState.claimableDailyCount,
                    onBuyClick = onOpenDiamondShop,
                    onDailyMissionsClick = { showDailyMissionsDialog = true }
                )

                // 3. Baris Pintasan (Kartu Saya, Mode 18+, API Key)
                ProfileShortcutsRow(
                    cardsCount = uiState.myCardsAndPaps.size,
                    adultModeEnabled = uiState.adultModeEnabled,
                    hasPermanentAdultAccess = uiState.hasPermanentAdultAccess,
                    isAgeVerified18Plus = uiState.ageVerified18Plus,
                    isApiKeyConfigured = uiState.isApiKeyConfigured,
                    onMyCardsClick = { showMyCardsDialog = true },
                    onAdultModeClick = {
                        if (uiState.ageVerified18Plus && uiState.hasPermanentAdultAccess) {
                            viewModel.onAdultModeToggled(!uiState.adultModeEnabled)
                        } else {
                            viewModel.clearAdultVerifyError()
                            showAdultVerifyDialog = true
                        }
                    },
                    onApiKeyClick = { showApiKeyGuideDialog = true }
                )

                // 4. Bagian Karakter Saya (Tab Semua / Publik / Pribadi + Grid 3 Kolom)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Karakter Saya",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        FilledTonalButton(
                            onClick = onCreateCharacter,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("profile_create_character_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Buat", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    SecondaryTabRow(
                        selectedTabIndex = selectedCharacterTab,
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.primary
                    ) {
                        Tab(
                            selected = selectedCharacterTab == 0,
                            onClick = { selectedCharacterTab = 0 },
                            text = {
                                Text(
                                    text = "Semua (${uiState.characters.size})",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("profile_tab_all")
                        )
                        Tab(
                            selected = selectedCharacterTab == 1,
                            onClick = { selectedCharacterTab = 1 },
                            text = {
                                Text(
                                    text = "Publik (${publicCharacters.size})",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("profile_tab_public")
                        )
                        Tab(
                            selected = selectedCharacterTab == 2,
                            onClick = { selectedCharacterTab = 2 },
                            text = {
                                Text(
                                    text = "Pribadi (${privateCharacters.size})",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("profile_tab_private")
                        )
                    }

                    if (displayedCharacters.isEmpty()) {
                        EmptyCharacterTabCard(
                            tabIndex = selectedCharacterTab,
                            onCreateCharacter = onCreateCharacter
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            displayedCharacters.chunked(3).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowItems.forEach { summary ->
                                        ProfileCharacterGridTile(
                                            summary = summary,
                                            onOpenChat = { onOpenChat(summary.character.id) },
                                            onEditCharacter = { onEditCharacter(summary.character.id) },
                                            onToggleVisibility = {
                                                viewModel.toggleCharacterVisibility(
                                                    characterId = summary.character.id,
                                                    makePublic = !summary.character.isPublic
                                                )
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    repeat(3 - rowItems.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    if (showEditProfileDialog) {
        EditUserProfileDialog(
            initialName = uiState.userName,
            initialBio = uiState.userBio,
            initialAvatarPath = uiState.userAvatarPath,
            isSaving = uiState.isSavingProfile,
            onSave = { name, bio, uri, remove ->
                viewModel.saveUserProfile(
                    name = name,
                    bio = bio,
                    newAvatarUri = uri,
                    removeAvatar = remove,
                    onDone = { showEditProfileDialog = false }
                )
            },
            onDismiss = { showEditProfileDialog = false }
        )
    }

    if (showDailyMissionsDialog) {
        DailyMissionsModalDialog(
            uiState = uiState,
            onClaimLogin = viewModel::claimDailyLogin,
            onClaimChat15 = viewModel::claimDailyChat15,
            onClaimExport = viewModel::claimDailyExport,
            onOpenDiamondShop = onOpenDiamondShop,
            onDismiss = { showDailyMissionsDialog = false }
        )
    }

    if (showMyCardsDialog) {
        MyCardsVaultDialog(
            items = uiState.myCardsAndPaps,
            onOpenCharacterChat = onOpenChat,
            onDismiss = { showMyCardsDialog = false }
        )
    }

    if (showAdultVerifyDialog) {
        AdultVerificationDialog(
            isAgeVerified18Plus = uiState.ageVerified18Plus,
            hasPermanentAdultAccess = uiState.hasPermanentAdultAccess,
            isOwnerOrVip = uiState.isOwnerOrVip,
            adultModeExpiresAtMillis = uiState.adultModeExpiresAtMillis,
            diamondBalance = uiState.diamondBalance,
            isApiKeyConfigured = uiState.isApiKeyConfigured,
            isCheckingIdPhoto = uiState.isCheckingIdPhoto,
            externalError = uiState.adultVerifyError,
            onVerifyAgeSuccess = viewModel::confirmAgeVerified18Plus,
            onCheckIdPhotoWithAi = viewModel::verifyIdPhotoWithAi,
            onPurchaseAdultModeWithDiamonds = {
                viewModel.purchaseAndEnableAdultMode {
                    showAdultVerifyDialog = false
                }
            },
            onVerifyOwnerPin = { pin ->
                val ok = viewModel.verifyOwnerPin(pin)
                if (ok) showAdultVerifyDialog = false
                ok
            },
            onOpenDiamondShop = onOpenDiamondShop,
            onDismiss = {
                viewModel.clearAdultVerifyError()
                showAdultVerifyDialog = false
            }
        )
    }

    if (showApiKeyGuideDialog) {
        AiAccessGuideDialog(
            onActivateKey = { key ->
                viewModel.activateApiKeyFromGuide(key)
                showApiKeyGuideDialog = false
            },
            onOpenSettings = onOpenSettings,
            onDismiss = { showApiKeyGuideDialog = false }
        )
    }

    if (showAccountAuthDialog) {
        VelvetAccountAuthDialog(
            isLoading = uiState.isAuthLoading,
            errorMessage = uiState.authErrorMessage,
            onLogin = { identifier, password ->
                viewModel.loginWithPassword(identifier, password) {
                    showAccountAuthDialog = false
                }
            },
            onRegister = { email, username, password, displayName ->
                viewModel.registerWithPassword(email, username, password, displayName) {
                    showAccountAuthDialog = false
                }
            },
            onClearError = viewModel::clearAuthError,
            onDismiss = {
                viewModel.clearAuthError()
                showAccountAuthDialog = false
            }
        )
    }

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
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_owner_pin_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (viewModel.verifyOwnerPin(ownerPinInput)) {
                            ownerPinInput = ""
                            ownerPinError = null
                            showOwnerPinDialog = false
                        } else {
                            ownerPinError = "Kredensial tidak cocok."
                        }
                    },
                    modifier = Modifier.testTag("profile_owner_pin_confirm")
                ) {
                    Text("Verifikasi")
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            ownerPinInput = ""
                            ownerPinError = null
                            showOwnerPinDialog = false
                            showEditProfileDialog = true
                        }
                    ) {
                        Text("Edit Profil")
                    }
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
            }
        )
    }
}

@Composable
private fun UserProfileHeaderCard(
    uiState: UserProfileUiState,
    onEditClick: () -> Unit,
    onCopyId: () -> Unit,
    onOpenAccountAuth: () -> Unit,
    onSyncServer: () -> Unit,
    onSignInGoogle: () -> Unit,
    onSignOutGoogle: () -> Unit
) {
    val context = LocalContext.current
    val avatarFile = uiState.userAvatarPath?.takeIf { File(it).exists() }?.let { File(it) }

    val statusLabel: String
    val statusBg: Color
    val statusFg: Color
    when {
        uiState.isOwnerBypass -> {
            statusLabel = "OWNER / DEV"
            statusBg = Color(0x33FBBF24)
            statusFg = Color(0xFFFDE68A)
        }
        uiState.isVipUnlocked -> {
            statusLabel = "VIP"
            statusBg = Color(0x33FBBF24)
            statusFg = Color(0xFFFDE68A)
        }
        uiState.adultModeEnabled -> {
            statusLabel = "18+ AKTIF"
            statusBg = Color(0x33F472B6)
            statusFg = Color(0xFFFBCFE8)
        }
        else -> {
            statusLabel = "FREE"
            statusBg = MaterialTheme.colorScheme.surfaceContainerHighest
            statusFg = MaterialTheme.colorScheme.onSurfaceVariant
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)
                                )
                            )
                        )
                        .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f), CircleShape)
                        .clickable(onClick = onEditClick),
                    contentAlignment = Alignment.Center
                ) {
                    if (avatarFile != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(avatarFile)
                                .crossfade(true)
                                .build(),
                            contentDescription = "Avatar pengguna",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (!uiState.googlePhotoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(uiState.googlePhotoUrl)
                                .crossfade(true)
                                .build(),
                            contentDescription = "Avatar akun Google",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = "Avatar pengguna default",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = uiState.userName,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (!uiState.accountUsername.isNullOrBlank()) {
                        Text(
                            text = "@${uiState.accountUsername}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = uiState.userLevelTitle,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = statusBg
                        ) {
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = statusFg,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onCopyId)
                            .padding(vertical = 2.dp)
                            .testTag("profile_copy_id_button")
                    ) {
                        Text(
                            text = "ID: ${uiState.userAccountId}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Salin ID akun",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (uiState.isBackendSynced) Icons.Rounded.CloudDone else Icons.Rounded.Email,
                            contentDescription = null,
                            tint = if (uiState.isBackendSynced || uiState.isGoogleSignedIn) Color(0xFF38BDF8) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        val activeIdentity = uiState.accountEmail
                            ?: uiState.googleEmail
                            ?: uiState.accountUsername?.let { "@$it" }
                        Text(
                            text = when {
                                !activeIdentity.isNullOrBlank() -> activeIdentity
                                uiState.isOwnerBypass -> "Akun Terverifikasi (${uiState.userAccountId})"
                                else -> "Mode Tamu Lokal (belum login)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (uiState.isAccountSignedIn || uiState.isOwnerBypass) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("profile_active_email_text")
                        )
                    }
                }

                IconButton(
                    onClick = onEditClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("profile_edit_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit Profil Pengguna",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Text(
                text = uiState.userBio.ifBlank { "Teman ngobrol hangat & cerita roleplay setiap hari." },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            // Akun Server VelvetChat & Login Google (Tanpa Firebase)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (uiState.isOwnerAccount) {
                        Color(0x66FBBF24)
                    } else if (uiState.isBackendSynced || uiState.isGoogleSignedIn) {
                        Color(0x5538BDF8)
                    } else {
                        MaterialTheme.colorScheme.outline
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (uiState.isBackendSynced) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                                    contentDescription = null,
                                    tint = if (uiState.isBackendSynced) Color(0xFF34D399) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = when {
                                        uiState.isBackendSynced && uiState.isGoogleSignedIn -> "Akun Google Tersinkron Supabase"
                                        uiState.isBackendSynced -> "Akun VelvetChat Tersinkron Supabase"
                                        uiState.isOwnerBypass -> "Status VIP Aktif"
                                        else -> "Sinkronisasi Akun & Profil Supabase"
                                    },
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            val identityLine = uiState.accountUsername?.let { "@$it" }
                                ?: uiState.accountEmail
                                ?: uiState.googleEmail
                            Text(
                                text = when {
                                    !identityLine.isNullOrBlank() ->
                                        "$identityLine • ID ${uiState.userAccountId}"
                                    uiState.isOwnerBypass ->
                                        "VIP Penuh • ID ${uiState.userAccountId}"
                                    else ->
                                        "Mode Tamu • ID ${uiState.userAccountId}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (uiState.isAccountSignedIn || uiState.isOwnerBypass) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (uiState.isBackendSynced) {
                                    IconButton(
                                        onClick = onSyncServer,
                                        enabled = !uiState.isSyncingServer,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("profile_sync_server_button")
                                    ) {
                                        if (uiState.isSyncingServer) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Refresh,
                                                contentDescription = "Sinkronkan akun dengan server",
                                                tint = Color(0xFF38BDF8),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = onSignOutGoogle,
                                    enabled = !uiState.isSigningInGoogle,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("google_sign_out_button")
                                ) {
                                    if (uiState.isSigningInGoogle) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                                            contentDescription = "Keluar akun",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Keluar", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = "Saldo Diamond, profil publik (@username), dan karakter buatan Anda tersinkron di Supabase. Riwayat obrolan & ingatan tetap tersimpan aman secara lokal.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (!uiState.isAccountSignedIn && !uiState.isOwnerBypass) {
                        FilledTonalButton(
                            onClick = onOpenAccountAuth,
                            enabled = !uiState.isAuthLoading && !uiState.isSigningInGoogle,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("auth_login_open_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Login,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Masuk / Daftar Akun VelvetChat",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }

                        Button(
                            onClick = onSignInGoogle,
                            enabled = !uiState.isSigningInGoogle && !uiState.isAuthLoading,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color(0xFF1F2937)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("google_sign_in_button")
                        ) {
                            if (uiState.isSigningInGoogle) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color(0xFF1F2937)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Menghubungkan akun Google…",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF4285F4)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "G",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = Color.White
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Masuk dengan Google",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.isOwnerBypass) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0x26FBBF24),
                    border = BorderStroke(1.dp, Color(0x55FBBF24)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "VIP Penuh • 999.999 💎 • Mode 18+ • Memori & Energi Tanpa Batas",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color(0xFFFDE68A),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ProfileStatChip(label = "${uiState.characters.size} Karakter", modifier = Modifier.weight(1f))
                ProfileStatChip(label = "${uiState.totalMessagesCount} Pesan", modifier = Modifier.weight(1f))
                ProfileStatChip(label = "${uiState.myCardsAndPaps.size} Koleksi", modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ProfileStatChip(label: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun DiamondBalanceActionCard(
    balance: Int,
    claimableCount: Int,
    onBuyClick: () -> Unit,
    onDailyMissionsClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF0E1B2E),
        border = BorderStroke(1.dp, Color(0x6638BDF8)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF0F2138), Color(0xFF1A1633))
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color(0x2E38BDF8)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Diamond,
                            contentDescription = "Saldo Diamond",
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Diamond",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFBAE6FD)
                        )
                        Text(
                            text = DiamondEconomy.formatDiamonds(balance),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                }

                Text(
                    text = "Pap • Video • Gacha • HP",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF94A3B8)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onBuyClick,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0284C7),
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("profile_buy_diamonds_button")
                ) {
                    Text("Beli", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }

                FilledTonalButton(
                    onClick = onDailyMissionsClick,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Color(0xFF232946),
                        contentColor = Color(0xFFE0F2FE)
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("profile_daily_missions_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CardGiftcard,
                        contentDescription = null,
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Misi Harian", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    if (claimableCount > 0) {
                        Spacer(modifier = Modifier.width(5.dp))
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFF472B6))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileShortcutsRow(
    cardsCount: Int,
    adultModeEnabled: Boolean,
    hasPermanentAdultAccess: Boolean,
    isAgeVerified18Plus: Boolean,
    isApiKeyConfigured: Boolean,
    onMyCardsClick: () -> Unit,
    onAdultModeClick: () -> Unit,
    onApiKeyClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ShortcutActionTile(
            icon = Icons.Rounded.Style,
            iconTint = Color(0xFFA78BFA),
            title = "Kartu Saya",
            subtitle = "$cardsCount item",
            onClick = onMyCardsClick,
            testTagName = "profile_shortcut_my_cards",
            modifier = Modifier.weight(1f)
        )

        val adultSubtitle = when {
            adultModeEnabled -> "Aktif"
            isAgeVerified18Plus && hasPermanentAdultAccess -> "Siap"
            else -> "Terkunci"
        }
        Surface(
            onClick = onAdultModeClick,
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(
                width = 1.dp,
                color = if (adultModeEnabled) Color(0x88F472B6) else MaterialTheme.colorScheme.outline
            ),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 92.dp)
                .testTag("profile_shortcut_adult_mode")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isAgeVerified18Plus && hasPermanentAdultAccess) {
                            Icons.Rounded.VerifiedUser
                        } else {
                            Icons.Rounded.Lock
                        },
                        contentDescription = "Mode 18+",
                        tint = if (adultModeEnabled) Color(0xFFF472B6) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Switch(
                        checked = adultModeEnabled,
                        onCheckedChange = { onAdultModeClick() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Color(0xFFDB2777)
                        ),
                        modifier = Modifier
                            .scale(0.7f)
                            .height(24.dp)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Mode 18+",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = adultSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (adultModeEnabled) Color(0xFFF472B6) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }

        ShortcutActionTile(
            icon = Icons.Rounded.Key,
            iconTint = if (isApiKeyConfigured) Color(0xFF34D399) else Color(0xFFFBBF24),
            title = "API Key",
            subtitle = if (isApiKeyConfigured) "Aktif" else "Atur",
            subtitleColor = if (isApiKeyConfigured) Color(0xFF34D399) else Color(0xFFFBBF24),
            onClick = onApiKeyClick,
            testTagName = "profile_shortcut_api_key",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ShortcutActionTile(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: () -> Unit,
    testTagName: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .heightIn(min = 92.dp)
            .testTag(testTagName)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = subtitleColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ProfileCharacterGridTile(
    summary: CharacterSummary,
    onOpenChat: () -> Unit,
    onEditCharacter: () -> Unit,
    onToggleVisibility: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val character = summary.character
    val portraitPath = character.avatarPath?.takeIf { File(it).exists() }
        ?: character.wallpaperPath?.takeIf { File(it).exists() }
    val accent = Color(character.accentColorHex)

    Surface(
        onClick = onOpenChat,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .aspectRatio(3f / 4.2f)
            .testTag("profile_char_tile_${character.id}")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (portraitPath != null) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(File(portraitPath))
                        .crossfade(true)
                        .build(),
                    contentDescription = character.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(accent.copy(alpha = 0.42f), Color(0xFF0F172A))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = character.name.take(1).uppercase(),
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }

            // Dark scrim for legibility
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0x55060911),
                                Color.Transparent,
                                Color(0xD9060911)
                            )
                        )
                    )
            )

            // Top-left visibility toggle pill (Publik / Pribadi)
            Surface(
                onClick = onToggleVisibility,
                shape = RoundedCornerShape(50),
                color = if (character.isPublic) Color(0xCC0284C7) else Color(0xCC1E293B),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (character.isPublic) Color(0xFF7DD3FC) else Color(0x8864748B)
                ),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .testTag("profile_char_visibility_${character.id}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (character.isPublic) Icons.Rounded.Public else Icons.Rounded.Lock,
                        contentDescription = if (character.isPublic) "Publik" else "Pribadi",
                        tint = Color.White,
                        modifier = Modifier.size(10.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = if (character.isPublic) "Publik" else "Pribadi",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }

            // Top-right quick edit icon
            Surface(
                onClick = onEditCharacter,
                shape = CircleShape,
                color = Color(0xAA090D16),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(24.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit ${character.name}",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            // Bottom info: Character name, Lv, message count
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = character.name,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Lv.${character.level}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFBAE6FD)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.ChatBubbleOutline,
                            contentDescription = null,
                            tint = Color(0xFFCBD5E1),
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "${summary.messageCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFCBD5E1)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyCharacterTabCard(
    tabIndex: Int,
    onCreateCharacter: () -> Unit
) {
    val message = when (tabIndex) {
        1 -> "Belum ada karakter berstatus Publik. Ketuk label \"Pribadi\" pada kartu karakter untuk mengubahnya ke Publik."
        2 -> "Belum ada karakter berstatus Pribadi."
        else -> "Belum ada karakter buatanmu. Buat karakter AI pertamamu untuk menemani obrolan!"
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (tabIndex == 0) {
                FilledTonalButton(onClick = onCreateCharacter) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Buat Karakter")
                }
            }
        }
    }
}
