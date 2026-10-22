package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

import id.sch.smanegeri1babatlmg.presensi.core.network.dto.WorkcodeResponse
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class AttendanceUiContractTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun contract_deserializesBothLocationsAndNullSchedule() {
        val nested = json.decodeFromString<WorkcodeResponse>("""
            {"status":"success","data":{"workcode_aktif":{"id":1,"nama_workcode":"Harian","kategori":"harian"},
              "attendance_ui":{"action":"arrival","reason":"arrival_open",
                "server_time":"2026-10-20T07:15:00+07:00",
                "effective_schedule":{"arrival":{"start":"2026-10-20T06:30:00+07:00","end":"2026-10-20T07:30:00+07:00","display":"06:30–07:30"}}}}}
        """.trimIndent())
        assertEquals("06:30–07:30", nested.data?.attendance_ui?.effective_schedule?.arrival?.display)
        val empty = json.decodeFromString<WorkcodeResponse>("""
            {"status":"success","data":null,"attendance_ui":{"action":"none","reason":"no_active_workcode","effective_schedule":null}}
        """.trimIndent())
        assertNull(empty.data)
        assertEquals("none", empty.attendance_ui?.action)
        assertNull(empty.attendance_ui?.effective_schedule)
    }

    @Test
    fun attendanceTimes_supportUtcAndOffsetAndHideMalformedValues() {
        assertEquals("07:15", attendanceDisplayTime("2026-10-20T00:15:00.000000Z"))
        assertEquals("07:15", attendanceDisplayTime("2026-10-20T07:15:00+07:00"))
        assertEquals("—", attendanceDisplayTime("invalid"))
    }

    @Test
    fun attendanceMapCamera_fitsRadiusAndBothLocationsInVisibleMapArea() {
        val camera = attendanceMapCamera(
            latitude = -7.1121,
            longitude = 112.1643,
            radiusMeters = 100.0,
            viewportWidthDp = 400f,
            viewportHeightDp = 800f,
            occludedBottomDp = 300f,
            occludedTopDp = 100f,
            userLatitude = -7.1125,
            userLongitude = 112.1650
        )

        assertTrue(camera.zoom in 0f..20f)
        assertNotEquals(-7.1121, camera.targetLatitude, 0.000001)
        assertEquals(112.1643, camera.targetLongitude, 0.00001)

        val largerRadius = attendanceMapCamera(
            latitude = -7.1121,
            longitude = 112.1643,
            radiusMeters = 200.0,
            viewportWidthDp = 400f,
            viewportHeightDp = 800f,
            occludedBottomDp = 300f,
            occludedTopDp = 100f,
            userLatitude = -7.1125,
            userLongitude = 112.1650
        )
        assertTrue(largerRadius.zoom < camera.zoom)
    }

    @Test
    fun attendanceMapCamera_radiusCircleFillsVisibleWidthInDp() {
        // Layar 1080 px pada density 3 = 360 dp; peta Google memakai dp untuk level zoom.
        val camera = attendanceMapCamera(
            latitude = -7.1121,
            longitude = 112.1643,
            radiusMeters = 100.0,
            viewportWidthDp = 360f,
            viewportHeightDp = 800f,
            occludedBottomDp = 300f,
            occludedTopDp = 100f
        )
        val metersPerDp = 156_543.03392 * kotlin.math.cos(Math.toRadians(-7.1121)) /
            Math.pow(2.0, camera.zoom.toDouble())
        val circleDiameterDp = 2 * 100.0 / metersPerDp
        val availableWidthDp = 360.0 - 2 * MAP_EDGE_PADDING_DP

        assertTrue("Lingkaran radius tidak boleh terpotong", circleDiameterDp <= availableWidthDp + 1)
        assertTrue("Lingkaran radius harus mengisi area peta", circleDiameterDp >= availableWidthDp * 0.9)
    }

    @Test
    fun attendanceMapCamera_shortWideCardFitsCircleByHeight() {
        // Kartu peta ringkas di beranda: lebar ±308 dp, tinggi ±156 dp.
        val camera = attendanceMapCamera(
            latitude = -7.1121,
            longitude = 112.1643,
            radiusMeters = 100.0,
            viewportWidthDp = 308f,
            viewportHeightDp = 156f,
            occludedBottomDp = 0f,
            occludedTopDp = 0f,
            edgePaddingDp = 18f
        )
        val metersPerDp = 156_543.03392 * kotlin.math.cos(Math.toRadians(-7.1121)) /
            Math.pow(2.0, camera.zoom.toDouble())
        val circleDiameterDp = 2 * 100.0 / metersPerDp

        assertTrue("Lingkaran harus muat di tinggi kartu: $circleDiameterDp dp", circleDiameterDp <= 156.0 - 2 * 18 + 1)
    }
}
