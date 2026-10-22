package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

import id.sch.smanegeri1babatlmg.presensi.core.network.api.WorkcodeApi
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AttendanceUiDto
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.DashboardData
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.WorkcodeData
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.WorkcodeResponse

class FakeWorkcodeApi : WorkcodeApi {
    var face = id.sch.smanegeri1babatlmg.presensi.core.network.dto.FaceStateDto(
        status = "approved", ready = true, model = "faceapi-resnet34-128", sample_count = 5)
    override suspend fun getMeState(ifNoneMatch: String?, installationId: String?): retrofit2.Response<id.sch.smanegeri1babatlmg.presensi.core.network.dto.MeStateResponse> {
        val old = getActiveWorkcode()
        return retrofit2.Response.success(id.sch.smanegeri1babatlmg.presensi.core.network.dto.MeStateResponse(
            "success", id.sch.smanegeri1babatlmg.presensi.core.network.dto.MeStateData(
                workcode_aktif = old.data?.workcode_aktif,
                presensi_hari_ini = old.data?.presensi_hari_ini,
                attendance_ui = old.data?.attendance_ui ?: old.attendance_ui,
                face = face
            )))
    }
    var callCount = 0
    var workcodeResult: Result<WorkcodeResponse> = Result.success(
        WorkcodeResponse(
            status = "success",
            data = DashboardData(
                attendance_ui = AttendanceUiDto(action = "arrival", reason = "arrival_open"),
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
        callCount++
        return workcodeResult.getOrThrow()
    }
}
