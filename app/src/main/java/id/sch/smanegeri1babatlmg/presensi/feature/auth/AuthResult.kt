package id.sch.smanegeri1babatlmg.presensi.feature.auth

sealed class AuthResult<out T> {
    data class Success<T>(val data: T) : AuthResult<T>()
    data class Error(val message: String, val isUnauthorized: Boolean = false) : AuthResult<Nothing>()
}
