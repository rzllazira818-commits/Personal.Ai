package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.preferences.AppSettings
import com.example.data.preferences.DiamondEconomy
import java.util.Calendar
import java.util.Locale

private enum class AdultVerifyMethod(val label: String) {
    BIRTH_DATE("Tgl Lahir"),
    ID_PHOTO("Foto ID"),
    ACCESS_CODE("Kode Akses")
}

@Composable
fun AdultVerificationDialog(
    isAgeVerified18Plus: Boolean,
    hasPermanentAdultAccess: Boolean,
    isOwnerOrVip: Boolean = false,
    adultModeExpiresAtMillis: Long = 0L,
    diamondBalance: Int,
    isApiKeyConfigured: Boolean,
    isCheckingIdPhoto: Boolean,
    externalError: String?,
    onVerifyAgeSuccess: () -> Unit,
    onCheckIdPhotoWithAi: (Uri) -> Unit,
    onPurchaseAdultModeWithDiamonds: () -> Unit,
    onVerifyOwnerPin: (String) -> Boolean,
    onOpenDiamondShop: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedMethod by remember { mutableStateOf(AdultVerifyMethod.BIRTH_DATE) }
    var dayInput by remember { mutableStateOf("") }
    var monthInput by remember { mutableStateOf("") }
    var yearInput by remember { mutableStateOf("") }
    var accessCodeInput by remember { mutableStateOf("") }
    var selectedIdPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }

    var logoTapCount by remember { mutableIntStateOf(0) }
    var lastLogoTapMs by remember { mutableLongStateOf(0L) }
    var showOwnerPinSection by remember { mutableStateOf(false) }
    var ownerPinInput by remember { mutableStateOf("") }
    var ownerPinError by remember { mutableStateOf<String?>(null) }

    val idPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedIdPhotoUri = uri
            localError = null
        }
    }

    val displayedError = localError ?: externalError

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = {
            Icon(
                imageVector = Icons.Rounded.VerifiedUser,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "VelvetChat",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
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
                                showOwnerPinSection = !showOwnerPinSection
                                ownerPinInput = ""
                                ownerPinError = null
                            }
                        }
                        .testTag("adult_dialog_velvet_title")
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (!isAgeVerified18Plus) {
                        "Verifikasi Mode Dewasa (18+)"
                    } else {
                        "Buka Mode Dewasa (18+)"
                    },
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Fitur utama VelvetChat adalah teman ngobrol & roleplay untuk semua suasana. Mode Dewasa (18+) bersifat opsional, memuat romansa dewasa terkendali tanpa deskripsi vulgar berlebihan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (showOwnerPinSection) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0x1FFBBF24),
                        border = BorderStroke(1.dp, Color(0x66FBBF24)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.WorkspacePremium,
                                    contentDescription = null,
                                    tint = Color(0xFFFBBF24),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Verifikasi Developer",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color(0xFFFDE68A)
                                )
                            }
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
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("adult_dialog_owner_pin_input")
                            )
                            Button(
                                onClick = {
                                    if (onVerifyOwnerPin(ownerPinInput)) {
                                        ownerPinInput = ""
                                        ownerPinError = null
                                    } else {
                                        ownerPinError = "Kredensial tidak cocok."
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("adult_dialog_owner_pin_submit")
                            ) {
                                Text("Verifikasi & Aktifkan")
                            }
                        }
                    }
                } else if (!isAgeVerified18Plus) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AdultVerifyMethod.entries.forEach { method ->
                            FilterChip(
                                selected = selectedMethod == method,
                                onClick = {
                                    selectedMethod = method
                                    accessCodeInput = ""
                                    localError = null
                                },
                                label = {
                                    Text(
                                        text = method.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    when (selectedMethod) {
                        AdultVerifyMethod.BIRTH_DATE -> {
                            Text(
                                text = "Masukkan tanggal lahir Anda (minimal usia 18 tahun):",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = dayInput,
                                    onValueChange = { v ->
                                        dayInput = v.filter { it.isDigit() }.take(2)
                                        localError = null
                                    },
                                    label = { Text("Tgl") },
                                    placeholder = { Text("DD") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("adult_dob_day_input")
                                )
                                OutlinedTextField(
                                    value = monthInput,
                                    onValueChange = { v ->
                                        monthInput = v.filter { it.isDigit() }.take(2)
                                        localError = null
                                    },
                                    label = { Text("Bln") },
                                    placeholder = { Text("MM") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("adult_dob_month_input")
                                )
                                OutlinedTextField(
                                    value = yearInput,
                                    onValueChange = { v ->
                                        yearInput = v.filter { it.isDigit() }.take(4)
                                        localError = null
                                    },
                                    label = { Text("Tahun") },
                                    placeholder = { Text("YYYY") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1.4f)
                                        .testTag("adult_dob_year_input")
                                )
                            }
                        }

                        AdultVerifyMethod.ID_PHOTO -> {
                            Text(
                                text = "Unggah foto bagian tanggal lahir pada kartu ID Anda (tidak disimpan ke server):",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            FilledTonalButton(
                                onClick = {
                                    idPhotoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("adult_pick_id_photo_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Badge,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    if (selectedIdPhotoUri == null) "Pilih Foto Bagian Tanggal Lahir ID"
                                    else "Ganti Foto ID"
                                )
                            }

                            selectedIdPhotoUri?.let { uri ->
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(uri)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = "Pratinjau foto tanggal lahir ID",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(110.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )

                                if (isApiKeyConfigured) {
                                    FilledTonalButton(
                                        onClick = { onCheckIdPhotoWithAi(uri) },
                                        enabled = !isCheckingIdPhoto,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("adult_verify_id_ai_button")
                                    ) {
                                        if (isCheckingIdPhoto) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Memeriksa foto ID…")
                                        } else {
                                            Text("Cek Otomatis dengan AI Pribadi")
                                        }
                                    }
                                }

                                Text(
                                    text = "Atau konfirmasi tanggal lahir yang tertera pada foto ID:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = dayInput,
                                        onValueChange = { v ->
                                            dayInput = v.filter { it.isDigit() }.take(2)
                                            localError = null
                                        },
                                        label = { Text("Tgl") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = monthInput,
                                        onValueChange = { v ->
                                            monthInput = v.filter { it.isDigit() }.take(2)
                                            localError = null
                                        },
                                        label = { Text("Bln") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = yearInput,
                                        onValueChange = { v ->
                                            yearInput = v.filter { it.isDigit() }.take(4)
                                            localError = null
                                        },
                                        label = { Text("Tahun") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1.4f)
                                    )
                                }
                            }
                        }

                        AdultVerifyMethod.ACCESS_CODE -> {
                            Text(
                                text = "Masukkan kode akses verifikasi 18+:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            OutlinedTextField(
                                value = accessCodeInput,
                                onValueChange = {
                                    accessCodeInput = it
                                    localError = null
                                },
                                label = { Text("Kode Akses 18+") },
                                placeholder = { Text("Masukkan kode verifikasi") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Key, contentDescription = null)
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("adult_access_code_input")
                            )
                        }
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Usia 18+ sudah terverifikasi.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }

                    if (!hasPermanentAdultAccess) {
                        Text(
                            text = "Membuka kunci Mode Dewasa (18+) berlaku selama 30 hari (1 bulan) dengan biaya ${DiamondEconomy.COST_ADULT_MODE_30_DAYS} Diamond (saldo kamu: ${DiamondEconomy.formatDiamonds(diamondBalance)} Diamond). Setelah 30 hari, mode otomatis terkunci kembali.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    } else if (isOwnerOrVip) {
                        Text(
                            text = "Mode Dewasa (18+) sudah terbuka permanen di akun Owner/VIP kamu. Aktifkan sekarang?",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        Text(
                            text = "Mode Dewasa (18+) aktif hingga ${DiamondEconomy.formatExpiryDate(adultModeExpiresAtMillis)} (masa berlaku 30 hari). Aktifkan sekarang?",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (!displayedError.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = displayedError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (showOwnerPinSection) {
                TextButton(onClick = { showOwnerPinSection = false }) {
                    Text("Kembali")
                }
            } else if (!isAgeVerified18Plus) {
                Button(
                    onClick = {
                        when (selectedMethod) {
                            AdultVerifyMethod.BIRTH_DATE -> {
                                val check = validateBirthDate18Plus(dayInput, monthInput, yearInput)
                                if (check.isSuccess) {
                                    localError = null
                                    onVerifyAgeSuccess()
                                } else {
                                    localError = check.exceptionOrNull()?.message
                                }
                            }

                            AdultVerifyMethod.ID_PHOTO -> {
                                val uri = selectedIdPhotoUri
                                if (uri == null) {
                                    localError = "Pilih foto bagian tanggal lahir ID terlebih dahulu."
                                } else if (yearInput.isNotBlank()) {
                                    val check = validateBirthDate18Plus(dayInput, monthInput, yearInput)
                                    if (check.isSuccess) {
                                        localError = null
                                        onVerifyAgeSuccess()
                                    } else {
                                        localError = check.exceptionOrNull()?.message
                                    }
                                } else if (isApiKeyConfigured) {
                                    onCheckIdPhotoWithAi(uri)
                                } else {
                                    localError = "Masukkan tanggal lahir dari foto ID Anda untuk verifikasi."
                                }
                            }

                            AdultVerifyMethod.ACCESS_CODE -> {
                                if (accessCodeInput.trim().uppercase(Locale.US) == AppSettings.ADULT_VERIFICATION_CODE) {
                                    localError = null
                                    onVerifyAgeSuccess()
                                } else {
                                    localError = "Kode akses tidak cocok. Gunakan kode verifikasi 18+ yang valid."
                                }
                            }
                        }
                    },
                    enabled = !isCheckingIdPhoto,
                    modifier = Modifier.testTag("adult_verify_submit_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Verifikasi 18+")
                }
            } else if (!hasPermanentAdultAccess && diamondBalance < DiamondEconomy.COST_ADULT_MODE_30_DAYS) {
                Button(
                    onClick = {
                        onDismiss()
                        onOpenDiamondShop()
                    },
                    modifier = Modifier.testTag("adult_go_diamond_shop_button")
                ) {
                    Icon(Icons.Rounded.Diamond, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Top-Up Diamond")
                }
            } else {
                Button(
                    onClick = onPurchaseAdultModeWithDiamonds,
                    modifier = Modifier.testTag("adult_unlock_confirm_button")
                ) {
                    Text(
                        if (hasPermanentAdultAccess) {
                            "Aktifkan Mode 18+"
                        } else {
                            "Buka 30 Hari (${DiamondEconomy.COST_ADULT_MODE_30_DAYS} 💎)"
                        }
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("adult_verify_cancel_button")
            ) {
                Text("Batal")
            }
        }
    )
}

fun validateBirthDate18Plus(
    dayStr: String,
    monthStr: String,
    yearStr: String
): Result<Unit> {
    val day = dayStr.toIntOrNull()
    val month = monthStr.toIntOrNull()
    val year = yearStr.toIntOrNull()
    val today = Calendar.getInstance()
    val currentYear = today.get(Calendar.YEAR)

    if (day == null || month == null || year == null || year < 1900 || year > currentYear) {
        return Result.failure(IllegalArgumentException("Masukkan tanggal, bulan, dan tahun lahir yang valid (DD/MM/YYYY)."))
    }
    if (month !in 1..12 || day !in 1..31) {
        return Result.failure(IllegalArgumentException("Tanggal atau bulan lahir tidak valid."))
    }

    val dob = Calendar.getInstance().apply {
        isLenient = false
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month - 1)
        set(Calendar.DAY_OF_MONTH, day)
    }

    val validDate = runCatching {
        dob.get(Calendar.YEAR)
        dob.get(Calendar.MONTH)
        dob.get(Calendar.DAY_OF_MONTH)
        true
    }.getOrDefault(false)
    if (!validDate) {
        return Result.failure(IllegalArgumentException("Tanggal lahir tersebut tidak ada di kalender."))
    }

    var age = today.get(Calendar.YEAR) - dob.get(Calendar.YEAR)
    if (today.get(Calendar.DAY_OF_YEAR) < dob.get(Calendar.DAY_OF_YEAR)) {
        age--
    }
    return if (age >= 18) {
        Result.success(Unit)
    } else {
        Result.failure(IllegalStateException("Usia terhitung $age tahun. Mode Dewasa (18+) hanya untuk usia 18 tahun ke atas."))
    }
}
