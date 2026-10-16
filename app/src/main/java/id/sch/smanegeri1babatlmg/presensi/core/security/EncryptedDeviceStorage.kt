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

private val Context.deviceDataStore: DataStore<Preferences> by preferencesDataStore(name = "device_secure_prefs")

@Singleton
class EncryptedDeviceStorage @Inject constructor(
    @ApplicationContext private val context: Context
) : SecureDeviceStorage {

    companion object {
        private val DEVICE_ID_KEY = stringPreferencesKey("encrypted_device_id")
        private val IV_KEY = stringPreferencesKey("device_id_iv")
        private const val KEY_ALIAS = "presensi_device_id_key"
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

    override fun getDeviceId(): Flow<String?> {
        return context.deviceDataStore.data.map { preferences ->
            val encryptedIdStr = preferences[DEVICE_ID_KEY]
            val ivStr = preferences[IV_KEY]
            if (encryptedIdStr != null && ivStr != null) {
                try {
                    val encryptedId = Base64.decode(encryptedIdStr, Base64.DEFAULT)
                    val iv = Base64.decode(ivStr, Base64.DEFAULT)
                    
                    val cipher = Cipher.getInstance(TRANSFORMATION)
                    val spec = GCMParameterSpec(128, iv)
                    cipher.init(Cipher.DECRYPT_MODE, getSecretKey(), spec)
                    
                    val decoded = cipher.doFinal(encryptedId)
                    String(decoded, Charsets.UTF_8)
                } catch (e: Exception) {
                    null
                }
            } else {
                null
            }
        }
    }

    override suspend fun saveDeviceId(deviceId: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getSecretKey())
        
        val encryptedBytes = cipher.doFinal(deviceId.toByteArray(Charsets.UTF_8))
        val iv = cipher.iv
        
        context.deviceDataStore.edit { prefs ->
            prefs[DEVICE_ID_KEY] = Base64.encodeToString(encryptedBytes, Base64.DEFAULT)
            prefs[IV_KEY] = Base64.encodeToString(iv, Base64.DEFAULT)
        }
    }
}
