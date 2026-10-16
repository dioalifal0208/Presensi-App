package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

import id.sch.smanegeri1babatlmg.presensi.core.network.api.WorkcodeApi
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.DashboardData
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.WorkcodeData
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.WorkcodeResponse

class FakeWorkcodeApi : WorkcodeApi {
    var workcodeResult: Result<WorkcodeResponse> = Result.success(
        WorkcodeResponse(
            status = "success",
            data = DashboardData(
                workcode_aktif = WorkcodeData(
                    id = 1,
                    nama_workcode = "Jadwal Reguler",
                    kategori = "Reguler",
                    jam_datang_mulai = "07:00:00",
                    jam_datang_selesai = "08:00:00",
                    jam_pulang_mulai = "15:00:00",
                    jam_pulang_selesai = "16:00:00"
                )
            )
        )
    )

    override suspend fun getActiveWorkcode(): WorkcodeResponse {
        return workcodeResult.getOrThrow()
    }
}