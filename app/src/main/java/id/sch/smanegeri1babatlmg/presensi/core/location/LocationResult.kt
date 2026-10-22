package id.sch.smanegeri1babatlmg.presensi.core.location

sealed class LocationResult {
    data class Success(
        val latitude: Double,
        val longitude: Double,
        val accuracy: Float,
        /** Titik lokasi berasal dari penyedia lokasi palsu (mock). Diputuskan server, bukan aplikasi. */
        val isMock: Boolean = false
    ) : LocationResult()

    data class Error(val message: String) : LocationResult()
}