package id.sch.smanegeri1babatlmg.presensi.feature.auth

import id.sch.smanegeri1babatlmg.presensi.core.device.DeviceIdentity
import id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider
import id.sch.smanegeri1babatlmg.presensi.feature.dashboard.FakeFcmRegistrationRepository
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

/** Kunci perangkat di sisi aplikasi: identitas HP dikirim saat login dan respons 403/426 dibaca. */
class DeviceLockAuthTest {

    private lateinit var api: FakeAuthApi
    private lateinit var repository: AuthRepositoryImpl

    private val device = object : DeviceIdentity {
        override val deviceId = "ffee112233445566"
        override val deviceModel = "Realme RMX2061"
    }

    @Before
    fun setup() {
        api = FakeAuthApi()
        repository = AuthRepositoryImpl(api, FakeSecureTokenStorage(), AuthTokenProvider(), FakeFcmRegistrationRepository(), device)
    }

    @Test
    fun loginSendsAndroidIdAndModel() = runTest {
        repository.login("peserta", "rahasia")

        assertEquals("ffee112233445566", api.lastLoginRequest?.deviceId)
        assertEquals("Realme RMX2061", api.lastLoginRequest?.deviceModel)
    }

    @Test
    fun accountLockedToAnotherPhoneIsReportedWithRejectionReason() = runTest {
        api.loginResult = Result.failure(httpError(403, """
            {"status":"error","code":"device_not_registered","message":"Akun Anda terdaftar di perangkat lain.",
             "data":{"registered_device_model":"Samsung A12",
                     "device_change_request":{"status":"rejected","rejection_reason":"Bukan HP pribadi","created_at":"2026-10-19T08:00:00+07:00"}}}
        """))

        val lock = (repository.login("peserta", "rahasia") as AuthResult.Error).deviceLock!!

        assertEquals(DeviceLockInfo.CODE_NOT_REGISTERED, lock.code)
        assertEquals("Samsung A12", lock.registeredDeviceModel)
        assertTrue(lock.isRejected)
        assertFalse(lock.isPending)
        assertEquals("Bukan HP pribadi", lock.rejectionReason)
    }

    @Test
    fun pendingChangeRequestIsReported() = runTest {
        api.loginResult = Result.failure(httpError(403, """
            {"status":"error","code":"device_change_pending","message":"Menunggu persetujuan admin.",
             "data":{"registered_device_model":"Samsung A12","device_change_request":{"status":"pending"}}}
        """))

        val lock = (repository.login("peserta", "rahasia") as AuthResult.Error).deviceLock!!

        assertTrue(lock.isPending)
        assertEquals("Menunggu persetujuan admin.", lock.message)
    }

    @Test
    fun otherForbiddenResponsesAreNotTreatedAsDeviceLock() = runTest {
        api.loginResult = Result.failure(httpError(403, """{"status":"error","message":"Akses ditolak."}"""))

        assertNull((repository.login("peserta", "rahasia") as AuthResult.Error).deviceLock)
    }

    @Test
    fun deviceLockedToAnotherAccountShowsServerMessage() = runTest {
        api.loginResult = Result.failure(httpError(403, """
            {"status":"error","code":"device_in_use","message":"Perangkat ini sudah terkunci untuk akun lain."}
        """))

        val error = repository.login("peserta", "rahasia") as AuthResult.Error

        assertNull(error.deviceLock)
        assertEquals("Perangkat ini sudah terkunci untuk akun lain.", error.message)
    }

    @Test
    fun outdatedAppIsFlaggedForUpdate() = runTest {
        api.loginResult = Result.failure(httpError(426, """{"status":"error","code":"app_update_required","message":"Perbarui aplikasi."}"""))

        val error = repository.login("peserta", "rahasia") as AuthResult.Error

        assertTrue(error.updateRequired)
        assertEquals("Perbarui aplikasi.", error.message)
    }

    @Test
    fun deviceChangeRequestUsesSameCredentialsAndThisPhone() = runTest {
        api.deviceChangeResult = Result.success(Response.success<JsonElement>(
            201, JsonObject(mapOf("message" to JsonPrimitive("Pengajuan terkirim.")))
        ))

        val result = repository.requestDeviceChange("peserta", "rahasia", "HP lama rusak")

        assertEquals(DeviceChangeResult.Submitted("Pengajuan terkirim."), result)
        assertEquals("ffee112233445566", api.lastDeviceChangeRequest?.deviceId)
        assertEquals("HP lama rusak", api.lastDeviceChangeRequest?.reason)
    }

    @Test
    fun deviceChangeHandlesAlreadyAllowedAndWrongPassword() = runTest {
        api.deviceChangeResult = Result.success(errorResponse(409, """{"code":"device_already_allowed"}"""))
        assertEquals(DeviceChangeResult.AlreadyAllowed, repository.requestDeviceChange("peserta", "rahasia", "HP lama rusak"))

        api.deviceChangeResult = Result.success(errorResponse(401, """{"message":"auth.failed"}"""))
        assertEquals(
            DeviceChangeResult.Error("Username atau password salah."),
            repository.requestDeviceChange("peserta", "salah", "HP lama rusak")
        )
    }

    private fun errorResponse(code: Int, body: String): Response<JsonElement> =
        Response.error(code, body.trimIndent().toResponseBody("application/json".toMediaType()))

    private fun httpError(code: Int, body: String) = HttpException(errorResponse(code, body))
}
