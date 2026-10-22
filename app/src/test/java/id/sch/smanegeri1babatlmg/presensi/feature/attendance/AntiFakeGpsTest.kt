package id.sch.smanegeri1babatlmg.presensi.feature.attendance

import id.sch.smanegeri1babatlmg.presensi.core.network.ApiError
import id.sch.smanegeri1babatlmg.presensi.core.network.api.AttendanceApi
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AttendancePrecheckRequest
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AttendanceRequest
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AttendanceSubmitResponse
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.LocationIntegrityDto
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class AntiFakeGpsTest {

    @Test
    fun serverFakeGpsStatusMapsToBlockingOutcome() {
        val outcome = AttendanceOutcomeMapper.fromError(
            ApiError(403, "fake_gps_detected", "Presensi diblokir. Aplikasi Fake GPS terpasang.", null)
        )

        assertTrue(outcome is AttendanceOutcome.FakeGpsDetected)
        assertEquals("Presensi diblokir. Aplikasi Fake GPS terpasang.", outcome.message)
    }

    @Test
    fun precheckSendsSignalsAndReportsServerDecision() = runTest {
        val api = FakePrecheckApi()
        val repository = AttendanceRepositoryImpl(api)
        val signals = LocationIntegrityDto(isMock = false, fakeApps = listOf("Fake GPS Location"))

        api.response = Response.error(
            403,
            """{"status":"fake_gps_detected","message":"Presensi diblokir. Hapus aplikasi Fake GPS."}"""
                .toResponseBody("application/json".toMediaType())
        )
        assertEquals(PrecheckResult.Blocked("Presensi diblokir. Hapus aplikasi Fake GPS."), repository.precheck(signals, 8f))
        assertEquals(listOf("Fake GPS Location"), api.lastRequest?.locationIntegrity?.fakeApps)
        assertEquals(8f, api.lastRequest?.accuracy)

        api.response = Response.success(JsonPrimitive("ok"))
        assertEquals(PrecheckResult.Allowed, repository.precheck(LocationIntegrityDto(), 8f))

        api.response = Response.error(401, "{}".toResponseBody("application/json".toMediaType()))
        assertTrue((repository.precheck(LocationIntegrityDto(), 8f) as PrecheckResult.Failed).unauthorized)
    }

    private class FakePrecheckApi : AttendanceApi {
        var response: Response<JsonElement> = Response.success(JsonPrimitive("ok"))
        var lastRequest: AttendancePrecheckRequest? = null

        override suspend fun precheck(request: AttendancePrecheckRequest): Response<JsonElement> {
            lastRequest = request
            return response
        }

        override suspend fun submitAttendance(idempotencyKey: String, request: AttendanceRequest): AttendanceSubmitResponse =
            error("not used")
    }
}
