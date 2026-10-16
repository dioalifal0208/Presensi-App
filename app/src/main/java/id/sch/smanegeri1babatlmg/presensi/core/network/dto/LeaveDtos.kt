package id.sch.smanegeri1babatlmg.presensi.core.network.dto

import kotlinx.serialization.Serializable

@Serializable
data class LeaveRequestFields(
    val tipe_izin: String,
    val jenis_izin: String,
    val keterangan: String,
    val tanggal: String,
    val izin_lebih_dari_satu_hari: Boolean,
    val tanggal_selesai: String? = null
)

@Serializable
data class LeaveRequestResponse(
    val status: String,
    val data: LeaveRequestResponseData? = null
)

@Serializable
data class LeaveRequestResponseData(
    val leave_request: LeaveRequestReceipt? = null
)

@Serializable
data class LeaveRequestReceipt(
    val id: Long,
    val kategori: String? = null,
    val tipe_izin: String,
    val jenis_izin: String,
    val tanggal: String,
    val izin_lebih_dari_satu_hari: Boolean,
    val tanggal_selesai: String? = null,
    val keterangan: String,
    val status_approval: String,
    val has_dokumen: Boolean
)

@Serializable
data class LeaveHistoryResponse(
    val status: String,
    val data: List<LeaveHistoryItemDto> = emptyList(),
    val meta: LeaveHistoryMetaDto? = null
)

@Serializable
data class LeaveHistoryItemDto(
    val id: Long,
    val kategori: String? = null,
    val tipe_izin: String,
    val jenis_izin: String,
    val tanggal: String,
    val izin_lebih_dari_satu_hari: Boolean = false,
    val tanggal_selesai: String? = null,
    val keterangan: String,
    val status_approval: String,
    val has_dokumen: Boolean = false,
    val participant: LeaveParticipantDto? = null,
    val workcode: LeaveWorkcodeDto? = null
)

@Serializable
data class LeaveParticipantDto(
    val id: Long,
    val nama: String? = null,
    val nis_nip: String? = null
)

@Serializable
data class LeaveWorkcodeDto(
    val id: Long,
    val nama_workcode: String? = null
)

@Serializable
data class LeaveHistoryMetaDto(
    val current_page: Int = 1,
    val last_page: Int = 1,
    val per_page: Int = 15,
    val total: Int = 0
)

@Serializable
data class LeaveApiErrorDto(
    val message: String? = null,
    val errors: Map<String, List<String>>? = null
)
