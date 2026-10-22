package id.sch.smanegeri1babatlmg.presensi.feature.attendance

import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AttendancePrecheckRequest
import id.sch.smanegeri1babatlmg.presensi.core.network.api.AttendanceApi
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.*
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.util.UUID

class AttendanceRepositoryTest {
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test fun switchingAccountCancelsAutomaticRetries() = runTest {
        val tokens = id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider().also { it.token = "A" }
        var calls = 0
        val api = object : AttendanceApi {
            override suspend fun precheck(request: AttendancePrecheckRequest) =
                retrofit2.Response.success<kotlinx.serialization.json.JsonElement>(kotlinx.serialization.json.JsonPrimitive("ok"))

            override suspend fun submitAttendance(idempotencyKey: String, request: AttendanceRequest): AttendanceSubmitResponse {
                calls++; throw IOException()
            }
        }
        val body = AttendanceRequest(installationId = UUID.randomUUID().toString(),
            deviceTimestamp = "2026-10-19T00:00:00Z", faceDescriptor = List(128) { .1f }, faceModel = FACE_MODEL_ID)
        val job = async {
            AttendanceRepositoryImpl(api, listOf(1000, 3000), tokens).submitAttendance(UUID.randomUUID().toString(), body)
        }
        runCurrent()
        tokens.token = "B"
        advanceUntilIdle()
        assertTrue(runCatching { job.await() }.exceptionOrNull() is kotlinx.coroutines.CancellationException)
        assertEquals(1, calls)
    }
    @Test fun retriesNetworkAndServerFailuresWithOneKeyAndIdenticalBody() = runTest {
        val keys = mutableListOf<String>()
        val bodies = mutableListOf<AttendanceRequest>()
        val api = object : AttendanceApi {
            override suspend fun precheck(request: AttendancePrecheckRequest) =
                retrofit2.Response.success<kotlinx.serialization.json.JsonElement>(kotlinx.serialization.json.JsonPrimitive("ok"))

            override suspend fun submitAttendance(idempotencyKey: String, request: AttendanceRequest): AttendanceSubmitResponse {
                keys += idempotencyKey; bodies += request
                if (keys.size == 1) throw IOException()
                if (keys.size == 2) throw id.sch.smanegeri1babatlmg.presensi.feature.auth.FakeAuthApi.createHttpException(503)
                return AttendanceSubmitResponse("already", "Sudah presensi")
            }
        }
        val body = AttendanceRequest(-6.2, 106.8, 10f, UUID.randomUUID().toString(),
            "2026-10-19T00:00:00Z", List(128) { 0.1f }, FACE_MODEL_ID)
        val key = UUID.randomUUID().toString()
        val result = AttendanceRepositoryImpl(api, listOf(1, 3)).submitAttendance(key, body)
        assertTrue(result is AttendanceOutcome.Already)
        assertEquals(listOf(key, key, key), keys)
        assertTrue(bodies.all { it == body })
    }
    @Test fun mismatchIsNeverRetried() = runTest {
        var calls = 0
        val api = object : AttendanceApi {
            override suspend fun precheck(request: AttendancePrecheckRequest) =
                retrofit2.Response.success<kotlinx.serialization.json.JsonElement>(kotlinx.serialization.json.JsonPrimitive("ok"))

            override suspend fun submitAttendance(idempotencyKey: String, request: AttendanceRequest): AttendanceSubmitResponse {
                calls++
                throw id.sch.smanegeri1babatlmg.presensi.feature.auth.FakeAuthApi.createHttpException(400, """{"status":"face_mismatch"}""")
            }
        }
        val body = AttendanceRequest(installationId = UUID.randomUUID().toString(),
            deviceTimestamp = "2026-10-19T00:00:00Z", faceDescriptor = List(128) { .1f }, faceModel = FACE_MODEL_ID)
        assertTrue(AttendanceRepositoryImpl(api).submitAttendance(UUID.randomUUID().toString(), body) is AttendanceOutcome.FaceMismatch)
        assertEquals(1, calls)
    }
}
