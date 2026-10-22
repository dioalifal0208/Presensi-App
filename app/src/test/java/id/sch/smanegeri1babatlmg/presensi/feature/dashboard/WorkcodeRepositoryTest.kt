package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AttendanceUiDto
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.EffectiveScheduleDto
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.ScheduleWindowDto
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.DashboardData
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.WorkcodeData
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.WorkcodeResponse
import id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider
import id.sch.smanegeri1babatlmg.presensi.feature.auth.FakeAuthApi
import id.sch.smanegeri1babatlmg.presensi.feature.auth.FakeSecureTokenStorage
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.IOException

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
    fun getActiveWorkcode_displaysServerScheduleWithoutSelectingDeviceDay() = runTest {
        fakeApi.workcodeResult = Result.success(
            WorkcodeResponse(
                status = "success",
                data = DashboardData(
                    attendance_ui = AttendanceUiDto(action = "arrival", reason = "arrival_open", effective_schedule = EffectiveScheduleDto(
                        arrival = ScheduleWindowDto(display = "06:30–07:30"),
                        departure = ScheduleWindowDto(display = "14:00–16:00")
                    )),
                    workcode_aktif = WorkcodeData(
                        id = 1,
                        nama_workcode = "Jadwal Reguler",
                        kategori = "Harian",
                        jam_datang_mulai = "07:00:00",
                        jam_datang_selesai = "08:00:00",
                        jam_pulang_mulai = "15:00:00",
                        jam_pulang_selesai = "16:00:00"
                    )
                )
            )
        )

        val result = repository.getActiveWorkcode()

        assertTrue(result is WorkcodeResult.Success)
        val data = (result as WorkcodeResult.Success).workcode
        assertNotNull(data)
        assertEquals("Jadwal Reguler", data?.namaWorkcode)
        assertEquals("Jam datang: 06:30–07:30", data?.jamDatangDisplay)
        assertEquals("Jam pulang: 14:00–16:00", data?.jamPulangDisplay)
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
        assertEquals("Tidak dapat terhubung ke server.", (result as WorkcodeResult.Error).message)
    }

    @Test
    fun getActiveWorkcode_http401_clearsSessionAndReturnsUnauthorized() = runTest {
        fakeStorage.saveToken("valid_token")
        tokenProvider.token = "valid_token"
        fakeApi.workcodeResult = Result.failure(FakeAuthApi.createHttpException(401))
        val result = repository.getActiveWorkcode()
        assertTrue((result as WorkcodeResult.Error).isUnauthorized)
        assertNull(fakeStorage.getToken().firstOrNull())
        assertNull(tokenProvider.token)
    }

    @Test
    fun getActiveWorkcode_http403_returnsForbiddenWithoutClearingSession() = runTest {
        fakeStorage.saveToken("valid_token")
        tokenProvider.token = "valid_token"
        fakeApi.workcodeResult = Result.failure(FakeAuthApi.createHttpException(403))
        val result = repository.getActiveWorkcode()
        assertTrue((result as WorkcodeResult.Error).isForbidden)
        assertEquals("valid_token", fakeStorage.getToken().firstOrNull())
    }
    @Test
    fun responseLocations_andActions_followServerAndFailClosed() = runTest {
        val original = fakeApi.workcodeResult.getOrThrow()
        val variants = listOf(
            Triple("arrival", "arrival_open", AttendanceAction.ARRIVAL),
            Triple("departure", "departure_open", AttendanceAction.DEPARTURE),
            Triple("none", "departure_not_open", AttendanceAction.NONE),
            Triple("future_action", "arrival_open", AttendanceAction.NONE),
            Triple("arrival", "future_reason", AttendanceAction.NONE),
            Triple("arrival", null, AttendanceAction.NONE)
        )
        for ((action, reason, expected) in variants) {
            val ui = AttendanceUiDto(action = action, reason = reason)
            fakeApi.workcodeResult = Result.success(original.copy(
                data = original.data!!.copy(attendance_ui = ui),
                attendance_ui = AttendanceUiDto(action = "none")
            ))
            assertEquals(expected, (repository.getActiveWorkcode(true) as WorkcodeResult.Success).attendanceAction)
        }
        fakeApi.workcodeResult = Result.success(original.copy(
            data = original.data!!.copy(attendance_ui = null),
            attendance_ui = AttendanceUiDto(action = "departure", reason = "departure_open")
        ))
        assertEquals(AttendanceAction.DEPARTURE, (repository.getActiveWorkcode(true) as WorkcodeResult.Success).attendanceAction)
        fakeApi.workcodeResult = Result.success(WorkcodeResponse(
            "success", data = null,
            attendance_ui = AttendanceUiDto(action = "none", reason = "no_active_workcode", message = "Belum ada workcode yang aktif.")
        ))
        val empty = repository.getActiveWorkcode(true) as WorkcodeResult.Success
        assertNull(empty.workcode)
        assertEquals(AttendanceAction.NONE, empty.attendanceAction)
        assertEquals("Belum ada workcode yang aktif.", empty.attendanceMessage)
    }

    @Test
    fun missingEffectiveSchedule_doesNotUseGeneralSchedule() = runTest {
        val result = repository.getActiveWorkcode() as WorkcodeResult.Success
        assertEquals("Jam datang: Jadwal belum tersedia", result.workcode?.jamDatangDisplay)
        assertEquals("Jam pulang: Jadwal belum tersedia", result.workcode?.jamPulangDisplay)
    }

    @Test
    fun failedRefresh_cannotRestoreStaleCachedAction() = runTest {
        repository.getActiveWorkcode()
        fakeApi.workcodeResult = Result.failure(IOException())
        assertTrue(repository.getActiveWorkcode(true) is WorkcodeResult.Error)
        assertTrue(repository.getActiveWorkcode() is WorkcodeResult.Error)
    }

}
