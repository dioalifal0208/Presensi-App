package id.sch.smanegeri1babatlmg.presensi.core.security

import kotlinx.coroutines.flow.Flow

interface SecureTokenStorage {
    fun getToken(): Flow<String?>
    suspend fun saveToken(token: String)
    suspend fun clearToken()
}
