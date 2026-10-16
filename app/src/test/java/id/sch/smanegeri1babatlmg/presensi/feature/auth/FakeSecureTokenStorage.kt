package id.sch.smanegeri1babatlmg.presensi.feature.auth

import id.sch.smanegeri1babatlmg.presensi.core.security.SecureTokenStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeSecureTokenStorage : SecureTokenStorage {
    private val tokenFlow = MutableStateFlow<String?>(null)

    override fun getToken(): Flow<String?> = tokenFlow

    override suspend fun saveToken(token: String) {
        tokenFlow.value = token
    }

    override suspend fun clearToken() {
        tokenFlow.value = null
    }
}
