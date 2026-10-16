package id.sch.smanegeri1babatlmg.presensi.feature.history

sealed class HistoryResult {
    data class Success(val data: HistoryPage) : HistoryResult()
    data class Error(
        val message: String,
        val isUnauthorized: Boolean = false,
        val isForbidden: Boolean = false
    ) : HistoryResult()
}
