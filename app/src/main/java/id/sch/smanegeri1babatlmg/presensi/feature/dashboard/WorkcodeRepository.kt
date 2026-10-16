package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

import id.sch.smanegeri1babatlmg.presensi.core.network.api.WorkcodeApi
import id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider
import id.sch.smanegeri1babatlmg.presensi.core.security.SecureTokenStorage
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

interface WorkcodeRepository {
    suspend fun getActiveWorkcode(forceRefresh: Boolean = false): WorkcodeResult
}

@Singleton
class WorkcodeRepositoryImpl @Inject constructor(
    private val workcodeApi: WorkcodeApi,
    private val tokenStorage: SecureTokenStorage,
    private val tokenProvider: AuthTokenProvider
) : WorkcodeRepository {
    @Volatile
    private var cachedResult: WorkcodeResult.Success? = null
    @Volatile
    private var cachedAtMillis: Long = 0L
    @Volatile
    private var cachedForDate: LocalDate? = null
    @Volatile
    private var cachedForSession: String? = null

    override suspend fun getActiveWorkcode(forceRefresh: Boolean): WorkcodeResult {
        val today = LocalDate.now(ZoneId.of("Asia/Jakarta"))
        val sessionFingerprint = tokenProvider.token?.sessionFingerprint()
        cachedResult?.let { cached ->
            if (!forceRefresh &&
                cachedForDate == today &&
                cachedForSession == sessionFingerprint &&
                System.currentTimeMillis() - cachedAtMillis < CACHE_MAX_AGE_MILLIS
            ) {
                return cached
            }
        }
        return try {
            val response = workcodeApi.getActiveWorkcode()
            // 🌟 PERUBAHAN UTAMA: Membaca struktur pembungkus (DashboardData)
            val dashboardData = response.data
            val workcodeData = dashboardData?.workcode_aktif
            val presensiData = dashboardData?.presensi_hari_ini

            val result = if (workcodeData != null) {
                val isHarian = workcodeData.kategori.trim().lowercase(Locale.ROOT) == "harian"

                var finalJamDatang = "Sesi Presensi: Fleksibel / Bebas"
                var finalJamPulang = "Kategori Workcode: ${workcodeData.kategori.replace("_", " ").uppercase()}"

                // 🌟 VARIABEL BARU: Untuk menyimpan jam mentah yang dikirim ke UI
                var rawJamDatangMulai: String? = null
                var rawJamDatangSelesai: String? = null
                var rawJamPulangMulai: String? = null
                var rawJamPulangSelesai: String? = null

                if (isHarian) {
                    // Laravel's weekly schedule is indexed Monday (0) through Sunday (6).
                    val targetIndex = LocalDate.now(ZoneId.of("Asia/Jakarta"))
                        .dayOfWeek.value - 1

                    var foundTodaySchedule = false
                    val jadwalElement = workcodeData.jadwal_per_hari

                    // 3. Ubah data mentah menjadi Array
                    val jadwalArray = when {
                        jadwalElement is JsonArray -> jadwalElement
                        jadwalElement is JsonPrimitive && jadwalElement.isString -> {
                            try {
                                kotlinx.serialization.json.Json.parseToJsonElement(jadwalElement.content) as? JsonArray
                            } catch (e: Exception) { null }
                        }
                        else -> null
                    }

                    // 4. Ambil jadwal TEPAT pada urutan hari ini
                    val todayScheduleJson = jadwalArray?.getOrNull(targetIndex) as? JsonObject

                    // 5. Terjemahkan ke UI
                    if (todayScheduleJson != null) {
                        val isLibur = todayScheduleJson["is_libur"]?.jsonPrimitive?.content == "true" ||
                                todayScheduleJson["is_libur"]?.jsonPrimitive?.content == "1"

                        if (isLibur) {
                            finalJamDatang = "HARI INI LIBUR"
                            finalJamPulang = "Tidak ada jadwal presensi."
                            foundTodaySchedule = true
                        } else {
                            val jamDatangMulai = todayScheduleJson["jam_datang_mulai"]?.jsonPrimitive?.content
                            val jamDatangSelesai = todayScheduleJson["jam_datang_selesai"]?.jsonPrimitive?.content
                            val jamPulangMulai = todayScheduleJson["jam_pulang_mulai"]?.jsonPrimitive?.content
                            val jamPulangSelesai = todayScheduleJson["jam_pulang_selesai"]?.jsonPrimitive?.content

                            if (!jamDatangMulai.isNullOrBlank()) {
                                finalJamDatang = "Jam datang: ${formatTime(jamDatangMulai)}–${formatTime(jamDatangSelesai)}"
                                finalJamPulang = "Jam pulang: ${formatTime(jamPulangMulai)}–${formatTime(jamPulangSelesai)}"
                                foundTodaySchedule = true

                                // Simpan jam mentah untuk diolah logika UI (Tombol Dinamis)
                                rawJamDatangMulai = jamDatangMulai
                                rawJamDatangSelesai = jamDatangSelesai
                                rawJamPulangMulai = jamPulangMulai
                                rawJamPulangSelesai = jamPulangSelesai
                            }
                        }
                    }

                    // 6. Jika JSON spesifik hari kosong, pakai jadwal default/cadangan dari workcode
                    if (!foundTodaySchedule && workcodeData.jam_datang_mulai != null) {
                        finalJamDatang = "Jam datang: ${formatTime(workcodeData.jam_datang_mulai)}–${formatTime(workcodeData.jam_datang_selesai)}"
                        finalJamPulang = "Jam pulang: ${formatTime(workcodeData.jam_pulang_mulai)}–${formatTime(workcodeData.jam_pulang_selesai)}"

                        // Simpan jam mentah untuk diolah logika UI (Tombol Dinamis)
                        rawJamDatangMulai = workcodeData.jam_datang_mulai
                        rawJamDatangSelesai = workcodeData.jam_datang_selesai
                        rawJamPulangMulai = workcodeData.jam_pulang_mulai
                        rawJamPulangSelesai = workcodeData.jam_pulang_selesai
                    }
                }

                // 7. Bentuk Domain Model dengan data lengkap
                val domainModel = WorkcodeDomainModel(
                    id = workcodeData.id,
                    namaWorkcode = workcodeData.nama_workcode,
                    kategori = workcodeData.kategori,
                    jamDatangDisplay = finalJamDatang,
                    jamPulangDisplay = finalJamPulang,
                    latitude = workcodeData.latitude?.toString()?.toDoubleOrNull(),
                    longitude = workcodeData.longitude?.toString()?.toDoubleOrNull(),
                    radiusMeters = workcodeData.radius_meters?.toString()?.toDoubleOrNull()?.toInt(),
                    // Properti Baru
                    jamDatangMulai = rawJamDatangMulai,
                    jamDatangSelesai = rawJamDatangSelesai,
                    jamPulangMulai = rawJamPulangMulai,
                    jamPulangSelesai = rawJamPulangSelesai
                )

                // 8. Evaluasi Status Presensi
                val sudahDatang = presensiData?.waktu_hadir != null
                val sudahPulang = presensiData?.waktu_pulang != null

                // 9. Kirim Hasil ke ViewModel
                WorkcodeResult.Success(
                    workcode = domainModel,
                    sudahAbsenDatang = sudahDatang,
                    sudahAbsenPulang = sudahPulang
                )
            } else {
                WorkcodeResult.Success(null) // Workcode aktif benar-benar kosong
            }
            cachedResult = result
            cachedAtMillis = System.currentTimeMillis()
            cachedForDate = today
            cachedForSession = sessionFingerprint
            result
        } catch (e: Exception) {
            val code = (e as? HttpException)?.code()
            when (code) {
                401 -> {
                    tokenProvider.token = null
                    tokenStorage.clearToken()
                    WorkcodeResult.Error("Sesi berakhir. Silakan masuk kembali.", isUnauthorized = true)
                }
                403 -> {
                    WorkcodeResult.Error("Akun Anda tidak memiliki akses jadwal presensi.", isForbidden = true)
                }
                else -> {
                    val msg = when (e) {
                        is SocketTimeoutException -> "Waktu koneksi habis. Coba lagi."
                        is IOException -> "Tidak dapat terhubung ke server."
                        else -> "Gagal memuat jadwal presensi. Coba lagi nanti."
                    }
                    WorkcodeResult.Error(msg)
                }
            }
        }
    }

    private fun formatTime(timeStr: String?): String {
        if (timeStr.isNullOrEmpty() || timeStr == "null") return "-"
        if (timeStr.length < 5) return timeStr
        return timeStr.substring(0, 5).replace(':', '.')
    }

    private companion object {
        val CACHE_MAX_AGE_MILLIS = java.util.concurrent.TimeUnit.MINUTES.toMillis(5)
    }
}

private fun String.sessionFingerprint(): String {
    val digest = java.security.MessageDigest.getInstance("SHA-256")
        .digest(toByteArray(Charsets.UTF_8))
    return digest.joinToString(separator = "") { byte -> "%02x".format(byte) }
}