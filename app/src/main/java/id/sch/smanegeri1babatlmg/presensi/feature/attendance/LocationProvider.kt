package id.sch.smanegeri1babatlmg.presensi.feature.attendance

interface LocationProvider {
    suspend fun getCurrentLocation(): LocationResult
}
