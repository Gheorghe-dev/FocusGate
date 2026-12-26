package com.focusgate.data.security

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.focusgate.data.local.prefs.CredentialStore
import com.focusgate.data.repository.SecurityRepository
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented test for the credential storage.
 *
 * The Android Keystore only exists on a real device (or emulator), so this test proves
 * that the whole round trip - set, verify, recover - works with the real Keystore.
 */
@RunWith(AndroidJUnit4::class)
class SecurityRepositoryInstrumentedTest {

    private lateinit var credentialStore: CredentialStore
    private lateinit var repository: SecurityRepository

    @Before
    fun setUp() {
        credentialStore = CredentialStore(ApplicationProvider.getApplicationContext())
        repository = SecurityRepository(credentialStore, CryptoManager())
    }

    @After
    fun tearDown() {
        runBlocking { repository.clearCredential() }
    }

    @Test
    fun aCredentialCanBeSetAndVerified() = runBlocking {
        val result = repository.setCredential("4711")
        assertTrue(result.isSuccess)

        val recoveryCode = result.getOrNull()
        assertNotNull(recoveryCode)
        assertTrue(repository.verify("4711"))
        assertFalse(repository.verify("4712"))
    }

    @Test
    fun theRecoveryCodeWorks() = runBlocking {
        val recoveryCode = repository.setCredential("4711").getOrNull()!!

        assertTrue(repository.verifyRecoveryCode(recoveryCode))
        assertFalse(repository.verifyRecoveryCode("WRONG-CODE"))
    }

    @Test
    fun theCredentialCanBeChanged() = runBlocking {
        repository.setCredential("4711")

        val result = repository.changeCredential("4711", "9000")

        assertTrue(result.isSuccess)
        assertTrue(repository.verify("9000"))
        assertFalse(repository.verify("4711"))
    }

    @Test
    fun aWrongOldCredentialIsRejected() = runBlocking {
        repository.setCredential("4711")

        val result = repository.changeCredential("0000", "9000")

        assertFalse(result.isSuccess)
        assertTrue(repository.verify("4711"))
    }

    @Test
    fun theCredentialCanBeRemoved() = runBlocking {
        repository.setCredential("4711")
        assertTrue(repository.hasCredential())

        repository.clearCredential()

        assertFalse(repository.hasCredential())
        assertFalse(repository.verify("4711"))
    }

    @Test
    fun theStoredPayloadIsNotThePlaintext() = runBlocking {
        repository.setCredential("secret-pin-1234")

        val payload = credentialStore.encryptedPayload.firstOrNull()
        assertNotNull(payload)
        assertFalse(payload!!.contains("secret-pin-1234"))
    }
}
