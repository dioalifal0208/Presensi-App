package id.sch.smanegeri1babatlmg.presensi.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AttendanceRequest(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracy: Float? = null,

    @SerialName("installation_id") // <-- Ini kunci utama yang diminta Laravel!
    val installationId: String,

    @SerialName("device_timestamp")
    val deviceTimestamp: String,

    // --- TAMBAHAN BARU: Mengirim 128-angka vektor wajah ke Laravel ---
    @SerialName("face_descriptor")
    val faceDescriptor: List<Float>? = null
)

@Serializable
data class AttendanceResultData(
    val message: String? = null,
    @SerialName("is_late")
    val isLate: Boolean? = null,
    @SerialName("late_formatted")
    val lateFormatted: String? = null
)
