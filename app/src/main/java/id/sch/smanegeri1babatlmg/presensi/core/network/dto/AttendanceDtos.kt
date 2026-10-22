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

    // Vektor wajah 128 dimensi (face-api.js ResNet-34), dikirim mentah tanpa pembulatan.
    @SerialName("face_descriptor")
    val faceDescriptor: List<Float>? = null,

    // Identitas model wajah; server menolak (426) bila tidak sama dengan model kanonik.
    @SerialName("face_model")
    val faceModel: String? = null,

    // Foto wajah hasil scan (data URL JPEG base64), bukti presensi di log laporan admin. Opsional.
    @SerialName("face_capture")
    val faceCapture: String? = null,

    // Anti fake GPS: sinyal integritas lokasi; server menolak & mencatat bila ada indikasi kecurangan.
    @SerialName("location_integrity")
    val locationIntegrity: LocationIntegrityDto? = null
)

// Respons sukses/"already": message ada di level atas, data hanya berisi attendance.
@Serializable
data class AttendanceSubmitResponse(
    val status: String,
    val message: String? = null,
    val data: AttendanceSubmitData? = null
)

@Serializable
data class AttendanceSubmitData(
    val attendance: AttendanceRecordDto? = null
)

@Serializable
data class AttendanceRecordDto(
    val id: Long? = null,
    val status: String? = null,
    val checked_in_at: String? = null,
    val checked_out_at: String? = null
)


/** Sinyal integritas lokasi (lihat LocationIntegrityChecker dan API_CONTRACT.md bagian anti fake GPS). */
@Serializable
data class LocationIntegrityDto(
    @SerialName("is_mock") val isMock: Boolean = false,
    @SerialName("mock_app_active") val mockAppActive: Boolean = false,
    @SerialName("fake_apps") val fakeApps: List<String> = emptyList(),
    val rooted: Boolean = false,
    val hooking: Boolean = false,
    @SerialName("developer_options") val developerOptions: Boolean = false,
    /** Merek + model HP, untuk kolom "HP" di catatan fake GPS admin. */
    @SerialName("device_model") val deviceModel: String? = null
)

/** POST attendance/precheck: pemeriksaan anti fake GPS sebelum kamera wajah dibuka. */
@Serializable
data class AttendancePrecheckRequest(
    val accuracy: Float? = null,
    @SerialName("location_integrity") val locationIntegrity: LocationIntegrityDto
)
