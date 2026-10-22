package id.sch.smanegeri1babatlmg.presensi.feature.auth

sealed class AuthResult<out T> {
    data class Success<T>(val data: T) : AuthResult<T>()
    data class Error(
        val message: String,
        val isUnauthorized: Boolean = false,
        /** Diisi bila login ditolak karena akun terkunci ke HP lain (403 device_*). */
        val deviceLock: DeviceLockInfo? = null,
        /** 426: aplikasi terlalu lama (mis. belum mengirim ID perangkat). */
        val updateRequired: Boolean = false
    ) : AuthResult<Nothing>()
}

/** Respons 403 kunci perangkat dari POST auth/login (lihat API_CONTRACT.md, Login dan Kunci Perangkat). */
data class DeviceLockInfo(
    /** device_not_registered | device_change_pending */
    val code: String,
    val message: String,
    val registeredDeviceModel: String?,
    /** Status pengajuan pindah perangkat untuk HP ini: pending | rejected | null */
    val requestStatus: String?,
    val rejectionReason: String?,
    val requestedAt: String?
) {
    val isPending: Boolean get() = code == CODE_PENDING || requestStatus == "pending"
    val isRejected: Boolean get() = !isPending && requestStatus == "rejected"

    companion object {
        const val CODE_NOT_REGISTERED = "device_not_registered"
        const val CODE_PENDING = "device_change_pending"
        /** HP ini sudah terkunci untuk akun peserta lain (satu HP satu akun). */
        const val CODE_IN_USE = "device_in_use"
    }
}

sealed class DeviceChangeResult {
    data class Submitted(val message: String) : DeviceChangeResult()
    /** HP ini sudah boleh dipakai (409): langsung login. */
    data object AlreadyAllowed : DeviceChangeResult()
    data class Error(val message: String) : DeviceChangeResult()
}
