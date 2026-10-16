package id.sch.smanegeri1babatlmg.presensi.core.location

sealed class LocationResult {
    data class Success(
        val latitude: Double,
        val longitude: Double,
        val accuracy: Float
    ) : LocationResult()

    data class Error(val message: String) : LocationResult()
}