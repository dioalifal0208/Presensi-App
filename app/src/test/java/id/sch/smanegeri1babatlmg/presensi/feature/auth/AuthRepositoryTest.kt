package id.sch.smanegeri1babatlmg.presensi.feature.auth

import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AuthResponse
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.TokenData
import id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider
import id.sch.smanegeri1babatlmg.presensi.feature.dashboard.FcmRegistrationRepository
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException

class AuthRepositoryTest {

    private lateinit var classUnderTest: AuthRepositoryImpl
    private lateinit var fakeApi: FakeAuthApi
    private lateinit var fakeStorage: FakeSecureTokenStorage
    private lateinit var tokenProvider: AuthTokenProvider
    private lateinit var fakeFcmRepository: FakeFcmRegistrationRepository

    @Before
    fun setup() {
        fakeApi = FakeAuthApi()
        fakeStorage = FakeSecureTokenStorage()
        tokenProvider = AuthTokenProvider()
        fakeFcmRepository = FakeFcmRegistrationRepository()
        classUnderTest = AuthRepositoryImpl(fakeApi, fakeStorage, tokenProvider, fakeFcmRepository)
    }

    @Test
    fun externalSessionInvalidationCannotReusePreviousUser() = runTest {
        fakeStorage.saveToken("account-A")
        tokenProvider.token = "account-A"
        fakeApi.meResult = Result.success(AuthResponse("success",
            id.sch.smanegeri1babatlmg.presensi.core.network.dto.UserResponseData(
                id.sch.smanegeri1babatlmg.presensi.core.network.dto.UserData(1, name = "A"))))
        assertEquals(1, (classUnderTest.checkSession() as AuthResult.Success).data.id)
        tokenProvider.token = null
        fakeStorage.clearToken()
        fakeApi.loginResult = Result.success(AuthResponse("success", TokenData("account-B")))
        fakeApi.meResult = Result.success(AuthResponse("success",
            id.sch.smanegeri1babatlmg.presensi.core.network.dto.UserResponseData(
                id.sch.smanegeri1babatlmg.presensi.core.network.dto.UserData(2, name = "B"))))
        classUnderTest.login("B", "test")
        assertEquals(2, (classUnderTest.checkSession() as AuthResult.Success).data.id)
    }

    @Test
    fun login_success_savesToken() = runTest {
        val result = classUnderTest.login("test", "test")
        
        assertTrue(result is AuthResult.Success)
        assertEquals("fake_token", fakeStorage.getToken().firstOrNull())
        assertEquals("fake_token", tokenProvider.token)
    }

    @Test
    fun login_http401_returnsInvalidCredentialsError() = runTest {
        fakeApi.loginResult = Result.failure(FakeAuthApi.createHttpException(401))
        
        val result = classUnderTest.login("test", "test")
        
        assertTrue(result is AuthResult.Error)
        assertEquals("Login gagal. Periksa kembali data Anda.", (result as AuthResult.Error).message)
    }

    @Test
    fun login_networkError_returnsNetworkUnavailable() = runTest {
        fakeApi.loginResult = Result.failure(IOException())
        
        val result = classUnderTest.login("test", "test")
        
        assertTrue(result is AuthResult.Error)
        assertEquals("Tidak dapat terhubung ke server.", (result as AuthResult.Error).message)
    }

    @Test
    fun login_timeoutError_returnsTimeoutError() = runTest {
        fakeApi.loginResult = Result.failure(SocketTimeoutException())
        
        val result = classUnderTest.login("test", "test")
        
        assertTrue(result is AuthResult.Error)
        assertEquals("Waktu koneksi habis. Coba lagi.", (result as AuthResult.Error).message)
    }
    
    @Test
    fun login_serverError_returnsServerError() = runTest {
        fakeApi.loginResult = Result.failure(FakeAuthApi.createHttpException(500))
        
        val result = classUnderTest.login("test", "test")
        
        assertTrue(result is AuthResult.Error)
        assertEquals("Server sedang mengalami gangguan (kode 500). Coba lagi nanti.", (result as AuthResult.Error).message)
    }

    @Test
    fun checkSession_http401_clearsTokenAndReturnsUnauthorized() = runTest {
        fakeStorage.saveToken("old_token")
        tokenProvider.token = "old_token"
        fakeApi.meResult = Result.failure(FakeAuthApi.createHttpException(401))
        
        val result = classUnderTest.checkSession()
        
        assertTrue(result is AuthResult.Error)
        val error = result as AuthResult.Error
        assertTrue(error.isUnauthorized)
        assertEquals("Sesi berakhir. Silakan masuk kembali.", error.message)
        assertEquals(null, fakeStorage.getToken().firstOrNull())
        assertEquals(null, tokenProvider.token)
    }

    @Test
    fun logout_success_clearsToken() = runTest {
        fakeStorage.saveToken("old_token")
        tokenProvider.token = "old_token"
        fakeApi.logoutResult = Result.success(Response.success(null))
        
        val result = classUnderTest.logout()
        
        assertTrue(result is AuthResult.Success)
        assertEquals(null, fakeStorage.getToken().firstOrNull())
        assertEquals(null, tokenProvider.token)
    }

    @Test
    fun logout_http401_clearsToken() = runTest {
        fakeStorage.saveToken("old_token")
        tokenProvider.token = "old_token"
        fakeApi.logoutResult = Result.success(Response.error(401, "{}".toResponseBody("application/json".toMediaType())))
        
        val result = classUnderTest.logout()
        
        assertTrue(result is AuthResult.Success)
        assertEquals(null, fakeStorage.getToken().firstOrNull())
        assertEquals(null, tokenProvider.token)
    }

    @Test
    fun logout_networkError_stillClearsToken() = runTest {
        fakeStorage.saveToken("old_token")
        tokenProvider.token = "old_token"
        fakeApi.logoutResult = Result.failure(IOException())
        
        val result = classUnderTest.logout()
        
        assertTrue(result is AuthResult.Success)
        assertEquals(null, fakeStorage.getToken().firstOrNull())
        assertEquals(null, tokenProvider.token)
    }

    @Test
    fun logout_fcmFailure_stillClearsSession() = runTest {
        fakeStorage.saveToken("old_token")
        tokenProvider.token = "old_token"
        fakeFcmRepository.unregisterFailure = IOException()

        val result = classUnderTest.logout()

        assertTrue(result is AuthResult.Success)
        assertEquals(null, fakeStorage.getToken().firstOrNull())
        assertEquals(null, tokenProvider.token)
    }

    @Test
    fun login_clientError_neverExposesServerBody() = runTest {
        fakeApi.loginResult = Result.failure(
            FakeAuthApi.createHttpException(422, "{\"message\":\"internal secret\"}")
        )

        val result = classUnderTest.login("test", "test")

        assertTrue(result is AuthResult.Error)
        assertEquals("Login gagal. Coba lagi atau periksa data Anda.", (result as AuthResult.Error).message)
    }

    @Test
    fun hasToken_populatesProvider() = runTest {
        fakeStorage.saveToken("saved_token")
        
        val hasToken = classUnderTest.hasToken()
        
        assertTrue(hasToken)
        assertEquals("saved_token", tokenProvider.token)
    }

    private class FakeFcmRegistrationRepository : FcmRegistrationRepository {
        var unregisterFailure: Exception? = null

        override suspend fun registerToken(token: String?): Boolean = true

        override suspend fun unregisterCurrentToken() {
            unregisterFailure?.let { throw it }
        }
    }
}
