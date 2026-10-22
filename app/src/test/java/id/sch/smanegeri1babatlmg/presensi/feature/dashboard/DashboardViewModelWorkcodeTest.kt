package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

import id.sch.smanegeri1babatlmg.presensi.core.network.dto.*
import id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider
import id.sch.smanegeri1babatlmg.presensi.feature.auth.*
import id.sch.smanegeri1babatlmg.presensi.feature.attendance.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.*
import org.junit.*
import org.junit.Assert.*

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelWorkcodeTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var api: FakeWorkcodeApi
    private lateinit var storage: FakeSecureTokenStorage
    private lateinit var tokens: AuthTokenProvider
    private lateinit var attendance: FakeDashboardAttendanceRepository
    private lateinit var states: AttendanceStateRepositoryImpl
    @Before fun setup() {
        Dispatchers.setMain(dispatcher)
        api = FakeWorkcodeApi(); storage = FakeSecureTokenStorage(); tokens = AuthTokenProvider()
        attendance = FakeDashboardAttendanceRepository()
        states = AttendanceStateRepositoryImpl(api, storage, tokens)
    }
    @After fun teardown() { Dispatchers.resetMain() }
    private suspend fun vm(): DashboardViewModel {
        storage.saveToken("session"); tokens.token = "session"
        val auth = AuthRepositoryImpl(FakeAuthApi(), storage, tokens, FakeFcmRegistrationRepository())
        return DashboardViewModel(auth, states, FakeDashboardLocationProvider(),
            FakeDashboardDeviceStorage(), attendance, FakeFcmRegistrationRepository(), tokens)
    }

    @Test fun readyStateOpensCameraOnlyAfterRefresh() = runTest(dispatcher) {
        val vm = vm(); runCurrent()
        assertEquals("Jadwal Reguler", vm.workcode?.namaWorkcode)
        assertTrue(vm.isFaceAttendanceAvailable)
        val next = async { vm.attendanceVerificationEvent.first() }
        vm.prepareAttendance(); runCurrent()
        assertEquals(Unit, next.await())
        assertEquals(2, api.callCount)
    }
    @Test fun pendingCannotOpenCamera() = runTest(dispatcher) {
        api.face = FaceStateDto(status = "pending", ready = false)
        val vm = vm(); runCurrent()
        vm.prepareAttendance(); runCurrent()
        assertFalse(vm.isFaceAttendanceAvailable)
        assertEquals("Data wajah menunggu persetujuan admin.", vm.submitMessage)
    }
    @Test fun enrollmentCtaUsesServerState() = runTest(dispatcher) {
        api.face = FaceStateDto(status = "none", can_enroll = true)
        val vm = vm(); runCurrent()
        val event = async { vm.enrollmentEvent.first() }
        vm.prepareAttendance(); runCurrent()
        assertEquals(Unit, event.await())
        assertEquals(0, attendance.callCount)
    }
    @Test fun newCaptureNewKeyRetrySameBodyAlreadyIsNotNewSuccess() = runTest(dispatcher) {
        val vm = vm(); runCurrent()
        attendance.result = AttendanceOutcome.Network("retry")
        val vector = FloatArray(128) { 0.1f }
        vm.submitAttendance(vector); runCurrent()
        assertTrue(vector.all { it == 0f })
        assertTrue(vm.canRetry)
        attendance.result = AttendanceOutcome.Already("Sudah presensi")
        vm.retryAttendance(); runCurrent()
        assertFalse(vm.isSubmitSuccess)
        assertEquals("Sudah presensi", vm.submitMessage)
        assertEquals(attendance.keys[0], attendance.keys[1])
        assertEquals(attendance.requests[0], attendance.requests[1])
        attendance.result = AttendanceOutcome.Success("Tercatat")
        vm.submitAttendance(FloatArray(128) { 0.2f }); runCurrent()
        assertNotEquals(attendance.keys[0], attendance.keys[2])
        assertTrue(vm.isSubmitSuccess)
    }
    @Test fun facePhotoIsSentAsJpegDataUrlAndKeptForRetry() = runTest(dispatcher) {
        val vm = vm(); runCurrent()
        attendance.result = AttendanceOutcome.Network("retry")
        val photo = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
        vm.submitAttendance(FloatArray(128) { 0.1f }, photo); runCurrent()
        assertTrue(photo.all { it == 0.toByte() })
        assertEquals("data:image/jpeg;base64,/9j/", attendance.requests[0].faceCapture)
        vm.retryAttendance(); runCurrent()
        assertEquals(attendance.requests[0].faceCapture, attendance.requests[1].faceCapture)
    }
    @Test fun invalidDescriptorNeverSent() = runTest(dispatcher) {
        val vm = vm(); runCurrent()
        val invalid = FloatArray(512) { 1f }
        vm.submitAttendance(invalid); runCurrent()
        assertTrue(invalid.all { it == 0f })
        assertEquals(0, attendance.callCount)
    }
    @Test fun refreshFailureRetainsDisplayButPreventsCapture() = runTest(dispatcher) {
        val vm = vm(); runCurrent()
        api.workcodeResult = Result.failure(java.io.IOException())
        vm.prepareAttendance(); runCurrent()
        assertNotNull(vm.workcode)
        assertFalse(vm.isFaceAttendanceAvailable)
        assertNotNull(vm.workcodeError)
        assertEquals(0, attendance.callCount)
    }
    @Test fun logoutClearsStateAndPendingAttempt() = runTest(dispatcher) {
        val vm = vm(); runCurrent()
        attendance.result = AttendanceOutcome.Network("retry")
        vm.submitAttendance(FloatArray(128) { 0.1f }); runCurrent()
        vm.logout(); runCurrent()
        assertNull(states.state.value)
        assertFalse(vm.canRetry)
    }
}
