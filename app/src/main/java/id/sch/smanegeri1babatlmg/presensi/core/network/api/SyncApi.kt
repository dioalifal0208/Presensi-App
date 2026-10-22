package id.sch.smanegeri1babatlmg.presensi.core.network.api

import retrofit2.Response
import retrofit2.http.POST

interface SyncApi {
    // Tarik ke bawah: minta halaman admin web memuat ulang datanya (sinkronisasi Android -> web).
    @POST("sync")
    suspend fun requestWebSync(): Response<Unit>
}
