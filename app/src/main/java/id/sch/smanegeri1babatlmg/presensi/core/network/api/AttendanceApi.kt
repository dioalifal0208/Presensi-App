package id.sch.smanegeri1babatlmg.presensi.core.network.api

import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AttendancePrecheckRequest
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AttendanceRequest
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AttendanceSubmitResponse
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

interface AttendanceApi {
    /** Anti fake GPS sebelum kamera dibuka: 200 {status: ok} atau 403 fake_gps_detected. */
    @POST("attendance/precheck")
    suspend fun precheck(@Body request: AttendancePrecheckRequest): retrofit2.Response<kotlinx.serialization.json.JsonElement>

    // Idempotency-Key dibuat sekali per upaya pemindaian wajah dan dipakai ulang
    // hanya untuk percobaan ulang jaringan dengan payload yang identik.
    @POST("attendance")
    suspend fun submitAttendance(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: AttendanceRequest
    ): AttendanceSubmitResponse
}
