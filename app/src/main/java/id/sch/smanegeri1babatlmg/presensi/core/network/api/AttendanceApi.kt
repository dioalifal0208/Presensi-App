package id.sch.smanegeri1babatlmg.presensi.core.network.api

import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AttendanceRequest
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AttendanceResultData
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AuthResponse
import retrofit2.http.Header
import retrofit2.http.Body
import retrofit2.http.POST

interface AttendanceApi {
    @POST("attendance")
    suspend fun submitAttendance(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: AttendanceRequest
    ): AuthResponse<AttendanceResultData>
}