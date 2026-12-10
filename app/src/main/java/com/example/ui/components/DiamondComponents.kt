package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.preferences.DiamondEconomy

@Composable
fun DiamondBalancePill(
    balance: Int,
    claimableCount: Int = 0,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTagName: String = "diamond_balance_pill"
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = Color(0x2638BDF8),
        border = BorderStroke(1.dp, Color(0x8838BDF8)),
        modifier = modifier.testTag(testTagName)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Diamond,
                contentDescription = "Saldo Diamond",
                tint = Color(0xFF38BDF8),
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = DiamondEconomy.formatDiamonds(balance),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = Color(0xFFE0F2FE),
                maxLines = 1
            )
            if (claimableCount > 0) {
                Spacer(modifier = Modifier.width(5.dp))
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF472B6))
                )
            }
        }
    }
}

@Composable
fun AiAccessGuideStepsCard(
    onActivateKey: (String) -> Unit,
    onEmptyClipboard: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Panduan Cepat 3 Langkah (Gratis)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )

            GuideStepRow(
                stepNumber = "1",
                title = "Ambil Kode Gratis di Google AI Studio",
                description = "Ketuk tombol di bawah untuk membuat atau menyalin API Key pribadi akun Google Anda."
            )

            FilledTonalButton(
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse(DiamondEconomy.GOOGLE_AI_STUDIO_KEY_URL)
                            )
                        )
                    }
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("guide_open_aistudio_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Ambil Kode Gratis", style = MaterialTheme.typography.labelLarge)
            }

            GuideStepRow(
                stepNumber = "2",
                title = "Copy Kode Akses (AIzaSy...)",
                description = "Salin kode API Key yang muncul di Google AI Studio ke clipboard HP Anda."
            )

            GuideStepRow(
                stepNumber = "3",
                title = "Tempel & Aktifkan",
                description = "Kembali ke VelvetChat lalu ketuk tombol di bawah untuk langsung mengaktifkan."
            )

            Button(
                onClick = {
                    val pasted = clipboardManager.getText()?.text?.trim().orEmpty()
                    if (pasted.isNotEmpty()) {
                        onActivateKey(pasted)
                    } else {
                        onEmptyClipboard()
                    }
                },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("guide_paste_activate_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentPaste,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Tempel & Aktifkan", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun GuideStepRow(
    stepNumber: String,
    title: String,
    description: String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
            modifier = Modifier.size(24.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = stepNumber,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AiAccessGuideDialog(
    onActivateKey: (String) -> Unit,
    onOpenSettings: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var manualKeyInput by remember { mutableStateOf("") }
    var clipboardError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Key,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = "Aktifkan Kode Akses AI Pribadi",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "VelvetChat tidak menyimpan API Key bawaan. Semua obrolan, Pap, Video, dan isi HP karakter memakai kuota gratis akun Google AI Studio milikmu sendiri.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                AiAccessGuideStepsCard(
                    onActivateKey = { pasted ->
                        clipboardError = null
                        onActivateKey(pasted)
                    },
                    onEmptyClipboard = {
                        clipboardError = "Clipboard masih kosong. Salin kode dari Google AI Studio atau tempel manual di bawah."
                    }
                )

                OutlinedTextField(
                    value = manualKeyInput,
                    onValueChange = {
                        manualKeyInput = it
                        clipboardError = null
                    },
                    label = { Text("Atau tempel manual di sini") },
                    placeholder = { Text("AIzaSy...") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_manual_api_key_input")
                )

                if (!clipboardError.isNullOrBlank()) {
                    Text(
                        text = clipboardError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            if (manualKeyInput.trim().isNotEmpty()) {
                Button(
                    onClick = { onActivateKey(manualKeyInput.trim()) },
                    modifier = Modifier.testTag("dialog_save_manual_key_button")
                ) {
                    Text("Aktifkan Kode")
                }
            } else if (onOpenSettings != null) {
                TextButton(
                    onClick = {
                        onDismiss()
                        onOpenSettings()
                    }
                ) {
                    Text("Buka Pengaturan")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )
}
