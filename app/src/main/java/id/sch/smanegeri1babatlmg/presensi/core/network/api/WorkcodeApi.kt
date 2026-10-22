package id.sch.smanegeri1babatlmg.presensi.core.network.api

import id.sch.smanegeri1babatlmg.presensi.core.network.dto.MeStateResponse
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.WorkcodeResponse
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header

interface WorkcodeApi {
    @GET("workcodes/active")
    suspend fun getActiveWorkcode(): WorkcodeResponse

    // Status presensi gabungan. Mengembalikan Response agar 304 Not Modified bisa ditangani.
    @GET("me/state")
    suspend fun getMeState(
        @Header("If-None-Match") ifNoneMatch: String? = null,
        // Agar server menutup tombol presensi bila HP ini sudah dipakai presensi akun lain.
        @Header("X-Installation-Id") installationId: String? = null
    ): Response<MeStateResponse>
}
