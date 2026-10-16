package id.sch.smanegeri1babatlmg.presensi.core.network.dto

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertTrue
import org.junit.Test

class AttendanceRequestSerializationTest {

    @Test
    fun attendanceRequest_serializesDeviceTimestampWithExpectedWireName() {
        val request = AttendanceRequest(
            latitude = -7.1121,
            longitude = 112.1643,
            accuracy = 10f,
            installationId = "installation-id",
            deviceTimestamp = "2026-10-16T08:30:00Z",
            faceDescriptor = listOf(0.1f)
        )

        val payload = Json.encodeToString(request)

        assertTrue(payload.contains("\"device_timestamp\":\"2026-10-16T08:30:00Z\""))
    }
}
