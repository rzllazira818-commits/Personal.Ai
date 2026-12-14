package com.example

import com.example.data.local.CharacterEntity
import com.example.data.local.CharacterGender
import com.example.data.local.VoicePreset
import com.example.ui.phone.CharacterPhoneEconomyEngine
import com.example.ui.phone.FinancialPersonality
import com.example.ui.phone.InventoryGiftItem
import com.example.ui.phone.ShopItemTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CharacterPhoneEconomyUnitTest {

    private fun makeChar(
        id: String,
        name: String,
        prompt: String,
        preset: VoicePreset
    ): CharacterEntity = CharacterEntity(
        id = id,
        name = name,
        greeting = "Halo",
        systemPrompt = prompt,
        voicePreset = preset.name
    )

    @Test
    fun `different characters have distinct financial profiles and wallets`() {
        val matreChar = makeChar(
            id = "c1",
            name = "Natasha",
            prompt = "Wanita elegan, glamor, matre dan suka barang mewah",
            preset = VoicePreset.SERAK_SENSUAL
        )
        val warmChar = makeChar(
            id = "c2",
            name = "Alesha",
            prompt = "Gadis manis sederhana yang hangat dan penyayang",
            preset = VoicePreset.MANJA_LEMBUT
        )

        val p1 = CharacterPhoneEconomyEngine.deriveProfile(matreChar)
        val p2 = CharacterPhoneEconomyEngine.deriveProfile(warmChar)

        assertEquals(FinancialPersonality.MATRE_GLAMOUR, p1.personality)
        assertEquals(FinancialPersonality.HANGAT_SEDERHANA, p2.personality)
        assertNotEquals(p1.initialCharacterWalletRp, p2.initialCharacterWalletRp)
        assertTrue(p1.dowryAmountRp > p2.dowryAmountRp)
    }

    @Test
    fun `gender determines dowry direction and profile gender`() {
        val femaleChar = makeChar("f1", "Clara", "Idol ceria", VoicePreset.CERIA)
        val maleChar = makeChar("m1", "Kaelen", "Pria karismatik CEO", VoicePreset.COWOK_KARMIS)

        val fProfile = CharacterPhoneEconomyEngine.deriveProfile(femaleChar)
        val mProfile = CharacterPhoneEconomyEngine.deriveProfile(maleChar)

        assertEquals(CharacterGender.FEMALE, fProfile.gender)
        assertEquals(CharacterGender.MALE, mProfile.gender)
    }

    @Test
    fun `cheap gift lowers loyalty for matre character but raises for warm character`() {
        val cheapItem = InventoryGiftItem(
            itemId = "item_keychain",
            name = "Gantungan Kunci Diskon",
            sellerType = "Second-hand",
            priceRp = 25_000L,
            tier = ShopItemTier.MURAH_SIMPEL,
            quantity = 1
        )
        val matreChar = makeChar("c1", "Natasha", "Matre dan suka barang mewah", VoicePreset.SERAK_SENSUAL)
        val warmChar = makeChar("c2", "Alesha", "Sederhana dan tulus", VoicePreset.MANJA_LEMBUT)

        val matreEval = CharacterPhoneEconomyEngine.evaluateGiftReaction(
            character = matreChar,
            profile = CharacterPhoneEconomyEngine.deriveProfile(matreChar),
            currentLoyaltyPercent = 60,
            item = cheapItem
        )
        val warmEval = CharacterPhoneEconomyEngine.evaluateGiftReaction(
            character = warmChar,
            profile = CharacterPhoneEconomyEngine.deriveProfile(warmChar),
            currentLoyaltyPercent = 60,
            item = cheapItem
        )

        assertTrue(matreEval.loyaltyDelta < 0)
        assertFalse(matreEval.isPositive)
        assertTrue(warmEval.loyaltyDelta > 0)
        assertTrue(warmEval.isPositive)
    }

    @Test
    fun `joint wallet and bank loans depend on character personality and loyalty`() {
        val strictChar = makeChar("d1", "Damian", "Cowok dingin dan tegas", VoicePreset.COWOK_DINGIN)
        val strictProfile = CharacterPhoneEconomyEngine.deriveProfile(strictChar)

        val (jointDenied, _) = CharacterPhoneEconomyEngine.evaluateJointWalletRequest(
            character = strictChar,
            profile = strictProfile,
            currentLoyaltyPercent = 50
        )
        val (jointApproved, _) = CharacterPhoneEconomyEngine.evaluateJointWalletRequest(
            character = strictChar,
            profile = strictProfile,
            currentLoyaltyPercent = 80
        )

        assertFalse(jointDenied)
        assertTrue(jointApproved)

        val highRiskOffer = CharacterPhoneEconomyEngine.getBankLoanOffers().first { it.isHighRisk }
        val microOffer = CharacterPhoneEconomyEngine.getBankLoanOffers().first { !it.isHighRisk }

        // Even before marriage, safe micro loan is allowed while high-risk is restricted by strict character
        val (preMarriedMicroApproved, _) = CharacterPhoneEconomyEngine.evaluateLoanRequest(
            character = strictChar,
            profile = strictProfile,
            currentLoyaltyPercent = 40,
            isMarried = false,
            activeLoans = emptyList(),
            offer = microOffer
        )
        assertTrue(preMarriedMicroApproved)

        val (highRiskDenied, _) = CharacterPhoneEconomyEngine.evaluateLoanRequest(
            character = strictChar,
            profile = strictProfile,
            currentLoyaltyPercent = 90,
            isMarried = true,
            activeLoans = emptyList(),
            offer = highRiskOffer
        )
        assertFalse(highRiskDenied)
    }

    @Test
    fun `job level upgrades and work gear scale mission reward and passive income at max`() {
        val ch = makeChar("c_work", "Elena", "Dosen dan penulis tenang", VoicePreset.DEWASA_KEIBUAN)
        val initial = CharacterPhoneEconomyEngine.fromEntityOrInit(ch, null)
        val firstMission = CharacterPhoneEconomyEngine.getWorkMissionsForCharacter(ch).first()

        val baseReward = CharacterPhoneEconomyEngine.computeEffectiveMissionRewardRp(ch, firstMission, initial)
        val upgraded = initial.copy(
            userJobLevel = 3,
            ownedWorkGearIds = listOf("gear_courier_bag", "gear_mech_keyboard")
        )
        val boostedReward = CharacterPhoneEconomyEngine.computeEffectiveMissionRewardRp(ch, firstMission, upgraded)
        val boostedCooldown = CharacterPhoneEconomyEngine.computeEffectiveMissionCooldownMs(ch, firstMission, upgraded)

        assertTrue(boostedReward > baseReward)
        assertTrue(boostedCooldown < firstMission.cooldownMs)

        // Lv.5 MAX generates passive income continuously without manual work
        val maxState = upgraded.copy(
            userJobLevel = CharacterPhoneEconomyEngine.MAX_JOB_LEVEL,
            characterJobLevel = CharacterPhoneEconomyEngine.MAX_JOB_LEVEL,
            ownedWorkGearIds = listOf("gear_auto_studio"),
            lastPassiveIncomeAt = 1_000_000L
        )
        val (settled, accrued) = CharacterPhoneEconomyEngine.settlePassiveIncome(
            character = ch,
            state = maxState,
            nowMs = 1_000_000L + 60_000L // +1 minute (4 ticks)
        )
        assertTrue(accrued)
        assertEquals(
            maxState.userWalletRp + CharacterPhoneEconomyEngine.BASE_USER_PASSIVE_PER_MIN_RP + 15_000L,
            settled.userWalletRp
        )
        assertEquals(
            maxState.characterWalletRp + CharacterPhoneEconomyEngine.BASE_CHARACTER_PASSIVE_PER_MIN_RP,
            settled.characterWalletRp
        )
    }

    @Test
    fun `chat economy context summary reflects realtime balances and gear`() {
        val ch = makeChar("c_chat", "Kaelen", "Arsitek tegas", VoicePreset.COWOK_DINGIN)
        val state = CharacterPhoneEconomyEngine.fromEntityOrInit(ch, null).copy(
            userWalletRp = 750_000L,
            characterWalletRp = 2_400_000L,
            userJobLevel = CharacterPhoneEconomyEngine.MAX_JOB_LEVEL,
            ownedWorkGearIds = listOf("gear_courier_bag")
        )
        val summary = CharacterPhoneEconomyEngine.buildChatEconomyContextSummary(ch, state, loyaltyPercent = 65)

        assertTrue(summary.contains("750.000"))
        assertTrue(summary.contains("2.400.000"))
        assertTrue(summary.contains("Lv.5"))
        assertTrue(summary.contains("Tas Kurir Anti-Air"))
        assertTrue(summary.contains("mahar"))
    }

    @Test
    fun `phone loyalty actions lower loyalty below 50 percent and generate reaction`() {
        val ch = makeChar("c_loy", "Sienna", "Hangat dan penyayang", VoicePreset.MANJA_LEMBUT)
        val profile = CharacterPhoneEconomyEngine.deriveProfile(ch)

        val before = com.example.ui.phone.CharacterPhoneGenerator.computeLoyaltyProfile(
            character = ch,
            messages = emptyList(),
            economyLoyaltyDelta = 0
        )
        assertTrue(before.percent >= 50)

        val droppedDelta = (com.example.ui.phone.PhoneLoyaltyAction.BREAK_PROMISE.delta * 2)
            .coerceIn(CharacterPhoneEconomyEngine.MIN_LOYALTY_MODIFIER, CharacterPhoneEconomyEngine.MAX_LOYALTY_MODIFIER)
        val after = com.example.ui.phone.CharacterPhoneGenerator.computeLoyaltyProfile(
            character = ch,
            messages = emptyList(),
            economyLoyaltyDelta = droppedDelta
        )
        assertTrue(after.percent < 50)
        assertTrue(after.allowCheatingScenario)

        val reaction = CharacterPhoneEconomyEngine.evaluatePhoneLoyaltyAction(
            character = ch,
            profile = profile,
            action = com.example.ui.phone.PhoneLoyaltyAction.SNOOP_CONFRONT
        )
        assertTrue(reaction.contains("Sienna"))
    }

    @Test
    fun `work missions have virtual durations and repeated shifts without chat gently lower loyalty`() {
        val dynamicChar = makeChar("c_dyn", "Klara", "Ceria dan ekspresif", VoicePreset.CERIA)
        val loyalChar = makeChar("c_mutlak", "Hana", "Setia mutlak hanya padamu selamanya", VoicePreset.MANJA_LEMBUT)

        val missions = CharacterPhoneEconomyEngine.getWorkMissionsForCharacter(dynamicChar)
        assertEquals(60, missions.first().virtualDurationMinutes)
        assertEquals("1 Jam", missions.first().durationLabel)
        assertTrue(missions.all { it.virtualDurationMinutes >= 60 })

        assertEquals(0, CharacterPhoneEconomyEngine.evaluateWorkShiftLoyaltyDelta(1))
        assertEquals(-1, CharacterPhoneEconomyEngine.evaluateWorkShiftLoyaltyDelta(2))
        assertEquals(-2, CharacterPhoneEconomyEngine.evaluateWorkShiftLoyaltyDelta(3))
        assertEquals(-3, CharacterPhoneEconomyEngine.evaluateWorkShiftLoyaltyDelta(4))

        val cumulativeDelta = (1..4).sumOf { CharacterPhoneEconomyEngine.evaluateWorkShiftLoyaltyDelta(it) }
        assertEquals(-6, cumulativeDelta)

        val beforeDynamic = com.example.ui.phone.CharacterPhoneGenerator.computeLoyaltyProfile(dynamicChar, emptyList(), 0)
        val afterDynamic = com.example.ui.phone.CharacterPhoneGenerator.computeLoyaltyProfile(dynamicChar, emptyList(), cumulativeDelta)
        assertTrue(afterDynamic.percent < beforeDynamic.percent)

        val afterLoyal = com.example.ui.phone.CharacterPhoneGenerator.computeLoyaltyProfile(loyalChar, emptyList(), cumulativeDelta)
        assertTrue(afterLoyal.isAbsolutelyLoyal)
        assertFalse(afterLoyal.allowCheatingScenario)
        assertTrue(afterLoyal.percent >= 90)
    }
}
