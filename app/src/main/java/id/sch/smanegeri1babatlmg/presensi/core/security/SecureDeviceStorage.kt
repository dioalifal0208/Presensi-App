package id.sch.smanegeri1babatlmg.presensi.core.security

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import java.util.UUID

interface SecureDeviceStorage {
    fun getDeviceId(): Flow<String?>
    suspend fun saveDeviceId(deviceId: String)
}

/** ID instalasi aplikasi (installation_id): dibuat sekali lalu disimpan, dipakai presensi dan me/state. */
suspend fun SecureDeviceStorage.getOrCreateInstallationId(): String =
    getDeviceId().firstOrNull()?.takeIf(String::isNotBlank)
        ?: UUID.randomUUID().toString().also { saveDeviceId(it) }
