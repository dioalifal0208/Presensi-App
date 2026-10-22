package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

/**
 * Menentukan jeda polling dashboard saat aplikasi di depan:
 * - 15 detik bila jendela presensi terbuka (attendance_ui.action != "none") atau wajah menunggu persetujuan;
 * - 60 detik selain itu;
 * - lebih cepat bila batas jadwal efektif (mulai/selesai) atau akhir kunci wajah jatuh sebelum itu.
 */
object RefreshPolicy {
    const val FAST_INTERVAL_MILLIS = 15_000L
    const val SLOW_INTERVAL_MILLIS = 60_000L
    const val BOUNDARY_GRACE_MILLIS = 1_500L
    const val MIN_DELAY_MILLIS = 1_000L

    fun nextDelayMillis(state: AttendanceState?, deviceNowMillis: Long): Long {
        if (state == null) return SLOW_INTERVAL_MILLIS
        val actionOpen = state.attendanceUiAction in setOf("arrival", "departure")
        val facePending = state.face?.status == "pending" || state.face?.isPending == true
        val base = if (actionOpen || facePending) FAST_INTERVAL_MILLIS else SLOW_INTERVAL_MILLIS
        val nextBoundary = state.boundariesDeviceMillis.firstOrNull { it > deviceNowMillis }
            ?: return base
        val untilBoundary = nextBoundary - deviceNowMillis + BOUNDARY_GRACE_MILLIS
        return minOf(base, untilBoundary).coerceAtLeast(MIN_DELAY_MILLIS)
    }
}
