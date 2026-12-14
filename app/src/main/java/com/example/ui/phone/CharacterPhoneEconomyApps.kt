package com.example.ui.phone

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CharacterEntity
import com.example.data.local.CharacterGender
import kotlinx.coroutines.delay

@Composable
fun EconomyBankAppView(
    character: CharacterEntity,
    phoneData: CharacterPhoneData,
    economy: CharacterPhoneEconomyState,
    onTriggerCharacterWork: () -> Unit,
    onUpgradeCharacterJob: (Boolean) -> Unit,
    onMarryWithDowry: () -> Unit,
    onRequestJointWallet: () -> Unit,
    onSharedTransfer: (JointTransferAction, Long) -> Unit,
    onApplyBankLoan: (String) -> Unit,
    onPayBankLoan: (String, Boolean, Boolean) -> Unit,
    onOpenWorkMissions: () -> Unit,
    onOpenShop: () -> Unit
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
        }
    }

    var selectedTransferAmount by remember { mutableLongStateOf(100_000L) }
    val charWorkRemainingSec = (((economy.characterLastWorkAt + 150_000L) - nowMs) / 1000L).coerceAtLeast(0L)
    val charGender = economy.profile.gender
    val charShiftPay = CharacterPhoneEconomyEngine.computeCharacterShiftIncomeRp(economy)
    val charNextUpgradeCost = CharacterPhoneEconomyEngine.nextCharacterJobUpgradeCost(economy.characterJobLevel)
    val charPassivePerMin = CharacterPhoneEconomyEngine.computeCharacterPassivePerMinuteRp(economy)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
            .testTag("phone_economy_bank_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Isolation Notice
        Surface(
            color = Color(0x990F172A),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, Color(0x5538BDF8)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Ekonomi Virtual HP ${character.name}",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color(0xFF38BDF8)
                )
                Text(
                    text = "Rupiah virtual ini berdiri sendiri khusus di HP ${character.name} dan terpisah total dari saldo Berlian utama akunmu.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFCBD5E1)
                )
            }
        }

        // Separated Wallets Overview
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = Color(0xCC161F33),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0x6634D399)),
                modifier = Modifier
                    .weight(1f)
                    .testTag("user_virtual_wallet_card")
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(16.dp))
                        Text("Dompet Kamu", style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                    }
                    Text(
                        text = CharacterPhoneEconomyEngine.formatRupiah(economy.userWalletRp),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF34D399),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text("Hasil misi kerja di HP ini", style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                }
            }

            Surface(
                color = Color(0xCC161F33),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0x66F472B6)),
                modifier = Modifier
                    .weight(1f)
                    .testTag("character_virtual_wallet_card")
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color(0xFFF472B6), modifier = Modifier.size(16.dp))
                        Text("Dompet ${character.name}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(
                        text = CharacterPhoneEconomyEngine.formatRupiah(economy.characterWalletRp),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFFF472B6),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text("Penghasilan pribadi ${character.name}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // Quick Shortcuts: Misi Kerja & Toko Hadiah
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onOpenWorkMissions,
                modifier = Modifier.weight(1f).testTag("economy_open_work_button"),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Rounded.Work, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFF38BDF8))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Misi Kerja", color = Color.White, maxLines = 1)
            }
            OutlinedButton(
                onClick = onOpenShop,
                modifier = Modifier.weight(1f).testTag("economy_open_shop_button"),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Rounded.ShoppingBag, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFFFACC15))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Toko & Hadiah", color = Color.White, maxLines = 1)
            }
        }

        // Character Income & Work Activity Card
        Surface(
            color = Color(0xCC161F33),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color(0x55A78BFA)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val lvLabel = if (economy.characterJobLevel >= CharacterPhoneEconomyEngine.MAX_JOB_LEVEL) {
                            "Lv.5 MAX"
                        } else {
                            "Lv.${economy.characterJobLevel}"
                        }
                        Text("Pekerjaan ${character.name} • $lvLabel", style = MaterialTheme.typography.labelSmall, color = Color(0xFFA78BFA))
                        Text(economy.characterJobTitle, style = MaterialTheme.typography.titleSmall, color = Color.White)
                    }
                    Surface(color = Color(0x2EA78BFA), shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = "+${CharacterPhoneEconomyEngine.formatRupiah(charShiftPay)}/shift",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFE9D5FF),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Text(
                    text = economy.characterLastActivityNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFCBD5E1)
                )
                Button(
                    onClick = onTriggerCharacterWork,
                    enabled = charWorkRemainingSec == 0L,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6)),
                    modifier = Modifier.fillMaxWidth().testTag("trigger_character_work_button")
                ) {
                    Text(
                        text = if (charWorkRemainingSec > 0L) {
                            "Shift ${character.name} selesai • Tunggu ${charWorkRemainingSec}d"
                        } else {
                            "Jalankan Aktivitas Kerja ${character.name}"
                        }
                    )
                }

                if (charPassivePerMin > 0L) {
                    Surface(
                        color = Color(0x2B34D399),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0x5534D399)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "👑 Karier ${character.name} MAX! Penghasilan pasif +${CharacterPhoneEconomyEngine.formatRupiah(charPassivePerMin)}/menit otomatis mengalir ke dompetnya.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFA7F3D0),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                } else if (charNextUpgradeCost != null) {
                    val costText = CharacterPhoneEconomyEngine.formatRupiah(charNextUpgradeCost)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onUpgradeCharacterJob(false) },
                            enabled = economy.characterWalletRp >= charNextUpgradeCost,
                            modifier = Modifier.weight(1f).testTag("upgrade_char_own_button"),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Up Saldo Dia ($costText)",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (economy.characterWalletRp >= charNextUpgradeCost) Color(0xFFE9D5FF) else Color(0xFF64748B),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = { onUpgradeCharacterJob(true) },
                            enabled = economy.userWalletRp >= charNextUpgradeCost,
                            modifier = Modifier.weight(1f).testTag("upgrade_char_sponsor_button"),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Sponsori ($costText)",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (economy.userWalletRp >= charNextUpgradeCost) Color(0xFF34D399) else Color(0xFF64748B),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Marriage & Gender-Based Mahar Card
        Surface(
            color = Color(0xCC1E1B4B),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, if (economy.isMarried) Color(0x8834D399) else Color(0x88F472B6)),
            modifier = Modifier.fillMaxWidth().testTag("marriage_dowry_card")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (economy.isMarried) "💍 Status: Sudah Menikah" else "💐 Status: Belum Menikah",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (economy.isMarried) Color(0xFF34D399) else Color(0xFFF472B6)
                    )
                    Text(
                        text = "Kesetiaan ${phoneData.loyaltyPercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFCBD5E1)
                    )
                }

                if (!economy.isMarried) {
                    val dowryText = CharacterPhoneEconomyEngine.formatRupiah(economy.dowryAmountRp)
                    val ruleText = if (charGender == CharacterGender.FEMALE) {
                        "${character.name} adalah karakter perempuan. Jika menikah, KAMU memberikan mahar $dowryText kepada ${character.name} (syarat kesetiaan ≥ 45%)."
                    } else {
                        "${character.name} adalah karakter laki-laki. Jika menikah, KAMU menerima mahar $dowryText dari ${character.name} (syarat kesetiaan ≥ 45%)."
                    }
                    Text(ruleText, style = MaterialTheme.typography.bodySmall, color = Color(0xFFE2E8F0))
                    Button(
                        onClick = onMarryWithDowry,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEC4899)),
                        modifier = Modifier.fillMaxWidth().testTag("marry_with_dowry_button")
                    ) {
                        Text(
                            text = if (charGender == CharacterGender.FEMALE) {
                                "Menikah & Beri Mahar ($dowryText)"
                            } else {
                                "Menikah & Terima Mahar ($dowryText)"
                            }
                        )
                    }
                } else {
                    Text(
                        text = "Dompet Gabungan & Transfer Bersama kini terbuka (keputusan tetap bergantung pada sifat & kesetiaan ${character.name}).",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD5E1)
                    )
                }
            }
        }

        // Married Features: Joint Wallet & Shared Transfer
        if (economy.isMarried) {
            // Joint Wallet & Transfer
            Surface(
                color = Color(0xCC161F33),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0x6638BDF8)),
                modifier = Modifier.fillMaxWidth().testTag("joint_wallet_card")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = if (economy.isJointWalletEnabled) Icons.Rounded.SwapHoriz else Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(18.dp)
                            )
                            Text("Dompet Gabungan & Transfer", style = MaterialTheme.typography.titleSmall, color = Color.White)
                        }
                        Text(
                            text = CharacterPhoneEconomyEngine.formatRupiah(economy.jointWalletRp),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF38BDF8)
                        )
                    }

                    if (!economy.isJointWalletEnabled) {
                        Text(
                            text = "Ajukan penggabungan dompet ke ${character.name}. Dia bisa setuju atau menolak sesuai kepribadiannya (butuh kesetiaan min. ${economy.profile.minLoyaltyForJointWallet}%).",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1)
                        )
                        Button(
                            onClick = onRequestJointWallet,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                            modifier = Modifier.fillMaxWidth().testTag("request_joint_wallet_button")
                        ) {
                            Text("Ajukan Dompet Gabungan ke ${character.name}")
                        }
                    } else {
                        Text("Pilih nominal transfer:", style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(50_000L, 100_000L, 250_000L, 500_000L).forEach { nominal ->
                                val selected = selectedTransferAmount == nominal
                                Surface(
                                    onClick = { selectedTransferAmount = nominal },
                                    color = if (selected) Color(0xFF38BDF8) else Color(0xFF1E293B),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = "${nominal / 1000}rb",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) Color(0xFF060A14) else Color.White,
                                        modifier = Modifier.padding(vertical = 8.dp).fillMaxWidth(),
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onSharedTransfer(JointTransferAction.DEPOSIT_TO_JOINT, selectedTransferAmount) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Text("Setor Gabungan", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = { onSharedTransfer(JointTransferAction.WITHDRAW_FROM_JOINT, selectedTransferAmount) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Text("Tarik Gabungan", style = MaterialTheme.typography.labelSmall, color = Color.White)
                            }
                        }
                    }

                    // Partner-to-partner transfer always available while married
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onSharedTransfer(JointTransferAction.SEND_TO_CHARACTER, selectedTransferAmount) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Text("Kirim ke ${character.name}", style = MaterialTheme.typography.labelSmall, color = Color(0xFFF472B6), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { onSharedTransfer(JointTransferAction.ASK_FROM_CHARACTER, selectedTransferAmount) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Text("Minta Transfer", style = MaterialTheme.typography.labelSmall, color = Color(0xFF34D399), maxLines = 1)
                        }
                    }
                }
            }
        }

        // Bank Loans & Installments (Available both BEFORE and AFTER marriage)
        Surface(
            color = Color(0xCC161F33),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color(0x66FBBF24)),
            modifier = Modifier.fillMaxWidth().testTag("bank_loan_card")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.AccountBalance, contentDescription = null, tint = Color(0xFFFBBF24), modifier = Modifier.size(18.dp))
                    Text(
                        text = if (economy.isMarried) "Bank Velvet • Pinjaman Rumah Tangga" else "Bank Velvet • Pinjaman Pribadi",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color(0xFFFBBF24)
                    )
                }
                Text(
                    text = if (economy.isMarried) {
                        "Pengajuan kredit rumah tangga butuh persetujuan ${character.name} (minimal kesetiaan ${economy.profile.loanWillingMinLoyalty}%)."
                    } else {
                        "Pinjaman pribadi & modal kerja tersedia sebelum menikah! Limit besar tetap mempertimbangkan saran ${character.name}."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFCBD5E1)
                )

                    val activeLoans = economy.loans.filter { !it.isPaidOff }
                    if (activeLoans.isNotEmpty()) {
                        Text("Pinjaman Berjalan:", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        activeLoans.forEach { loan ->
                            Surface(
                                color = Color(0xFF0F172A),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, Color(0x55EF4444)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(loan.title, style = MaterialTheme.typography.titleSmall, color = Color.White)
                                    Text(
                                        text = "Bunga ${loan.interestPercent}% • Sisa Tagihan: ${CharacterPhoneEconomyEngine.formatRupiah(loan.remainingPayableRp)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFFCA5A5)
                                    )
                                    LinearProgressIndicator(
                                        progress = { loan.paidInstallments.toFloat() / loan.totalInstallments.coerceAtLeast(1) },
                                        color = Color(0xFFFBBF24),
                                        trackColor = Color(0xFF1E293B),
                                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
                                    )
                                    Text(
                                        text = "Cicilan ${loan.paidInstallments}/${loan.totalInstallments} (${CharacterPhoneEconomyEngine.formatRupiah(loan.installmentAmountRp)}/bayar)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF94A3B8)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                        Button(
                                            onClick = { onPayBankLoan(loan.id, false, false) },
                                            modifier = Modifier.weight(1f),
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                                        ) {
                                            Text("Bayar 1x (Dompetmu)", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        if (economy.isJointWalletEnabled) {
                                            OutlinedButton(
                                                onClick = { onPayBankLoan(loan.id, false, true) },
                                                modifier = Modifier.weight(1f),
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                                            ) {
                                                Text("Bayar (Gabungan)", style = MaterialTheme.typography.labelSmall, color = Color(0xFF38BDF8), maxLines = 1)
                                            }
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { onPayBankLoan(loan.id, true, false) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Lunasi Sekaligus (${CharacterPhoneEconomyEngine.formatRupiah(loan.remainingPayableRp)})", color = Color(0xFF34D399))
                                    }
                                }
                            }
                        }
                    }

                    Text("Ajukan Paket Pinjaman:", style = MaterialTheme.typography.labelMedium, color = Color.White)
                    CharacterPhoneEconomyEngine.getBankLoanOffers().forEach { offer ->
                        Surface(
                            color = Color(0xFF0F172A),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(offer.title, style = MaterialTheme.typography.titleSmall, color = Color.White)
                                    Text(offer.summary, style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD5E1))
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = { onApplyBankLoan(offer.id) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("Ajukan", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

        // Transaction Ledger
        Surface(
            color = Color(0xCC111827),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Mutasi Keuangan HP ${character.name}", style = MaterialTheme.typography.titleSmall, color = Color.White)
                economy.ledger.take(10).forEach { tx ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tx.title, style = MaterialTheme.typography.bodySmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(tx.actorLabel, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                        }
                        Text(
                            text = tx.amountText,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (tx.isPositive) Color(0xFF34D399) else Color(0xFFFCA5A5)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WorkMissionsAppView(
    character: CharacterEntity,
    economy: CharacterPhoneEconomyState,
    onCompleteMission: (String, Int) -> Unit,
    onUpgradeUserJob: () -> Unit,
    onOpenShop: () -> Unit
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
        }
    }

    var activeMissionId by remember { mutableStateOf<String?>(null) }
    val missions = remember(character.id) { CharacterPhoneEconomyEngine.getWorkMissionsForCharacter(character) }
    val currentTitle = CharacterPhoneEconomyEngine.userJobTitleForLevel(economy.userJobLevel)
    val currentMultiplier = CharacterPhoneEconomyEngine.jobIncomeMultiplierForLevel(economy.userJobLevel)
    val nextUpgrade = CharacterPhoneEconomyEngine.nextUserJobUpgrade(economy.userJobLevel)
    val (gearIncomeBonusPct, gearCooldownCutPct, gearPassiveBonus) = CharacterPhoneEconomyEngine.computeUserGearBonuses(
        character = character,
        ownedGearIds = economy.ownedWorkGearIds
    )
    val passivePerMin = CharacterPhoneEconomyEngine.computeUserPassivePerMinuteRp(character, economy)
    val virtualNowMs = VirtualClockHelper.computeVirtualNowMs(economy.virtualClockOffsetMs, nowMs)
    val virtualTimeLabel = VirtualClockHelper.formatTimeHHmm(virtualNowMs)
    val workStreak = economy.consecutiveWorkShiftsWithoutChat

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
            .testTag("phone_work_missions_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = Color(0xCC0F172A),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color(0x6634D399)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Dompet Kamu (HP ${character.name})", style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                    Text(
                        text = CharacterPhoneEconomyEngine.formatRupiah(economy.userWalletRp),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF34D399)
                    )
                    Text(
                        text = "Selesai kerja: ${economy.userCompletedJobsCount}x shift • Jam Virtual: $virtualTimeLabel WIB",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFCBD5E1)
                    )
                }
                OutlinedButton(onClick = onOpenShop) {
                    Text("Toko & Alat", color = Color(0xFFFACC15))
                }
            }
        }

        Surface(
            color = if (workStreak >= 2) Color(0x33F43F5E) else Color(0x2238BDF8),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, if (workStreak >= 2) Color(0x77FB7185) else Color(0x5538BDF8)),
            modifier = Modifier.fillMaxWidth().testTag("work_streak_warning_banner")
        ) {
            Text(
                text = when {
                    workStreak >= 2 ->
                        "⏳ Kamu sudah bekerja ${workStreak}x berturut-turut tanpa pulang ke obrolan! ${character.name} mulai kesepian dan kesetiaannya turun perlahan. Kembali ke obrolan untuk pulang kerja!"
                    workStreak == 1 ->
                        "🕒 Baru 1 shift selesai (${economy.lastWorkShiftTitle.ifBlank { "kerja" }}). ${character.name} menunggumu di obrolan; jika kerja terus tanpa pulang, kesetiaan bisa turun perlahan."
                    else ->
                        "🕒 Setiap shift kerja memajukan Jam Virtual HP. Kerja 1x aman, tapi kerja terus-menerus tanpa pulang ke obrolan membuat ${character.name} kesepian & menurunkan kesetiaan."
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (workStreak >= 2) Color(0xFFFECDD3) else Color(0xFFBAE6FD),
                modifier = Modifier.padding(12.dp)
            )
        }

        // Career Upgrade & MAX Passive Income Card
        Surface(
            color = Color(0xCC161F33),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                1.dp,
                if (passivePerMin > 0L) Color(0x8834D399) else Color(0x6638BDF8)
            ),
            modifier = Modifier.fillMaxWidth().testTag("user_career_upgrade_card")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (economy.userJobLevel >= CharacterPhoneEconomyEngine.MAX_JOB_LEVEL) {
                                "Karier Kamu • Lv.5 MAX 👑"
                            } else {
                                "Karier Kamu • Lv.${economy.userJobLevel}/${CharacterPhoneEconomyEngine.MAX_JOB_LEVEL}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (passivePerMin > 0L) Color(0xFF34D399) else Color(0xFF38BDF8)
                        )
                        Text(currentTitle, style = MaterialTheme.typography.titleSmall, color = Color.White)
                    }
                    Surface(
                        color = if (passivePerMin > 0L) Color(0x2E34D399) else Color(0x2E38BDF8),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Upah ${currentMultiplier}x",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (passivePerMin > 0L) Color(0xFF34D399) else Color(0xFF38BDF8),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                if (gearIncomeBonusPct > 0 || gearCooldownCutPct > 0 || gearPassiveBonus > 0L) {
                    Text(
                        text = "Bonus Alat Kerja Aktif: +$gearIncomeBonusPct% upah, -$gearCooldownCutPct% cooldown" +
                            if (gearPassiveBonus > 0L) ", +${CharacterPhoneEconomyEngine.formatRupiah(gearPassiveBonus)}/mnt pasif" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFACC15)
                    )
                }

                if (passivePerMin > 0L) {
                    Surface(
                        color = Color(0x2B34D399),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0x6634D399)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(18.dp))
                            Text(
                                text = "Penghasilan Pasif Aktif! Mengalir otomatis +${CharacterPhoneEconomyEngine.formatRupiah(passivePerMin)}/menit terus-menerus tanpa perlu kerja manual (cair tiap 15 detik).",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFA7F3D0)
                            )
                        }
                    }
                } else if (nextUpgrade != null) {
                    val enoughShifts = economy.userCompletedJobsCount >= nextUpgrade.minShiftsRequired
                    val enoughMoney = economy.userWalletRp >= nextUpgrade.costRp
                    Text(
                        text = "Target Lv.${nextUpgrade.nextLevel} (${nextUpgrade.nextTitle} • ${nextUpgrade.incomeMultiplier}x): " +
                            "min. ${nextUpgrade.minShiftsRequired}x shift & biaya ${CharacterPhoneEconomyEngine.formatRupiah(nextUpgrade.costRp)}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD5E1)
                    )
                    if (nextUpgrade.nextLevel == CharacterPhoneEconomyEngine.MAX_JOB_LEVEL) {
                        Text(
                            text = "💡 Lv.5 MAX membuka penghasilan pasif otomatis yang terus mengalir tanpa kerja!",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFDE047)
                        )
                    }
                    Button(
                        onClick = onUpgradeUserJob,
                        enabled = enoughShifts && enoughMoney,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                        modifier = Modifier.fillMaxWidth().testTag("upgrade_user_job_button")
                    ) {
                        Text(
                            text = when {
                                !enoughShifts -> "Butuh ${nextUpgrade.minShiftsRequired - economy.userCompletedJobsCount}x Shift Lagi"
                                !enoughMoney -> "Kurang Dana (${CharacterPhoneEconomyEngine.formatRupiah(nextUpgrade.costRp)})"
                                else -> "Upgrade ke Lv.${nextUpgrade.nextLevel} (${CharacterPhoneEconomyEngine.formatRupiah(nextUpgrade.costRp)})"
                            }
                        )
                    }
                }
            }
        }

        Text(
            text = "Selesaikan verifikasi kerja atau beli Perlengkapan Kerja di toko agar upah makin besar. Salah jawab membuat cooldown ulang tanpa bayaran.",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFCBD5E1)
        )

        missions.forEach { mission ->
            val effectiveReward = CharacterPhoneEconomyEngine.computeEffectiveMissionRewardRp(character, mission, economy)
            val effectiveCooldownMs = CharacterPhoneEconomyEngine.computeEffectiveMissionCooldownMs(character, mission, economy)
            val lastDone = economy.missionCooldowns[mission.id] ?: 0L
            val remainingSec = (((lastDone + effectiveCooldownMs) - nowMs) / 1000L).coerceAtLeast(0L)
            val unlocked = economy.userCompletedJobsCount >= mission.minJobsRequired
            val isExpanded = activeMissionId == mission.id

            Surface(
                color = Color(0xCC161F33),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    1.dp,
                    when {
                        !unlocked -> Color.White.copy(alpha = 0.08f)
                        remainingSec > 0L -> Color(0x55FBBF24)
                        else -> Color(0x6638BDF8)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("work_mission_${mission.id}")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mission.title, style = MaterialTheme.typography.titleSmall, color = Color.White)
                            Text(mission.description, style = MaterialTheme.typography.bodySmall, color = Color(0xFF94A3B8))
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Surface(color = Color(0x2E34D399), shape = RoundedCornerShape(10.dp)) {
                                Text(
                                    text = CharacterPhoneEconomyEngine.formatRupiah(effectiveReward),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFF34D399),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                            Surface(color = Color(0x2638BDF8), shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = "⏱ +${mission.durationLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF7DD3FC),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    when {
                        !unlocked -> {
                            Text(
                                text = "🔒 Terkunci: selesaikan minimal ${mission.minJobsRequired}x misi kerja dulu.",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFCA5A5)
                            )
                        }
                        remainingSec > 0L -> {
                            Text(
                                text = "⏳ Istirahat shift: tersedia lagi dalam ${remainingSec} detik",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFBBF24)
                            )
                        }
                        isExpanded -> {
                            Surface(
                                color = Color(0xFF0F172A),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, Color(0x5538BDF8)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(mission.challengeQuestion, style = MaterialTheme.typography.labelMedium, color = Color(0xFF38BDF8))
                                    mission.challengeOptions.forEachIndexed { optIdx, optText ->
                                        OutlinedButton(
                                            onClick = {
                                                activeMissionId = null
                                                onCompleteMission(mission.id, optIdx)
                                            },
                                            modifier = Modifier.fillMaxWidth().testTag("work_option_${mission.id}_$optIdx")
                                        ) {
                                            Text(optText, color = Color.White, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            Button(
                                onClick = { activeMissionId = mission.id },
                                modifier = Modifier.fillMaxWidth().testTag("start_work_${mission.id}")
                            ) {
                                Text("Kerjakan Shift (+${CharacterPhoneEconomyEngine.formatRupiah(effectiveReward)})")
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class ShopFilterMode(val label: String) {
    ALL("Semua"),
    WORK_GEAR("Alat Kerja"),
    GIFTS("Hadiah")
}

@Composable
fun InteractivePhoneShopAppView(
    character: CharacterEntity,
    phoneData: CharacterPhoneData,
    economy: CharacterPhoneEconomyState,
    onBuyItem: (String) -> Unit,
    onGiveGift: (String) -> Unit,
    onOpenWorkMissions: () -> Unit
) {
    val catalog = remember(character.id) { CharacterPhoneEconomyEngine.getShopCatalogForCharacter(character) }
    var filterMode by remember { mutableStateOf(ShopFilterMode.ALL) }
    val filteredCatalog = remember(catalog, filterMode) {
        when (filterMode) {
            ShopFilterMode.ALL -> catalog
            ShopFilterMode.WORK_GEAR -> catalog.filter { it.itemCategory == ShopItemCategory.WORK_GEAR }
            ShopFilterMode.GIFTS -> catalog.filter { it.itemCategory == ShopItemCategory.GIFT }
        }
    }
    val (gearBonusPct, gearCooldownCutPct, gearPassive) = CharacterPhoneEconomyEngine.computeUserGearBonuses(
        character = character,
        ownedGearIds = economy.ownedWorkGearIds
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
            .testTag("phone_interactive_shop_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Wallet + Loyalty
        Surface(
            color = Color(0xCC0F172A),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color(0x66FACC15)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Saldo Belanja Kamu", style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                    Text(
                        text = CharacterPhoneEconomyEngine.formatRupiah(economy.userWalletRp),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF34D399)
                    )
                    Text(
                        text = "Kesetiaan ${character.name}: ${phoneData.loyaltyPercent}% • Alat Kerja: ${economy.ownedWorkGearIds.size} aktif",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFF472B6)
                    )
                }
                OutlinedButton(onClick = onOpenWorkMissions) {
                    Text("Cari Uang", color = Color(0xFF38BDF8))
                }
            }
        }

        if (economy.ownedWorkGearIds.isNotEmpty()) {
            Surface(
                color = Color(0x2B38BDF8),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0x6638BDF8)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "🛠️ Perlengkapan Kerja Aktif: +$gearBonusPct% upah misi, -$gearCooldownCutPct% cooldown" +
                        if (gearPassive > 0L) ", +${CharacterPhoneEconomyEngine.formatRupiah(gearPassive)}/mnt pasif MAX" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFBAE6FD),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        // Inventory / Gift Bag Section
        Surface(
            color = Color(0xCC1E1B4B),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color(0x66F472B6)),
            modifier = Modifier.fillMaxWidth().testTag("gift_inventory_section")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = Color(0xFFF472B6), modifier = Modifier.size(18.dp))
                    Text(
                        text = "Tas Hadiah (${economy.inventory.sumOf { it.quantity }} barang siap diberikan)",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White
                    )
                }
                if (economy.inventory.isEmpty()) {
                    Text(
                        text = "Belum ada kado di tas hadiah. Beli hadiah di bawah untuk diberikan ke ${character.name}, atau beli Alat Kerja untuk melipatgandakan penghasilan!",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD5E1)
                    )
                } else {
                    economy.inventory.forEach { inv ->
                        Surface(
                            color = Color(0xFF0F172A),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${inv.name} (x${inv.quantity})", style = MaterialTheme.typography.titleSmall, color = Color.White)
                                    Text("${inv.sellerType} • Nilai ${CharacterPhoneEconomyEngine.formatRupiah(inv.priceRp)}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                                }
                                Button(
                                    onClick = { onGiveGift(inv.itemId) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEC4899)),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("give_gift_${inv.itemId}")
                                ) {
                                    Text("Berikan", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Catalog Section + Filter Pills
        Text("Second-hand & Toko Online (${character.name})", style = MaterialTheme.typography.titleSmall, color = Color.White)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ShopFilterMode.entries.forEach { mode ->
                val selected = filterMode == mode
                val tag = when (mode) {
                    ShopFilterMode.ALL -> "shop_filter_all"
                    ShopFilterMode.WORK_GEAR -> "shop_filter_gear"
                    ShopFilterMode.GIFTS -> "shop_filter_gifts"
                }
                Surface(
                    onClick = { filterMode = mode },
                    color = if (selected) Color(0xFF38BDF8) else Color(0xCC161F33),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, if (selected) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier.weight(1f).testTag(tag)
                ) {
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (selected) Color(0xFF060A14) else Color.White,
                        modifier = Modifier.padding(vertical = 10.dp).fillMaxWidth(),
                        maxLines = 1,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }

        filteredCatalog.forEach { item ->
            val isWorkGear = item.itemCategory == ShopItemCategory.WORK_GEAR
            val isOwnedGear = isWorkGear && item.id in economy.ownedWorkGearIds
            val canAfford = economy.userWalletRp >= item.priceRp
            Surface(
                color = Color(0xCC161F33),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    1.dp,
                    when {
                        isOwnedGear -> Color(0x8834D399)
                        isWorkGear -> Color(0x5538BDF8)
                        else -> Color.White.copy(alpha = 0.12f)
                    }
                ),
                modifier = Modifier.fillMaxWidth().testTag("shop_item_${item.id}")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.titleSmall, color = Color.White)
                            Text(
                                text = "${item.sellerType} • ${item.categoryLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isWorkGear) Color(0xFF38BDF8) else Color(0xFFFACC15)
                            )
                        }
                        if (isOwnedGear) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Sudah dimiliki",
                                tint = Color(0xFF34D399)
                            )
                        } else {
                            Text(
                                text = CharacterPhoneEconomyEngine.formatRupiah(item.priceRp),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (canAfford) Color(0xFF34D399) else Color(0xFFFCA5A5)
                            )
                        }
                    }
                    Text(item.description, style = MaterialTheme.typography.bodySmall, color = Color(0xFFCBD5E1))
                    Button(
                        onClick = { onBuyItem(item.id) },
                        enabled = !isOwnedGear && canAfford,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isWorkGear) Color(0xFF0284C7) else Color(0xFF38BDF8),
                            contentColor = if (isWorkGear) Color.White else Color(0xFF060A14)
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("buy_item_${item.id}")
                    ) {
                        Text(
                            text = when {
                                isOwnedGear -> "✅ Sudah Dimiliki • Efek Kerja Aktif"
                                canAfford && isWorkGear -> "Beli & Pasang Alat Kerja (${CharacterPhoneEconomyEngine.formatRupiah(item.priceRp)})"
                                canAfford -> "Beli Hadiah (${CharacterPhoneEconomyEngine.formatRupiah(item.priceRp)})"
                                else -> "Saldo Kurang (${CharacterPhoneEconomyEngine.formatRupiah(item.priceRp)})"
                            }
                        )
                    }
                }
            }
        }
    }
}
