package id.sch.smanegeri1babatlmg.presensi.core.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "secure_prefs")

@Singleton
class EncryptedTokenStorage @Inject constructor(
    @ApplicationContext private val context: Context
) : SecureTokenStorage {

    companion object {
        private val TOKEN_KEY = stringPreferencesKey("encrypted_token")
        private val IV_KEY = stringPreferencesKey("token_iv")
        private const val KEY_ALIAS = "presensi_token_key"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }

    private val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply {
        load(null)
    }

    init {
        if (!keyStore.containsAlias(KEY_ALIAS)) {
            val keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEYSTORE
            )
            val keySpec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
            keyGenerator.init(keySpec)
            keyGenerator.generateKey()
        }
    }

    private fun getSecretKey(): SecretKey {
        return keyStore.getKey(KEY_ALIAS, null) as SecretKey
    }

    override fun getToken(): Flow<String?> {
        return context.dataStore.data.map { preferences ->
            val encryptedTokenStr = preferences[TOKEN_KEY]
            val ivStr = preferences[IV_KEY]
            if (encryptedTokenStr != null && ivStr != null) {
                try {
                    val encryptedToken = Base64.decode(encryptedTokenStr, Base64.DEFAULT)
                    val iv = Base64.decode(ivStr, Base64.DEFAULT)
                    
                    val cipher = Cipher.getInstance(TRANSFORMATION)
                    val spec = GCMParameterSpec(128, iv)
                    cipher.init(Cipher.DECRYPT_MODE, getSecretKey(), spec)
                    
                    val decoded = cipher.doFinal(encryptedToken)
                    String(decoded, Charsets.UTF_8)
                } catch (e: Exception) {
                    null
                }
            } else {
                null
            }
        }
    }

    override suspend fun saveToken(token: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getSecretKey())
        
        val encryptedBytes = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        val iv = cipher.iv
        
        context.dataStore.edit { prefs ->
            prefs[TOKEN_KEY] = Base64.encodeToString(encryptedBytes, Base64.DEFAULT)
            prefs[IV_KEY] = Base64.encodeToString(iv, Base64.DEFAULT)
        }
    }

    override suspend fun clearToken() {
        context.dataStore.edit { prefs ->
            prefs.remove(TOKEN_KEY)
            prefs.remove(IV_KEY)
        }
    }
}
