package id.sch.smanegeri1babatlmg.presensi.core.network.api

import id.sch.smanegeri1babatlmg.presensi.core.network.dto.WorkcodeResponse
import retrofit2.http.GET

interface WorkcodeApi {
    @GET("workcodes/active")
    suspend fun getActiveWorkcode(): WorkcodeResponse
}