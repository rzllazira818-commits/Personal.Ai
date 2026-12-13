package com.example.ui.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.preferences.DiamondEconomy
import java.io.File

@Composable
fun EditUserProfileDialog(
    initialName: String,
    initialBio: String,
    initialAvatarPath: String?,
    isSaving: Boolean,
    onSave: (name: String, bio: String, pickedAvatarUri: Uri?, removeAvatar: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var nameInput by remember(initialName) { mutableStateOf(initialName) }
    var bioInput by remember(initialBio) { mutableStateOf(initialBio) }
    var pickedAvatarUri by remember { mutableStateOf<Uri?>(null) }
    var removeAvatar by remember { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedAvatarUri = uri
            removeAvatar = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text("Edit Profil Pengguna", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .clickable {
                            avatarPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val existingFile = initialAvatarPath?.takeIf { !removeAvatar && File(it).exists() }?.let { File(it) }
                    when {
                        pickedAvatarUri != null -> {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(pickedAvatarUri)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "Pratinjau foto profil",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        existingFile != null -> {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(existingFile)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "Foto profil pengguna",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = "Avatar default",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = {
                            avatarPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("edit_user_pick_avatar_button")
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pilih Foto")
                    }
                    if (!removeAvatar && (pickedAvatarUri != null || !initialAvatarPath.isNullOrBlank())) {
                        OutlinedButton(
                            onClick = {
                                pickedAvatarUri = null
                                removeAvatar = true
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Hapus")
                        }
                    }
                }

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it.take(32) },
                    label = { Text("Nama Pengguna") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_user_name_input")
                )

                OutlinedTextField(
                    value = bioInput,
                    onValueChange = { bioInput = it.take(140) },
                    label = { Text("Bio Singkat") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_user_bio_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(nameInput, bioInput, pickedAvatarUri, removeAvatar) },
                enabled = !isSaving,
                modifier = Modifier.testTag("save_user_profile_button")
            ) {
                Text(if (isSaving) "Menyimpan…" else "Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@Composable
fun DailyMissionsModalDialog(
    uiState: UserProfileUiState,
    onClaimLogin: () -> Unit,
    onClaimChat15: () -> Unit,
    onClaimExport: () -> Unit,
    onOpenDiamondShop: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = {
            Icon(
                imageVector = Icons.Rounded.CardGiftcard,
                contentDescription = null,
                tint = Color(0xFF38BDF8),
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text("Misi Harian Gratis", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Kumpulkan hingga 4 Diamond gratis setiap hari. Saldo kamu saat ini: ${DiamondEconomy.formatDiamonds(uiState.diamondBalance)} 💎.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                ProfileMissionCardRow(
                    title = "Login Harian",
                    subtitle = "Buka aplikasi VelvetChat hari ini",
                    reward = DiamondEconomy.REWARD_DAILY_LOGIN,
                    isReady = !uiState.dailyLoginClaimed,
                    isClaimed = uiState.dailyLoginClaimed,
                    onClaim = onClaimLogin,
                    testTagName = "profile_claim_login_mission"
                )

                val chatTarget = DiamondEconomy.DAILY_CHAT_TARGET
                ProfileMissionCardRow(
                    title = "Kirim 15 Pesan Chat",
                    subtitle = "${uiState.dailyChatCount.coerceAtMost(chatTarget)}/$chatTarget pesan hari ini",
                    progress = uiState.dailyChatCount.toFloat() / chatTarget.toFloat(),
                    reward = DiamondEconomy.REWARD_DAILY_CHAT_15,
                    isReady = uiState.dailyChatCount >= chatTarget && !uiState.dailyChatClaimed,
                    isClaimed = uiState.dailyChatClaimed,
                    onClaim = onClaimChat15,
                    testTagName = "profile_claim_chat_mission"
                )

                ProfileMissionCardRow(
                    title = "Export / Bagikan 1 Karakter",
                    subtitle = if (uiState.dailyExportDone) "File .velvet sudah diekspor hari ini" else "Ekspor atau bagikan file .velvet",
                    reward = DiamondEconomy.REWARD_DAILY_EXPORT,
                    isReady = uiState.dailyExportDone && !uiState.dailyExportClaimed,
                    isClaimed = uiState.dailyExportClaimed,
                    onClaim = onClaimExport,
                    testTagName = "profile_claim_export_mission"
                )
            }
        },
        confirmButton = {
            FilledTonalButton(
                onClick = {
                    onDismiss()
                    onOpenDiamondShop()
                }
            ) {
                Icon(Icons.Rounded.Diamond, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Toko Diamond")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )
}

@Composable
private fun ProfileMissionCardRow(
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
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = if (isReady && !isClaimed) Color(0x8838BDF8) else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    subtitle,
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
                            .height(5.dp)
                            .clip(CircleShape)
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Button(
                onClick = onClaim,
                enabled = isReady && !isClaimed,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF0284C7),
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.testTag(testTagName)
            ) {
                if (isClaimed) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Klaim", style = MaterialTheme.typography.labelSmall)
                } else {
                    Text("+$reward 💎", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun MyCardsVaultDialog(
    items: List<MyCollectionMediaItem>,
    onOpenCharacterChat: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var filterTab by remember { mutableIntStateOf(0) } // 0=Semua, 1=Gacha, 2=Pap
    var zoomedItem by remember { mutableStateOf<MyCollectionMediaItem?>(null) }

    val filtered = remember(items, filterTab) {
        when (filterTab) {
            1 -> items.filter { !it.isPap }
            2 -> items.filter { it.isPap }
            else -> items
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Style,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text("Kartu & Pap Saya (${items.size})", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Semua", "Gacha", "Pap Selfie").forEachIndexed { idx, label ->
                        FilterChip(
                            selected = filterTab == idx,
                            onClick = { filterTab = idx },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                if (filtered.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(30.dp)
                            )
                            Text(
                                text = "Belum ada koleksi kartu atau Pap.",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Tarik Gacha (30 💎) atau Minta Pap (50 💎) saat mengobrol dengan karakter untuk mengisinya.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        filtered.chunked(3).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { media ->
                                    val badgeColor = when (media.badge) {
                                        "SSR" -> Color(0xFFF472B6)
                                        "SR" -> Color(0xFFA78BFA)
                                        "PAP" -> Color(0xFF34D399)
                                        else -> Color(0xFF38BDF8)
                                    }
                                    Surface(
                                        onClick = { zoomedItem = media },
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.55f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(3f / 4f)
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize()) {
                                            val file = File(media.imagePath)
                                            if (file.exists()) {
                                                AsyncImage(
                                                    model = ImageRequest.Builder(context)
                                                        .data(file)
                                                        .crossfade(true)
                                                        .build(),
                                                    contentDescription = media.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        Brush.verticalGradient(
                                                            listOf(Color.Transparent, Color(0xCC090D16))
                                                        )
                                                    )
                                            )
                                            Surface(
                                                color = badgeColor,
                                                shape = RoundedCornerShape(6.dp),
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(5.dp)
                                            ) {
                                                Text(
                                                    text = media.badge,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = Color(0xFF090D16),
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                            Text(
                                                text = media.characterName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(6.dp)
                                            )
                                        }
                                    }
                                }
                                repeat(3 - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )

    zoomedItem?.let { item ->
        Dialog(
            onDismissRequest = { zoomedItem = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xEE050811))
                    .clickable { zoomedItem = null }
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(File(item.imagePath))
                            .crossfade(true)
                            .build(),
                        contentDescription = item.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(18.dp))
                    )
                    Text(
                        text = "${item.characterName} • ${item.badge}",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                zoomedItem = null
                                onDismiss()
                                onOpenCharacterChat(item.characterId)
                            }
                        ) {
                            Text("Buka Obrolan")
                        }
                        IconButton(
                            onClick = { zoomedItem = null },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x44FFFFFF))
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VelvetAccountAuthDialog(
    isLoading: Boolean,
    errorMessage: String?,
    onLogin: (identifier: String, password: String) -> Unit,
    onRegister: (email: String, username: String, password: String, displayName: String) -> Unit,
    onClearError: () -> Unit,
    onDismiss: () -> Unit
) {
    var isRegisterMode by remember { mutableStateOf(false) }
    var identifierInput by remember { mutableStateOf("") }
    var emailInput by remember { mutableStateOf("") }
    var usernameInput by remember { mutableStateOf("") }
    var displayNameInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = if (isRegisterMode) "Daftar Akun VelvetChat" else "Masuk Akun VelvetChat",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Masuk atau daftar dengan Email & Kata Sandi melalui Supabase Auth. Hanya ID akun, @username, dan nama tampilan yang disimpan ke profil publik—email dan kata sandi tidak pernah dipublikasikan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !isRegisterMode,
                        onClick = {
                            isRegisterMode = false
                            onClearError()
                        },
                        label = { Text("Masuk") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("auth_mode_login_chip")
                    )
                    FilterChip(
                        selected = isRegisterMode,
                        onClick = {
                            isRegisterMode = true
                            onClearError()
                        },
                        label = { Text("Daftar Baru") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("auth_mode_register_chip")
                    )
                }

                if (!isRegisterMode) {
                    OutlinedTextField(
                        value = identifierInput,
                        onValueChange = {
                            identifierInput = it
                            onClearError()
                        },
                        label = { Text("Email") },
                        placeholder = { Text("email@contoh.com") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_identifier_input")
                    )
                } else {
                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = {
                            emailInput = it
                            onClearError()
                        },
                        label = { Text("Email (wajib)") },
                        placeholder = { Text("email@contoh.com") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_register_email_input")
                    )
                    OutlinedTextField(
                        value = usernameInput,
                        onValueChange = { raw ->
                            usernameInput = raw.replace(" ", "").take(30)
                            onClearError()
                        },
                        label = { Text("Username (wajib, unik, tanpa spasi)") },
                        placeholder = { Text("mis. luna_velvet") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_register_username_input")
                    )
                    OutlinedTextField(
                        value = displayNameInput,
                        onValueChange = {
                            displayNameInput = it.take(36)
                            onClearError()
                        },
                        label = { Text("Nama Tampilan") },
                        placeholder = { Text("mis. Luna Velvet") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_register_displayname_input")
                    )
                }

                OutlinedTextField(
                    value = passwordInput,
                    onValueChange = {
                        passwordInput = it
                        onClearError()
                    },
                    label = { Text("Kata Sandi") },
                    placeholder = { Text(if (isRegisterMode) "Minimal 6 karakter" else "Masukkan kata sandi") },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (passwordVisible) "Sembunyikan sandi" else "Tampilkan sandi"
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_password_input")
                )

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isRegisterMode) {
                        onRegister(emailInput, usernameInput, passwordInput, displayNameInput)
                    } else {
                        onLogin(identifierInput, passwordInput)
                    }
                },
                enabled = !isLoading,
                modifier = Modifier.testTag("auth_submit_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(if (isRegisterMode) "Daftar & Masuk" else "Masuk")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isLoading
            ) {
                Text("Batal")
            }
        }
    )
}

