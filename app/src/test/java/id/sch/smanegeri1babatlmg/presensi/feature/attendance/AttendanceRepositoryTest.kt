package id.sch.smanegeri1babatlmg.presensi.feature.attendance

import id.sch.smanegeri1babatlmg.presensi.core.network.api.AttendanceApi
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AttendanceRequest
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AttendanceResultData
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AuthResponse
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AttendanceRepositoryTest {

    @Test
    fun submitAttendance_forwardsIdempotencyKeyAndFinalPayload() = kotlinx.coroutines.runBlocking {
        val api = FakeAttendanceApi()
        val repository = AttendanceRepositoryImpl(api, Json)
        val request = AttendanceRequest(
            latitude = -6.2,
            longitude = 106.8,
            accuracy = 12f,
            installationId = "installation-id",
            deviceTimestamp = "2026-10-16T08:30:00Z",
            faceDescriptor = listOf(0.1f, 0.2f)
        )

        val result = repository.submitAttendance("retry-key", request)

        assertTrue(result.isSuccess)
        assertEquals("retry-key", api.lastIdempotencyKey)
        assertEquals(request, api.lastRequest)
        assertEquals("2026-10-16T08:30:00Z", api.lastRequest?.deviceTimestamp)
    }

    private class FakeAttendanceApi : AttendanceApi {
        var lastIdempotencyKey: String? = null
        var lastRequest: AttendanceRequest? = null

        override suspend fun submitAttendance(
            idempotencyKey: String,
            request: AttendanceRequest
        ): AuthResponse<AttendanceResultData> {
            lastIdempotencyKey = idempotencyKey
            lastRequest = request
            return AuthResponse("success", AttendanceResultData(message = "OK"))
        }
    }
}
