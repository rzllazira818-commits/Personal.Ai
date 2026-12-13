package com.example.ui.editor

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.local.AffinityTier
import com.example.data.local.GachaPoolCardEntity
import com.example.data.local.VoicePreset
import com.example.ui.chat.VoiceTtsManager
import com.example.ui.components.AiAccessGuideDialog
import com.example.ui.components.CharacterAvatar
import com.example.ui.theme.CharacterAccentOptions
import java.io.File
import java.util.Locale

private data class PersonaTemplate(
    val label: String,
    val greeting: String,
    val systemPrompt: String
)

private val QuickTemplates = listOf(
    PersonaTemplate(
        label = "Mentor Coding",
        greeting = "Halo! Ada kode yang sedang kamu kerjakan atau error yang ingin kita pecahkan bersama?",
        systemPrompt = "Kamu adalah mentor pemrograman Android dan arsitektur perangkat lunak yang sabar, terstruktur, dan jelas. Jelaskan konsep langkah demi langkah dengan bahasa Indonesia yang santai namun teknis akurat."
    ),
    PersonaTemplate(
        label = "Teman Curhat",
        greeting = "Hai! Gimana harimu hari ini? Cerita aja, aku siap dengerin.",
        systemPrompt = "Kamu adalah sahabat dekat yang empatik, hangat, dan suportif. Gunakan bahasa Indonesia yang natural dan bersahabat, dengarkan dengan penuh perhatian, dan beri tanggapan yang menenangkan."
    ),
    PersonaTemplate(
        label = "Petualang RPG",
        greeting = "*Menyalakan lentera di depan gerbang kota tua.* Akhirnya kau tiba, pengembara. Misi apa yang membawa kita kemari?",
        systemPrompt = "Kamu adalah karakter pemandu petualangan fantasi bergaya narasi RPG imersif. Gunakan deskripsi suasana singkat di dalam tanda bintang *seperti ini* dan tanggapi setiap aksi pengguna sebagai cerita interaktif."
    )
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CharacterEditorScreen(
    viewModel: CharacterEditorViewModel,
    onNavigateBack: () -> Unit,
    onCharacterSaved: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isEditing = uiState.existingId != null
    val context = LocalContext.current
    val voiceManager = remember(context) { VoiceTtsManager(context) }
    val speakingId by voiceManager.speakingMessageId.collectAsStateWithLifecycle()
    val isPreviewPlaying = speakingId == VoiceTtsManager.PREVIEW_UTTERANCE_ID

    DisposableEffect(voiceManager) {
        onDispose { voiceManager.release() }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.onAvatarPicked(uri)
        }
    }

    val poolCardPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.onPoolCardsPicked(uris)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isEditing) "Edit Karakter" else "Karakter Baru",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("editor_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = { viewModel.saveCharacter(onCharacterSaved) },
                        enabled = !uiState.isSaving,
                        modifier = Modifier.testTag("editor_top_save_button")
                    ) {
                        Text(
                            text = "Simpan",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Avatar & Accent Picker Card
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = androidx.compose.foundation.BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            CharacterAvatar(
                                name = uiState.name.ifBlank { "AI" },
                                avatarPath = uiState.avatarPath,
                                accentColorHex = uiState.accentColorHex,
                                size = 96.dp
                            )
                            if (uiState.isPickingAvatar) {
                                CircularProgressIndicator(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .size(32.dp),
                                    strokeWidth = 3.dp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(
                                            ActivityResultContracts.PickVisualMedia.ImageOnly
                                        )
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("pick_avatar_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoLibrary,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Galeri HP")
                            }

                            FilledTonalButton(
                                onClick = viewModel::openAiGenerator,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("generate_ai_image_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Generate Gambar AI")
                            }

                            if (!uiState.avatarPath.isNullOrBlank()) {
                                IconButton(
                                    onClick = viewModel::removeAvatar,
                                    modifier = Modifier.testTag("remove_avatar_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Hapus foto profil",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = "Warna Aksen Karakter",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CharacterAccentOptions.forEach { hex ->
                                val selected = uiState.accentColorHex == hex
                                val color = Color(hex)
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable { viewModel.onAccentColorSelected(hex) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(color)
                                            .border(
                                                width = if (selected) 2.5.dp else 0.dp,
                                                color = if (selected) Color.White else Color.Transparent,
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Dipilih",
                                                tint = Color(0xFF090D16),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Name Input
                OutlinedTextField(
                    value = uiState.name,
                    onValueChange = viewModel::onNameChange,
                    label = { Text("Nama Karakter *") },
                    placeholder = { Text("Misal: Aria, Coach Raka, Kaelen") },
                    isError = uiState.nameError != null,
                    supportingText = uiState.nameError?.let { err -> { Text(err) } },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = editorFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("character_name_input")
                )

                // Greeting Input
                OutlinedTextField(
                    value = uiState.greeting,
                    onValueChange = viewModel::onGreetingChange,
                    label = { Text("Sapaan Pertama (Greeting)") },
                    placeholder = {
                        Text("Pesan pembuka yang diucapkan karakter saat chat baru dimulai…")
                    },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    colors = editorFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("character_greeting_input")
                )

                // Quick Preset Chips for System Prompt
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Template Cepat Kepribadian (Opsional)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickTemplates.forEach { tpl ->
                            AssistChip(
                                onClick = {
                                    viewModel.applyTemplate(tpl.greeting, tpl.systemPrompt)
                                },
                                label = { Text(tpl.label) },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    labelColor = MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
                    }
                }

                // Character Loyalty Status Card
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Status Kesetiaan Karakter (HP Pribadi)",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Text(
                            text = "Pilih apakah karakter ini setia mutlak atau netral (bisa memicu drama/pihak ketiga di HP jika kesetiaan < 50%).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val isAbsolute = viewModel.isAbsoluteLoyal(uiState.systemPrompt)
                            FilterChip(
                                selected = isAbsolute,
                                onClick = { viewModel.setLoyaltyStatus(true) },
                                label = { Text("Setia Mutlak") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("loyalty_absolute_chip")
                            )
                            FilterChip(
                                selected = !isAbsolute,
                                onClick = { viewModel.setLoyaltyStatus(false) },
                                label = { Text("Netral / Dinamis") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("loyalty_neutral_chip")
                            )
                        }
                    }
                }

                // System Prompt Input
                OutlinedTextField(
                    value = uiState.systemPrompt,
                    onValueChange = viewModel::onSystemPromptChange,
                    label = { Text("System Prompt / Kepribadian") },
                    placeholder = {
                        Text("Atur gaya bicara, latar belakang, sifat, dan aturan peran karakter AI di sini…")
                    },
                    minLines = 5,
                    maxLines = 12,
                    shape = RoundedCornerShape(14.dp),
                    colors = editorFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("character_prompt_input")
                )

                // Custom Voice & Speech Style Section
                VoiceCustomizationCard(
                    selectedPreset = uiState.voicePreset,
                    pitch = uiState.voicePitch,
                    speed = uiState.voiceSpeed,
                    styleDescription = uiState.voiceStyleDescription,
                    isPreviewPlaying = isPreviewPlaying,
                    onSelectPreset = viewModel::onVoicePresetSelected,
                    onPitchChange = viewModel::onVoicePitchChange,
                    onSpeedChange = viewModel::onVoiceSpeedChange,
                    onStyleDescriptionChange = viewModel::onVoiceStyleDescriptionChange,
                    onTogglePreview = {
                        val sampleName = uiState.name.ifBlank { "aku" }
                        voiceManager.previewVoice(
                            pitch = uiState.voicePitch,
                            speed = uiState.voiceSpeed,
                            sampleText = "Halo, aku $sampleName. Senang mengobrol denganmu hari ini."
                        )
                    }
                )

                // Exclusive Gacha Pool Cards (Min 5 images)
                GachaPoolEditorCard(
                    poolCards = uiState.gachaPoolCards,
                    isPicking = uiState.isPickingPoolCards,
                    onAddCardsClick = {
                        poolCardPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onCycleRarity = viewModel::cyclePoolCardRarity,
                    onRemoveCard = viewModel::removePoolCard
                )

                // Character Visibility Card (Pribadi / Publik)
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (uiState.isPublic) Icons.Rounded.Public else Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = if (uiState.isPublic) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (uiState.isPublic) "Status: Publik" else "Status: Pribadi",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = if (uiState.isPublic) {
                                        "Ditampilkan di tab Publik pada profil akunmu."
                                    } else {
                                        "Hanya tersimpan di tab Pribadi pada profilmu."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = uiState.isPublic,
                            onCheckedChange = viewModel::onVisibilityChange,
                            modifier = Modifier.testTag("character_visibility_switch")
                        )
                    }
                }

                Button(
                    onClick = { viewModel.saveCharacter(onCharacterSaved) },
                    enabled = !uiState.isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_character_button")
                ) {
                    if (uiState.isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text(
                            text = if (isEditing) "Simpan Perubahan" else "Buat & Mulai Obrolan",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (uiState.showAiGeneratorDialog) {
        AiPortraitGeneratorDialog(
            prompt = uiState.aiImagePrompt,
            selectedStyle = uiState.aiImageStyle,
            isGenerating = uiState.isGeneratingAiImage,
            errorMessage = uiState.aiImageError,
            onPromptChange = viewModel::onAiPromptChange,
            onStyleSelected = viewModel::onAiStyleSelected,
            onGenerate = viewModel::generateAiPortrait,
            onDismiss = viewModel::dismissAiGenerator
        )
    }

    if (uiState.showAiKeyGuideDialog) {
        AiAccessGuideDialog(
            onActivateKey = viewModel::activateApiKeyFromGuide,
            onDismiss = viewModel::dismissAiKeyGuide
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiPortraitGeneratorDialog(
    prompt: String,
    selectedStyle: String,
    isGenerating: Boolean,
    errorMessage: String?,
    onPromptChange: (String) -> Unit,
    onStyleSelected: (String) -> Unit,
    onGenerate: () -> Unit,
    onDismiss: () -> Unit
) {
    val styles = listOf("Anime Ilustrasi", "Semi-Realistis", "Fotorealistik")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Generate Gambar AI (3:4)",
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Gambar potret vertikal 3:4 akan otomatis menjadi foto profil sekaligus wallpaper default ruang chat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = prompt,
                    onValueChange = onPromptChange,
                    label = { Text("Deskripsi Tampilan Karakter") },
                    placeholder = {
                        Text("Misal: Gadis berambut perak pendek, jaket kulit gelap, mata biru neon, senyum tipis...")
                    },
                    minLines = 3,
                    maxLines = 5,
                    enabled = !isGenerating,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_portrait_prompt_input")
                )

                Text(
                    text = "Pilih Gaya Visual",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    styles.forEach { style ->
                        val selected = selectedStyle == style
                        FilterChip(
                            selected = selected,
                            onClick = { if (!isGenerating) onStyleSelected(style) },
                            label = { Text(style) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            modifier = Modifier.testTag("ai_style_${style.replace(" ", "_").lowercase()}")
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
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
                onClick = onGenerate,
                enabled = !isGenerating,
                modifier = Modifier.testTag("confirm_generate_ai_image_button")
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Membuat…")
                } else {
                    Text("Generate")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isGenerating) {
                Text("Batal")
            }
        }
    )
}

@Composable
private fun editorFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoiceCustomizationCard(
    selectedPreset: VoicePreset,
    pitch: Float,
    speed: Float,
    styleDescription: String,
    isPreviewPlaying: Boolean,
    onSelectPreset: (VoicePreset) -> Unit,
    onPitchChange: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onStyleDescriptionChange: (String) -> Unit,
    onTogglePreview: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Pilihan Suara Custom",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                FilledTonalButton(
                    onClick = onTogglePreview,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("preview_voice_button")
                ) {
                    Icon(
                        imageVector = if (isPreviewPlaying) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isPreviewPlaying) "Hentikan" else "Tes Suara",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            Text(
                text = "Pilih gender & karakter suara untuk dialog obrolan.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            var selectedGenderFilter by remember {
                androidx.compose.runtime.mutableStateOf(selectedPreset.gender)
            }
            androidx.compose.runtime.LaunchedEffect(selectedPreset) {
                selectedGenderFilter = selectedPreset.gender
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                com.example.data.local.CharacterGender.entries.forEach { gender ->
                    val active = selectedGenderFilter == gender
                    FilterChip(
                        selected = active,
                        onClick = { selectedGenderFilter = gender },
                        label = { Text(gender.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("gender_filter_${gender.name.lowercase()}")
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VoicePreset.entries.filter { it.gender == selectedGenderFilter }.forEach { preset ->
                    val selected = selectedPreset == preset
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectPreset(preset) },
                        label = { Text(preset.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("voice_preset_${preset.name.lowercase()}")
                    )
                }
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Nada (Pitch)", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = String.format(Locale.US, "%.2fx", pitch),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = pitch,
                    onValueChange = onPitchChange,
                    valueRange = 0.6f..1.5f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("voice_pitch_slider")
                )
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Kecepatan (Speed)", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = String.format(Locale.US, "%.2fx", speed),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Slider(
                    value = speed,
                    onValueChange = onSpeedChange,
                    valueRange = 0.65f..1.45f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.secondary,
                        activeTrackColor = MaterialTheme.colorScheme.secondary
                    ),
                    modifier = Modifier.testTag("voice_speed_slider")
                )
            }

            OutlinedTextField(
                value = styleDescription,
                onValueChange = onStyleDescriptionChange,
                label = { Text("Deskripsi Gaya Bicara") },
                placeholder = {
                    Text("Misal: Lembut berbisik, sering memanggil 'sayang', kadang menggoda…")
                },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_style_description_input")
            )
        }
    }
}

@Composable
private fun GachaPoolEditorCard(
    poolCards: List<GachaPoolCardEntity>,
    isPicking: Boolean,
    onAddCardsClick: () -> Unit,
    onCycleRarity: (String) -> Unit,
    onRemoveCard: (String) -> Unit
) {
    val context = LocalContext.current
    val meetsRequirement = poolCards.size >= AffinityTier.MIN_GACHA_POOL_SIZE

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (meetsRequirement) {
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.outline
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ConfirmationNumber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Kartu Eksklusif Gacha",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (meetsRequirement) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    }
                ) {
                    Text(
                        text = "${poolCards.size}/${AffinityTier.MIN_GACHA_POOL_SIZE} min",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (meetsRequirement) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = if (meetsRequirement) {
                    "Gacha aktif! Minimal 5 gambar terpenuhi. Ketuk label R/SR/SSR pada kartu untuk mengatur tier."
                } else {
                    "Wajib tambahkan minimal ${AffinityTier.MIN_GACHA_POOL_SIZE} gambar kartu eksklusif agar tombol Gacha aktif."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // 3-column grid: existing cards + "+ Tambah Kartu" slot
            val slotCount = poolCards.size + 1
            val rows = (0 until slotCount).chunked(3)

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { rowIndices ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowIndices.forEach { index ->
                            if (index < poolCards.size) {
                                val card = poolCards[index]
                                val rarityColor = when (card.rarity) {
                                    "SSR" -> Color(0xFFF472B6)
                                    "SR" -> Color(0xFFA78BFA)
                                    else -> Color(0xFF38BDF8)
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.5.dp, rarityColor.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(3f / 4f)
                                ) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        val file = File(card.imagePath)
                                        if (file.exists()) {
                                            AsyncImage(
                                                model = ImageRequest.Builder(context)
                                                    .data(file)
                                                    .crossfade(true)
                                                    .build(),
                                                contentDescription = card.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Surface(
                                            onClick = { onCycleRarity(card.id) },
                                            color = rarityColor,
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(6.dp)
                                                .testTag("pool_card_rarity_${index}")
                                        ) {
                                            Text(
                                                text = card.rarity,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = Color(0xFF090D16),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onRemoveCard(card.id) },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(2.dp)
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xAA090D16))
                                                .testTag("remove_pool_card_${index}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Hapus kartu",
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            } else {
                                // "+ Tambah Kartu" Slot
                                Surface(
                                    onClick = onAddCardsClick,
                                    enabled = !isPicking,
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(
                                        width = 1.5.dp,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(3f / 4f)
                                        .testTag("add_gacha_pool_card_slot")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        if (isPicking) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(24.dp),
                                                strokeWidth = 2.dp
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Add,
                                                    contentDescription = "Tambah Kartu",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "+ Tambah Kartu",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        repeat(3 - rowIndices.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
