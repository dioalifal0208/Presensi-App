package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

import id.sch.smanegeri1babatlmg.presensi.core.network.dto.FaceStateDto
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.MeStateData
import java.time.Instant
import java.time.OffsetDateTime

/** Status wajah peserta menurut server (objek "face" pada /me/state). */
data class FaceState(
    val status: String,
    val ready: Boolean,
    val blockerStatus: String?,
    val blockerMessage: String?,
    val model: String?,
    val sampleCount: Int,
    val canEnroll: Boolean,
    val locked: Boolean,
    val retryAfterSeconds: Int?,
    /** Waktu perangkat (epoch ms) saat kunci gagal-wajah berakhir, bila sedang terkunci. */
    val lockedUntilDeviceMillis: Long?
) {
    val isPending: Boolean
        get() = blockerStatus == STATUS_PENDING || (blockerStatus == null && status == "pending")

    /** Peserta harus mendaftarkan (ulang) wajah sebelum bisa presensi. */
    val needsEnrollment: Boolean
        get() = !ready && canEnroll && !isPending

    fun isLockedAt(deviceNowMillis: Long): Boolean =
        locked && (lockedUntilDeviceMillis == null || lockedUntilDeviceMillis > deviceNowMillis)

    fun remainingLockSeconds(deviceNowMillis: Long): Int? =
        lockedUntilDeviceMillis?.let { ((it - deviceNowMillis + 999) / 1000).toInt().coerceAtLeast(0) }

    companion object {
        const val STATUS_NOT_REGISTERED = "face_not_registered"
        const val STATUS_PENDING = "face_pending"
        const val STATUS_REJECTED = "face_rejected"
        const val STATUS_REENROLL = "face_reenroll_required"
    }
}

/** Snapshot gabungan dari GET /me/state yang dipakai dashboard dan penjadwal refresh. */
data class AttendanceState(
    val dashboard: WorkcodeResult.Success,
    val attendanceUiAction: String?,
    val face: FaceState?,
    val serverTime: String?,
    val stateVersion: String?,
    /** server_time dikurangi waktu perangkat saat respons diterima. */
    val serverOffsetMillis: Long,
    /** Batas jadwal efektif (mulai/selesai datang & pulang, akhir kunci) dalam waktu perangkat. */
    val boundariesDeviceMillis: List<Long>,
    val fetchedAtMillis: Long
)

internal fun FaceStateDto.toDomain(deviceNowMillis: Long): FaceState = FaceState(
    status = status ?: "none",
    ready = ready,
    blockerStatus = blocker?.status?.takeIf { it.isNotBlank() },
    blockerMessage = blocker?.message?.takeIf { it.isNotBlank() },
    model = model,
    sampleCount = sample_count,
    canEnroll = can_enroll,
    locked = locked,
    retryAfterSeconds = retry_after_seconds,
    lockedUntilDeviceMillis = if (locked) {
        retry_after_seconds?.let { deviceNowMillis + it * 1000L }
    } else {
        null
    }
)

internal fun MeStateData.toAttendanceState(deviceNowMillis: Long): AttendanceState {
    val serverMillis = server_time?.let(::parseIsoMillis)
    val offset = serverMillis?.let { it - deviceNowMillis } ?: 0L
    val face = face?.toDomain(deviceNowMillis)
    val schedule = attendance_ui?.effective_schedule
    val boundaries = listOfNotNull(
        schedule?.arrival?.start,
        schedule?.arrival?.end,
        schedule?.departure?.start,
        schedule?.departure?.end
    ).mapNotNull(::parseIsoMillis).map { it - offset } + listOfNotNull(face?.lockedUntilDeviceMillis)
    return AttendanceState(
        dashboard = mapDashboardResult(workcode_aktif, presensi_hari_ini, attendance_ui),
        attendanceUiAction = attendance_ui?.action,
        face = face,
        serverTime = server_time,
        stateVersion = state_version,
        serverOffsetMillis = offset,
        boundariesDeviceMillis = boundaries.sorted(),
        fetchedAtMillis = deviceNowMillis
    )
}

internal fun parseIsoMillis(value: String): Long? =
    runCatching { OffsetDateTime.parse(value).toInstant().toEpochMilli() }.getOrNull()
        ?: runCatching { Instant.parse(value).toEpochMilli() }.getOrNull()
