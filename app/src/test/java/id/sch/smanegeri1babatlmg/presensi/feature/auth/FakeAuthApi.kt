package id.sch.smanegeri1babatlmg.presensi.feature.auth

import id.sch.smanegeri1babatlmg.presensi.core.network.api.AuthApi
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AuthResponse
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.DeviceChangeRequestBody
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.LoginRequest
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.TokenData
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.UserResponseData
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.UserData
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.MultipartBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response

class FakeAuthApi : AuthApi {
    var lastLoginRequest: LoginRequest? = null
    var loginResult: Result<AuthResponse<TokenData>> = Result.success(AuthResponse("success", TokenData("fake_token")))
    var meResult: Result<AuthResponse<UserResponseData>> = Result.success(
        AuthResponse("success", UserResponseData(UserData(id = 1, name = "Test Name")))
    )
    var photoResult: Result<JsonElement> = Result.success(JsonPrimitive("{}"))
    var photoChangeResult: Result<Response<JsonElement>> = Result.success(
        Response.success(JsonPrimitive("{}"))
    )
    var photoChangeCalls = 0
    var logoutResult: Result<Response<Void>> = Result.success(Response.success(null))
    var lastDeviceChangeRequest: DeviceChangeRequestBody? = null
    var deviceChangeResult: Result<Response<JsonElement>> = Result.success(Response.success(JsonPrimitive("{}")))

    override suspend fun login(request: LoginRequest): AuthResponse<TokenData> {
        lastLoginRequest = request
        return loginResult.getOrThrow()
    }

    override suspend fun requestDeviceChange(body: DeviceChangeRequestBody): Response<JsonElement> {
        lastDeviceChangeRequest = body
        return deviceChangeResult.getOrThrow()
    }

    override suspend fun getMe(): AuthResponse<UserResponseData> {
        return meResult.getOrThrow()
    }

    override suspend fun getMyPhoto(): JsonElement = photoResult.getOrThrow()

    override suspend fun submitPhotoChangeRequest(
        idempotencyKey: String,
        photo: MultipartBody.Part
    ): Response<JsonElement> {
        photoChangeCalls++
        return photoChangeResult.getOrThrow()
    }

    override suspend fun logout(): Response<Void> {
        return logoutResult.getOrThrow()
    }

    companion object {
        fun createHttpException(code: Int, body: String = "{}"): HttpException {
            return HttpException(Response.error<Any>(code, body.toResponseBody("application/json".toMediaType())))
        }
    }
}
