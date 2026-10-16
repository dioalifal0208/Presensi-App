package id.sch.smanegeri1babatlmg.presensi.feature.history

import id.sch.smanegeri1babatlmg.presensi.core.network.api.HistoryApi
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.HistoryItemDto
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.HistoryMetaDto
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.HistoryResponse

class FakeHistoryApi : HistoryApi {
    var historyResult: Result<HistoryResponse> = Result.success(
        HistoryResponse(
            status = "success",
            data = emptyList(),
            meta = HistoryMetaDto(1, 1, 15, 0)
        )
    )

    override suspend fun getHistory(page: Int, perPage: Int): HistoryResponse {
        return historyResult.getOrThrow()
    }
}
