package id.sch.smanegeri1babatlmg.presensi.feature.history

import id.sch.smanegeri1babatlmg.presensi.core.network.dto.HistoryItemDto
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.HistoryLeaveRequestDto
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.HistoryMetaDto
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.HistoryResponse
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.HistoryWorkcodeDto
import id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider
import id.sch.smanegeri1babatlmg.presensi.feature.auth.FakeAuthApi
import id.sch.smanegeri1babatlmg.presensi.feature.auth.FakeSecureTokenStorage
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.IOException

class HistoryRepositoryTest {

    private lateinit var fakeApi: FakeHistoryApi
    private lateinit var fakeStorage: FakeSecureTokenStorage
    private lateinit var tokenProvider: AuthTokenProvider
    private lateinit var repository: HistoryRepositoryImpl

    @Before
    fun setup() {
        fakeApi = FakeHistoryApi()
        fakeStorage = FakeSecureTokenStorage()
        tokenProvider = AuthTokenProvider()
        repository = HistoryRepositoryImpl(fakeApi, fakeStorage, tokenProvider)
    }

    @Test
    fun getHistory_success_mapsDataCorrectly() = runTest {
        val dto = HistoryItemDto(
            id = 1,
            workcode = HistoryWorkcodeDto(1, "Jadwal Pagi", "Reguler"),
            status = "Hadir",
            waktu_hadir = "2026-09-24T06:30:00.000000Z",
            waktu_pulang = null,
            created_at = "2026-09-24T06:30:00.000000Z",
            leave_request = null
        )
        fakeApi.historyResult = Result.success(
            HistoryResponse("success", listOf(dto), HistoryMetaDto(1, 1, 15, 1))
        )

        val result = repository.getHistory(1)

        assertTrue(result is HistoryResult.Success)
        val data = (result as HistoryResult.Success).data
        assertEquals(1, data.items.size)
        assertEquals("Jadwal Pagi", data.items[0].title)
        assertEquals("Reguler", data.items[0].subtitle)
        assertEquals("Hadir", data.items[0].status)
        // Format changes based on timezone, so we just verify it doesn't crash and maps something
        assertNotNull(data.items[0].waktuHadir)
        assertEquals("-", data.items[0].waktuPulang)
        assertFalse(data.canLoadMore)
    }

    @Test
    fun getHistory_prefersServerTanggalOverCreatedAt() = runTest {
        // Presensi manual untuk 30 Sep yang dicatat admin pada 2 Okt (izin: tanpa jam hadir).
        val manual = HistoryItemDto(
            id = 2,
            status = "izin",
            tanggal = "2026-09-30",
            created_at = "2026-10-02T02:00:00.000000Z"
        )
        // Server lama tanpa field tanggal: tetap jatuh ke created_at.
        val legacy = HistoryItemDto(id = 3, status = "alpha", created_at = "2026-10-01T09:00:00.000000Z")
        fakeApi.historyResult = Result.success(
            HistoryResponse("success", listOf(manual, legacy), HistoryMetaDto(1, 1, 15, 2))
        )

        val data = (repository.getHistory(1) as HistoryResult.Success).data

        assertEquals("2026-09-30", data.items[0].tanggalPresensi)
        assertEquals("2026-10-01", data.items[1].tanggalPresensi)
    }

    @Test
    fun getHistory_empty_returnsEmptyList() = runTest {
        fakeApi.historyResult = Result.success(
            HistoryResponse("success", emptyList(), HistoryMetaDto(1, 1, 15, 0))
        )

        val result = repository.getHistory(1)

        assertTrue(result is HistoryResult.Success)
        val data = (result as HistoryResult.Success).data
        assertTrue(data.items.isEmpty())
        assertFalse(data.canLoadMore)
    }

    @Test
    fun getHistory_canLoadMore_isTrueWhenCurrentPageLessThanLastPage() = runTest {
        fakeApi.historyResult = Result.success(
            HistoryResponse("success", emptyList(), HistoryMetaDto(1, 2, 15, 20))
        )

        val result = repository.getHistory(1)

        assertTrue(result is HistoryResult.Success)
        assertTrue((result as HistoryResult.Success).data.canLoadMore)
    }

    @Test
    fun getHistory_networkError_returnsErrorMessage() = runTest {
        fakeApi.historyResult = Result.failure(IOException())

        val result = repository.getHistory(1)

        assertTrue(result is HistoryResult.Error)
        val error = result as HistoryResult.Error
        assertEquals("Tidak dapat terhubung ke server.", error.message)
        assertFalse(error.isUnauthorized)
        assertFalse(error.isForbidden)
    }

    @Test
    fun getHistory_http401_clearsSessionAndReturnsUnauthorized() = runTest {
        fakeStorage.saveToken("valid_token")
        tokenProvider.token = "valid_token"
        fakeApi.historyResult = Result.failure(FakeAuthApi.createHttpException(401))

        val result = repository.getHistory(1)

        assertTrue(result is HistoryResult.Error)
        val error = result as HistoryResult.Error
        assertTrue(error.isUnauthorized)
        assertEquals("Sesi berakhir. Silakan masuk kembali.", error.message)
        assertNull(fakeStorage.getToken().firstOrNull())
        assertNull(tokenProvider.token)
    }

    @Test
    fun getHistory_http403_returnsForbiddenWithoutClearingSession() = runTest {
        fakeStorage.saveToken("valid_token")
        tokenProvider.token = "valid_token"
        fakeApi.historyResult = Result.failure(FakeAuthApi.createHttpException(403))

        val result = repository.getHistory(1)

        assertTrue(result is HistoryResult.Error)
        val error = result as HistoryResult.Error
        assertTrue(error.isForbidden)
        assertEquals("Akun Anda tidak memiliki akses riwayat presensi.", error.message)
        assertEquals("valid_token", fakeStorage.getToken().firstOrNull())
        assertEquals("valid_token", tokenProvider.token)
    }
}
