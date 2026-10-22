package id.sch.smanegeri1babatlmg.presensi.feature.auth

import id.sch.smanegeri1babatlmg.presensi.core.device.DeviceIdentity
import id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider
import id.sch.smanegeri1babatlmg.presensi.feature.dashboard.FakeFcmRegistrationRepository
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonElement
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
    fun accountLockedToAnotherPhoneShowsServerMessage() = runTest {
        api.loginResult = Result.failure(httpError(403, """
            {"status":"error","code":"device_not_registered",
             "message":"Akun Anda sudah terdaftar di HP lain (Samsung A12). Minta admin mereset kunci perangkat agar bisa login di HP ini.",
             "data":{"registered_device_model":"Samsung A12"}}
        """))

        val error = repository.login("peserta", "rahasia") as AuthResult.Error

        assertEquals(
            "Akun Anda sudah terdaftar di HP lain (Samsung A12). Minta admin mereset kunci perangkat agar bisa login di HP ini.",
            error.message
        )
        assertFalse(error.updateRequired)
    }

    @Test
    fun deviceLockedToAnotherAccountShowsServerMessage() = runTest {
        api.loginResult = Result.failure(httpError(403, """
            {"status":"error","code":"device_in_use","message":"Perangkat ini sudah terkunci untuk akun lain."}
        """))

        assertEquals("Perangkat ini sudah terkunci untuk akun lain.", (repository.login("peserta", "rahasia") as AuthResult.Error).message)
    }

    @Test
    fun otherForbiddenResponsesUseGenericMessage() = runTest {
        api.loginResult = Result.failure(httpError(403, """{"status":"error","message":"Akses ditolak."}"""))

        assertEquals("Login gagal. Coba lagi atau periksa data Anda.", (repository.login("peserta", "rahasia") as AuthResult.Error).message)
    }

    @Test
    fun outdatedAppIsFlaggedForUpdate() = runTest {
        api.loginResult = Result.failure(httpError(426, """{"status":"error","code":"app_update_required","message":"Perbarui aplikasi."}"""))

        val error = repository.login("peserta", "rahasia") as AuthResult.Error

        assertTrue(error.updateRequired)
        assertEquals("Perbarui aplikasi.", error.message)
    }

    private fun errorResponse(code: Int, body: String): Response<JsonElement> =
        Response.error(code, body.trimIndent().toResponseBody("application/json".toMediaType()))

    private fun httpError(code: Int, body: String) = HttpException(errorResponse(code, body))
}
