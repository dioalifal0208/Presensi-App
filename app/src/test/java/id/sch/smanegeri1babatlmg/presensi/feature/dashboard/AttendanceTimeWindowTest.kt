package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

import java.time.LocalTime
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AttendanceTimeWindowTest {
    @Test
    fun acceptsServerTimeWithSecondsAndInclusiveBoundaries() {
        assertTrue(
            isWaktuAktif(
                "07:00:00",
                "08:00:00",
                LocalTime.of(7, 0)
            )
        )
        assertTrue(
            isWaktuAktif(
                "07:00:00",
                "08:00:00",
                LocalTime.of(8, 0)
            )
        )
    }

    @Test
    fun handlesOvernightWindow() {
        assertTrue(
            isWaktuAktif(
                "22:00:00",
                "02:00:00",
                LocalTime.of(23, 0)
            )
        )
        assertTrue(
            isWaktuAktif(
                "22:00:00",
                "02:00:00",
                LocalTime.of(1, 0)
            )
        )
        assertFalse(
            isWaktuAktif(
                "22:00:00",
                "02:00:00",
                LocalTime.of(12, 0)
            )
        )
    }

    @Test
    fun rejectsMissingOrInvalidTimes() {
        assertFalse(isWaktuAktif(null, "08:00:00", LocalTime.of(7, 30)))
        assertFalse(isWaktuAktif("not-a-time", "08:00:00", LocalTime.of(7, 30)))
    }
}
