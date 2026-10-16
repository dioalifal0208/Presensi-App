package id.sch.smanegeri1babatlmg.presensi.core.network.api

import id.sch.smanegeri1babatlmg.presensi.core.network.dto.HistoryResponse
import retrofit2.http.GET
import retrofit2.http.Query

interface HistoryApi {
    @GET("attendance-history")
    suspend fun getHistory(
        @Query("page") page: Int,
        @Query("per_page") perPage: Int = 15
    ): HistoryResponse
}