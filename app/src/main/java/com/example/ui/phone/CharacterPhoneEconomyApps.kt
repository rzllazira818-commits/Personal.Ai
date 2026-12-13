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
    val charWorkRemainingSec = (((economy.characterLastWorkAt + 180_000L) - nowMs) / 1000L).coerceAtLeast(0L)
    val charGender = economy.profile.gender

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
                        Text("Pekerjaan ${character.name}", style = MaterialTheme.typography.labelSmall, color = Color(0xFFA78BFA))
                        Text(economy.characterJobTitle, style = MaterialTheme.typography.titleSmall, color = Color.White)
                    }
                    Surface(color = Color(0x2EA78BFA), shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = "+${CharacterPhoneEconomyEngine.formatRupiah(economy.profile.shiftIncomeRp)}/shift",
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
                        text = "Dompet Gabungan, Transfer Bersama, & Pinjaman Bank kini terbuka (keputusan tetap bergantung pada sifat & kesetiaan ${character.name}).",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD5E1)
                    )
                }
            }
        }

        // Married Features: Joint Wallet, Shared Transfer, & Bank Loans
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

            // Bank Loans & Installments
            Surface(
                color = Color(0xCC161F33),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0x66FBBF24)),
                modifier = Modifier.fillMaxWidth().testTag("bank_loan_card")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.AccountBalance, contentDescription = null, tint = Color(0xFFFBBF24), modifier = Modifier.size(18.dp))
                        Text("Bank Velvet • Pinjaman & Cicilan", style = MaterialTheme.typography.titleSmall, color = Color(0xFFFBBF24))
                    }
                    Text(
                        text = "Pengajuan kredit butuh persetujuan ${character.name} (minimal kesetiaan ${economy.profile.loanWillingMinLoyalty}%).",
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
                    Text("Selesai kerja: ${economy.userCompletedJobsCount}x shift", style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD5E1))
                }
                OutlinedButton(onClick = onOpenShop) {
                    Text("Ke Toko", color = Color(0xFFFACC15))
                }
            }
        }

        Text(
            text = "Selesaikan verifikasi kerja dengan teliti untuk mendapatkan upah Rupiah. Salah jawab membuat cooldown ulang tanpa bayaran.",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFCBD5E1)
        )

        missions.forEach { mission ->
            val lastDone = economy.missionCooldowns[mission.id] ?: 0L
            val remainingSec = (((lastDone + mission.cooldownMs) - nowMs) / 1000L).coerceAtLeast(0L)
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
                        Surface(color = Color(0x2E34D399), shape = RoundedCornerShape(10.dp)) {
                            Text(
                                text = CharacterPhoneEconomyEngine.formatRupiah(mission.rewardRp),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF34D399),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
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
                                Text("Kerjakan Shift (+${CharacterPhoneEconomyEngine.formatRupiah(mission.rewardRp)})")
                            }
                        }
                    }
                }
            }
        }
    }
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
                        text = "Kesetiaan ${character.name}: ${phoneData.loyaltyPercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFF472B6)
                    )
                }
                OutlinedButton(onClick = onOpenWorkMissions) {
                    Text("Cari Uang", color = Color(0xFF38BDF8))
                }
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
                        text = "Belum ada barang di tas hadiah. Beli barang di bawah lalu berikan kepada ${character.name} untuk melihat responsnya!",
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

        // Catalog Section
        Text("Second-hand & Toko Online (${character.name})", style = MaterialTheme.typography.titleSmall, color = Color.White)
        catalog.forEach { item ->
            val canAfford = economy.userWalletRp >= item.priceRp
            Surface(
                color = Color(0xCC161F33),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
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
                            Text("${item.sellerType} • ${item.categoryLabel}", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFACC15))
                        }
                        Text(
                            text = CharacterPhoneEconomyEngine.formatRupiah(item.priceRp),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (canAfford) Color(0xFF34D399) else Color(0xFFFCA5A5)
                        )
                    }
                    Text(item.description, style = MaterialTheme.typography.bodySmall, color = Color(0xFFCBD5E1))
                    Button(
                        onClick = { onBuyItem(item.id) },
                        enabled = canAfford,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF38BDF8),
                            contentColor = Color(0xFF060A14)
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("buy_item_${item.id}")
                    ) {
                        Text(
                            text = if (canAfford) {
                                "Beli Barang (${CharacterPhoneEconomyEngine.formatRupiah(item.priceRp)})"
                            } else {
                                "Saldo Kurang (${CharacterPhoneEconomyEngine.formatRupiah(item.priceRp)})"
                            }
                        )
                    }
                }
            }
        }
    }
}
