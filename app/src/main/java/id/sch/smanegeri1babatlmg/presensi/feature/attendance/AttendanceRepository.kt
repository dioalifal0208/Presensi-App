package id.sch.smanegeri1babatlmg.presensi.feature.attendance

import id.sch.smanegeri1babatlmg.presensi.core.network.api.AttendanceApi
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AttendanceRequest
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AttendanceResultData
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AuthResponse
import kotlinx.serialization.json.Json
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

interface AttendanceRepository {
    suspend fun submitAttendance(
        idempotencyKey: String,
        request: AttendanceRequest
    ): Result<AuthResponse<AttendanceResultData>>
}

@Singleton
class AttendanceRepositoryImpl @Inject constructor(
    private val api: AttendanceApi,
    private val json: Json
) : AttendanceRepository {
    override suspend fun submitAttendance(
        idempotencyKey: String,
        request: AttendanceRequest
    ): Result<AuthResponse<AttendanceResultData>> {
        return try {
            val response = api.submitAttendance(idempotencyKey, request)
            Result.success(response)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }
}

class ApiException(val code: Int, message: String, val status: String) : Exception(message)