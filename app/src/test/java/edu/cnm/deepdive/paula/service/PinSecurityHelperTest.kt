package edu.cnm.deepdive.paula.service

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class PinSecurityHelperTest {

    @Test
    fun hashPin_producesSaltHashFormatWithUniqueSalts() {
        val pin = "1234"
        val firstHash = PinSecurityHelper.hashPin(pin)
        val secondHash = PinSecurityHelper.hashPin(pin)
        assertNotEquals(firstHash, secondHash)
        assertTrue(firstHash.contains(":"))
        assertTrue(secondHash.contains(":"))
    }

    @Test
    fun verifyPin_returnsTrueForMatchingPinAndFalseForWrongPinOrBlankNullStoredHash() {
        val pin = "1234"
        val storedHash = PinSecurityHelper.hashPin(pin)
        assertTrue(PinSecurityHelper.verifyPin(pin, storedHash))
        assertFalse(PinSecurityHelper.verifyPin("wrongPin", storedHash))
        assertFalse(PinSecurityHelper.verifyPin(pin, ""))
        assertFalse(PinSecurityHelper.verifyPin(pin, null))
    }

    @Test
    fun verifyPin_verifiesLegacy64CharUnsaltedSHA256HexHashAndNeedsUpgradeReturnsTrueForLegacyHash() {
        val pin = "1234"
        val legacyHash = "03ac674216f3e15c761ee1a5e255f067953623c8b388b4459e13f978d7c846f4"
        assertTrue(PinSecurityHelper.verifyPin(pin, legacyHash))
        assertTrue(PinSecurityHelper.needsUpgrade(legacyHash))
        val pbkdf2Hash = PinSecurityHelper.hashPin(pin)
        assertFalse(PinSecurityHelper.needsUpgrade(pbkdf2Hash))
    }
}