package id.sch.smanegeri1babatlmg.presensi.feature.auth

import id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider
import id.sch.smanegeri1babatlmg.presensi.feature.dashboard.FakeFcmRegistrationRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    private lateinit var viewModel: AuthViewModel
    private lateinit var fakeRepository: AuthRepositoryImpl
    private lateinit var fakeApi: FakeAuthApi
    private lateinit var fakeStorage: FakeSecureTokenStorage
    private lateinit var tokenProvider: AuthTokenProvider
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        fakeApi = FakeAuthApi()
        fakeStorage = FakeSecureTokenStorage()
        tokenProvider = AuthTokenProvider()
        fakeRepository = AuthRepositoryImpl(fakeApi, fakeStorage, tokenProvider, FakeFcmRegistrationRepository())
        viewModel = AuthViewModel(fakeRepository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun login_emptyFields_showsLocalError() {
        viewModel.updateLogin("")
        viewModel.updatePassword("")
        
        viewModel.onLoginClick()
        
        assertEquals("Harap isi semua kolom.", viewModel.errorMessage)
        assertFalse(viewModel.isLoading)
    }

    @Test
    fun login_passwordWithSpaces_showsLocalValidationError() {
        viewModel.updateLogin("username")
        viewModel.updatePassword(" password")
        viewModel.onLoginClick()
        assertEquals("Password tidak boleh diawali atau diakhiri spasi.", viewModel.errorMessage)
        assertFalse(viewModel.isLoading)

        viewModel.updatePassword("password ")
        viewModel.onLoginClick()
        assertEquals("Password tidak boleh diawali atau diakhiri spasi.", viewModel.errorMessage)
        assertFalse(viewModel.isLoading)
    }

    @Test
    fun login_passesExactLoginAndPasswordWithoutModification() = runTest {
        val exactLogin = "  User.Name_123@Domain.Com  "
        val exactPassword = "P@ss w0rd!#123"

        viewModel.updateLogin(exactLogin)
        viewModel.updatePassword(exactPassword)

        viewModel.onLoginClick()
        testDispatcher.scheduler.advanceUntilIdle()

        assertNotNull(fakeApi.lastLoginRequest)
        assertEquals(exactLogin, fakeApi.lastLoginRequest?.login)
        assertEquals(exactPassword, fakeApi.lastLoginRequest?.password)
    }

    @Test
    fun login_success_triggersSuccessEvent() = runTest {
        viewModel.updateLogin("test")
        viewModel.updatePassword("test")
        
        viewModel.onLoginClick()
        testDispatcher.scheduler.advanceUntilIdle()
        
        assertNull(viewModel.errorMessage)
        assertFalse(viewModel.isLoading)
        // Check if token was saved
        assertTrue(fakeRepository.hasToken())
    }

    @Test
    fun login_invalidCredentials_showsError() = runTest {
        fakeApi.loginResult = Result.failure(FakeAuthApi.createHttpException(401))
        viewModel.updateLogin("test")
        viewModel.updatePassword("test")
        
        viewModel.onLoginClick()
        testDispatcher.scheduler.advanceUntilIdle()
        
        assertEquals("Login gagal. Periksa kembali data Anda.", viewModel.errorMessage)
        assertFalse(viewModel.isLoading)
    }
}
