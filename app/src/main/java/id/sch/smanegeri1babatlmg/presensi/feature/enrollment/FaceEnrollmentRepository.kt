package id.sch.smanegeri1babatlmg.presensi.feature.enrollment

import id.sch.smanegeri1babatlmg.presensi.core.network.NetworkErrors
import id.sch.smanegeri1babatlmg.presensi.core.network.ApiErrorParser
import id.sch.smanegeri1babatlmg.presensi.core.network.api.FaceEnrollmentApi
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.FaceEnrollmentRequest
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.FaceStateDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException
import java.util.Base64
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

sealed interface FaceEnrollmentOutcome {
    val message: String

    data class Submitted(override val message: String, val face: FaceStateDto?) : FaceEnrollmentOutcome
    data class AlreadyRegistered(override val message: String) : FaceEnrollmentOutcome
    data class InvalidData(override val message: String) : FaceEnrollmentOutcome
    data class ModelMismatch(override val message: String) : FaceEnrollmentOutcome
    data class Unauthorized(override val message: String) : FaceEnrollmentOutcome
    data class Network(override val message: String) : FaceEnrollmentOutcome
    data class Error(override val message: String) : FaceEnrollmentOutcome
}

interface FaceEnrollmentRepository {
    suspend fun submitEnrollment(
        descriptors: List<FloatArray>,
        photoJpeg: ByteArray?,
        model: String
    ): FaceEnrollmentOutcome
}

@Singleton
class FaceEnrollmentRepositoryImpl internal constructor(
    private val api: FaceEnrollmentApi,
    private val retryDelaysMillis: List<Long>
) : FaceEnrollmentRepository {

    @Inject
    constructor(api: FaceEnrollmentApi) : this(api, listOf(1_000L, 3_000L))

    override suspend fun submitEnrollment(
        descriptors: List<FloatArray>,
        photoJpeg: ByteArray?,
        model: String
    ): FaceEnrollmentOutcome {
        if (model != id.sch.smanegeri1babatlmg.presensi.feature.attendance.FACE_MODEL_ID ||
            descriptors.size !in 3..10 || descriptors.any { it.size != 128 || it.any { f -> !f.isFinite() } } ||
            !id.sch.smanegeri1babatlmg.presensi.core.face.FaceVectors.isConsistentEnrollment(descriptors) ||
            photoJpeg == null || photoJpeg.isEmpty() || photoJpeg.size > MAX_PHOTO_BYTES) {
            return FaceEnrollmentOutcome.InvalidData("Data wajah atau foto tidak valid. Ambil ulang foto wajah.")
        }
        val request = FaceEnrollmentRequest(
            descriptors = descriptors.map { it.toList() },
            photo = photoJpeg?.toJpegDataUrl(),
            model = model
        )
        // Satu key untuk satu hasil pengambilan; dipakai ulang hanya untuk percobaan ulang jaringan.
        val idempotencyKey = UUID.randomUUID().toString()
        while (true) {
            try {
                val response = api.submitEnrollment(idempotencyKey, request)
                if (response.status != "success") return FaceEnrollmentOutcome.Error("Pendaftaran belum terkonfirmasi. Muat ulang status.")
                return FaceEnrollmentOutcome.Submitted(
                    message = response.message?.takeIf { it.isNotBlank() } ?: DEFAULT_SUBMITTED,
                    face = response.data?.face
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                return mapError(e)
            } catch (e: IOException) {
                return FaceEnrollmentOutcome.Network("${NetworkErrors.message(e)} Hasil pengajuan belum diketahui. Periksa status sebelum mengirim ulang.")
            } catch (e: SerializationException) {
                return FaceEnrollmentOutcome.Error("Respons pendaftaran wajah tidak dapat dibaca.")
            }
        }
    }

    private fun mapError(e: HttpException): FaceEnrollmentOutcome {
        val error = ApiErrorParser.parse(e)
        val message = error.message
        return when {
            error.httpCode == 401 -> FaceEnrollmentOutcome.Unauthorized("Sesi berakhir. Silakan masuk kembali.")
            error.status == "face_already_registered" || error.httpCode == 409 ->
                FaceEnrollmentOutcome.AlreadyRegistered(message ?: "Data wajah Anda sudah terdaftar dan aktif.")
            error.status == "face_model_mismatch" || error.httpCode == 426 ->
                FaceEnrollmentOutcome.ModelMismatch(message ?: "Versi aplikasi/model wajah tidak sesuai. Perbarui aplikasi.")
            error.status == "invalid_face_data" || error.httpCode == 422 ->
                FaceEnrollmentOutcome.InvalidData(message ?: "Data wajah tidak valid. Silakan ulangi pengambilan wajah.")
            error.httpCode == 413 -> FaceEnrollmentOutcome.InvalidData("Ukuran foto terlalu besar. Silakan ulangi.")
            error.httpCode == 429 -> FaceEnrollmentOutcome.Error("Terlalu banyak permintaan. Coba lagi sebentar lagi.")
            error.httpCode == 404 -> FaceEnrollmentOutcome.Error("Endpoint pendaftaran wajah belum tersedia pada server.")
            else -> FaceEnrollmentOutcome.Error(message ?: "Pendaftaran wajah gagal (HTTP ${error.httpCode}). Coba lagi.")
        }
    }

    internal companion object {
        const val DEFAULT_SUBMITTED = "Data wajah terkirim dan menunggu persetujuan admin."
        // Batas server ~1,5 MB untuk string data URL; base64 menambah ~33%.
        const val MAX_PHOTO_BYTES = 1_100_000

        /** Foto opsional: bila terlalu besar, kirim tanpa foto daripada ditolak server. */
        fun ByteArray.toJpegDataUrl(): String? {
            if (isEmpty() || size > MAX_PHOTO_BYTES) return null
            return "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(this)
        }
    }
}
