package id.sch.smanegeri1babatlmg.presensi.feature.attendance

import id.sch.smanegeri1babatlmg.presensi.core.security.SecureDeviceStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeSecureDeviceStorage : SecureDeviceStorage {
    private val deviceIdFlow = MutableStateFlow<String?>(null)

    override fun getDeviceId(): Flow<String?> = deviceIdFlow

    override suspend fun saveDeviceId(deviceId: String) {
        deviceIdFlow.value = deviceId
    }
}
