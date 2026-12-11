package com.example.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.preferences.AppSettings
import com.example.data.preferences.DiamondEconomy
import com.example.data.preferences.ReplyStyle
import com.example.ui.components.AdultVerificationDialog
import com.example.ui.components.AiAccessGuideStepsCard
import com.example.ui.components.DiamondBalancePill
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: (() -> Unit)? = null,
    onOpenDiamondShop: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val hasSavedKey = uiState.savedApiKey.isNotBlank()
    var showAdultConfirmDialog by remember { mutableStateOf(false) }
    var showOwnerPinDialog by remember { mutableStateOf(false) }
    var ownerPinInput by remember { mutableStateOf("") }
    var ownerPinError by remember { mutableStateOf<String?>(null) }
    var aboutTapCount by remember { mutableIntStateOf(0) }
    var lastAboutTapMs by remember { mutableLongStateOf(0L) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background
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
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (onNavigateBack != null) {
                            IconButton(
                                onClick = onNavigateBack,
                                modifier = Modifier.testTag("settings_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Kembali ke obrolan"
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Pengaturan",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Atur Kode Akses AI Pribadi tanpa key bawaan dan preferensi aplikasi.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    DiamondBalancePill(
                        balance = uiState.diamondBalance,
                        onClick = onOpenDiamondShop,
                        testTagName = "settings_diamond_pill"
                    )
                }

                // Personal AI Access Key Card (No Built-in Key)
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
                                    imageVector = Icons.Rounded.Key,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Kode Akses AI Pribadi",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (hasSavedKey) {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.errorContainer
                                }
                            ) {
                                Text(
                                    text = if (hasSavedKey) "Aktif" else "Belum Diatur",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hasSavedKey) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = "Seluruh obrolan, generate Pap/Video, dan sinkronisasi HP karakter memakai kuota gratis akun Google Anda sendiri.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // 3-step beginner-friendly guide
                        AiAccessGuideStepsCard(
                            onActivateKey = viewModel::pasteAndActivateApiKey,
                            onEmptyClipboard = viewModel::notifyClipboardEmpty
                        )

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
                                    text = "Model Gemini Aktif (v1beta)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            AppSettings.AVAILABLE_MODELS.forEach { modelOption ->
                                val isSelected = uiState.modelName == modelOption
                                val subtitle = "Respons cepat, ringan, dan kompatibel dengan endpoint v1beta"
                                val testTagName = "model_option_" +
                                    modelOption.replace("-", "_").replace(".", "_")

                                Surface(
                                    onClick = { viewModel.onModelSelected(modelOption) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outline
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag(testTagName)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = modelOption,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                            Text(
                                                text = subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Icon(
                                            imageVector = if (isSelected) {
                                                Icons.Rounded.CheckCircle
                                            } else {
                                                Icons.Rounded.RadioButtonUnchecked
                                            },
                                            contentDescription = if (isSelected) "Dipilih" else "Pilih $modelOption",
                                            tint = if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = uiState.apiKeyInput,
                            onValueChange = viewModel::onApiKeyInputChange,
                            label = { Text("Kode Akses AI Pribadi (Gemini API Key)") },
                            placeholder = { Text("AIzaSy...") },
                            singleLine = true,
                            visualTransformation = if (uiState.isApiKeyVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = viewModel::toggleApiKeyVisibility,
                                    modifier = Modifier.testTag("toggle_api_key_visibility")
                                ) {
                                    Icon(
                                        imageVector = if (uiState.isApiKeyVisible) {
                                            Icons.Rounded.VisibilityOff
                                        } else {
                                            Icons.Rounded.Visibility
                                        },
                                        contentDescription = if (uiState.isApiKeyVisible) {
                                            "Sembunyikan Kode Akses"
                                        } else {
                                            "Tampilkan Kode Akses"
                                        }
                                    )
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("api_key_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = viewModel::saveApiKey,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("save_api_key_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Save,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Simpan Kode")
                            }

                            FilledTonalButton(
                                onClick = viewModel::testConnection,
                                enabled = !uiState.isTestingConnection,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("test_api_key_button")
                            ) {
                                if (uiState.isTestingConnection) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text("Tes Koneksi")
                                }
                            }
                        }

                        if (hasSavedKey) {
                            TextButton(
                                onClick = viewModel::clearApiKey,
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .testTag("clear_api_key_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Hapus Kode Akses",
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        AnimatedVisibility(visible = uiState.statusMessage != null) {
                            uiState.statusMessage?.let { msg ->
                                val bg = if (uiState.isStatusSuccess) {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.errorContainer
                                }
                                val fg = if (uiState.isStatusSuccess) {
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
                                            imageVector = if (uiState.isStatusSuccess) {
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

                // Temperature Tuning Card
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val tempDisplay = String.format(Locale.US, "%.1f", uiState.temperature)
                        val modeLabel = when {
                            uiState.temperature < 0.4f -> "Fokus & Konsisten"
                            uiState.temperature <= 0.9f -> "Seimbang (Disarankan)"
                            else -> "Ekspresif & Kreatif"
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Kreativitas Balasan (Temperature)",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = tempDisplay,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Slider(
                            value = uiState.temperature,
                            onValueChange = { raw ->
                                val rounded = (raw * 10f).roundToInt() / 10f
                                viewModel.onTemperatureChange(rounded)
                            },
                            valueRange = 0f..1.5f,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("temperature_slider")
                        )

                        Text(
                            text = "Gaya saat ini: $modeLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Reply Style ("Gaya Balasan") Card
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.ChatBubbleOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Gaya Balasan (Panjang Dialog)",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        Text(
                            text = "Diterapkan ketat pada System Instruksi agar AI mengikuti panjang obrolan dan format *aksi*.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        ReplyStyle.entries.forEach { styleOption ->
                            val isSelected = uiState.replyStyle == styleOption
                            Surface(
                                onClick = { viewModel.onReplyStyleSelected(styleOption) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reply_style_${styleOption.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = styleOption.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                        Text(
                                            text = styleOption.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = if (isSelected) {
                                            Icons.Rounded.CheckCircle
                                        } else {
                                            Icons.Rounded.RadioButtonUnchecked
                                        },
                                        contentDescription = null,
                                        tint = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Auto-Voice TTS Card
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Auto-Voice Karakter (TTS)",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Bacakan otomatis dialog karakter bahasa Indonesia (abaikan teks *aksi*).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = uiState.autoVoiceEnabled,
                            onCheckedChange = viewModel::onAutoVoiceToggled,
                            modifier = Modifier.testTag("settings_auto_voice_switch")
                        )
                    }
                }

                // VIP Status & 18+ Adult Mode Card
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (uiState.isVipUnlocked || uiState.adultModePurchased) {
                            Color(0x80FBBF24)
                        } else {
                            MaterialTheme.colorScheme.outline
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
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
                                    imageVector = Icons.Rounded.WorkspacePremium,
                                    contentDescription = null,
                                    tint = if (uiState.isVipUnlocked) Color(0xFFFBBF24) else MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Status VIP & Mode Dewasa (18+)",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (uiState.isVipUnlocked) Color(0x33FBBF24) else MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Text(
                                    text = when {
                                        uiState.isVipUnlocked && uiState.isOwnerBypass -> "OWNER / DEV"
                                        uiState.isVipUnlocked -> "VIP PERMANEN"
                                        uiState.adultModePurchased -> "18+ (30 HARI)"
                                        else -> "STANDAR"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (uiState.isVipUnlocked) Color(0xFFFDE68A) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Mode Dewasa (18+)",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = when {
                                        uiState.isOwnerBypass -> "Terbuka permanen tanpa batas waktu (Owner / Developer)."
                                        uiState.isVipUnlocked -> "Terbuka permanen tanpa batas (VIP)."
                                        !uiState.ageVerified18Plus -> "Terkunci Verifikasi 18+ (Tanggal Lahir, Foto ID, atau Kode Akses). Opsional — berlaku 30 hari dengan ${DiamondEconomy.COST_ADULT_MODE_30_DAYS} Diamond."
                                        uiState.adultModePurchased -> "Aktif selama 30 hari (berakhir ${DiamondEconomy.formatExpiryDate(uiState.adultModeExpiresAtMillis)}). Ketuk untuk menyalakan/mematikan."
                                        else -> "Usia 18+ terverifikasi • Buka selama 30 hari (1 bulan) seharga ${DiamondEconomy.COST_ADULT_MODE_30_DAYS} Diamond."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = uiState.adultModeEnabled,
                                onCheckedChange = { wantEnable ->
                                    if (wantEnable) {
                                        val hasActivePass = uiState.isOwnerBypass ||
                                            uiState.isVipUnlocked ||
                                            (uiState.adultModePurchased && uiState.adultModeExpiresAtMillis > System.currentTimeMillis())
                                        if (uiState.ageVerified18Plus && hasActivePass) {
                                            viewModel.onAdultModeToggled(true)
                                        } else {
                                            viewModel.clearAdultUnlockError()
                                            showAdultConfirmDialog = true
                                        }
                                    } else {
                                        viewModel.onAdultModeToggled(false)
                                    }
                                },
                                modifier = Modifier.testTag("settings_adult_mode_switch")
                            )
                        }
                    }
                }

                // About VelvetChat Positioning Card
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "VelvetChat",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        val now = System.currentTimeMillis()
                                        aboutTapCount = if (now - lastAboutTapMs <= 3500L) aboutTapCount + 1 else 1
                                        lastAboutTapMs = now
                                        if (aboutTapCount >= 5) {
                                            aboutTapCount = 0
                                            ownerPinInput = ""
                                            ownerPinError = null
                                            showOwnerPinDialog = true
                                        }
                                    }
                                    .testTag("settings_about_velvet_title")
                            )
                            Text(
                                text = "Teman ngobrol, curhat, dan partner roleplay harian untuk menemani di saat kesepian. Mendukung alur cerita drama hingga pertarungan/aksi fiksi yang bebas mengalir, dengan Mode Dewasa (18+) opsional yang tetap terkunci verifikasi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Server Sync URL Card (Account, Diamond, History & Items)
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Dns,
                                    contentDescription = null,
                                    tint = Color(0xFF38BDF8)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Server Akun & Sinkronisasi Diamond",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }

                        Text(
                            text = "Terpisah dari Kode Akses AI. Digunakan untuk menyimpan saldo Diamond, riwayat top-up/redeem, dan item akun agar aman saat ganti perangkat.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = uiState.backendUrlInput,
                            onValueChange = viewModel::onBackendUrlInputChange,
                            label = { Text("URL Backend Node.js") },
                            placeholder = { Text("https://velvetchat-api.azurewebsites.net") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("backend_url_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = viewModel::saveBackendUrl,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("save_backend_url_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Save,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Simpan URL")
                            }

                            FilledTonalButton(
                                onClick = viewModel::syncAccountNow,
                                enabled = uiState.isBackendSynced && !uiState.isSyncingBackend,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("sync_backend_now_button")
                            ) {
                                if (uiState.isSyncingBackend) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Sinkronkan")
                                }
                            }
                        }

                        AnimatedVisibility(visible = uiState.backendStatusMessage != null) {
                            uiState.backendStatusMessage?.let { msg ->
                                Surface(
                                    color = if (uiState.isBackendStatusSuccess) {
                                        MaterialTheme.colorScheme.tertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.errorContainer
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (uiState.isBackendStatusSuccess) {
                                            MaterialTheme.colorScheme.onTertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onErrorContainer
                                        },
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Hybrid Local + Server Storage Privacy Info Card
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Penyimpanan Lokal & Sinkronisasi Akun",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Karakter, riwayat obrolan, ingatan, dan Kode Akses AI tetap tersimpan lokal di perangkat Anda (mendukung ekspor/impor .velvet). Saat login akun aktif, saldo Diamond, riwayat top-up/redeem, dan item akun tersinkron aman di server.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showAdultConfirmDialog) {
        AdultVerificationDialog(
            isAgeVerified18Plus = uiState.ageVerified18Plus,
            hasPermanentAdultAccess = uiState.isVipUnlocked || uiState.isOwnerBypass || uiState.adultModePurchased,
            isOwnerOrVip = uiState.isVipUnlocked || uiState.isOwnerBypass,
            adultModeExpiresAtMillis = uiState.adultModeExpiresAtMillis,
            diamondBalance = uiState.diamondBalance,
            isApiKeyConfigured = hasSavedKey,
            isCheckingIdPhoto = uiState.isCheckingIdPhoto,
            externalError = uiState.adultUnlockError,
            onVerifyAgeSuccess = {
                viewModel.confirmAgeVerified18Plus()
            },
            onCheckIdPhotoWithAi = { uri ->
                viewModel.verifyIdPhotoWithAi(uri)
            },
            onPurchaseAdultModeWithDiamonds = {
                if (uiState.isVipUnlocked || uiState.isOwnerBypass || uiState.adultModePurchased) {
                    viewModel.onAdultModeToggled(true)
                    showAdultConfirmDialog = false
                } else {
                    viewModel.purchaseAndEnableAdultMode {
                        showAdultConfirmDialog = false
                    }
                }
            },
            onVerifyOwnerPin = { pin ->
                val ok = viewModel.verifyOwnerPin(pin)
                if (ok) {
                    showAdultConfirmDialog = false
                }
                ok
            },
            onOpenDiamondShop = onOpenDiamondShop,
            onDismiss = {
                showAdultConfirmDialog = false
                viewModel.clearAdultUnlockError()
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
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_owner_pin_input")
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
                    modifier = Modifier.testTag("settings_owner_pin_confirm")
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
