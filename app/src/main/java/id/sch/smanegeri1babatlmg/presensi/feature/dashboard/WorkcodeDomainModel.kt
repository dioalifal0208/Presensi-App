package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

data class WorkcodeDomainModel(
    val id: Long,
    val namaWorkcode: String,
    val kategori: String,
    val jamDatangDisplay: String,
    val jamPulangDisplay: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val radiusMeters: Int? = null
)
