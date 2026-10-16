package id.sch.smanegeri1babatlmg.presensi.feature.attendance

class FakeLocationProvider : LocationProvider {
    var result: LocationResult = LocationResult.Success(0.0, 0.0, 0f, 0L)

    override suspend fun getCurrentLocation(): LocationResult {
        return result
    }
}
