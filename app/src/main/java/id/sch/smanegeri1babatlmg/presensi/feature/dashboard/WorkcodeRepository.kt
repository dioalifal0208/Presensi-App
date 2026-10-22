package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

import id.sch.smanegeri1babatlmg.presensi.core.network.api.WorkcodeApi
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AttendanceUiDto
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.PresensiHariIniData
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.WorkcodeData
import id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider
import id.sch.smanegeri1babatlmg.presensi.core.security.SecureTokenStorage
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import javax.inject.Inject
import javax.inject.Singleton

interface WorkcodeRepository {
    suspend fun getActiveWorkcode(forceRefresh: Boolean = false): WorkcodeResult
}

@Singleton
class WorkcodeRepositoryImpl @Inject constructor(
    private val workcodeApi: WorkcodeApi,
    private val tokenStorage: SecureTokenStorage,
    private val tokenProvider: AuthTokenProvider
) : WorkcodeRepository {
    @Volatile private var cachedResult: WorkcodeResult.Success? = null
    @Volatile private var cachedAtMillis: Long = 0L
    @Volatile private var cachedForSession: String? = null

    override suspend fun getActiveWorkcode(forceRefresh: Boolean): WorkcodeResult {
        val sessionFingerprint = tokenProvider.token?.sessionFingerprint()
        cachedResult?.let { cached ->
            if (!forceRefresh && cachedForSession == sessionFingerprint &&
                System.currentTimeMillis() - cachedAtMillis < CACHE_MAX_AGE_MILLIS
            ) return cached
        }

        return try {
            val response = workcodeApi.getActiveWorkcode()
            val dashboardData = response.data
            val attendanceUi = dashboardData?.attendance_ui ?: response.attendance_ui
            val workcodeData = dashboardData?.workcode_aktif
            val attendanceData = dashboardData?.presensi_hari_ini
            val result = mapDashboardResult(workcodeData, attendanceData, attendanceUi)
            cachedResult = result
            cachedAtMillis = System.currentTimeMillis()
            cachedForSession = sessionFingerprint
            result
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            cachedResult = null
            when ((e as? HttpException)?.code()) {
                401 -> {
                    tokenProvider.token = null
                    tokenStorage.clearToken()
                    WorkcodeResult.Error("Sesi berakhir. Silakan masuk kembali.", isUnauthorized = true)
                }
                403 -> WorkcodeResult.Error("Akun Anda tidak memiliki akses jadwal presensi.", isForbidden = true)
                else -> WorkcodeResult.Error(
                    when (e) {
                        is SocketTimeoutException -> "Waktu koneksi habis. Coba lagi."
                        is IOException -> "Tidak dapat terhubung ke server."
                        else -> "Gagal memuat jadwal presensi. Coba lagi nanti."
                    }
                )
            }
        }
    }

    private companion object {
        val CACHE_MAX_AGE_MILLIS = java.util.concurrent.TimeUnit.MINUTES.toMillis(5)
    }
}

internal fun String.sessionFingerprint(): String {
    val digest = java.security.MessageDigest.getInstance("SHA-256").digest(toByteArray(Charsets.UTF_8))
    return digest.joinToString(separator = "") { byte -> "%02x".format(byte) }
}

/**
 * Pemetaan tunggal dari data dashboard server (workcode, presensi hari ini, attendance_ui)
 * ke model UI. Dipakai oleh /workcodes/active maupun /me/state agar hasilnya identik.
 */
internal fun mapDashboardResult(
    workcodeData: WorkcodeData?,
    attendanceData: PresensiHariIniData?,
    attendanceUi: AttendanceUiDto?
): WorkcodeResult.Success = if (workcodeData == null) {
    WorkcodeResult.Success(null, attendanceMessage = attendanceUi?.message)
} else {
    WorkcodeResult.Success(
        workcode = WorkcodeDomainModel(
            id = workcodeData.id,
            namaWorkcode = workcodeData.nama_workcode,
            kategori = workcodeData.kategori,
            jamDatangDisplay = formatSchedule("Jam datang", attendanceUi?.effective_schedule?.arrival?.display),
            jamPulangDisplay = formatSchedule("Jam pulang", attendanceUi?.effective_schedule?.departure?.display),
            latitude = workcodeData.latitude,
            longitude = workcodeData.longitude,
            radiusMeters = workcodeData.radius_meters
        ),
        sudahAbsenDatang = attendanceData?.waktu_hadir != null,
        sudahAbsenPulang = attendanceData?.waktu_pulang != null,
        waktuHadir = attendanceData?.waktu_hadir,
        waktuPulang = attendanceData?.waktu_pulang,
        attendanceAction = when {
            attendanceUi?.action == "arrival" && attendanceUi.reason == "arrival_open" -> AttendanceAction.ARRIVAL
            attendanceUi?.action == "departure" && attendanceUi.reason == "departure_open" -> AttendanceAction.DEPARTURE
            else -> AttendanceAction.NONE
        },
        attendanceMessage = attendanceUi?.message,
        attendanceActionLabel = attendanceUi?.action_label
    )
}

private fun formatSchedule(label: String, display: String?): String =
    display?.takeIf { it.isNotBlank() }?.let { "$label: $it" } ?: "$label: Jadwal belum tersedia"
