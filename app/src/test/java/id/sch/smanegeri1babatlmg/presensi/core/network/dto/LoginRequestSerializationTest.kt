package id.sch.smanegeri1babatlmg.presensi.core.network.dto

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginRequestSerializationTest {
    @Test
    fun loginRequest_serializesDeviceNameCorrectly() {
        val request = LoginRequest(
            login = "test_user",
            password = "test_password",
            deviceName = "PRESENSI SMABA Android"
        )
        val jsonString = Json.encodeToString(request)
        
        assertTrue(jsonString.contains("\"device_name\":\"PRESENSI SMABA Android\""))
        assertTrue(jsonString.contains("\"login\":\"test_user\""))
        assertTrue(jsonString.contains("\"password\":\"test_password\""))
    }
}
