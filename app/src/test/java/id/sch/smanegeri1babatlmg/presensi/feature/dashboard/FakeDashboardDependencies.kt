package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

import id.sch.smanegeri1babatlmg.presensi.core.location.LocationProvider
import id.sch.smanegeri1babatlmg.presensi.core.location.LocationResult
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AttendanceRequest
import id.sch.smanegeri1babatlmg.presensi.feature.attendance.AttendanceOutcome
import id.sch.smanegeri1babatlmg.presensi.core.security.SecureDeviceStorage
import id.sch.smanegeri1babatlmg.presensi.feature.attendance.AttendanceRepository

class FakeDashboardLocationProvider : LocationProvider {
    override suspend fun getCurrentLocation(): LocationResult =
        LocationResult.Success(-6.2, 106.8, 10f)
}

class FakeDashboardDeviceStorage : SecureDeviceStorage {
    private var deviceId: String? = "test-installation"

    override fun getDeviceId(): kotlinx.coroutines.flow.Flow<String?> =
        kotlinx.coroutines.flow.flowOf(deviceId)

    override suspend fun saveDeviceId(deviceId: String) {
        this.deviceId = deviceId
    }
}

class FakeDashboardAttendanceRepository : AttendanceRepository {
    var callCount = 0
    var result: AttendanceOutcome = AttendanceOutcome.Success("OK")
    val keys = mutableListOf<String>()
    val requests = mutableListOf<AttendanceRequest>()

    override suspend fun submitAttendance(
        idempotencyKey: String,
        request: AttendanceRequest
    ): AttendanceOutcome {
        callCount++
        keys += idempotencyKey
        requests += request
        return result
    }
}

class FakeFcmRegistrationRepository : FcmRegistrationRepository {
    override suspend fun registerToken(token: String?): Boolean = true

    override suspend fun unregisterCurrentToken() = Unit
}
