package id.sch.smanegeri1babatlmg.presensi.core.network.api

import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Query

interface LeaveApi {
    @GET("leave-requests")
    suspend fun getLeaveRequests(
        @Query("page") page: Int,
        @Query("per_page") perPage: Int,
        @Query("status_approval") statusApproval: String?,
        @Query("participant_id") participantId: String?
    ): Response<ResponseBody>

    @Multipart
    @POST("leave-requests")
    suspend fun submitLeaveRequest(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Part("tipe_izin") leaveType: RequestBody,
        @Part("jenis_izin") leaveKind: RequestBody,
        @Part("keterangan") description: RequestBody,
        @Part("tanggal") startDate: RequestBody,
        @Part("izin_lebih_dari_satu_hari") multiDay: RequestBody,
        @Part("tanggal_selesai") endDate: RequestBody?,
        @Part document: MultipartBody.Part
    ): Response<ResponseBody>
}
