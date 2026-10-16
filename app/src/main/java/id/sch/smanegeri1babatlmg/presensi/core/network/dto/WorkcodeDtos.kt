package id.sch.smanegeri1babatlmg.presensi.core.network.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.SerialName

// 1. Representasi Data Workcode
@Serializable
data class WorkcodeData(
    val id: Long,
    val nama_workcode: String,
    val kategori: String,
    val tanggal: String? = null,
    val hari_aktif: List<Int>? = null,
    val jam_datang_mulai: String? = null,
    val jam_datang_selesai: String? = null,
    val jam_pulang_mulai: String? = null,
    val jam_pulang_selesai: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val radius_meters: Int? = null,
    val jadwal_per_hari: JsonElement? = null
)

// 2. 🌟 TAMBAHAN BARU: Penangkap status presensi user hari ini
@Serializable
data class PresensiHariIniData(
    val waktu_hadir: String? = null,
    val waktu_pulang: String? = null
)

// 3. 🌟 TAMBAHAN BARU: Pembungkus (Wrapper) data dari JSON
@Serializable
data class DashboardData(
    val workcode_aktif: WorkcodeData? = null,
    val presensi_hari_ini: PresensiHariIniData? = null
)

// 4. Struktur Utama Response
@Serializable
data class WorkcodeResponse(
    val status: String,
    // 🌟 PERUBAHAN: 'data' sekarang menunjuk ke DashboardData (pembungkusnya)
    val data: DashboardData? = null
)