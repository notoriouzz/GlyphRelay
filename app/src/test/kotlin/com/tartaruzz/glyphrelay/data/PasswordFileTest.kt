package com.tartaruzz.glyphrelay.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordFileTest {
    private val plain = "{\"test\": \"é😀\"}".toByteArray()

    @Test
    fun opensOnlyWithTheSamePassword() {
        val sealed = PasswordFile.seal(plain, "caf\u00E9 1234")
        assertTrue(PasswordFile.isSealed(sealed))
        assertFalse(PasswordFile.isSealed(plain))
        assertFalse(String(sealed, Charsets.ISO_8859_1).contains("test"))
        // Another keyboard may send the same letter as two characters.
        assertArrayEquals(plain, PasswordFile.open(sealed, "cafe\u0301 1234"))
        assertNull(PasswordFile.open(sealed, "wrong"))
        assertFalse(sealed.contentEquals(PasswordFile.seal(plain, "caf\u00E9 1234")))
    }

    @Test
    fun refusesEveryChangedPart() {
        val sealed = PasswordFile.seal(plain, "password")
        // Iterations, salt, nonce, text and tag.
        for (index in listOf(12, 15, 16, 32, 44, sealed.size - 1)) {
            val damaged = sealed.copyOf().also { it[index] = (it[index] + 1).toByte() }
            assertNull("byte $index", PasswordFile.open(damaged, "password"))
        }
        assertNull(PasswordFile.open(sealed.copyOf(sealed.size - 5), "password"))
        assertNull(PasswordFile.open(sealed.copyOf(46), "password"))
    }
}
