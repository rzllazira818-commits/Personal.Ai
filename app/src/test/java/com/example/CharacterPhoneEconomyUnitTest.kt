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
        val (highRiskDenied, _) = CharacterPhoneEconomyEngine.evaluateLoanRequest(
            character = strictChar,
            profile = strictProfile,
            currentLoyaltyPercent = 90,
            activeLoans = emptyList(),
            offer = highRiskOffer
        )
        assertFalse(highRiskDenied)
    }
}
