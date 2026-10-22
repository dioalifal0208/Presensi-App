package id.sch.smanegeri1babatlmg.presensi.core.network

import id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider
import id.sch.smanegeri1babatlmg.presensi.core.security.SecureTokenStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class AuthInterceptorTest {

    private lateinit var mockWebServer: MockWebServer
    private lateinit var tokenProvider: AuthTokenProvider
    private lateinit var tokenStorage: FakeSecureTokenStorage
    private lateinit var okHttpClient: OkHttpClient

    @Before
    fun setup() {
        mockWebServer = MockWebServer()
        mockWebServer.start()
        tokenProvider = AuthTokenProvider()
        tokenStorage = FakeSecureTokenStorage()
        okHttpClient = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(tokenProvider, tokenStorage, mockWebServer.url("/")))
            .build()
    }

    @After
    fun tearDown() {
        mockWebServer.shutdown()
    }

    @Test
    fun intercept_neverSendsTokenToAnotherOrigin() {
        val other = MockWebServer()
        other.start()
        try {
            other.enqueue(MockResponse().setResponseCode(200))
            tokenProvider.token = "must-not-leak"
            okHttpClient.newCall(Request.Builder().url(other.url("/photo")).build()).execute().use { }
            assertNull(other.takeRequest().getHeader("Authorization"))
        } finally { other.shutdown() }
    }

    @Test
    fun intercept_withoutToken_setsAcceptAndOmitsAuthorization() {
        mockWebServer.enqueue(MockResponse().setResponseCode(200))
        tokenProvider.token = null

        okHttpClient.newCall(
            Request.Builder().url(mockWebServer.url("/")).build()
        ).execute()

        val recordedRequest = mockWebServer.takeRequest()
        assertNull(recordedRequest.getHeader("Authorization"))
        assertEquals("application/json", recordedRequest.getHeader("Accept"))
    }

    @Test
    fun intercept_withToken_addsBearerAuthorizationAndAccept() {
        mockWebServer.enqueue(MockResponse().setResponseCode(200))
        tokenProvider.token = "unit-test-token"

        okHttpClient.newCall(
            Request.Builder().url(mockWebServer.url("/")).build()
        ).execute()

        val recordedRequest = mockWebServer.takeRequest()
        assertEquals("Bearer unit-test-token", recordedRequest.getHeader("Authorization"))
        assertEquals("application/json", recordedRequest.getHeader("Accept"))
    }

    @Test
    fun intercept_loadsBearerTokenFromSecureStorageWhenProviderIsEmpty() {
        mockWebServer.enqueue(MockResponse().setResponseCode(200))
        runBlocking { tokenStorage.saveToken("stored-token") }

        okHttpClient.newCall(
            Request.Builder().url(mockWebServer.url("/")).build()
        ).execute()

        val recordedRequest = mockWebServer.takeRequest()
        assertEquals("Bearer stored-token", recordedRequest.getHeader("Authorization"))
        assertEquals("stored-token", tokenProvider.token)
    }

    private class FakeSecureTokenStorage : SecureTokenStorage {
        private val token = MutableStateFlow<String?>(null)

        override fun getToken(): Flow<String?> = token

        override suspend fun saveToken(token: String) {
            this.token.value = token
        }

        override suspend fun clearToken() {
            token.value = null
        }
    }
}
