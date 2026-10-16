package id.sch.smanegeri1babatlmg.presensi.core.network

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.util.UUID

class IdempotencyKeyInterceptorTest {

    private lateinit var server: MockWebServer
    private lateinit var client: OkHttpClient

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
        client = OkHttpClient.Builder()
            .addInterceptor(IdempotencyKeyInterceptor())
            .build()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun post_generatesUuidV4AndKeepsSameKeyForRedirectRetry() {
        server.enqueue(
            MockResponse()
                .setResponseCode(307)
                .addHeader("Location", "/retry")
        )
        server.enqueue(MockResponse().setResponseCode(200))

        client.newCall(
            Request.Builder()
                .url(server.url("/api/v1/attendance"))
                .post(ByteArray(0).toRequestBody())
                .build()
        ).execute().close()

        val first = server.takeRequest()
        val retry = server.takeRequest()
        val firstKey = first.getHeader("Idempotency-Key")
        assertNotNull(firstKey)
        assertEquals(4, UUID.fromString(firstKey).version())
        assertEquals(firstKey, retry.getHeader("Idempotency-Key"))
    }

    @Test
    fun postWithExistingKey_preservesKey() {
        server.enqueue(MockResponse().setResponseCode(200))

        client.newCall(
            Request.Builder()
                .url(server.url("/api/v1/attendance"))
                .header("Idempotency-Key", "caller-retry-key")
                .post(ByteArray(0).toRequestBody())
                .build()
        ).execute().close()

        assertEquals("caller-retry-key", server.takeRequest().getHeader("Idempotency-Key"))
    }

    @Test
    fun loginAndFcmPost_areExempt() {
        repeat(2) {
            server.enqueue(MockResponse().setResponseCode(200))
        }

        listOf("/api/v1/auth/login", "/api/v1/fcm/register").forEach { path ->
            client.newCall(
                Request.Builder()
                    .url(server.url(path))
                    .post(ByteArray(0).toRequestBody())
                    .build()
            ).execute().close()
        }

        assertNull(server.takeRequest().getHeader("Idempotency-Key"))
        assertNull(server.takeRequest().getHeader("Idempotency-Key"))
    }
}
