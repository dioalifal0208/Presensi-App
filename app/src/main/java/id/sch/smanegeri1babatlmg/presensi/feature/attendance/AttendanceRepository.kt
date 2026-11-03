package id.sch.smanegeri1babatlmg.presensi.feature.attendance

import id.sch.smanegeri1babatlmg.presensi.core.network.NetworkErrors
import id.sch.smanegeri1babatlmg.presensi.core.network.ApiErrorParser
import id.sch.smanegeri1babatlmg.presensi.core.network.api.AttendanceApi
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AttendancePrecheckRequest
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AttendanceRequest
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.LocationIntegrityDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

interface AttendanceRepository {
    /**
     * Mengirim satu upaya presensi. [idempotencyKey] harus baru untuk setiap pemindaian wajah;
     * key yang sama hanya dipakai ulang di dalam repository untuk percobaan ulang jaringan
     * dengan payload yang identik.
     */
    suspend fun submitAttendance(
        idempotencyKey: String,
        request: AttendanceRequest
    ): AttendanceOutcome

    /** Pemeriksaan anti fake GPS sebelum kamera dibuka (server memutuskan dan mencatat). */
    suspend fun precheck(integrity: LocationIntegrityDto, accuracy: Float?): PrecheckResult = PrecheckResult.Allowed
}

sealed interface PrecheckResult {
    data object Allowed : PrecheckResult
    /** Server menolak karena indikasi lokasi palsu: tampilkan pesan, jangan buka kamera. */
    data class Blocked(val message: String) : PrecheckResult
    /** Gagal memeriksa (jaringan/sesi): pesan untuk pengguna; presensi final tetap diperiksa server. */
    data class Failed(val message: String, val unauthorized: Boolean = false) : PrecheckResult
}

@Singleton
class AttendanceRepositoryImpl internal constructor(
    private val api: AttendanceApi,
    private val retryDelaysMillis: List<Long>,
    private val tokens: id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider? = null
) : AttendanceRepository {

    @Inject
    constructor(api: AttendanceApi, tokens: id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider) :
        this(api, DEFAULT_RETRY_DELAYS_MILLIS, tokens)
    constructor(api: AttendanceApi) : this(api, DEFAULT_RETRY_DELAYS_MILLIS, null)

    override suspend fun submitAttendance(
        idempotencyKey: String,
        request: AttendanceRequest
    ): AttendanceOutcome {
        require(java.util.UUID.fromString(idempotencyKey).toString() == idempotencyKey.lowercase())
        require(request.faceDescriptor?.let { it.size == 128 && it.all(Float::isFinite) } == true)
        require(request.faceModel == FACE_MODEL_ID)
        // Own the list so caller mutations cannot change a retried payload.
        val frozenRequest = request.copy(faceDescriptor = request.faceDescriptor!!.toList())
        val generation = tokens?.generation
        var attempt = 0
        while (true) {
            if (tokens != null && tokens.generation != generation) throw CancellationException("Session changed")
            try {
                val response = api.submitAttendance(idempotencyKey, frozenRequest)
                return AttendanceOutcomeMapper.fromResponse(response)
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                if (e.code() in 500..599 && attempt < retryDelaysMillis.size) {
                    e.response()?.errorBody()?.close()
                    delay(retryDelaysMillis[attempt++])
                    continue
                }
                return AttendanceOutcomeMapper.fromError(ApiErrorParser.parse(e))
            } catch (e: IOException) {
                // Server mungkin sudah mencatat permintaan yang responsnya hilang. Percobaan ulang
                // memakai key dan payload yang sama sehingga backend mengembalikan hasil tersimpan.
                if (attempt >= retryDelaysMillis.size) {
                    return AttendanceOutcome.Network("${NetworkErrors.message(e)} ${AttendanceOutcomeMapper.DEFAULT_NETWORK}")
                }
                delay(retryDelaysMillis[attempt])
                attempt++
            } catch (e: SerializationException) {
                return AttendanceOutcome.WindowOrRuleError("Respons presensi dari server tidak dapat dibaca.")
            } catch (e: Exception) {
                return AttendanceOutcome.WindowOrRuleError("Gagal mengirim presensi. Silakan lakukan pemindaian ulang.")
            }
        }
    }

    override suspend fun precheck(integrity: LocationIntegrityDto, accuracy: Float?): PrecheckResult = try {
        val response = api.precheck(AttendancePrecheckRequest(accuracy = accuracy, locationIntegrity = integrity))
        when {
            response.isSuccessful -> PrecheckResult.Allowed
            else -> {
                val error = ApiErrorParser.parse(response.code(), response.errorBody()?.string())
                when {
                    error.status == "fake_gps_detected" -> PrecheckResult.Blocked(
                        error.message ?: AttendanceOutcomeMapper.DEFAULT_FAKE_GPS
                    )
                    error.httpCode == 401 -> PrecheckResult.Failed(AttendanceOutcomeMapper.DEFAULT_UNAUTHORIZED, unauthorized = true)
                    else -> PrecheckResult.Failed(error.message ?: "Pemeriksaan keamanan lokasi gagal. Coba lagi.")
                }
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: java.io.IOException) {
        PrecheckResult.Failed("Pemeriksaan keamanan lokasi gagal. ${NetworkErrors.message(e)}")
    } catch (e: Exception) {
        PrecheckResult.Failed("Tidak dapat memeriksa keamanan lokasi. Periksa koneksi lalu coba lagi.")
    }

    internal companion object {
        val DEFAULT_RETRY_DELAYS_MILLIS = listOf(1_000L, 3_000L)
    }
}
