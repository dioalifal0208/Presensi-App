package id.sch.smanegeri1babatlmg.presensi.feature.leave

import id.sch.smanegeri1babatlmg.presensi.core.network.api.LeaveApi
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.LeaveHistoryItemDto
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.LeaveHistoryResponse
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.LeaveRequestFields
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.LeaveRequestReceipt
import id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider
import id.sch.smanegeri1babatlmg.presensi.core.security.SecureTokenStorage
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import javax.inject.Inject
import javax.inject.Singleton

data class LeaveDocument(
    val bytes: ByteArray,
    val fileName: String,
    val mimeType: String
)

data class LeaveSubmission(
    val fields: LeaveRequestFields,
    val document: LeaveDocument
)

data class LeaveHistoryFilter(
    val statusApproval: String? = null,
    val participantId: String? = null
)

data class LeaveHistoryItem(
    val id: Long,
    val type: String,
    val kind: String,
    val startDate: String,
    val isMultiDay: Boolean,
    val endDate: String?,
    val description: String,
    val status: String,
    val hasDocument: Boolean,
    val participantName: String?,
    val participantId: String?,
    val workcodeName: String?
)

data class LeaveHistoryPage(
    val items: List<LeaveHistoryItem>,
    val currentPage: Int,
    val lastPage: Int,
    val total: Int
) {
    val canLoadMore: Boolean
        get() = currentPage < lastPage
}

sealed interface LeaveSubmissionResult {
    data class Success(val receipt: LeaveRequestReceipt?) : LeaveSubmissionResult
    data class DefinitiveError(
        val message: String,
        val httpCode: Int,
        val unauthorized: Boolean = false
    ) : LeaveSubmissionResult
}

sealed interface LeaveHistoryResult {
    data class Success(val page: LeaveHistoryPage) : LeaveHistoryResult
    data class Error(
        val message: String,
        val unauthorized: Boolean = false
    ) : LeaveHistoryResult
}

interface LeaveRepository {
    suspend fun submit(
        idempotencyKey: String,
        submission: LeaveSubmission
    ): LeaveSubmissionResult

    suspend fun getHistory(
        page: Int,
        filter: LeaveHistoryFilter
    ): LeaveHistoryResult
}

@Singleton
class LeaveRepositoryImpl @Inject constructor(
    private val leaveApi: LeaveApi,
    private val json: Json,
    private val tokenStorage: SecureTokenStorage,
    private val tokenProvider: AuthTokenProvider
) : LeaveRepository {

    override suspend fun submit(
        idempotencyKey: String,
        submission: LeaveSubmission
    ): LeaveSubmissionResult {
        val fields = submission.fields
        val document = MultipartBody.Part.createFormData(
            name = "dokumen",
            filename = submission.document.fileName,
            body = submission.document.bytes.toRequestBody(
                submission.document.mimeType.toMediaType()
            )
        )
        val response = leaveApi.submitLeaveRequest(
            idempotencyKey = idempotencyKey,
            leaveType = fields.tipe_izin.asMultipartPart(),
            leaveKind = fields.jenis_izin.asMultipartPart(),
            description = fields.keterangan.asMultipartPart(),
            startDate = fields.tanggal.asMultipartPart(),
            multiDay = (if (fields.izin_lebih_dari_satu_hari) "1" else "0").asMultipartPart(),
            endDate = fields.tanggal_selesai?.asMultipartPart(),
            document = document
        )

        if (!response.isSuccessful) {
            val failure = readApiFailure(response)
            if (failure.unauthorized) clearSession()
            return LeaveSubmissionResult.DefinitiveError(
                message = failure.message,
                httpCode = failure.code,
                unauthorized = failure.unauthorized
            )
        }

        val receipt = response.body()?.use { body ->
            try {
                json.decodeFromString<id.sch.smanegeri1babatlmg.presensi.core.network.dto.LeaveRequestResponse>(
                    body.string()
                ).data?.leave_request
            } catch (_: SerializationException) {
                null
            }
        }
        return LeaveSubmissionResult.Success(receipt)
    }

    override suspend fun getHistory(
        page: Int,
        filter: LeaveHistoryFilter
    ): LeaveHistoryResult {
        val response = leaveApi.getLeaveRequests(
            page = page,
            perPage = DEFAULT_PAGE_SIZE,
            statusApproval = filter.statusApproval,
            participantId = filter.participantId?.takeIf(String::isNotBlank)
        )
        if (!response.isSuccessful) {
            val failure = readApiFailure(response)
            if (failure.unauthorized) clearSession()
            return LeaveHistoryResult.Error(failure.message, failure.unauthorized)
        }

        val historyResponse = try {
            response.body()?.use { body ->
                json.decodeFromString<LeaveHistoryResponse>(body.string())
            } ?: LeaveHistoryResponse(status = "success")
        } catch (_: SerializationException) {
            return LeaveHistoryResult.Error("Respons riwayat izin dari server tidak dapat dibaca.")
        }
        val meta = historyResponse.meta
        return LeaveHistoryResult.Success(
            LeaveHistoryPage(
                items = historyResponse.data.map { it.toDomain() },
                currentPage = meta?.current_page ?: 1,
                lastPage = meta?.last_page ?: 1,
                total = meta?.total ?: historyResponse.data.size
            )
        )
    }

    private fun LeaveHistoryItemDto.toDomain() = LeaveHistoryItem(
        id = id,
        type = tipe_izin,
        kind = jenis_izin,
        startDate = tanggal,
        isMultiDay = izin_lebih_dari_satu_hari,
        endDate = tanggal_selesai,
        description = keterangan,
        status = status_approval,
        hasDocument = has_dokumen,
        participantName = participant?.nama,
        participantId = participant?.nis_nip,
        workcodeName = workcode?.nama_workcode
    )

    private suspend fun clearSession() {
        tokenProvider.token = null
        tokenStorage.clearToken()
    }

    private suspend fun readApiFailure(response: Response<*>): ApiFailure {
        val errorBody = response.errorBody()?.use { it.string() }
        val message = if (!errorBody.isNullOrBlank()) {
            errorMessage(errorBody) ?: fallbackMessage(response.code())
        } else {
            fallbackMessage(response.code())
        }
        return ApiFailure(
            code = response.code(),
            message = message,
            unauthorized = response.code() == 401
        )
    }

    private fun fallbackMessage(code: Int): String = when (code) {
        400 -> "Kunci permintaan tidak valid atau pengajuan bertumpang tindih."
        401 -> "Sesi berakhir. Silakan masuk kembali."
        403 -> "Akun Anda tidak memiliki akses ke fitur izin."
        409 -> "Kunci permintaan telah digunakan untuk payload yang berbeda."
        422 -> "Data pengajuan tidak valid. Periksa kembali isian Anda."
        else -> "Permintaan gagal (HTTP $code)."
    }

    private fun errorMessage(body: String): String? {
        val response = try {
            json.parseToJsonElement(body) as? JsonObject
        } catch (_: SerializationException) {
            null
        } ?: return null
        return (response["message"] as? JsonPrimitive)
            ?.contentOrNull
            ?.takeIf(String::isNotBlank)
    }

    private fun String.asMultipartPart() =
        toRequestBody("text/plain; charset=utf-8".toMediaType())

    private data class ApiFailure(
        val code: Int,
        val message: String,
        val unauthorized: Boolean
    )

    private companion object {
        const val DEFAULT_PAGE_SIZE = 15
    }
}
