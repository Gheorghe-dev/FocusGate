package com.focusgate.data.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests for the credential hashing.
 *
 * The Keystore-backed encryption itself needs a real device, which is covered by the
 * instrumented test `SecurityRepositoryInstrumentedTest`.
 */
class CryptoManagerTest {

    private val cryptoManager = CryptoManager()

    @Test
    fun `the same secret produces the same hash for the same salt`() {
        val salt = cryptoManager.randomSalt()

        assertEquals(cryptoManager.hash("1234", salt), cryptoManager.hash("1234", salt))
    }

    @Test
    fun `a different secret produces a different hash`() {
        val salt = cryptoManager.randomSalt()

        assertNotEquals(cryptoManager.hash("1234", salt), cryptoManager.hash("1235", salt))
    }

    @Test
    fun `a different salt produces a different hash`() {
        assertNotEquals(
            cryptoManager.hash("1234", cryptoManager.randomSalt()),
            cryptoManager.hash("1234", cryptoManager.randomSalt()),
        )
    }

    @Test
    fun `matches accepts the right secret and rejects a wrong one`() {
        val salt = cryptoManager.randomSalt()
        val hash = cryptoManager.hash("my-pin", salt)

        assertTrue(cryptoManager.matches("my-pin", salt, hash))
        assertFalse(cryptoManager.matches("my-pinx", salt, hash))
    }

    @Test
    fun `salts are random`() {
        assertNotEquals(
            cryptoManager.randomSalt().toList(),
            cryptoManager.randomSalt().toList(),
        )
    }

    @Test
    fun `recovery codes are readable and unique`() {
        val first = cryptoManager.newRecoveryCode()
        val second = cryptoManager.newRecoveryCode()

        assertEquals(9, first.length) // 8 characters plus the dash
        assertTrue(first.contains('-'))
        assertEquals(first, first.uppercase())
        assertNotEquals(first, second)
    }
}
