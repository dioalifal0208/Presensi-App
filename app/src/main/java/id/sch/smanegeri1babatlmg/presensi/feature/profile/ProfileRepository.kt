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
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class ProfilePhotoState(
    val activePhotoUrl: String?,
    val faceStatus: String?,
    val hasPendingRequest: Boolean,
    val requestStatus: String? = null
)

data class PhotoChangeReceipt(val status: String, val hasPendingRequest: Boolean)

data class PhotoUpload(
    val bytes: ByteArray,
    val fileName: String,
    val mimeType: String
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
        return ProfilePhotoState(
            activePhotoUrl = activeUrl?.let(::resolvePhotoUrl),
            faceStatus = data?.findElement("active_photo")?.asObject()?.findString("status")
                ?: data?.findString("face_status"),
            hasPendingRequest = data?.findString("has_pending_photo_change").equals("true", ignoreCase = true),
            requestStatus = data?.findElement("photo_change_request")?.asObject()?.findString("status")
        )
    }

    suspend fun submitPhotoChange(upload: PhotoUpload): PhotoChangeReceipt {
        val photoPart = MultipartBody.Part.createFormData(
            name = "photo",
            filename = upload.fileName,
            body = upload.bytes.toRequestBody(upload.mimeType.toMediaType())
        )
        val response = authApi.submitPhotoChangeRequest(
            idempotencyKey = UUID.randomUUID().toString(),
            photo = photoPart
        )
        if (!response.isSuccessful) throw HttpException(response)
        val data = response.body()?.objectAt("data")
            ?: throw kotlinx.serialization.SerializationException("Missing photo change receipt")
        val status = data.findElement("photo_change_request")?.asObject()?.findString("status")
            ?: throw kotlinx.serialization.SerializationException("Missing photo change status")
        val pending = data.findString("has_pending_photo_change")
            ?: throw kotlinx.serialization.SerializationException("Missing photo change pending flag")
        return PhotoChangeReceipt(status, pending.equals("true", ignoreCase = true))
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
