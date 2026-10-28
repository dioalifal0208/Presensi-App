package id.sch.smanegeri1babatlmg.presensi.core.network.dto

import kotlinx.serialization.Serializable

@Serializable
data class HistoryWorkcodeDto(
    val id: Long,
    val nama_workcode: String? = null,
    val kategori: String? = null
)

@Serializable
data class HistoryLeaveRequestDto(
    val id: Long,
    val status_approval: String? = null,
    val tipe: String? = null
)

@Serializable
data class HistoryItemDto(
    val id: Long,
    val workcode: HistoryWorkcodeDto? = null,
    val status: String? = null,
    /** Tanggal presensi (yyyy-MM-dd) dari server; kosong pada server versi lama. */
    val tanggal: String? = null,
    val waktu_hadir: String? = null,
    val waktu_pulang: String? = null,
    val created_at: String? = null,
    val leave_request: HistoryLeaveRequestDto? = null
)

@Serializable
data class HistoryMetaDto(
    val current_page: Int,
    val last_page: Int,
    val per_page: Int,
    val total: Int
)

@Serializable
data class HistoryResponse(
    val status: String,
    val data: List<HistoryItemDto> = emptyList(),
    val meta: HistoryMetaDto? = null
)
