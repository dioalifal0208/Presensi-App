package id.sch.smanegeri1babatlmg.presensi.core.location

interface LocationProvider {
    suspend fun getCurrentLocation(): LocationResult
}