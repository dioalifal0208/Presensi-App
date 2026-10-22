package id.sch.smanegeri1babatlmg.presensi.core.network.api

import id.sch.smanegeri1babatlmg.presensi.core.network.dto.FaceEnrollmentRequest
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.FaceEnrollmentResponse
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

interface FaceEnrollmentApi {
    @POST("me/face-enrollment")
    suspend fun submitEnrollment(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: FaceEnrollmentRequest
    ): FaceEnrollmentResponse
}
