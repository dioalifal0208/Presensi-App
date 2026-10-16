package id.sch.smanegeri1babatlmg.presensi.feature.attendance

sealed class LocationResult {
    data class Success(
        val latitude: Double,
        val longitude: Double,
        val accuracy: Float,
        val timestamp: Long
    ) : LocationResult()
    object NoPermission : LocationResult()
    object CoarseOnly : LocationResult()
    object GpsDisabled : LocationResult()
    object Timeout : LocationResult()
    object PoorAccuracy : LocationResult()
    data class Error(val message: String) : LocationResult()
}
