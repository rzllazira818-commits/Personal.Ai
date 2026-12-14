package com.example.ui.chat

import android.app.Activity
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.delay
import com.example.data.local.AffinityTier
import com.example.data.local.CharacterEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.GachaCardEntity
import com.example.data.preferences.DiamondEconomy
import com.example.data.preferences.ReplyStyle
import com.example.ui.components.AiAccessGuideDialog
import com.example.ui.components.CharacterAvatar
import com.example.ui.components.DiamondBalancePill
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    onNavigateBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenPhone: (String) -> Unit,
    onOpenMemory: (String) -> Unit,
    onEditCharacter: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDiamondShop: () -> Unit,
    onShareJsonUri: (android.net.Uri, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    var menuExpanded by remember { mutableStateOf(false) }
    var previewImagePath by remember { mutableStateOf<String?>(null) }
    var previewVideoPath by remember { mutableStateOf<String?>(null) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val context = LocalContext.current
    val voiceManager = remember(context) { VoiceTtsManager(context) }
    val speakingMessageId by voiceManager.speakingMessageId.collectAsStateWithLifecycle()

    DisposableEffect(voiceManager) {
        onDispose {
            voiceManager.release()
        }
    }

    DisposableEffect(viewModel) {
        viewModel.setScreenActive(true)
        onDispose {
            viewModel.setScreenActive(false)
        }
    }

    LaunchedEffect(uiState.energyCooldownUntilMillis, uiState.showEnergyCooldownModal) {
        while (uiState.energyCooldownUntilMillis > System.currentTimeMillis() || uiState.showEnergyCooldownModal) {
            nowMillis = System.currentTimeMillis()
            if (uiState.showEnergyCooldownModal &&
                uiState.energyCooldownUntilMillis in 1L..nowMillis
            ) {
                viewModel.dismissEnergyCooldownModal()
            }
            delay(1000L)
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportToUri(uri)
        }
    }

    val wallpaperPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.pickWallpaperFromGallery(uri)
        }
    }

    val chatPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.attachImageFromUri(uri)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ChatEvent.ShowSnackbar -> snackbarHostState.showSnackbar(event.message)
                is ChatEvent.LaunchShareJson -> onShareJsonUri(event.uri, event.characterName)
                is ChatEvent.NavigateToPhone -> onOpenPhone(event.characterId)
                is ChatEvent.SpeakAutoReply -> voiceManager.speakDialogue(
                    messageId = event.messageId,
                    rawContent = event.content,
                    pitch = event.pitch,
                    speed = event.speed
                )
            }
        }
    }

    val totalItems = uiState.messages.size + if (uiState.isTyping) 1 else 0
    LaunchedEffect(totalItems) {
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    val character = uiState.character
    val accentColor = remember(character?.accentColorHex) {
        Color(character?.accentColorHex ?: 0xFF38BDF8L)
    }
    val wallpaperFile = remember(character?.wallpaperPath, character?.avatarPath) {
        val candidate = character?.wallpaperPath ?: character?.avatarPath
        candidate?.takeIf { it.isNotBlank() && File(it).exists() }?.let { File(it) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Crisp full-bleed character wallpaper (no blur) + subtle dark gradient scrim for readability
        if (wallpaperFile != null) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(wallpaperFile)
                    .crossfade(true)
                    .build(),
                contentDescription = "Wallpaper ruang obrolan",
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.High,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xA6070B13),
                                Color(0x94070B13),
                                Color(0xBF070B13)
                            )
                        )
                    )
            )
        }

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = character != null) {
                                    character?.let { onOpenProfile(it.id) }
                                }
                                .padding(vertical = 4.dp, horizontal = 4.dp)
                                .testTag("chat_header_profile_button")
                        ) {
                            if (character != null) {
                                CharacterAvatar(
                                    name = character.name,
                                    avatarPath = character.avatarPath,
                                    accentColorHex = character.accentColorHex,
                                    size = 40.dp
                                )
                            }
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = character?.name ?: "Memuat…",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subtitleText = when {
                                    uiState.isTyping -> "Sedang mengetik…"
                                    character != null -> {
                                        val tier = AffinityTier.forLevel(character.level)
                                        "Lv.${character.level} ${tier.displayName} • ${uiState.modelName}"
                                    }
                                    else -> uiState.modelName
                                }
                                Text(
                                    text = subtitleText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (uiState.isTyping) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        Color(0xFFCBD5E1)
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.testTag("chat_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Kembali ke daftar karakter",
                                tint = Color.White
                            )
                        }
                    },
                    actions = {
                        if (character != null) {
                            IconButton(
                                onClick = { onOpenMemory(character.id) },
                                modifier = Modifier.testTag("chat_open_memory_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Psychology,
                                    contentDescription = "Buka memori ${character.name}",
                                    tint = Color.White
                                )
                            }

                            IconButton(
                                onClick = viewModel::requestOpenCharacterPhone,
                                modifier = Modifier.testTag("open_character_phone_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Smartphone,
                                    contentDescription = "Buka HP pribadi ${character.name}",
                                    tint = Color.White
                                )
                            }
                        }

                        IconButton(
                            onClick = viewModel::toggleAutoVoice,
                            modifier = Modifier.testTag("chat_auto_voice_toggle")
                        ) {
                            Icon(
                                imageVector = if (uiState.autoVoiceEnabled) {
                                    Icons.AutoMirrored.Rounded.VolumeUp
                                } else {
                                    Icons.AutoMirrored.Rounded.VolumeOff
                                },
                                contentDescription = if (uiState.autoVoiceEnabled) {
                                    "Matikan Auto-Voice"
                                } else {
                                    "Aktifkan Auto-Voice"
                                },
                                tint = if (uiState.autoVoiceEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color(0xFF94A3B8)
                                }
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier.testTag("chat_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Menu obrolan",
                                    tint = Color.White
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                if (character != null) {
                                    DropdownMenuItem(
                                        text = { Text("Memori Karakter") },
                                        leadingIcon = { Icon(Icons.Rounded.Psychology, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            onOpenMemory(character.id)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Profil & Kedekatan") },
                                        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            onOpenProfile(character.id)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Ganti Wallpaper") },
                                        leadingIcon = { Icon(Icons.Rounded.Wallpaper, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            viewModel.openWallpaperSheet()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text("Auto-Voice")
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Switch(
                                                    checked = uiState.autoVoiceEnabled,
                                                    onCheckedChange = null
                                                )
                                            }
                                        },
                                        leadingIcon = {
                                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null)
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            viewModel.toggleAutoVoice()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text("Pesan Lanjutan Otomatis")
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Switch(
                                                    checked = uiState.proactiveFollowUpEnabled,
                                                    onCheckedChange = null
                                                )
                                            }
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            viewModel.toggleProactiveFollowUp()
                                        },
                                        modifier = Modifier.testTag("chat_proactive_toggle")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Edit Karakter") },
                                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            onEditCharacter(character.id)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Ekspor ke File (.velvet)") },
                                        leadingIcon = { Icon(Icons.Rounded.FileUpload, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            val safeName = character.name
                                                .lowercase()
                                                .replace(Regex("[^a-z0-9]+"), "_")
                                                .trim('_')
                                                .ifBlank { "karakter" }
                                            exportLauncher.launch("${safeName}.velvet")
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Bagikan Karakter (.velvet)") },
                                        leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            viewModel.shareCharacterJson()
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Reset Obrolan") },
                                    leadingIcon = { Icon(Icons.Rounded.RestartAlt, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        viewModel.resetConversation()
                                    }
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color(0x99080C16)
                    )
                )
            },
            bottomBar = {
                ChatComposerBar(
                    inputText = uiState.inputText,
                    pendingImagePath = uiState.pendingImagePath,
                    characterName = character?.name ?: "karakter",
                    isTyping = uiState.isTyping,
                    onInputChange = viewModel::onInputChange,
                    onAttachPhoto = {
                        chatPhotoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onRemovePendingImage = viewModel::removePendingImage,
                    onSend = viewModel::sendMessage
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Reply style quick strip + missing key alert
                AnimatedVisibility(visible = !uiState.isApiKeyConfigured) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.9f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Key,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Kode Akses AI Pribadi belum aktif.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            TextButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.testTag("chat_open_settings_button")
                            ) {
                                Text(
                                    text = "Aktifkan",
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }

                // Compact Quick Action Strip: Diamond pill, Energy badge, Pap/Video requests, and Reply Style chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DiamondBalancePill(
                        balance = uiState.diamondBalance,
                        claimableCount = uiState.claimableDailyCount,
                        onClick = onOpenDiamondShop,
                        testTagName = "chat_diamond_pill"
                    )

                    if (uiState.virtualClockLabel.isNotBlank() && character != null) {
                        AssistChip(
                            onClick = viewModel::requestOpenCharacterPhone,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = "Jam virtual HP karakter",
                                    tint = if (uiState.isLeftAlone) Color(0xFFFDE047) else Color(0xFF38BDF8),
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = if (uiState.isLeftAlone) {
                                        "${uiState.virtualClockLabel} • Sendiri"
                                    } else {
                                        uiState.virtualClockLabel
                                    },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = Color(0x99101726),
                                labelColor = if (uiState.isLeftAlone) Color(0xFFFEF08A) else Color(0xFFBAE6FD)
                            ),
                            border = AssistChipDefaults.assistChipBorder(
                                enabled = true,
                                borderColor = if (uiState.isLeftAlone) Color(0x88FBBF24) else Color(0x6638BDF8)
                            ),
                            modifier = Modifier.testTag("chat_virtual_clock_chip")
                        )
                    }

                    if (uiState.pendingWorkShiftsCount > 0 && character != null) {
                        AssistChip(
                            onClick = viewModel::returnFromWorkAndGreet,
                            enabled = !uiState.isTyping,
                            label = {
                                Text(
                                    text = "🏠 Pulang Kerja (${uiState.pendingWorkShiftsCount}x)",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = Color(0x991E1B4B),
                                labelColor = Color(0xFFDDD6FE)
                            ),
                            border = AssistChipDefaults.assistChipBorder(
                                enabled = !uiState.isTyping,
                                borderColor = Color(0x88A78BFA)
                            ),
                            modifier = Modifier.testTag("chat_return_from_work_chip")
                        )
                    }

                    val isCooldownActive = !uiState.isOwnerAccount &&
                        uiState.sessionEnergyRemaining <= 0 &&
                        uiState.energyCooldownUntilMillis > nowMillis
                    val energyChipLabel = when {
                        uiState.isOwnerAccount -> "∞ VIP"
                        isCooldownActive -> "⏳ ${formatCountdownMmSs(uiState.energyCooldownUntilMillis - nowMillis)}"
                        else -> "${uiState.sessionEnergyRemaining}/${DiamondEconomy.MAX_SESSION_ENERGY}"
                    }
                    AssistChip(
                        onClick = {
                            if (isCooldownActive || uiState.sessionEnergyRemaining <= 0 || (!uiState.isOwnerAccount && uiState.sessionEnergyRemaining <= 3)) {
                                viewModel.openEnergyCooldownModal()
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isCooldownActive) Icons.Rounded.HourglassTop else Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = when {
                                    uiState.isOwnerAccount -> Color(0xFFFBBF24)
                                    isCooldownActive -> Color(0xFFF472B6)
                                    else -> Color(0xFF34D399)
                                },
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(
                                text = energyChipLabel,
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = Color(0x99101726),
                            labelColor = if (isCooldownActive) Color(0xFFFBCFE8) else Color(0xFFE2E8F0)
                        ),
                        border = AssistChipDefaults.assistChipBorder(
                            enabled = true,
                            borderColor = if (isCooldownActive) Color(0x88F472B6) else Color.White.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier.testTag("chat_energy_chip")
                    )

                    AssistChip(
                        onClick = { viewModel.openMediaRequestDialog(MediaRequestType.PAP) },
                        enabled = !uiState.isTyping,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = null,
                                tint = Color(0xFFF472B6),
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(
                                text = "Minta Pap (${DiamondEconomy.COST_REQUEST_PAP}💎)",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = Color(0x9917132B),
                            labelColor = Color(0xFFFCE7F3)
                        ),
                        border = AssistChipDefaults.assistChipBorder(
                            enabled = !uiState.isTyping,
                            borderColor = Color(0x66F472B6)
                        ),
                        modifier = Modifier.testTag("chat_request_pap_chip")
                    )

                    AssistChip(
                        onClick = { viewModel.openMediaRequestDialog(MediaRequestType.VIDEO) },
                        enabled = !uiState.isTyping,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Videocam,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(
                                text = "Video (${DiamondEconomy.COST_CREATE_VIDEO}💎)",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = Color(0x990D1E2E),
                            labelColor = Color(0xFFE0F2FE)
                        ),
                        border = AssistChipDefaults.assistChipBorder(
                            enabled = !uiState.isTyping,
                            borderColor = Color(0x6638BDF8)
                        ),
                        modifier = Modifier.testTag("chat_request_video_chip")
                    )

                    ReplyStyle.entries.forEach { styleOption ->
                        val selected = uiState.replyStyle == styleOption
                        val shortLabel = when (styleOption) {
                            ReplyStyle.SHORT -> "Singkat"
                            ReplyStyle.MEDIUM -> "Sedang"
                            ReplyStyle.LONG -> "Roleplay"
                        }
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.setReplyStyle(styleOption) },
                            label = {
                                Text(
                                    text = shortLabel,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color(0x88101726),
                                labelColor = Color(0xFFCBD5E1),
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = Color.White.copy(alpha = 0.16f),
                                selectedBorderColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("chat_reply_style_${styleOption.name.lowercase()}")
                        )
                    }

                    AssistChip(
                        onClick = onOpenSettings,
                        leadingIcon = {
                            Icon(
                                imageVector = if (uiState.adultModeEnabled) {
                                    Icons.Rounded.Favorite
                                } else {
                                    Icons.Rounded.VerifiedUser
                                },
                                contentDescription = null,
                                tint = if (uiState.adultModeEnabled) Color(0xFFF472B6) else Color(0xFF38BDF8),
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (uiState.adultModeEnabled) "18+ Romansa" else "Standar",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = if (uiState.adultModeEnabled) Color(0x992A1228) else Color(0x99101726),
                            labelColor = if (uiState.adultModeEnabled) Color(0xFFFBCFE8) else Color(0xFFBAE6FD)
                        ),
                        border = AssistChipDefaults.assistChipBorder(
                            enabled = true,
                            borderColor = if (uiState.adultModeEnabled) Color(0x88F472B6) else Color(0x5538BDF8)
                        ),
                        modifier = Modifier.testTag("chat_maturity_mode_chip")
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.TopCenter
                ) {
                    if (uiState.messages.isEmpty() && !uiState.isTyping) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                color = Color(0x99101726),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
                            ) {
                                Text(
                                    text = "Mulai percakapan dengan ${character?.name ?: "karakter ini"}.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFE2E8F0),
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(
                                horizontal = 14.dp,
                                vertical = 12.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .widthIn(max = 760.dp)
                                .fillMaxSize()
                        ) {
                            itemsIndexed(
                                items = uiState.messages,
                                key = { _, msg -> msg.id }
                            ) { index, message ->
                                val isLast = index == uiState.messages.lastIndex
                                ChatMessageBubble(
                                    message = message,
                                    characterName = character?.name ?: "AI",
                                    avatarPath = character?.avatarPath,
                                    accentColorHex = character?.accentColorHex ?: 0xFF38BDF8L,
                                    accentColor = accentColor,
                                    isSpeakingThis = speakingMessageId == message.id,
                                    onToggleSpeak = {
                                        voiceManager.toggleSpeak(
                                            messageId = message.id,
                                            rawContent = message.content,
                                            pitch = character?.voicePitch ?: 1.0f,
                                            speed = character?.voiceSpeed ?: 1.0f
                                        )
                                    },
                                    onImageClick = { path -> previewImagePath = path },
                                    onVideoClick = { path -> previewVideoPath = path },
                                    showLastMessageActions = isLast && !uiState.isTyping,
                                    onContinueLastMessage = viewModel::continueLastNarrative,
                                    onRegenerateLastMessage = viewModel::regenerateLastCharacterReply,
                                    onEditLastMessage = viewModel::requestEditLastMessage,
                                    onDeleteLastMessage = viewModel::requestDeleteLastMessage
                                )
                            }

                            if (uiState.isTyping) {
                                item(key = "typing_indicator") {
                                    TypingIndicatorBubble(
                                        characterName = character?.name ?: "AI",
                                        avatarPath = character?.avatarPath,
                                        accentColorHex = character?.accentColorHex ?: 0xFF38BDF8L,
                                        statusLabel = uiState.generatingMediaLabel ?: "Sedang mengetik…"
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = uiState.errorMessage != null) {
                    uiState.errorMessage?.let { err ->
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.92f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(
                                        onClick = viewModel::retryLastTurn,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            "Coba Lagi",
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                    TextButton(
                                        onClick = onOpenSettings,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            "Pengaturan",
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                    Spacer(modifier = Modifier.weight(1f))
                                    TextButton(
                                        onClick = viewModel::dismissError,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            "Tutup",
                                            color = MaterialTheme.colorScheme.onErrorContainer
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

    // Wallpaper Picker Bottom Sheet
    if (uiState.showWallpaperSheet && character != null) {
        WallpaperPickerBottomSheet(
            character = character,
            gachaCards = uiState.gachaCards,
            onSelectPath = viewModel::setWallpaperPath,
            onUploadFromGallery = {
                wallpaperPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onDismiss = viewModel::dismissWallpaperSheet
        )
    }

    // Edit Last Message Dialog
    uiState.editingMessage?.let { editing ->
        var draftText by remember(editing.id) { mutableStateOf(editing.content) }
        AlertDialog(
            onDismissRequest = viewModel::dismissEditDialog,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = "Edit Pesan Terakhir",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { draftText = it },
                    minLines = 3,
                    maxLines = 8,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_last_message_input")
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (editing.role == "user") {
                        TextButton(
                            onClick = {
                                viewModel.confirmEditLastMessage(draftText, regenerateReply = true)
                            },
                            enabled = draftText.trim().isNotEmpty(),
                            modifier = Modifier.testTag("save_and_regenerate_button")
                        ) {
                            Text("Simpan & Kirim Ulang")
                        }
                    }
                    Button(
                        onClick = {
                            viewModel.confirmEditLastMessage(draftText, regenerateReply = false)
                        },
                        enabled = draftText.trim().isNotEmpty(),
                        modifier = Modifier.testTag("confirm_edit_message_button")
                    ) {
                        Text("Simpan")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissEditDialog) {
                    Text("Batal")
                }
            }
        )
    }

    // Delete Last Message Dialog
    if (uiState.showDeleteLastConfirm) {
        AlertDialog(
            onDismissRequest = viewModel::dismissDeleteLastConfirm,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Hapus Pesan Terakhir?") },
            text = {
                Text(
                    "Pesan terakhir akan dihapus dari riwayat obrolan lokal.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = viewModel::confirmDeleteLastMessage,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_last_message_button")
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissDeleteLastConfirm) {
                    Text("Batal")
                }
            }
        )
    }

    // Fullscreen Image Preview Dialog
    previewImagePath?.let { imgPath ->
        Dialog(
            onDismissRequest = { previewImagePath = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xEE050811))
                    .clickable { previewImagePath = null },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(File(imgPath))
                        .crossfade(true)
                        .build(),
                    contentDescription = "Pratinjau foto obrolan",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                )
                IconButton(
                    onClick = { previewImagePath = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(20.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0xAA0F172A))
                        .testTag("close_chat_image_preview_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup pratinjau foto",
                        tint = Color.White
                    )
                }
            }
        }
    }

    // Fullscreen Short Video Player Dialog
    previewVideoPath?.let { vidPath ->
        Dialog(
            onDismissRequest = { previewVideoPath = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xF2050811)),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            val controller = MediaController(ctx)
                            controller.setAnchorView(this)
                            setMediaController(controller)
                            setVideoURI(Uri.fromFile(File(vidPath)))
                            setOnPreparedListener { mp ->
                                mp.isLooping = true
                                start()
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 48.dp)
                        .aspectRatio(3f / 4f)
                        .clip(RoundedCornerShape(18.dp))
                )
                IconButton(
                    onClick = { previewVideoPath = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(20.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0xAA0F172A))
                        .testTag("close_chat_video_player_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup pemutar video",
                        tint = Color.White
                    )
                }
            }
        }
    }

    // 80 Diamond Confirmation Dialog for HP Pribadi Karakter
    if (uiState.showPhoneUnlockDialog && character != null) {
        val cost = DiamondEconomy.COST_OPEN_PHONE
        val hasEnough = uiState.diamondBalance >= cost
        AlertDialog(
            onDismissRequest = viewModel::dismissPhoneUnlockDialog,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Smartphone,
                    contentDescription = null,
                    tint = Color(0xFF38BDF8),
                    modifier = Modifier.size(30.dp)
                )
            },
            title = {
                Text("Buka HP Pribadi ${character.name}?")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Membuka HP pribadi ${character.name} hanya dikenakan biaya 1x saja secara permanen ($cost Diamond). Setelah terbuka, Anda dapat membuka HP ${character.name} kapan saja secara gratis tanpa bayar lagi.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Saldo Diamond Kamu", style = MaterialTheme.typography.labelMedium)
                            Text(
                                text = "${uiState.diamondBalance} 💎",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (hasEnough) Color(0xFF38BDF8) else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            },
            confirmButton = {
                if (hasEnough) {
                    Button(
                        onClick = viewModel::confirmOpenCharacterPhone,
                        modifier = Modifier.testTag("confirm_unlock_phone_button")
                    ) {
                        Icon(Icons.Rounded.Diamond, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Buka Permanen ($cost 💎)")
                    }
                } else {
                    Button(
                        onClick = {
                            viewModel.dismissPhoneUnlockDialog()
                            onOpenDiamondShop()
                        },
                        modifier = Modifier.testTag("phone_go_diamond_shop_button")
                    ) {
                        Text("Isi Diamond / Misi")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissPhoneUnlockDialog) {
                    Text("Batal")
                }
            }
        )
    }

    // Minta Pap (50 Diamond) / Bikin Video Pendek (100 Diamond) Dialog
    uiState.pendingMediaRequest?.let { mediaType ->
        val isVideo = mediaType == MediaRequestType.VIDEO
        val cost = if (isVideo) DiamondEconomy.COST_CREATE_VIDEO else DiamondEconomy.COST_REQUEST_PAP
        val hasEnough = uiState.diamondBalance >= cost
        AlertDialog(
            onDismissRequest = viewModel::dismissMediaRequestDialog,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = {
                Icon(
                    imageVector = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.CameraAlt,
                    contentDescription = null,
                    tint = if (isVideo) Color(0xFF38BDF8) else Color(0xFFF472B6),
                    modifier = Modifier.size(30.dp)
                )
            },
            title = {
                Text(
                    if (isVideo) "Bikin Video Pendek (${cost} 💎)" else "Minta Pap / Selfie (${cost} 💎)"
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isVideo) {
                            "${character?.name ?: "Karakter"} akan membuatkan video pendek berdurasi singkat sesuai permintaanmu menggunakan AI pribadimu."
                        } else {
                            "${character?.name ?: "Karakter"} akan mengirimkan foto selfie / Pap sesuai gaya dan suasana obrolan saat ini."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = uiState.mediaHintInput,
                        onValueChange = viewModel::onMediaHintChange,
                        label = { Text("Permintaan Pose / Suasana (Opsional)") },
                        placeholder = {
                            Text(
                                if (isVideo) "Misal: Melambai manja di kamar saat malam..." else "Misal: Selfie senyum pakai hoodie..."
                            )
                        },
                        maxLines = 3,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("media_request_hint_input")
                    )
                    Text(
                        text = "Biaya: $cost Diamond • Saldo kamu: ${uiState.diamondBalance} Diamond",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (hasEnough) Color(0xFF38BDF8) else MaterialTheme.colorScheme.error
                    )
                }
            },
            confirmButton = {
                if (hasEnough) {
                    Button(
                        onClick = viewModel::confirmMediaRequest,
                        modifier = Modifier.testTag("confirm_media_request_button")
                    ) {
                        Text(if (isVideo) "Buat Video ($cost 💎)" else "Kirim Pap ($cost 💎)")
                    }
                } else {
                    Button(
                        onClick = {
                            viewModel.dismissMediaRequestDialog()
                            onOpenDiamondShop()
                        },
                        modifier = Modifier.testTag("media_go_diamond_shop_button")
                    ) {
                        Text("Isi Diamond / Misi")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissMediaRequestDialog) {
                    Text("Batal")
                }
            }
        )
    }

    // 3-step AI Access Guide Popup when AI key is missing
    if (uiState.showAiKeyGuideDialog) {
        AiAccessGuideDialog(
            onActivateKey = viewModel::activateApiKeyFromGuide,
            onOpenSettings = onOpenSettings,
            onDismiss = viewModel::dismissAiKeyGuide
        )
    }

    // Session Energy Cooldown Modal with AdMob Rewarded Ad (+15 Energy) and Diamond Skip
    if (uiState.showEnergyCooldownModal && !uiState.isOwnerAccount) {
        val activity = context as? Activity
        val targetUntil = uiState.energyCooldownUntilMillis
        val remMillis = when {
            targetUntil > nowMillis -> targetUntil - nowMillis
            uiState.cooldownRemainingMillis > 0L -> uiState.cooldownRemainingMillis
            else -> 0L
        }
        val canAffordSkip = uiState.diamondBalance >= DiamondEconomy.COST_SKIP_COOLDOWN

        AlertDialog(
            onDismissRequest = viewModel::dismissEnergyCooldownModal,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = Color(0xFF34D399),
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text("Isi Ulang Energi Chat")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (remMillis > 0L) {
                            "Energi sesi kamu telah habis (15/15 pesan). Pulih otomatis dalam:"
                        } else {
                            "Sisa energi chat kamu tinggal ${uiState.sessionEnergyRemaining} pesan. Tonton iklan reward atau gunakan Diamond agar obrolan terus berlanjut!"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (remMillis > 0L) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, Color(0x66F472B6)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = formatCountdownMmSs(remMillis),
                                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFFF472B6),
                                    modifier = Modifier.testTag("energy_cooldown_countdown_text")
                                )
                                Text(
                                    text = "Jeda istirahat 30 menit",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Tombol Tonton Iklan Rewarded (+15 Energi)
                    Button(
                        onClick = {
                            if (activity != null) {
                                com.example.ads.RewardedAdManager.showRewardedAd(
                                    activity = activity,
                                    onRewardEarned = { amount ->
                                        viewModel.onRewardedAdWatched(amount)
                                    },
                                    onAdFailedOrDismissed = { reason ->
                                        viewModel.onRewardedAdDismissedOrFailed(reason)
                                    }
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF10B981),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("watch_rewarded_ad_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Tonton Iklan (+15 ⚡ Energi Gratis)",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = "Atau lewati waktu tunggu sekarang menggunakan ${DiamondEconomy.COST_SKIP_COOLDOWN} Diamond (saldo kamu: ${DiamondEconomy.formatDiamonds(uiState.diamondBalance)} 💎).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                if (canAffordSkip) {
                    Button(
                        onClick = { viewModel.skipEnergyCooldown(onOpenDiamondShop) },
                        modifier = Modifier.testTag("skip_energy_cooldown_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FastForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Lewati (${DiamondEconomy.COST_SKIP_COOLDOWN} 💎)")
                    }
                } else {
                    Button(
                        onClick = {
                            viewModel.dismissEnergyCooldownModal()
                            onOpenDiamondShop()
                        },
                        modifier = Modifier.testTag("energy_go_diamond_shop_button")
                    ) {
                        Text("Isi Diamond / Misi")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissEnergyCooldownModal,
                    modifier = Modifier.testTag("energy_wait_button")
                ) {
                    Text("Tutup")
                }
            }
        )
    }
}

private fun formatCountdownMmSs(millis: Long): String {
    val totalSec = (millis.coerceAtLeast(0L) / 1000L).toInt()
    val min = totalSec / 60
    val sec = totalSec % 60
    return String.format(Locale.US, "%02d:%02d", min, sec)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WallpaperPickerBottomSheet(
    character: CharacterEntity,
    gachaCards: List<GachaCardEntity>,
    onSelectPath: (String?) -> Unit,
    onUploadFromGallery: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val cardImages = remember(gachaCards) {
        gachaCards.filter { !it.imagePath.isNullOrBlank() && File(it.imagePath).exists() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Ganti Wallpaper Obrolan",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onUploadFromGallery,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("wallpaper_gallery_button")
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Galeri HP")
                }

                if (!character.avatarPath.isNullOrBlank() && File(character.avatarPath).exists()) {
                    OutlinedButton(
                        onClick = { onSelectPath(character.avatarPath) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("wallpaper_profile_button")
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Foto Profil")
                    }
                }
            }

            if (cardImages.isNotEmpty()) {
                Text(
                    text = "Dari Koleksi Kartu Gacha",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    cardImages.forEach { card ->
                        Surface(
                            onClick = { onSelectPath(card.imagePath) },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (character.wallpaperPath == card.imagePath) 2.dp else 1.dp,
                                color = if (character.wallpaperPath == card.imagePath) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                }
                            ),
                            modifier = Modifier
                                .width(84.dp)
                                .aspectRatio(3f / 4f)
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(File(card.imagePath!!))
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = card.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    color = Color(0xAA090D16),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                ) {
                                    Text(
                                        text = card.rarity,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            TextButton(
                onClick = { onSelectPath("") },
                modifier = Modifier
                    .align(Alignment.End)
                    .testTag("wallpaper_plain_button")
            ) {
                Text("Gunakan Latar Gelap Polos")
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChatMessageBubble(
    message: ChatMessageEntity,
    characterName: String,
    avatarPath: String?,
    accentColorHex: Long,
    accentColor: Color,
    isSpeakingThis: Boolean,
    onToggleSpeak: () -> Unit,
    onImageClick: (String) -> Unit,
    onVideoClick: (String) -> Unit,
    showLastMessageActions: Boolean,
    onContinueLastMessage: () -> Unit,
    onRegenerateLastMessage: () -> Unit,
    onEditLastMessage: () -> Unit,
    onDeleteLastMessage: () -> Unit
) {
    val context = LocalContext.current
    val isUser = message.role == "user"
    val timeText = remember(message.timestamp) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.timestamp))
    }
    val formattedText = remember(message.content, isUser) {
        ChatTextFormatter.formatActionDialogue(
            rawText = message.content,
            actionColor = Color(0xFF94A3B8),
            dialogueColor = if (isUser) Color(0xFFE0F2FE) else Color(0xFFF8FAFC)
        )
    }
    val imageFile = remember(message.imagePath) {
        message.imagePath?.takeIf { it.isNotBlank() && File(it).exists() }?.let { File(it) }
    }
    val videoFile = remember(message.videoPath) {
        message.videoPath?.takeIf { it.isNotBlank() && File(it).exists() }?.let { File(it) }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.Bottom
        ) {
            if (!isUser) {
                CharacterAvatar(
                    name = characterName,
                    avatarPath = avatarPath,
                    accentColorHex = accentColorHex,
                    size = 30.dp,
                    modifier = Modifier.padding(end = 8.dp, bottom = 2.dp)
                )
            }

            // Glassmorphism semi-transparent bubble
            Surface(
                shape = RoundedCornerShape(
                    topStart = 18.dp,
                    topEnd = 18.dp,
                    bottomStart = if (isUser) 18.dp else 4.dp,
                    bottomEnd = if (isUser) 4.dp else 18.dp
                ),
                color = if (isUser) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
                } else {
                    Color(0xB80F172A)
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isUser) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                    } else {
                        Color.White.copy(alpha = 0.14f)
                    }
                ),
                modifier = Modifier.widthIn(max = 320.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    if (message.isGreeting && !isUser) {
                        Text(
                            text = "Sapaan Pembuka",
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }

                    if (videoFile != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(3f / 4f)
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    width = 1.dp,
                                    color = Color(0x6638BDF8),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .background(Color(0xFF090D16))
                                .clickable { onVideoClick(videoFile.absolutePath) }
                                .testTag("chat_message_video_${message.id}")
                        ) {
                            if (imageFile != null) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(imageFile)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = "Thumbnail video pendek",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0x55090D16)),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xCC0284C7),
                                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.7f)),
                                    modifier = Modifier.size(56.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Putar video pendek",
                                            tint = Color.White,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                }
                            }
                            Surface(
                                color = Color(0xCC090D16),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Videocam,
                                        contentDescription = null,
                                        tint = Color(0xFF38BDF8),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "VIDEO PENDEK",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                        if (message.content.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    } else if (imageFile != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(imageFile)
                                .crossfade(true)
                                .build(),
                            contentDescription = "Foto terlampir dalam obrolan",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 240.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    width = 1.dp,
                                    color = Color.White.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onImageClick(imageFile.absolutePath) }
                                .testTag("chat_message_image_${message.id}")
                        )
                        if (message.content.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }

                    if (message.content.isNotBlank()) {
                        Text(
                            text = formattedText,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!isUser) {
                            val hasDialogue = remember(message.content) {
                                ChatTextFormatter.extractDialogueOnlyForVoice(message.content).isNotBlank()
                            }
                            if (hasDialogue) {
                                IconButton(
                                    onClick = onToggleSpeak,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("speak_message_button_${message.id}")
                                ) {
                                    Icon(
                                        imageVector = if (isSpeakingThis) {
                                            Icons.Rounded.Stop
                                        } else {
                                            Icons.AutoMirrored.Rounded.VolumeUp
                                        },
                                        contentDescription = if (isSpeakingThis) {
                                            "Hentikan suara"
                                        } else {
                                            "Bacakan dialog"
                                        },
                                        tint = if (isSpeakingThis) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            Color(0xFF94A3B8)
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.width(1.dp))
                            }
                        }

                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFCBD5E1).copy(alpha = 0.78f)
                        )
                    }
                }
            }
        }

        if (showLastMessageActions) {
            FlowRow(
                modifier = Modifier.padding(
                    top = 2.dp,
                    start = if (isUser) 0.dp else 38.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                TextButton(
                    onClick = onContinueLastMessage,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("continue_last_message_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastForward,
                        contentDescription = "Lanjutkan obrolan karakter",
                        modifier = Modifier.size(15.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Lanjutkan",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (!isUser && !message.isGreeting) {
                    TextButton(
                        onClick = onRegenerateLastMessage,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("regenerate_last_message_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Regenerasi balasan karakter",
                            modifier = Modifier.size(15.dp),
                            tint = Color(0xFFBAE6FD)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Regenerasi",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFBAE6FD)
                        )
                    }
                }

                TextButton(
                    onClick = onEditLastMessage,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("edit_last_message_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit pesan terakhir",
                        modifier = Modifier.size(15.dp),
                        tint = Color(0xFFCBD5E1)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Edit",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFCBD5E1)
                    )
                }

                TextButton(
                    onClick = onDeleteLastMessage,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("delete_last_message_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Hapus pesan terakhir",
                        modifier = Modifier.size(15.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Hapus",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun TypingIndicatorBubble(
    characterName: String,
    avatarPath: String?,
    accentColorHex: Long,
    statusLabel: String = "Sedang mengetik…"
) {
    val transition = rememberInfiniteTransition(label = "typing")
    val dot1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(550, delayMillis = 0),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot1"
    )
    val dot2 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(550, delayMillis = 180),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot2"
    )
    val dot3 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(550, delayMillis = 360),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot3"
    )

    Row(
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("typing_indicator")
    ) {
        CharacterAvatar(
            name = characterName,
            avatarPath = avatarPath,
            accentColorHex = accentColorHex,
            size = 30.dp,
            modifier = Modifier.padding(end = 8.dp, bottom = 2.dp)
        )

        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = 4.dp,
                bottomEnd = 18.dp
            ),
            color = Color(0xB80F172A),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(dot1, dot2, dot3).forEach { alpha ->
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .alpha(alpha)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFCBD5E1)
                )
            }
        }
    }
}

@Composable
private fun ChatComposerBar(
    inputText: String,
    pendingImagePath: String?,
    characterName: String,
    isTyping: Boolean,
    onInputChange: (String) -> Unit,
    onAttachPhoto: () -> Unit,
    onRemovePendingImage: () -> Unit,
    onSend: () -> Unit
) {
    val context = LocalContext.current
    val pendingFile = remember(pendingImagePath) {
        pendingImagePath?.takeIf { it.isNotBlank() && File(it).exists() }?.let { File(it) }
    }

    Surface(
        color = Color(0xCC090D16),
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.10f)
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedVisibility(visible = pendingFile != null) {
                    pendingFile?.let { file ->
                        Surface(
                            color = Color(0xB3172033),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(file)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = "Pratinjau lampiran foto",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(58.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Foto / Screenshot siap dikirim",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Karakter akan membaca detail gambar saat pesan dikirim.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF94A3B8),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = onRemovePendingImage,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("chat_remove_pending_image_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Hapus lampiran foto",
                                        tint = Color(0xFFCBD5E1)
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onAttachPhoto,
                        enabled = !isTyping,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color(0xB3172033),
                            contentColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .size(50.dp)
                            .testTag("chat_attach_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = "Pilih foto atau screenshot dari galeri"
                        )
                    }

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = onInputChange,
                        placeholder = {
                            Text(
                                text = "Kirim pesan ke $characterName…",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = Color(0xFF94A3B8)
                            )
                        },
                        maxLines = 5,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color(0xB3172033),
                            unfocusedContainerColor = Color(0x99172033),
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )

                    val canSend = (inputText.trim().isNotEmpty() || pendingFile != null) && !isTyping
                    IconButton(
                        onClick = onSend,
                        enabled = canSend,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            disabledContainerColor = Color(0x80172033),
                            disabledContentColor = Color(0xFF64748B)
                        ),
                        modifier = Modifier
                            .size(50.dp)
                            .testTag("send_message_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Kirim pesan"
                        )
                    }
                }
            }
        }
    }
}
