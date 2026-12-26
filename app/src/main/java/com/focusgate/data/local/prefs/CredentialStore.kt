package com.focusgate.data.local.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.credentialDataStore: DataStore<Preferences> by preferencesDataStore(name = "focusgate_credentials")

/**
 * Stores the (already encrypted) credential blob.
 *
 * The plaintext PIN / password never reaches this class - only the encrypted payload
 * produced by [com.focusgate.data.security.CryptoManager].
 */
@Singleton
class CredentialStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val ENCRYPTED_PAYLOAD = stringPreferencesKey("encrypted_credential_payload")
    }

    val encryptedPayload: Flow<String?> = context.credentialDataStore.data
        .catch { throwable ->
            if (throwable is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw throwable
            }
        }
        .map { it[Keys.ENCRYPTED_PAYLOAD] }

    suspend fun setEncryptedPayload(payload: String) {
        context.credentialDataStore.edit { it[Keys.ENCRYPTED_PAYLOAD] = payload }
    }

    suspend fun clear() {
        context.credentialDataStore.edit { it.remove(Keys.ENCRYPTED_PAYLOAD) }
    }
}
