package com.focusgate.data.repository

import com.focusgate.data.local.prefs.CredentialStore
import com.focusgate.data.security.CryptoManager
import java.util.Base64
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Owns the optional PIN / password that protects critical settings.
 *
 * The credential is never stored in plaintext: only a PBKDF2 hash (salted) wrapped in an
 * Android Keystore-encrypted blob is persisted.
 */
@Singleton
class SecurityRepository @Inject constructor(
    private val credentialStore: CredentialStore,
    private val cryptoManager: CryptoManager,
) {

    private data class Payload(
        val salt: String,
        val hash: String,
        val recoveryHash: String,
        val createdAt: Long,
    ) {
        fun serialize(): String = listOf(salt, hash, recoveryHash, createdAt.toString()).joinToString(SEPARATOR)

        companion object {
            fun parse(raw: String): Payload? {
                val parts = raw.split(SEPARATOR)
                if (parts.size != 4) return null
                return Payload(
                    salt = parts[0],
                    hash = parts[1],
                    recoveryHash = parts[2],
                    createdAt = parts[3].toLongOrNull() ?: 0L,
                )
            }
        }
    }

    private val _isEnabled = MutableStateFlow(false)
    val isEnabled: Flow<Boolean> = _isEnabled.asStateFlow()

    private val _keystoreAvailable = MutableStateFlow(true)
    val keystoreAvailable: Flow<Boolean> = _keystoreAvailable.asStateFlow()

    /** True when a credential is configured on this device. */
    suspend fun hasCredential(): Boolean = loadPayload() != null

    /**
     * Creates a credential and returns the recovery code that the user must store
     * somewhere safe. The recovery code is shown exactly once.
     */
    suspend fun setCredential(secret: String): Result<String> {
        if (secret.length < 4) {
            return Result.failure(IllegalArgumentException("Use at least 4 characters"))
        }
        val recoveryCode = cryptoManager.newRecoveryCode()
        val salt = cryptoManager.randomSalt()
        val hash = cryptoManager.hash(secret, salt)
        val recoveryHash = cryptoManager.hash(recoveryCode, salt)
        val payload = Payload(
            salt = Base64.getEncoder().encodeToString(salt),
            hash = hash,
            recoveryHash = recoveryHash,
            createdAt = System.currentTimeMillis(),
        )
        val encrypted = try {
            cryptoManager.encrypt(payload.serialize())
        } catch (error: Exception) {
            // The Android Keystore refused to encrypt, so no credential can be stored.
            _keystoreAvailable.value = false
            return Result.failure(
                IllegalStateException("The Android Keystore is unavailable on this device", error),
            )
        }
        credentialStore.setEncryptedPayload(encrypted)
        _isEnabled.value = true
        return Result.success(recoveryCode)
    }

    /** Verifies a secret against the stored credential. */
    suspend fun verify(secret: String): Boolean {
        val payload = loadPayload() ?: return false
        val salt = Base64.getDecoder().decode(payload.salt)
        return cryptoManager.matches(secret, salt, payload.hash)
    }

    /** Verifies a recovery code. Used by the "forgot PIN" recovery flow. */
    suspend fun verifyRecoveryCode(code: String): Boolean {
        val payload = loadPayload() ?: return false
        val salt = Base64.getDecoder().decode(payload.salt)
        return cryptoManager.matches(code.trim().uppercase(), salt, payload.recoveryHash)
    }

    /** Replaces the credential; the old recovery code stops working. */
    suspend fun changeCredential(oldSecret: String, newSecret: String): Result<String> {
        if (!verify(oldSecret)) return Result.failure(IllegalArgumentException("The current credential is incorrect"))
        return setCredential(newSecret)
    }

    /** Removes the credential entirely. */
    suspend fun clearCredential() {
        credentialStore.clear()
        _isEnabled.value = false
    }

    /** Emits whether a credential exists, refreshing the cached value. */
    suspend fun refreshEnabledState(): Boolean {
        val enabled = credentialStore.encryptedPayload.first() != null
        _isEnabled.value = enabled
        return enabled
    }

    val enabledFlow: Flow<Boolean> = credentialStore.encryptedPayload.map { it != null }

    private suspend fun loadPayload(): Payload? {
        val encrypted = credentialStore.encryptedPayload.first() ?: return null
        val plain = cryptoManager.decrypt(encrypted) ?: return null
        return Payload.parse(plain)
    }

    private companion object {
        const val SEPARATOR = "\u001E"
    }
}
