package id.sch.smanegeri1babatlmg.presensi.core.security

import kotlinx.coroutines.flow.Flow

interface SecureDeviceStorage {
    fun getDeviceId(): Flow<String?>
    suspend fun saveDeviceId(deviceId: String)
}
