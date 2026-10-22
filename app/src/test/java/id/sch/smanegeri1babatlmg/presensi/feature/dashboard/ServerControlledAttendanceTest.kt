package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerControlledAttendanceTest {

    @Test
    fun workcodeModel_keepsScheduleAsDisplayOnly() {
        val workcode = WorkcodeDomainModel(
            id = 1,
            namaWorkcode = "Jadwal",
            kategori = "harian",
            jamDatangDisplay = "Jam datang: 07:00-08:00",
            jamPulangDisplay = "Jam pulang: 15:00-16:00"
        )

        assertEquals("Jam datang: 07:00-08:00", workcode.jamDatangDisplay)
        assertEquals("Jam pulang: 15:00-16:00", workcode.jamPulangDisplay)
        assertTrue(workcode.id > 0)
    }
}
