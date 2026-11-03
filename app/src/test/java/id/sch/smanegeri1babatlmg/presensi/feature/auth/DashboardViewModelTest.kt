package id.sch.smanegeri1babatlmg.presensi.feature.auth

import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AuthResponse
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.ParticipantData
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.UserData
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.UserResponseData
import id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider
import id.sch.smanegeri1babatlmg.presensi.feature.dashboard.DashboardViewModel
import id.sch.smanegeri1babatlmg.presensi.feature.dashboard.FakeWorkcodeApi
import id.sch.smanegeri1babatlmg.presensi.feature.dashboard.FakeDashboardAttendanceRepository
import id.sch.smanegeri1babatlmg.presensi.feature.dashboard.FakeDashboardDeviceStorage
import id.sch.smanegeri1babatlmg.presensi.feature.dashboard.FakeDashboardLocationProvider
import id.sch.smanegeri1babatlmg.presensi.feature.dashboard.FakeFcmRegistrationRepository
import id.sch.smanegeri1babatlmg.presensi.feature.dashboard.WorkcodeRepositoryImpl
import id.sch.smanegeri1babatlmg.presensi.feature.dashboard.AttendanceStateRepositoryImpl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import okhttp3.ResponseBody.Companion.toResponseBody
import kotlinx.coroutines.flow.firstOrNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {

    private lateinit var fakeApi: FakeAuthApi
    private lateinit var fakeWorkcodeApi: FakeWorkcodeApi
    private lateinit var fakeStorage: FakeSecureTokenStorage
    private lateinit var tokenProvider: AuthTokenProvider
    private lateinit var fakeRepository: AuthRepositoryImpl
    private lateinit var workcodeRepository: AttendanceStateRepositoryImpl
    private val testDispatcher = StandardTestDispatcher()

    private suspend fun createViewModel(): DashboardViewModel {
        fakeStorage.saveToken("test-session")
        return DashboardViewModel(
            fakeRepository,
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
        fakeApi = FakeAuthApi()
        fakeWorkcodeApi = FakeWorkcodeApi()
        fakeStorage = FakeSecureTokenStorage()
        tokenProvider = AuthTokenProvider()
        fakeRepository = AuthRepositoryImpl(fakeApi, fakeStorage, tokenProvider, FakeFcmRegistrationRepository())
        workcodeRepository = AttendanceStateRepositoryImpl(fakeWorkcodeApi, fakeStorage, tokenProvider)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun loadUser_withName_displaysName() = runTest {
        val user = UserData(id = 1, name = "John Doe", username = "johndoe", participant = ParticipantData(nama = "Participant Name"))
        fakeApi.meResult = Result.success(AuthResponse("success", UserResponseData(user)))
        
        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()
        
        assertEquals("John Doe", viewModel.userName)
    }

    @Test
    fun loadUser_withoutNameButWithUsername_displaysUsername() = runTest {
        val user = UserData(id = 1, name = "", username = "johndoe", participant = ParticipantData(nama = "Participant Name"))
        fakeApi.meResult = Result.success(AuthResponse("success", UserResponseData(user)))
        
        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()
        
        assertEquals("johndoe", viewModel.userName)
    }

    @Test
    fun loadUser_withoutNameAndUsernameButWithParticipant_displaysParticipantNama() = runTest {
        val user = UserData(id = 1, name = null, username = "   ", participant = ParticipantData(nama = "Participant Name"))
        fakeApi.meResult = Result.success(AuthResponse("success", UserResponseData(user)))
        
        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()
        
        assertEquals("Participant Name", viewModel.userName)
    }

    @Test
    fun loadUser_withoutAnyValidName_displaysPengguna() = runTest {
        val user = UserData(id = 1, name = null, username = null, participant = ParticipantData(nama = ""))
        fakeApi.meResult = Result.success(AuthResponse("success", UserResponseData(user)))
        
        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()
        
        assertEquals("Pengguna", viewModel.userName)
    }

    @Test
    fun logout_networkError_clearsSessionAndStopsLoading() = runTest {
        fakeApi.logoutResult = Result.failure(java.io.IOException())
        val viewModel = createViewModel()
        
        viewModel.logout()
        testDispatcher.scheduler.advanceUntilIdle()
        
        assertEquals(null, viewModel.errorMessage)
        assertFalse(viewModel.isLoggingOut)
    }

    @Test
    fun loadUser_networkErrorOnOpen_keepsSessionAndRetriesUntilServerAnswers() = runTest {
        val user = UserData(id = 1, name = "John Doe")
        fakeApi.meResult = Result.failure(java.io.IOException())

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceTimeBy(1_000)
        testDispatcher.scheduler.runCurrent()

        assertTrue(viewModel.isSessionLoading)
        assertTrue(viewModel.sessionError != null)
        assertEquals("test-session", fakeStorage.getToken().firstOrNull())

        fakeApi.meResult = Result.success(AuthResponse("success", UserResponseData(user)))
        testDispatcher.scheduler.advanceTimeBy(20_000)
        testDispatcher.scheduler.runCurrent()

        assertFalse(viewModel.isSessionLoading)
        assertEquals(null, viewModel.sessionError)
        assertEquals("John Doe", viewModel.userName)
    }

    @Test
    fun loadUser_manualRetry_recoversWithoutClearingToken() = runTest {
        fakeApi.meResult = Result.failure(java.io.IOException())
        val viewModel = createViewModel()
        testDispatcher.scheduler.runCurrent()
        assertTrue(viewModel.sessionError != null)

        fakeApi.meResult = Result.success(AuthResponse("success", UserResponseData(UserData(id = 1, name = "QA"))))
        viewModel.retrySession()
        testDispatcher.scheduler.runCurrent()

        assertEquals("QA", viewModel.userName)
        assertEquals(null, viewModel.sessionError)
        assertEquals("test-session", fakeStorage.getToken().firstOrNull())
    }
    @Test
    fun loadUser_unauthorizedOnOpen_clearsSession() = runTest {
        fakeApi.meResult = Result.failure(retrofit2.HttpException(retrofit2.Response.error<Any>(401, "".toResponseBody())))

        createViewModel()
        testDispatcher.scheduler.advanceTimeBy(1_000)
        testDispatcher.scheduler.runCurrent()

        assertEquals(null, fakeStorage.getToken().firstOrNull())
    }
}
