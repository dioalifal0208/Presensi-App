package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

data class WorkcodeDomainModel(
    val id: Long,
    val namaWorkcode: String,
    val kategori: String,
    val jamDatangDisplay: String,
    val jamPulangDisplay: String,

    // Tambahan wajib untuk Google Maps (Bisa null jika dari API sedang kosong)
    val latitude: Double? = null,
    val longitude: Double? = null,
    val radiusMeters: Int? = null,

    // 🌟 PROPERTI BARU UNTUK LOGIKA TOMBOL DINAMIS
    val jamDatangMulai: String? = null,
    val jamDatangSelesai: String? = null,
    val jamPulangMulai: String? = null,
    val jamPulangSelesai: String? = null
)