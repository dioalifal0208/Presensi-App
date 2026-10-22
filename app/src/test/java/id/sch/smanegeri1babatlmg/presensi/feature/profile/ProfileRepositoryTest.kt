package id.sch.smanegeri1babatlmg.presensi.feature.profile

import id.sch.smanegeri1babatlmg.presensi.core.network.api.AuthApi
import id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider
import id.sch.smanegeri1babatlmg.presensi.feature.auth.FakeAuthApi
import id.sch.smanegeri1babatlmg.presensi.feature.auth.FakeSecureTokenStorage
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.UUID

class ProfileRepositoryTest {
    @Test
    fun latestRequest_isSeparateFromApprovedActivePhoto() = runTest {
        val api = FakeAuthApi()
        val repository = ProfileRepository(api, FakeSecureTokenStorage(), AuthTokenProvider())
        for (status in listOf("pending", "rejected", "approved")) {
            api.photoResult = Result.success(Json.parseToJsonElement("""
                {"data":{
                  "face_status":"approved",
                  "active_photo":{"status":"approved","photo_url":"/active.jpg"},
                  "photo_change_request":{"id":1,"status":"$status","photo_url":"/request.jpg"},
                  "has_pending_photo_change":${status == "pending"}
                }}
            """.trimIndent()))
            val state = repository.loadPhotoState()
            assertEquals("approved", state.faceStatus)
            assertEquals(status, state.requestStatus)
            assertEquals(status == "pending", state.hasPendingRequest)
            assertTrue(state.activePhotoUrl!!.endsWith("/active.jpg"))
        }
    }

    @Test
    fun noPhotoRequest_keepsActivePhotoStatus() = runTest {
        val api = FakeAuthApi()
        api.photoResult = Result.success(Json.parseToJsonElement("""
            {"data":{"face_status":"approved","photo_change_request":null,"has_pending_photo_change":false}}
        """.trimIndent()))
        val state = ProfileRepository(api, FakeSecureTokenStorage(), AuthTokenProvider()).loadPhotoState()
        assertFalse(state.hasPendingRequest)
        assertNull(state.requestStatus)
        assertEquals("approved", state.faceStatus)
    }

    @Test
    fun photoUpload_sendsOnlyPhotoWithNewUuidAndReadsPendingReceipt() = runTest {
        val server = MockWebServer()
        server.start()
        try {
            val api = Retrofit.Builder().baseUrl(server.url("/api/v1/"))
                .addConverterFactory(Json.asConverterFactory("application/json".toMediaType()))
                .build().create(AuthApi::class.java)
            val repository = ProfileRepository(api, FakeSecureTokenStorage(), AuthTokenProvider())
            val keys = mutableListOf<String>()
            repeat(2) {
                server.enqueue(MockResponse().setResponseCode(201).setBody("""
                    {"status":"success","data":{"photo_change_request":{"id":1,"status":"pending"},"has_pending_photo_change":true}}
                """.trimIndent()))
                val receipt = repository.submitPhotoChange(PhotoUpload(byteArrayOf(1, 2, 3), "photo.jpg", "image/jpeg"))
                assertEquals("pending", receipt.status)
                assertTrue(receipt.hasPendingRequest)
                val request = server.takeRequest()
                assertEquals("/api/v1/me/photo-change-requests", request.path)
                val body = request.body.readUtf8()
                assertTrue(body.contains("name=\"photo\""))
                assertFalse(body.contains("face_descriptor"))
                val key = request.getHeader("Idempotency-Key")!!
                assertEquals(4, UUID.fromString(key).version())
                keys.add(key)
            }
            assertNotEquals(keys[0], keys[1])
        } finally {
            server.shutdown()
        }
    }
}
