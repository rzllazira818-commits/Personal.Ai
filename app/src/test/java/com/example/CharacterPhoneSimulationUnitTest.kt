package com.example

import com.example.data.local.CharacterEntity
import com.example.data.local.VoicePreset
import com.example.data.preferences.DiamondEconomy
import com.example.ui.phone.CharacterPhoneData
import com.example.ui.phone.CharacterPhoneGenerator
import com.example.ui.phone.ChatPhoneBridgeHelper
import com.example.ui.phone.LeftAloneDetector
import com.example.ui.phone.LoyaltyProfile
import com.example.ui.phone.LoyaltyTierPolicy
import com.example.ui.phone.PhoneAppointmentItem
import com.example.ui.phone.PhoneAppointmentStorage
import com.example.ui.phone.PhoneMessageItem
import com.example.ui.phone.PhoneSyncPolicy
import com.example.ui.phone.VirtualClockHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CharacterPhoneSimulationUnitTest {

    private fun makeChar(
        id: String = "char_sim_1",
        name: String = "Klara",
        prompt: String = "Karakter hangat dan ekspresif"
    ) = CharacterEntity(
        id = id,
        name = name,
        greeting = "Halo",
        systemPrompt = prompt,
        voicePreset = VoicePreset.MANJA_LEMBUT.name
    )

    @Test
    fun `virtual clock shifts hours sets exact time and resets to WIB`() {
        val baseRealMs = 1_765_000_000_000L // fixed UTC epoch
        val plus1h = VirtualClockHelper.shiftOffsetHours(0L, 1)
        assertEquals(3_600_000L, plus1h)

        val plus3h = VirtualClockHelper.shiftOffsetHours(plus1h, 3)
        assertEquals(4 * 3_600_000L, plus3h)

        val exactOffset = VirtualClockHelper.computeOffsetForHourMinute(
            targetHour = 16,
            targetMinute = 45,
            currentOffsetMs = plus3h,
            realNowMs = baseRealMs
        )
        val virtualMs = VirtualClockHelper.computeVirtualNowMs(exactOffset, baseRealMs)
        assertEquals("16:45", VirtualClockHelper.formatTimeHHmm(virtualMs))
        assertEquals("Sore", VirtualClockHelper.getTimeOfDayLabel(virtualMs))

        val resetMs = VirtualClockHelper.computeVirtualNowMs(0L, baseRealMs)
        assertEquals(baseRealMs, resetMs)
    }

    @Test
    fun `loyalty tier policy covers all 6 tiers down to 10 percent and enforces Setia Mutlak vs Dinamis`() {
        val (d85, ruleMutlak) = LoyaltyTierPolicy.tierLabelAndDirective(85, isAbsolutelyLoyal = true)
        assertTrue(d85.contains("Hangat & Manis"))
        assertTrue(ruleMutlak.contains("SETIA MUTLAK") && ruleMutlak.contains("DILARANG"))

        val (d65, _) = LoyaltyTierPolicy.tierLabelAndDirective(65, isAbsolutelyLoyal = false)
        assertTrue(d65.contains("51%–79%"))

        val (d48, _) = LoyaltyTierPolicy.tierLabelAndDirective(48, isAbsolutelyLoyal = false)
        assertTrue(d48.contains("45%–50%"))

        val (d35, _) = LoyaltyTierPolicy.tierLabelAndDirective(35, isAbsolutelyLoyal = false)
        assertTrue(d35.contains("30%–44%"))

        val (d20, _) = LoyaltyTierPolicy.tierLabelAndDirective(20, isAbsolutelyLoyal = false)
        assertTrue(d20.contains("11%–29%"))

        val (dFloor, ruleDinamis) = LoyaltyTierPolicy.tierLabelAndDirective(3, isAbsolutelyLoyal = false)
        assertTrue(dFloor.contains("10%"))
        assertTrue(ruleDinamis.contains("NETRAL / DINAMIS"))
    }

    @Test
    fun `phone sync policy checks 5 daily coupons and 30 min cooldown requiring 20 diamonds`() {
        val now = 10_000_000L
        val firstFree = PhoneSyncPolicy.evaluate(
            lastPhoneSyncAt = 0L,
            dailyCouponsRemaining = DiamondEconomy.DAILY_FREE_PHONE_SYNC_COUPONS,
            nowMs = now
        )
        assertTrue(firstFree.canSyncFree)
        assertFalse(firstFree.requiresDiamondConfirmation)

        val duringCooldown = PhoneSyncPolicy.evaluate(
            lastPhoneSyncAt = now - (10 * 60_000L),
            dailyCouponsRemaining = 4,
            nowMs = now
        )
        assertFalse(duringCooldown.canSyncFree)
        assertTrue(duringCooldown.requiresDiamondConfirmation)
        assertTrue(duringCooldown.cooldownRemainingMs >= 19 * 60_000L)
        assertTrue(duringCooldown.reasonMessage.contains("20 Diamond"))

        val afterCooldown = PhoneSyncPolicy.evaluate(
            lastPhoneSyncAt = now - (31 * 60_000L),
            dailyCouponsRemaining = 1,
            nowMs = now
        )
        assertTrue(afterCooldown.canSyncFree)

        val zeroCoupons = PhoneSyncPolicy.evaluate(
            lastPhoneSyncAt = 0L,
            dailyCouponsRemaining = 0,
            nowMs = now
        )
        assertFalse(zeroCoupons.canSyncFree)
        assertTrue(zeroCoupons.requiresDiamondConfirmation)
    }

    @Test
    fun `append only phone merge keeps earlier 0800 messages above incoming 1230 messages`() {
        val base = CharacterPhoneData(
            characterName = "Klara",
            loyaltyPercent = 62,
            loyaltyStatus = "Cukup Terbuka (62%)",
            isAbsolutelyLoyal = false,
            batteryPercent = 82,
            signalLabel = "5G • VelvetNet",
            voiceMemoTitle = "Memo.m4a",
            voiceMemoDuration = "00:15",
            voiceMemoTranscript = "Pagi",
            diarySnippet = "Pagi",
            regularMessages = listOf(
                PhoneMessageItem("Nadia", "Pagi Klara, jam 08:00 sarapan yuk", "08:00", false)
            ),
            echoSecretChats = listOf(
                PhoneMessageItem("Raka", "Jangan lupa jam 15:00 ketemu di Kafe Senopati", "08:15", true)
            ),
            albumItems = emptyList(),
            callLogs = emptyList(),
            diaryEntries = emptyList(),
            bedsideNotes = emptyList(),
            mapLocations = emptyList(),
            screenActivities = emptyList(),
            contacts = emptyList()
        )
        val incoming = base.copy(
            regularMessages = listOf(
                PhoneMessageItem("Kamu", "Lagi ngapain siang ini?", "12:30", false)
            ),
            echoSecretChats = listOf(
                PhoneMessageItem("Raka", "Aku udah di Kafe Senopati ya", "12:30", true)
            )
        )

        val merged = CharacterPhoneGenerator.mergePhoneDataAppendOnly(base, incoming)
        assertEquals(2, merged.regularMessages.size)
        assertEquals("08:00", merged.regularMessages[0].time)
        assertEquals("12:30", merged.regularMessages[1].time)

        assertEquals(2, merged.echoSecretChats.size)
        assertEquals("08:15", merged.echoSecretChats[0].time)
        assertEquals("12:30", merged.echoSecretChats[1].time)
    }

    @Test
    fun `left alone detector and persistent appointments wire into simulation context with no-meta rule`() {
        val (left1, reason1) = LeftAloneDetector.detectTransition("Aku mandi dulu ya sebentar", false, "")
        assertTrue(left1)
        assertTrue(reason1.contains("mandi"))

        val (back1, _) = LeftAloneDetector.detectTransition("Aku udah selesai mandi nih", left1, reason1)
        assertFalse(back1)

        val refVirtualMs = 1_765_000_000_000L
        val dueAppt = PhoneAppointmentItem(
            partnerName = "Raka",
            venue = "Kafe Senopati",
            targetHour = 15,
            targetMinute = 0,
            targetEpochMs = refVirtualMs - 60_000L,
            topic = "Ketemu sore",
            isSecretEcho = true
        )
        val roundTrip = PhoneAppointmentStorage.parseJson(PhoneAppointmentStorage.toJson(listOf(dueAppt)))
        assertEquals(1, roundTrip.size)
        assertEquals(15, roundTrip[0].targetHour)

        val block = ChatPhoneBridgeHelper.buildSimulationContextBlock(
            character = makeChar(),
            loyaltyProfile = LoyaltyProfile(42, "Ragu (42%)", false, false, true),
            virtualNowMs = refVirtualMs,
            isLeftAlone = true,
            leftAloneReason = "Pengguna sedang pergi kerja",
            appointments = roundTrip,
            phoneData = null
        )
        assertTrue(block.contains("SEDANG SENDIRI / DITINGGAL SEMENTARA"))
        assertTrue(block.contains("30%–44%"))
        assertTrue(block.contains("Raka"))
        assertTrue(block.contains("DILARANG KERAS"))
    }

    @Test
    fun `work shifts advance virtual clock and inject returning home and loneliness context`() {
        val baseRealMs = 1_765_000_000_000L
        val startOffset = VirtualClockHelper.computeOffsetForHourMinute(13, 0, 0L, baseRealMs)
        val afterOneHourOffset = VirtualClockHelper.shiftOffsetMinutes(startOffset, 60)
        val virtualAfterWork = VirtualClockHelper.computeVirtualNowMs(afterOneHourOffset, baseRealMs)
        assertEquals("14:00", VirtualClockHelper.formatTimeHHmm(virtualAfterWork))

        val lonelyBlock = ChatPhoneBridgeHelper.buildSimulationContextBlock(
            character = makeChar(),
            loyaltyProfile = LoyaltyProfile(55, "Normal (55%)", false, false, false),
            virtualNowMs = virtualAfterWork,
            isLeftAlone = true,
            leftAloneReason = "Pengguna sedang bekerja (Kurir Antar Paket Harian, shift ke-3)",
            appointments = emptyList(),
            phoneData = null,
            consecutiveWorkShiftsWithoutChat = 3,
            lastWorkShiftTitle = "Kurir Antar Paket Harian"
        )
        assertTrue(lonelyBlock.contains("3 shift berturut-turut"))
        assertTrue(lonelyBlock.contains("kesepian"))

        val returnBlock = ChatPhoneBridgeHelper.buildSimulationContextBlock(
            character = makeChar(),
            loyaltyProfile = LoyaltyProfile(55, "Normal (55%)", false, false, false),
            virtualNowMs = virtualAfterWork,
            isLeftAlone = false,
            leftAloneReason = "",
            appointments = emptyList(),
            phoneData = null,
            pendingWorkReturnNote = "Pengguna baru saja pulang kerja (Kurir Antar Paket Harian) pada pukul 14:00 WIB"
        )
        assertTrue(returnBlock.contains("BARU SAJA PULANG KERJA"))
        assertTrue(returnBlock.contains("14:00 WIB"))
        assertTrue(returnBlock.contains("menekan tombol kerja di HP"))
    }
}
