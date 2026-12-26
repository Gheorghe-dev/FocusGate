package com.focusgate.data.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Cryptographic helpers backed by the Android Keystore.
 *
 * Design:
 *  - A non-exportable AES-256-GCM key lives inside the Android Keystore and is used to
 *    encrypt the stored credential blob. The blob therefore never exists on disk in
 *    plaintext, and the key material cannot be extracted from the device.
 *  - The user's PIN / password is never stored. Only a PBKDF2-HMAC-SHA256 hash (with a
 *    random per-credential salt) is stored, inside that encrypted blob.
 *
 * Everything here works completely offline and without any third-party dependency.
 */
@Singleton
class CryptoManager @Inject constructor() {

    private val secureRandom = SecureRandom()

    /**
     * Encrypts [plainText] with the Keystore key and returns a Base64 blob that contains
     * the IV followed by the ciphertext.
     */
    fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val iv = cipher.iv
        val cipherText = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + cipherText.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(cipherText, 0, combined, iv.size, cipherText.size)
        return Base64.getEncoder().encodeToString(combined)
    }

    /** Reverses [encrypt]. Returns null when the blob cannot be decrypted. */
    fun decrypt(blob: String): String? = runCatching {
        val combined = Base64.getDecoder().decode(blob)
        require(combined.size > IV_LENGTH) { "ciphertext too short" }
        val iv = combined.copyOfRange(0, IV_LENGTH)
        val cipherText = combined.copyOfRange(IV_LENGTH, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(GCM_TAG_LENGTH, iv))
        String(cipher.doFinal(cipherText), Charsets.UTF_8)
    }.getOrNull()

    /** Creates a fresh random salt for a credential. */
    fun randomSalt(): ByteArray = ByteArray(SALT_LENGTH).also { secureRandom.nextBytes(it) }

    /**
     * Derives a PBKDF2-HMAC-SHA256 hash of [secret].
     *
     * The iteration count is deliberately high: the hash has to be resistant to brute
     * force even if an attacker manages to read the (encrypted) stored blob.
     */
    fun hash(secret: String, salt: ByteArray): String {
        val spec = PBEKeySpec(secret.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
        val derived = factory.generateSecret(spec).encoded
        return Base64.getEncoder().encodeToString(derived)
    }

    /** Constant-time comparison of two hash strings. */
    fun matches(secret: String, salt: ByteArray, expectedHash: String): Boolean {
        val actual = hash(secret, salt)
        return MessageDigest.isEqual(
            actual.toByteArray(Charsets.UTF_8),
            expectedHash.toByteArray(Charsets.UTF_8),
        )
    }

    /** Generates a readable recovery code, e.g. "K7FT-92QM". */
    fun newRecoveryCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val chars = CharArray(RECOVERY_LENGTH) { alphabet[secureRandom.nextInt(alphabet.length)] }
        return buildString {
            chars.forEachIndexed { index, c ->
                if (index == RECOVERY_LENGTH / 2) append('-')
                append(c)
            }
        }
    }

    /** True when the device has a working Android Keystore implementation. */
    fun isKeystoreAvailable(): Boolean = runCatching { secretKey(); true }.getOrDefault(false)

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "focusgate_credential_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_LENGTH = 12
        const val GCM_TAG_LENGTH = 128
        const val SALT_LENGTH = 16
        const val ITERATIONS = 120_000
        const val KEY_LENGTH_BITS = 256
        const val RECOVERY_LENGTH = 8
        const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    }
}
