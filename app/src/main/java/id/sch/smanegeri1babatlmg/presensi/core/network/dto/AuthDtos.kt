package id.sch.smanegeri1babatlmg.presensi.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LoginRequest(
    val login: String,
    val password: String,
    @SerialName("device_name")
    val deviceName: String,
    // Kunci perangkat: ANDROID_ID + model HP. Null di unit test / perangkat tanpa ANDROID_ID.
    @SerialName("device_id")
    val deviceId: String? = null,
    @SerialName("device_model")
    val deviceModel: String? = null
)

/** POST auth/device-change-requests: dari HP baru, diverifikasi dengan password (tanpa token). */
@Serializable
data class DeviceChangeRequestBody(
    val login: String,
    val password: String,
    @SerialName("device_id")
    val deviceId: String,
    @SerialName("device_model")
    val deviceModel: String?,
    val reason: String
)

@Serializable
data class TokenData(
    val token: String
)

@Serializable
data class UserResponseData(
    val user: UserData
)

@Serializable
data class UserData(
    val id: Int,
    val username: String? = null,
    val email: String? = null,
    val role: String? = null,
    val name: String? = null,
    val participant: ParticipantData? = null
)

@Serializable
data class ParticipantData(
    val nis_nip: String? = null,
    val nama: String? = null,
    val face_status: String? = null,
    val photo_url: String? = null,
    // Kontrak D: objek face yang sama dengan /me/state (aditif, boleh tidak ada di server lama).
    val face: FaceStateDto? = null
)

@Serializable
data class AuthResponse<T>(
    val status: String,
    val data: T? = null
)
