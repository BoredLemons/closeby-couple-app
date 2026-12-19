package com.closeby.app

import com.closeby.app.util.PairingCodeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingCodeUtilsTest {

    @Test
    fun generateCodeAlwaysProducesSixDigits() {
        repeat(25) {
            val code = PairingCodeUtils.generateCode()
            assertTrue("Expected 6 digits, got '$code'", PairingCodeUtils.isValidCode(code))
        }
    }

    @Test
    fun normalizeStripsNonDigitsAndLimitsToSix() {
        assertEquals("123456", PairingCodeUtils.normalize("12-34 5678"))
        assertEquals("42", PairingCodeUtils.normalize("a4b2"))
    }

    @Test
    fun isValidCodeRejectsShortLongOrAlphabetic() {
        assertFalse(PairingCodeUtils.isValidCode("12345"))
        assertFalse(PairingCodeUtils.isValidCode("1234567"))
        assertFalse(PairingCodeUtils.isValidCode("12a456"))
        assertTrue(PairingCodeUtils.isValidCode("007319"))
    }
}
