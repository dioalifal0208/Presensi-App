package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

import id.sch.smanegeri1babatlmg.presensi.core.network.dto.DashboardData
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.WorkcodeData
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.WorkcodeResponse
import id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider
import id.sch.smanegeri1babatlmg.presensi.feature.auth.AuthRepositoryImpl
import id.sch.smanegeri1babatlmg.presensi.feature.auth.FakeAuthApi
import id.sch.smanegeri1babatlmg.presensi.feature.auth.FakeSecureTokenStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelWorkcodeTest {

    private lateinit var fakeAuthApi: FakeAuthApi
    private lateinit var fakeWorkcodeApi: FakeWorkcodeApi
    private lateinit var fakeStorage: FakeSecureTokenStorage
    private lateinit var tokenProvider: AuthTokenProvider
    private lateinit var authRepository: AuthRepositoryImpl
    private lateinit var workcodeRepository: WorkcodeRepositoryImpl
    private val testDispatcher = StandardTestDispatcher()

    private suspend fun createViewModel(): DashboardViewModel {
        fakeStorage.saveToken("test-session")
        return DashboardViewModel(
            authRepository,
            workcodeRepository,
            FakeDashboardLocationProvider(),
            FakeDashboardDeviceStorage(),
            FakeDashboardAttendanceRepository(),
            FakeFcmRegistrationRepository()
        )
    }

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        fakeAuthApi = FakeAuthApi()
        fakeWorkcodeApi = FakeWorkcodeApi()
        fakeStorage = FakeSecureTokenStorage()
        tokenProvider = AuthTokenProvider()
        authRepository = AuthRepositoryImpl(
            fakeAuthApi,
            fakeStorage,
            tokenProvider,
            FakeFcmRegistrationRepository()
        )
        workcodeRepository = WorkcodeRepositoryImpl(fakeWorkcodeApi, fakeStorage, tokenProvider)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun init_loadsWorkcodeSuccessfully() = runTest {
        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        assertFalse(viewModel.isLoadingWorkcode)
        assertNull(viewModel.workcodeError)
        assertNotNull(viewModel.workcode)
        assertEquals("Jadwal Reguler", viewModel.workcode?.namaWorkcode)
    }

    @Test
    fun loadWorkcode_nullData_showsNullWorkcodeWithoutError() = runTest {
        fakeWorkcodeApi.workcodeResult = Result.success(
            WorkcodeResponse(status = "success", data = null)
        )
        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        assertFalse(viewModel.isLoadingWorkcode)
        assertNull(viewModel.workcodeError)
        assertNull(viewModel.workcode)
    }

    @Test
    fun loadWorkcode_networkError_showsErrorAndAllowsRetry() = runTest {
        fakeWorkcodeApi.workcodeResult = Result.failure(IOException())
        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        assertFalse(viewModel.isLoadingWorkcode)
        assertEquals("Tidak dapat terhubung ke server.", viewModel.workcodeError)
        assertNull(viewModel.workcode)

        fakeWorkcodeApi.workcodeResult = Result.success(
            WorkcodeResponse(
                status = "success",
                data = DashboardData(
                    workcode_aktif = WorkcodeData(
                        id = 2L,
                        nama_workcode = "Jadwal Ujian",
                        kategori = "Ujian",
                        jam_datang_mulai = "07:30:00",
                        jam_datang_selesai = "08:30:00",
                        jam_pulang_mulai = "12:00:00",
                        jam_pulang_selesai = "13:00:00"
                    )
                )
            )
        )
        viewModel.loadWorkcode()
        testDispatcher.scheduler.advanceUntilIdle()

        assertFalse(viewModel.isLoadingWorkcode)
        assertNull(viewModel.workcodeError)
        assertEquals("Jadwal Ujian", viewModel.workcode?.namaWorkcode)
    }
}
