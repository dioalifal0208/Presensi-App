package id.sch.smanegeri1babatlmg.presensi.feature.profile

import id.sch.smanegeri1babatlmg.presensi.core.network.api.AuthApi
import id.sch.smanegeri1babatlmg.presensi.BuildConfig
import id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider
import id.sch.smanegeri1babatlmg.presensi.core.security.SecureTokenStorage
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class ProfilePhotoState(
    val activePhotoUrl: String?,
    val faceStatus: String?,
    val hasPendingRequest: Boolean
)

data class PhotoUpload(
    val bytes: ByteArray,
    val fileName: String,
    val mimeType: String,
    val faceDescriptor: List<Float>
)

@Singleton
class ProfileRepository @Inject constructor(
    private val authApi: AuthApi,
    private val tokenStorage: SecureTokenStorage,
    private val tokenProvider: AuthTokenProvider
) {
    suspend fun loadPhotoState(): ProfilePhotoState {
        val response = authApi.getMyPhoto()
        val data = response.objectAt("data") ?: response.asObject()
        val activeUrl = data?.findString("active_photo_url")
            ?: data?.findString("photo_url")
            ?: data?.findString("active_photo")
            ?: data?.findString("photo")
            ?: data?.findNestedUrl("active_photo")
            ?: data?.findNestedUrl("photo")
        val pendingRequest = data?.findElement("pending_request")
            ?: data?.findElement("pending_photo_request")
            ?: data?.findElement("pending")
        val pendingStatus = pendingRequest
            ?.asObject()
            ?.findString("status")
            ?: pendingRequest?.asObject()?.findString("status_approval")
            ?: data?.findString("pending_status")
            ?: data?.findString("pending_request_status")

        return ProfilePhotoState(
            activePhotoUrl = activeUrl?.let(::resolvePhotoUrl),
            faceStatus = pendingStatus ?: data?.findString("face_status"),
            hasPendingRequest = pendingStatus.equals("pending", ignoreCase = true) ||
                pendingRequest is JsonPrimitive &&
                pendingRequest.contentOrNull.equals("true", ignoreCase = true) ||
                data?.findString("has_pending_request").equals("true", ignoreCase = true)
        )
    }

    suspend fun submitPhotoChange(upload: PhotoUpload) {
        val photoBody = upload.bytes.toRequestBody(upload.mimeType.toMediaType())
        val photoPart = MultipartBody.Part.createFormData(
            name = "photo",
            filename = upload.fileName,
            body = photoBody
        )
        val descriptorParts = upload.faceDescriptor.map { value ->
            MultipartBody.Part.createFormData(
                name = "face_descriptor[]",
                value = value.toString()
            )
        }
        val response = authApi.submitPhotoChangeRequest(
            idempotencyKey = UUID.randomUUID().toString(),
            photo = photoPart,
            faceDescriptor = descriptorParts
        )
        if (!response.isSuccessful) {
            throw HttpException(response)
        }
    }

    suspend fun clearSession() {
        tokenProvider.token = null
        tokenStorage.clearToken()
    }

    private fun JsonElement?.asObject(): JsonObject? = this as? JsonObject

    private fun JsonElement.objectAt(key: String): JsonObject? =
        (this as? JsonObject)?.get(key) as? JsonObject

    private fun JsonObject.findString(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank)

    private fun JsonObject.findElement(key: String): JsonElement? = this[key]

    private fun JsonObject.findNestedUrl(key: String): String? =
        (this[key] as? JsonObject)?.let {
            it.findString("url") ?: it.findString("photo_url")
        }

    private fun resolvePhotoUrl(url: String): String {
        val apiBaseUrl = BuildConfig.API_BASE_URL.toHttpUrl()
        val origin = apiBaseUrl.newBuilder()
            .encodedPath("/")
            .query(null)
            .fragment(null)
            .build()
        return origin.resolve(url)?.toString() ?: url
    }
}
