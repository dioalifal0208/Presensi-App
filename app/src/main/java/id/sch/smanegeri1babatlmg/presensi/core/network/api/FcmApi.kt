package id.sch.smanegeri1babatlmg.presensi.core.network.api

import id.sch.smanegeri1babatlmg.presensi.core.network.dto.FcmTokenRequest
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.POST

interface FcmApi {
    @POST("fcm/register")
    suspend fun registerToken(@Body request: FcmTokenRequest): Response<ResponseBody>

    @DELETE("fcm/unregister")
    suspend fun unregisterToken(): Response<ResponseBody>
}
