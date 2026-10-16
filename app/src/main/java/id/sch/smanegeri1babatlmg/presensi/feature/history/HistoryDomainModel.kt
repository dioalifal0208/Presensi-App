package id.sch.smanegeri1babatlmg.presensi.feature.history

data class HistoryItem(
    val id: Long,
    val title: String,
    val subtitle: String?,
    val status: String,
    val waktuHadir: String,
    val waktuPulang: String,
    val kategori: String? = null,
    val workcodeId: Long? = null,
    val tanggalPresensi: String? = null
)

data class HistoryPage(
    val items: List<HistoryItem>,
    val canLoadMore: Boolean
)
