package id.sch.smanegeri1babatlmg.presensi.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

typealias MeStateDto = MeStateData

// Kontrak A: GET /api/v1/me/state (status presensi gabungan, mendukung ETag/304).
@Serializable
data class MeStateResponse(
    val status: String,
    val data: MeStateData? = null
)

@Serializable
data class MeStateData(
    val server_time: String? = null,
    val state_version: String? = null,
    val workcode_aktif: WorkcodeData? = null,
    val presensi_hari_ini: PresensiHariIniData? = null,
    val attendance_ui: AttendanceUiDto? = null,
    val face: FaceStateDto? = null
)

// Objek "face" yang sama dipakai oleh /me/state, /me (participant.face) dan respons pendaftaran wajah.
@Serializable
data class FaceStateDto(
    val status: String? = null,
    val ready: Boolean = false,
    val blocker: FaceBlockerDto? = null,
    val model: String? = null,
    val sample_count: Int = 0,
    val can_enroll: Boolean = false,
    val locked: Boolean = false,
    val retry_after_seconds: Int? = null
)

@Serializable
data class FaceBlockerDto(
    val status: String? = null,
    val message: String? = null
)

// Kontrak B: POST /api/v1/me/face-enrollment.
@Serializable
data class FaceEnrollmentRequest(
    val descriptors: List<List<Float>>,
    val photo: String? = null,
    val model: String
)

@Serializable
data class FaceEnrollmentResponse(
    val status: String,
    val message: String? = null,
    val data: FaceEnrollmentResponseData? = null
)

@Serializable
data class FaceEnrollmentResponseData(
    val face: FaceStateDto? = null
)

// Bentuk error JSON yang seragam dari backend: {status, message, retry_after_seconds}.
@Serializable
data class ApiErrorBody(
    val status: String? = null,
    val message: String? = null,
    @SerialName("retry_after_seconds")
    val retryAfterSeconds: Int? = null
)
