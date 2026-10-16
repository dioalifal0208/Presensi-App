package id.sch.smanegeri1babatlmg.presensi.feature.auth

import id.sch.smanegeri1babatlmg.presensi.core.network.api.AuthApi
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.LoginRequest
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.UserData
import id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider
import id.sch.smanegeri1babatlmg.presensi.core.security.SecureTokenStorage
import id.sch.smanegeri1babatlmg.presensi.feature.dashboard.FcmRegistrationRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.firstOrNull
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import javax.inject.Inject
import javax.inject.Singleton

interface AuthRepository {
    suspend fun login(login: String, password: String): AuthResult<Unit>
    suspend fun checkSession(): AuthResult<UserData>
    suspend fun logout(): AuthResult<Unit>
    suspend fun hasToken(): Boolean
    suspend fun clearSession()
}

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val authApi: AuthApi,
    private val tokenStorage: SecureTokenStorage,
    private val tokenProvider: AuthTokenProvider,
    private val fcmRegistrationRepository: FcmRegistrationRepository
) : AuthRepository {

    // 🌟 PERBAIKAN: Brankas Memori (Cache) untuk menyimpan data user
    private var cachedUser: UserData? = null

    override suspend fun login(login: String, password: String): AuthResult<Unit> {
        return try {
            val response = authApi.login(
                LoginRequest(login = login, password = password, deviceName = "PRESENSI SMABA Android")
            )
            val token = response.data?.token
            if (!token.isNullOrBlank()) {
                tokenProvider.token = token
                tokenStorage.saveToken(token)

                // Baris 'cachedUser = response.data.user' dihapus dari sini

                AuthResult.Success(Unit)
            } else {
                AuthResult.Error("Login tidak dapat diproses. Coba lagi.")
            }
        } catch (e: Exception) {
            AuthResult.Error(mapError(e, isLogin = true))
        }
    }

    override suspend fun checkSession(): AuthResult<UserData> {
        return try {
            if (!hasToken()) {
                return AuthResult.Error("Sesi belum dimulai. Silakan masuk.", isUnauthorized = true)
            }

            // 🌟 PERBAIKAN: Jika data user sudah ada di brankas RAM, kembalikan instan (0 detik)
            if (cachedUser != null) {
                return AuthResult.Success(cachedUser!!)
            }

            val response = authApi.getMe()
            val userData = response.data?.user
            if (userData != null) {
                cachedUser = userData // Simpan ke brankas
                AuthResult.Success(userData)
            } else {
                AuthResult.Error("SESSION RESPONSE - Missing data.user")
            }
        } catch (e: Exception) {
            val isUnauthorized = (e as? HttpException)?.code() == 401
            if (isUnauthorized) {
                clearSession()
                AuthResult.Error("Sesi berakhir. Silakan masuk kembali.", isUnauthorized = true)
            } else {
                AuthResult.Error(mapError(e, isLogin = false))
            }
        }
    }

    override suspend fun logout(): AuthResult<Unit> {
        val hasToken = hasToken()
        try {
            if (hasToken) {
                try {
                    fcmRegistrationRepository.unregisterCurrentToken()
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    // FCM cleanup is best-effort and must not keep a user signed in.
                }
                try {
                    authApi.logout()
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    // Local logout takes precedence when the device is offline.
                }
            }
        } finally {
            clearSession()
        }
        return AuthResult.Success(Unit)
    }

    override suspend fun hasToken(): Boolean {
        val token = tokenStorage.getToken().firstOrNull()
        if (!token.isNullOrBlank()) {
            tokenProvider.token = token
            return true
        }
        return false
    }

    override suspend fun clearSession() {
        tokenProvider.token = null
        tokenStorage.clearToken()
        cachedUser = null
    }

    private fun mapError(e: Exception, isLogin: Boolean): String {
        return when (e) {
            is HttpException -> when {
                e.code() == 401 && !isLogin -> "Sesi berakhir. Silakan masuk kembali."
                e.code() == 401 && isLogin -> "Login gagal. Periksa kembali data Anda."
                isLogin && e.code() >= 500 -> "Terjadi gangguan pada server. Coba lagi nanti."
                isLogin -> "Login gagal. Coba lagi atau periksa data Anda."
                else -> errorDetails()
            }
            is SocketTimeoutException -> "Waktu koneksi habis. Coba lagi."
            is IOException -> "Tidak dapat terhubung ke server."
            else -> errorDetails()
        }
    }

    private fun errorDetails(): String {
        return "Permintaan tidak dapat diproses. Coba lagi."
    }
}
