package id.sch.smanegeri1babatlmg.presensi.core.network

import id.sch.smanegeri1babatlmg.presensi.core.network.api.WorkcodeApi
import id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider
import id.sch.smanegeri1babatlmg.presensi.core.security.SecureTokenStorage
import kotlinx.serialization.json.Json
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class WorkcodeApiEndpointTest {

    @Test
    fun activeWorkcode_usesApiV1PathAndJsonAcceptHeader() {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setBody("""{"status":"success","data":null}""")
            )
            val tokenProvider = AuthTokenProvider().apply { token = "valid-test-token" }
            val api = Retrofit.Builder()
                .baseUrl(server.url("/api/v1/"))
                .client(
                    OkHttpClient.Builder()
                        .addInterceptor(AuthInterceptor(tokenProvider, FakeTokenStorage(), server.url("/")))
                        .build()
                )
                .addConverterFactory(
                    Json.asConverterFactory("application/json".toMediaType())
                )
                .build()
                .create(WorkcodeApi::class.java)

            runBlocking { api.getActiveWorkcode() }

            val request = server.takeRequest()
            assertEquals("/api/v1/workcodes/active", request.path)
            assertEquals("application/json", request.getHeader("Accept"))
            assertEquals("Bearer valid-test-token", request.getHeader("Authorization"))
        } finally {
            server.shutdown()
        }
    }

    private class FakeTokenStorage : SecureTokenStorage {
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
