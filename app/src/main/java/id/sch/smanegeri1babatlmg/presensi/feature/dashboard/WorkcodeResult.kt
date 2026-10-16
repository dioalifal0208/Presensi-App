package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

sealed class WorkcodeResult {
    data class Success(
        val workcode: WorkcodeDomainModel?,
        // 🌟 TAMBAHAN BARU: Status presensi user hari ini untuk workcode aktif
        val sudahAbsenDatang: Boolean = false,
        val sudahAbsenPulang: Boolean = false
    ) : WorkcodeResult()

    data class Error(
        val message: String,
        val isUnauthorized: Boolean = false,
        val isForbidden: Boolean = false
    ) : WorkcodeResult()
}