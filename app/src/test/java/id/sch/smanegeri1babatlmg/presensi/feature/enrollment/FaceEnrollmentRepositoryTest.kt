package id.sch.smanegeri1babatlmg.presensi.feature.enrollment

import id.sch.smanegeri1babatlmg.presensi.core.network.api.FaceEnrollmentApi
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.*
import id.sch.smanegeri1babatlmg.presensi.feature.attendance.FACE_MODEL_ID
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class FaceEnrollmentRepositoryTest {
    @Test fun fiveRawDescriptorsAndJpegAreSentAsPendingEnrollment() = runTest {
        var received: FaceEnrollmentRequest? = null
        val api = object : FaceEnrollmentApi {
            override suspend fun submitEnrollment(idempotencyKey: String, request: FaceEnrollmentRequest): FaceEnrollmentResponse {
                java.util.UUID.fromString(idempotencyKey)
                received = request
                return FaceEnrollmentResponse("success", "Menunggu admin", FaceEnrollmentResponseData(
                    FaceStateDto(status = "pending", ready = false)))
            }
        }
        val samples = List(5) { FloatArray(128) { .1f } }
        val photo = byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte())
        val result = FaceEnrollmentRepositoryImpl(api).submitEnrollment(samples, photo, FACE_MODEL_ID)
        assertTrue(result is FaceEnrollmentOutcome.Submitted)
        assertEquals("pending", (result as FaceEnrollmentOutcome.Submitted).face?.status)
        assertEquals(FACE_MODEL_ID, received!!.model)
        assertEquals(5, received!!.descriptors.size)
        assertEquals(samples[0].toList(), received!!.descriptors[0])
        assertTrue(received!!.photo!!.startsWith("data:image/jpeg;base64,"))
    }
    @Test fun invalidDimensionsAndInconsistentSamplesNeverReachServer() = runTest {
        val api = object : FaceEnrollmentApi {
            override suspend fun submitEnrollment(idempotencyKey: String, request: FaceEnrollmentRequest): FaceEnrollmentResponse =
                error("Invalid enrollment must not be sent")
        }
        val repo = FaceEnrollmentRepositoryImpl(api)
        assertTrue(repo.submitEnrollment(List(5) { FloatArray(512) }, byteArrayOf(1), FACE_MODEL_ID) is FaceEnrollmentOutcome.InvalidData)
        assertTrue(repo.submitEnrollment(listOf(FloatArray(128), FloatArray(128), FloatArray(128) { 1f }),
            byteArrayOf(1), FACE_MODEL_ID) is FaceEnrollmentOutcome.InvalidData)
        assertTrue(repo.submitEnrollment(List(5) { FloatArray(128) }, null, FACE_MODEL_ID) is FaceEnrollmentOutcome.InvalidData)
    }
    @Test fun ambiguousEnrollmentIsNotBlindlyRetried() = runTest {
        var calls = 0
        val api = object : FaceEnrollmentApi {
            override suspend fun submitEnrollment(idempotencyKey: String, request: FaceEnrollmentRequest): FaceEnrollmentResponse {
                calls++; throw IOException()
            }
        }
        val result = FaceEnrollmentRepositoryImpl(api).submitEnrollment(List(5) { FloatArray(128) { .1f } },
            byteArrayOf(1), FACE_MODEL_ID)
        assertTrue(result is FaceEnrollmentOutcome.Network)
        assertEquals(1, calls)
    }
}
