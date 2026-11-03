package id.sch.smanegeri1babatlmg.presensi.feature.auth

import id.sch.smanegeri1babatlmg.presensi.core.network.NetworkErrors
import id.sch.smanegeri1babatlmg.presensi.core.device.DeviceIdentity
import id.sch.smanegeri1babatlmg.presensi.core.device.NoDeviceIdentity
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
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
    private val fcmRegistrationRepository: FcmRegistrationRepository,
    private val deviceIdentity: DeviceIdentity = NoDeviceIdentity
) : AuthRepository {

    private val errorJson = Json { ignoreUnknownKeys = true; isLenient = true }

    // 🌟 PERBAIKAN: Brankas Memori (Cache) untuk menyimpan data user
    private var cachedUser: UserData? = null
    init { tokenProvider.onSessionChanged { cachedUser = null } }

    override suspend fun login(login: String, password: String): AuthResult<Unit> {
        return try {
            val response = authApi.login(
                LoginRequest(
                    login = login,
                    password = password,
                    deviceName = "PRESENSI SMABA Android",
                    deviceId = deviceIdentity.deviceId,
                    deviceModel = deviceIdentity.deviceModel.ifBlank { null }
                )
            )
            val token = response.data?.token
            if (!token.isNullOrBlank()) {
                tokenStorage.saveToken(token)
                tokenProvider.token = token
                kotlinx.coroutines.withTimeoutOrNull(5_000) {
                    try { fcmRegistrationRepository.registerToken() }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { /* Polling remains available without Firebase. */ }
                }

                // Baris 'cachedUser = response.data.user' dihapus dari sini

                AuthResult.Success(Unit)
            } else {
                AuthResult.Error("Login tidak dapat diproses. Coba lagi.")
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            val http = e as? HttpException
            when (http?.code()) {
                403 -> {
                    // Kunci perangkat: tampilkan pesan server apa adanya (berisi arahan menghubungi admin).
                    val root = errorObject(http.response()?.errorBody()?.string())
                    if (root.string("code") in DeviceLockCodes.ALL) {
                        AuthResult.Error(root.string("message") ?: "User sudah terdaftar pada device lain, kontak admin!")
                    } else {
                        AuthResult.Error(mapError(e, isLogin = true))
                    }
                }
                426 -> AuthResult.Error(
                    errorMessageOf(http) ?: "Versi aplikasi Anda sudah usang. Perbarui aplikasi untuk dapat login.",
                    updateRequired = true
                )
                else -> AuthResult.Error(mapError(e, isLogin = true))
            }
        }
    }

    private fun errorMessageOf(e: HttpException): String? =
        errorObject(e.response()?.errorBody()?.string()).string("message")

    private fun errorObject(raw: String?): JsonObject? =
        raw?.let { runCatching { errorJson.parseToJsonElement(it) as? JsonObject }.getOrNull() }

    private fun JsonObject?.string(key: String): String? =
        (this?.get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf(String::isNotBlank)

    override suspend fun checkSession(): AuthResult<UserData> {
        return try {
            if (!hasToken()) {
                return AuthResult.Error("Sesi belum dimulai. Silakan masuk.", isUnauthorized = true)
            }

            // 🌟 PERBAIKAN: Jika data user sudah ada di brankas RAM, kembalikan instan (0 detik)
            if (cachedUser != null) {
                return AuthResult.Success(cachedUser!!)
            }

            val generation = tokenProvider.generation
            val response = authApi.getMe()
            if (generation != tokenProvider.generation) return AuthResult.Error("Sesi berubah. Silakan masuk kembali.", true)
            val userData = response.data?.user
            if (userData != null) {
                cachedUser = userData // Simpan ke brankas
                AuthResult.Success(userData)
            } else {
                AuthResult.Error("SESSION RESPONSE - Missing data.user")
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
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
        val generation = tokenProvider.generation
        val token = tokenStorage.getToken().firstOrNull()
        if (generation != tokenProvider.generation) return !tokenProvider.token.isNullOrBlank()
        if (!token.isNullOrBlank()) {
            tokenProvider.publishIfCurrent(generation) { tokenProvider.token = token }
            return true
        }
        tokenProvider.token = null
        return false
    }

    override suspend fun clearSession() {
        tokenProvider.token = null
        kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { tokenStorage.clearToken() }
        cachedUser = null
    }

    private fun mapError(e: Exception, isLogin: Boolean): String {
        return when (e) {
            is HttpException -> when {
                e.code() == 401 && !isLogin -> "Sesi berakhir. Silakan masuk kembali."
                e.code() == 401 && isLogin -> "Login gagal. Periksa kembali data Anda."
                isLogin && (e.code() >= 500 || e.code() == 404 || e.code() == 429) -> NetworkErrors.httpMessage(e.code(), errorDetails())
                isLogin -> "Login gagal. Coba lagi atau periksa data Anda."
                else -> NetworkErrors.httpMessage(e.code(), errorDetails())
            }
            is IOException -> NetworkErrors.message(e)
            else -> errorDetails()
        }
    }

    private fun errorDetails(): String {
        return "Permintaan tidak dapat diproses. Coba lagi."
    }
}
