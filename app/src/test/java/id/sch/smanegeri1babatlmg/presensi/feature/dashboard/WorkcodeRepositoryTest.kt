package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

import id.sch.smanegeri1babatlmg.presensi.core.network.dto.WorkcodeResponse
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.DashboardData
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.WorkcodeData
import id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider
import id.sch.smanegeri1babatlmg.presensi.feature.auth.FakeAuthApi
import id.sch.smanegeri1babatlmg.presensi.feature.auth.FakeSecureTokenStorage
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId

class WorkcodeRepositoryTest {

    private lateinit var fakeApi: FakeWorkcodeApi
    private lateinit var fakeStorage: FakeSecureTokenStorage
    private lateinit var tokenProvider: AuthTokenProvider
    private lateinit var repository: WorkcodeRepositoryImpl

    @Before
    fun setup() {
        fakeApi = FakeWorkcodeApi()
        fakeStorage = FakeSecureTokenStorage()
        tokenProvider = AuthTokenProvider()
        repository = WorkcodeRepositoryImpl(fakeApi, fakeStorage, tokenProvider)
    }

    @Test
    fun getActiveWorkcode_success_formatsTimeAndReturnsData() = runTest {
        val schedule = buildJsonObject {
            put("jam_datang_mulai", JsonPrimitive("07:00:00"))
            put("jam_datang_selesai", JsonPrimitive("08:00:00"))
            put("jam_pulang_mulai", JsonPrimitive("15:00:00"))
            put("jam_pulang_selesai", JsonPrimitive("16:00:00"))
        }
        fakeApi.workcodeResult = Result.success(
            WorkcodeResponse(
                status = "success",
                data = DashboardData(
                    workcode_aktif = WorkcodeData(
                        id = 1,
                        nama_workcode = "Jadwal Reguler",
                        kategori = "Harian",
                        jadwal_per_hari = JsonArray(List(7) { schedule })
                    )
                )
            )
        )

        val result = repository.getActiveWorkcode()

        assertTrue(result is WorkcodeResult.Success)
        val data = (result as WorkcodeResult.Success).workcode
        assertNotNull(data)
        assertEquals("Jadwal Reguler", data?.namaWorkcode)
        assertEquals("Harian", data?.kategori)
        assertEquals("Jam datang: 07.00–08.00", data?.jamDatangDisplay)
        assertEquals("Jam pulang: 15.00–16.00", data?.jamPulangDisplay)
    }

    @Test
    fun getActiveWorkcode_nullData_returnsSuccessWithNull() = runTest {
        fakeApi.workcodeResult = Result.success(WorkcodeResponse(status = "success", data = null))

        val result = repository.getActiveWorkcode()

        assertTrue(result is WorkcodeResult.Success)
        assertNull((result as WorkcodeResult.Success).workcode)
    }

    @Test
    fun getActiveWorkcode_networkError_returnsErrorMessage() = runTest {
        fakeApi.workcodeResult = Result.failure(IOException())

        val result = repository.getActiveWorkcode()

        assertTrue(result is WorkcodeResult.Error)
        val error = result as WorkcodeResult.Error
        assertEquals("Tidak dapat terhubung ke server.", error.message)
        assertFalse(error.isUnauthorized)
        assertFalse(error.isForbidden)
    }

    @Test
    fun getActiveWorkcode_http401_clearsSessionAndReturnsUnauthorized() = runTest {
        fakeStorage.saveToken("valid_token")
        tokenProvider.token = "valid_token"
        fakeApi.workcodeResult = Result.failure(FakeAuthApi.createHttpException(401))

        val result = repository.getActiveWorkcode()

        assertTrue(result is WorkcodeResult.Error)
        val error = result as WorkcodeResult.Error
        assertTrue(error.isUnauthorized)
        assertEquals("Sesi berakhir. Silakan masuk kembali.", error.message)
        assertNull(fakeStorage.getToken().firstOrNull())
        assertNull(tokenProvider.token)
    }

    @Test
    fun getActiveWorkcode_http403_returnsForbiddenWithoutClearingSession() = runTest {
        fakeStorage.saveToken("valid_token")
        tokenProvider.token = "valid_token"
        fakeApi.workcodeResult = Result.failure(FakeAuthApi.createHttpException(403))

        val result = repository.getActiveWorkcode()

        assertTrue(result is WorkcodeResult.Error)
        val error = result as WorkcodeResult.Error
        assertTrue(error.isForbidden)
        assertEquals("Akun Anda tidak memiliki akses jadwal presensi.", error.message)
        assertEquals("valid_token", fakeStorage.getToken().firstOrNull())
        assertEquals("valid_token", tokenProvider.token)
    }
}
