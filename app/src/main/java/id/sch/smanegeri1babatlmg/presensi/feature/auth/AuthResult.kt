package id.sch.smanegeri1babatlmg.presensi.feature.auth

sealed class AuthResult<out T> {
    data class Success<T>(val data: T) : AuthResult<T>()
    data class Error(
        val message: String,
        val isUnauthorized: Boolean = false,
        /** 426: aplikasi terlalu lama (mis. belum mengirim ID perangkat). */
        val updateRequired: Boolean = false
    ) : AuthResult<Nothing>()
}

/** Kode 403 kunci perangkat dari POST auth/login (lihat API_CONTRACT.md, Login dan Kunci Perangkat). */
object DeviceLockCodes {
    /** Akun ini sudah terkunci ke HP lain; ganti HP lewat Reset kunci oleh admin. */
    const val NOT_REGISTERED = "device_not_registered"

    /** HP ini sudah terkunci untuk akun peserta lain (satu HP satu akun). */
    const val IN_USE = "device_in_use"

    val ALL = setOf(NOT_REGISTERED, IN_USE)
}
