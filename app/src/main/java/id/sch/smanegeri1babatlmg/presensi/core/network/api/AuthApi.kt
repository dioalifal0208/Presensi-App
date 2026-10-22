package id.sch.smanegeri1babatlmg.presensi.core.network.api

import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AuthResponse
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.DeviceChangeRequestBody
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.LoginRequest
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.TokenData
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.UserResponseData
import kotlinx.serialization.json.JsonElement
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.Part
import retrofit2.http.POST

interface AuthApi {
    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): AuthResponse<TokenData>

    @POST("auth/device-change-requests")
    suspend fun requestDeviceChange(@Body body: DeviceChangeRequestBody): Response<JsonElement>

    @GET("me")
    suspend fun getMe(): AuthResponse<UserResponseData>

    @GET("me/photo")
    suspend fun getMyPhoto(): JsonElement

    @Multipart
    @POST("me/photo-change-requests")
    suspend fun submitPhotoChangeRequest(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Part photo: MultipartBody.Part
    ): Response<JsonElement>

    @POST("auth/logout")
    suspend fun logout(): Response<Void>
}
