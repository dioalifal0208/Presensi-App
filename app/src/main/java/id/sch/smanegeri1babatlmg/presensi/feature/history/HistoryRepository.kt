package id.sch.smanegeri1babatlmg.presensi.feature.history

import id.sch.smanegeri1babatlmg.presensi.core.network.api.HistoryApi
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.HistoryItemDto
import id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider
import id.sch.smanegeri1babatlmg.presensi.core.security.SecureTokenStorage
import retrofit2.HttpException
import java.io.IOException
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeParseException
import java.net.SocketTimeoutException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

interface HistoryRepository {
    suspend fun getHistory(page: Int): HistoryResult
}

@Singleton
class HistoryRepositoryImpl @Inject constructor(
    private val historyApi: HistoryApi,
    private val tokenStorage: SecureTokenStorage,
    private val tokenProvider: AuthTokenProvider
) : HistoryRepository {

    private val inputFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSSSSXXX", Locale.US)
    private val inputFormatFallback = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US)

    private val outputFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).apply {
        timeZone = TimeZone.getDefault()
    }

    override suspend fun getHistory(page: Int): HistoryResult {
        return try {
            val response = historyApi.getHistory(page)
            val mappedItems = response.data.map { dto ->
                HistoryItem(
                    id = dto.id,
                    title = dto.workcode?.nama_workcode ?: "Jadwal tidak tersedia",
                    subtitle = dto.workcode?.kategori ?: dto.leave_request?.tipe,
                    status = mapStatus(dto.status),
                    waktuHadir = formatIso(dto.waktu_hadir) ?: "-",
                    waktuPulang = formatIso(dto.waktu_pulang) ?: "-",
                    kategori = dto.workcode?.kategori,
                    workcodeId = dto.workcode?.id,
                    // Kolom tanggal server lebih dulu: created_at bisa berbeda dari hari presensi
                    // (mis. presensi manual yang dicatat admin belakangan).
                    tanggalPresensi = localDate(dto.tanggal)
                        ?: attendanceDate(dto.waktu_hadir)
                        ?: attendanceDate(dto.created_at)
                )
            }
            val canLoadMore = response.meta?.let { it.current_page < it.last_page } ?: false
            HistoryResult.Success(HistoryPage(mappedItems, canLoadMore))
        } catch (e: Exception) {
            val code = (e as? HttpException)?.code()
            when (code) {
                401 -> {
                    tokenProvider.token = null
                    tokenStorage.clearToken()
                    HistoryResult.Error("Sesi berakhir. Silakan masuk kembali.", isUnauthorized = true)
                }
                403 -> {
                    HistoryResult.Error("Akun Anda tidak memiliki akses riwayat presensi.", isForbidden = true)
                }
                else -> {
                    val msg = when (e) {
                        is SocketTimeoutException -> "Waktu koneksi habis. Coba lagi."
                        is IOException -> "Tidak dapat terhubung ke server."
                        else -> "Gagal memuat riwayat presensi. Coba lagi nanti."
                    }
                    HistoryResult.Error(msg)
                }
            }
        }
    }

    private fun mapStatus(status: String?): String {
        return when (status?.lowercase()) {
            "hadir" -> "Hadir"
            "alpha" -> "Alpha"
            "izin" -> "Izin"
            "sakit" -> "Sakit"
            "lupa_absen" -> "Lupa Absen"
            else -> status ?: "Tidak diketahui"
        }
    }

    private fun formatIso(iso: String?): String? {
        if (iso.isNullOrBlank()) return null
        return try {
            val date = try {
                inputFormat.parse(iso)
            } catch (e: Exception) {
                inputFormatFallback.parse(iso)
            }
            date?.let { outputFormat.format(it) } ?: iso
        } catch (e: Exception) {
            iso
        }
    }

    private fun localDate(value: String?): String? =
        value?.let {
            try {
                LocalDate.parse(it).toString()
            } catch (_: DateTimeParseException) {
                null
            }
        }

    private fun attendanceDate(iso: String?): String? =
        iso?.let {
            try {
                OffsetDateTime.parse(it)
                    .atZoneSameInstant(ZoneId.of("Asia/Jakarta"))
                    .toLocalDate()
                    .toString()
            } catch (_: DateTimeParseException) {
                null
            }
        }

}
