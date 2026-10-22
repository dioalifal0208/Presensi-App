package id.sch.smanegeri1babatlmg.presensi.feature.attendance

import id.sch.smanegeri1babatlmg.presensi.core.network.ApiError
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AttendanceSubmitResponse

/** Hasil akhir pengiriman presensi yang sudah dipetakan dari status backend. */
sealed interface AttendanceOutcome {
    val message: String

    data class Success(override val message: String) : AttendanceOutcome
    data class Already(override val message: String) : AttendanceOutcome
    data class FaceMismatch(override val message: String) : AttendanceOutcome
    data class FaceLocked(override val message: String, val retryAfterSeconds: Int?) : AttendanceOutcome
    data class FaceNotRegistered(override val message: String) : AttendanceOutcome
    data class FacePending(override val message: String) : AttendanceOutcome
    data class FaceRejected(override val message: String) : AttendanceOutcome
    data class FaceReenrollRequired(override val message: String) : AttendanceOutcome
    data class FaceModelMismatch(override val message: String) : AttendanceOutcome
    data class AppUpdateRequired(override val message: String) : AttendanceOutcome
    data class WindowOrRuleError(override val message: String) : AttendanceOutcome
    data class Unauthorized(override val message: String) : AttendanceOutcome
    data class Network(override val message: String) : AttendanceOutcome
    data class RateLimited(override val message: String, val retryAfterSeconds: Int) : AttendanceOutcome
    /** Anti fake GPS: presensi diblokir karena lokasi palsu / aplikasi fake GPS / root / hooking. */
    data class FakeGpsDetected(override val message: String) : AttendanceOutcome

    /** True bila peserta perlu diarahkan ke alur pendaftaran wajah. */
    val needsEnrollment: Boolean
        get() = this is FaceNotRegistered || this is FaceRejected || this is FaceReenrollRequired
}

object AttendanceOutcomeMapper {
    const val DEFAULT_SUCCESS = "Presensi berhasil dicatat."
    const val DEFAULT_ALREADY = "Presensi sudah tercatat sebelumnya."
    const val DEFAULT_MISMATCH = "Wajah tidak cocok. Silakan pindai ulang."
    const val DEFAULT_LOCKED = "Terlalu banyak percobaan wajah gagal. Coba lagi nanti."
    const val DEFAULT_NOT_REGISTERED = "Data wajah belum terdaftar. Silakan daftarkan wajah Anda."
    const val DEFAULT_PENDING = "Data wajah Anda masih menunggu persetujuan admin."
    const val DEFAULT_REJECTED = "Data wajah Anda ditolak admin. Silakan daftarkan ulang."
    const val DEFAULT_REENROLL = "Data wajah perlu didaftarkan ulang untuk model wajah terbaru."
    const val DEFAULT_MODEL_MISMATCH = "Versi aplikasi/model wajah tidak sesuai. Perbarui aplikasi."
    const val DEFAULT_APP_UPDATE = "Versi aplikasi perlu diperbarui untuk melakukan presensi."
    const val DEFAULT_UNAUTHORIZED = "Sesi Anda telah berakhir. Silakan login kembali."
    const val DEFAULT_NETWORK = "Status presensi sedang diperiksa. Muat ulang data sebelum mencoba kembali."
    const val DEFAULT_FAKE_GPS = "Presensi diblokir karena indikasi lokasi palsu terdeteksi di HP ini."
    const val DEFAULT_REJECTED_BY_SERVER = "Permintaan presensi ditolak oleh server."

    fun fromResponse(response: AttendanceSubmitResponse): AttendanceOutcome = when (response.status) {
        "success" -> AttendanceOutcome.Success(response.message.orDefault(DEFAULT_SUCCESS))
        "already" -> AttendanceOutcome.Already(response.message.orDefault(DEFAULT_ALREADY))
        else -> AttendanceOutcome.WindowOrRuleError(response.message.orDefault(DEFAULT_REJECTED_BY_SERVER))
    }

    fun fromError(error: ApiError): AttendanceOutcome {
        if (error.httpCode == 401) return AttendanceOutcome.Unauthorized(DEFAULT_UNAUTHORIZED)
        val message = error.message
        return when (error.status) {
            "face_mismatch" -> AttendanceOutcome.FaceMismatch(message.orDefault(DEFAULT_MISMATCH))
            "face_locked" -> AttendanceOutcome.FaceLocked(
                lockedMessage(message, error.retryAfterSeconds),
                error.retryAfterSeconds
            )
            "face_not_registered" -> AttendanceOutcome.FaceNotRegistered(message.orDefault(DEFAULT_NOT_REGISTERED))
            "face_pending" -> AttendanceOutcome.FacePending(message.orDefault(DEFAULT_PENDING))
            "face_rejected" -> AttendanceOutcome.FaceRejected(message.orDefault(DEFAULT_REJECTED))
            "face_reenroll_required" -> AttendanceOutcome.FaceReenrollRequired(message.orDefault(DEFAULT_REENROLL))
            "face_model_mismatch" -> AttendanceOutcome.FaceModelMismatch(message.orDefault(DEFAULT_MODEL_MISMATCH))
            "app_update_required" -> AttendanceOutcome.AppUpdateRequired(message.orDefault(DEFAULT_APP_UPDATE))
            "fake_gps_detected" -> AttendanceOutcome.FakeGpsDetected(message.orDefault(DEFAULT_FAKE_GPS))
            else -> fromHttpCode(error)
        }
    }

    private fun fromHttpCode(error: ApiError): AttendanceOutcome = when (error.httpCode) {
        401 -> AttendanceOutcome.Unauthorized(DEFAULT_UNAUTHORIZED)
        426 -> AttendanceOutcome.AppUpdateRequired(error.message.orDefault(DEFAULT_APP_UPDATE))
        // 429 tanpa status berasal dari throttle umum Laravel (pesan bawaan berbahasa Inggris).
        429 -> AttendanceOutcome.RateLimited(
            error.retryAfterSeconds?.let { "Terlalu banyak permintaan. Coba lagi dalam $it detik." }
                ?: "Terlalu banyak permintaan. Coba lagi sebentar lagi.",
            error.retryAfterSeconds ?: 60
        )
        // Kompatibilitas server lama yang mengirim status "error" untuk wajah tidak cocok.
        400 -> if (error.message?.contains("Wajah tidak cocok", ignoreCase = true) == true) {
            AttendanceOutcome.FaceMismatch(error.message)
        } else {
            AttendanceOutcome.WindowOrRuleError(error.message.orDefault(DEFAULT_REJECTED_BY_SERVER))
        }
        in 500..599 -> AttendanceOutcome.Network("Server belum merespons. Coba kirim ulang permintaan yang sama.")
        else -> AttendanceOutcome.WindowOrRuleError(error.message.orDefault(DEFAULT_REJECTED_BY_SERVER))
    }

    private fun lockedMessage(message: String?, retryAfterSeconds: Int?): String =
        message ?: retryAfterSeconds?.let {
            "Terlalu banyak percobaan wajah gagal. Coba lagi dalam ${formatDuration(it)}."
        } ?: DEFAULT_LOCKED

    fun formatDuration(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val minutes = safe / 60
        val rest = safe % 60
        return when {
            minutes == 0 -> "$rest detik"
            rest == 0 -> "$minutes menit"
            else -> "$minutes menit $rest detik"
        }
    }

    private fun String?.orDefault(default: String): String = this?.takeIf { it.isNotBlank() } ?: default
}
