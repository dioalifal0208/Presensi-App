package id.sch.smanegeri1babatlmg.presensi.feature.leave

import id.sch.smanegeri1babatlmg.presensi.core.network.NetworkErrors
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.LeaveRequestFields
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.LeaveRequestReceipt
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.UserData
import id.sch.smanegeri1babatlmg.presensi.feature.auth.AuthRepository
import id.sch.smanegeri1babatlmg.presensi.feature.auth.AuthResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class LeaveViewModel @Inject constructor(
    private val repository: LeaveRepository,
    private val authRepository: AuthRepository
) : ViewModel() {
    var isSubmitting by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var isNetworkError by mutableStateOf(false)
        private set
    var receipt by mutableStateOf<LeaveRequestReceipt?>(null)
        private set
    var hasSucceeded by mutableStateOf(false)
        private set

    var isRoleLoading by mutableStateOf(false)
        private set
    private var roleResolved = false
    var roleError by mutableStateOf<String?>(null)
        private set
    var isAdmin by mutableStateOf(false)
        private set
    var historyItems by mutableStateOf<List<LeaveHistoryItem>>(emptyList())
        private set
    var isHistoryLoading by mutableStateOf(false)
        private set
    var isRefreshingHistory by mutableStateOf(false)
        private set
    var isLoadingMore by mutableStateOf(false)
        private set
    var historyError by mutableStateOf<String?>(null)
        private set
    var historyHasLoaded by mutableStateOf(false)
        private set
    var historyCanLoadMore by mutableStateOf(false)
        private set
    var historyTotal by mutableStateOf(0)
        private set
    var selectedStatusFilter by mutableStateOf<String?>(null)
        private set
    var participantFilter by mutableStateOf("")
        private set

    private var currentPage = 1
    private var refreshPending = false
    private var lastHistoryLoadedAtMillis = 0L
    private var pendingSubmission: LeaveSubmission? = null
    private var pendingIdempotencyKey: String? = null
    private val _sessionExpiredEvent = MutableSharedFlow<String>()
    val sessionExpiredEvent = _sessionExpiredEvent.asSharedFlow()

    val canRetry: Boolean
        get() = isNetworkError && pendingSubmission != null && pendingIdempotencyKey != null

    init {
        loadRole()
    }

    fun loadRole() {
        if (isRoleLoading) return
        isRoleLoading = true
        viewModelScope.launch {
            when (val result = authRepository.checkSession()) {
                is AuthResult.Success -> {
                    isAdmin = result.data.role.isAdminRole()
                    isRoleLoading = false
                    roleResolved = true
                    roleError = null
                    refreshHistory(force = true)
                }
                is AuthResult.Error -> {
                    isRoleLoading = false
                    roleError = result.message
                    historyError = result.message
                    isHistoryLoading = false
                    if (result.isUnauthorized) _sessionExpiredEvent.emit(result.message)
                }
            }
        }
    }

    fun submit(submission: LeaveSubmission) {
        if (isSubmitting || pendingIdempotencyKey != null) return
        val validationMessage = validate(submission)
        if (validationMessage != null) {
            message = validationMessage
            isNetworkError = false
            return
        }

        pendingSubmission = submission
        pendingIdempotencyKey = UUID.randomUUID().toString()
        sendPendingSubmission()
    }

    fun retry() {
        if (!canRetry || isSubmitting) return
        sendPendingSubmission()
    }

    fun discardRetry() {
        if (isSubmitting) return
        pendingSubmission = null
        pendingIdempotencyKey = null
        message = null
        isNetworkError = false
    }

    fun clearSuccess() {
        receipt = null
        hasSucceeded = false
        message = null
        isNetworkError = false
    }

    fun refreshHistory(force: Boolean = false) {
        if (!roleResolved) return
        if (isHistoryLoading || isRefreshingHistory || isLoadingMore) {
            if (force) refreshPending = true
            return
        }
        if (!force && historyHasLoaded &&
            System.currentTimeMillis() - lastHistoryLoadedAtMillis < HISTORY_REFRESH_INTERVAL_MILLIS
        ) return
        isRefreshingHistory = historyHasLoaded
        isHistoryLoading = !historyHasLoaded
        viewModelScope.launch {
            historyError = null
            currentPage = 1
            try {
                when (val result = requestHistory(page = 1)) {
                    is LeaveHistoryResult.Success -> {
                        historyItems = result.page.items
                        applyPageMeta(result.page)
                        historyHasLoaded = true
                        lastHistoryLoadedAtMillis = System.currentTimeMillis()
                    }
                    is LeaveHistoryResult.Error -> handleHistoryError(result)
                }
            } finally {
                isHistoryLoading = false
                isRefreshingHistory = false
                refreshIfPending()
            }
        }
    }

    fun loadMore() {
        if (isLoadingMore || !historyCanLoadMore || isRoleLoading) return
        viewModelScope.launch {
            isLoadingMore = true
            try {
                when (val result = requestHistory(page = currentPage + 1)) {
                    is LeaveHistoryResult.Success -> {
                        historyItems = historyItems + result.page.items
                        applyPageMeta(result.page)
                        historyHasLoaded = true
                    }
                    is LeaveHistoryResult.Error -> handleHistoryError(result)
                }
            } finally {
                isLoadingMore = false
                refreshIfPending()
            }
        }
    }

    fun updateStatusFilter(status: String?) {
        if (!isAdmin || selectedStatusFilter == status) return
        selectedStatusFilter = status
        refreshHistory(force = true)
    }

    fun updateParticipantFilter(participantId: String) {
        if (!isAdmin || participantFilter == participantId) return
        participantFilter = participantId
        refreshHistory(force = true)
    }

    private fun refreshIfPending() {
        if (!refreshPending) return
        refreshPending = false
        refreshHistory()
    }

    private suspend fun requestHistory(page: Int): LeaveHistoryResult =
        try {
            repository.getHistory(
                page = page,
                filter = LeaveHistoryFilter(
                    statusApproval = selectedStatusFilter,
                    participantId = participantFilter
                )
            )
        } catch (exception: IOException) {
            LeaveHistoryResult.Error(NetworkErrors.message(exception))
        } catch (exception: CancellationException) {
            throw exception
        }

    private suspend fun handleHistoryError(result: LeaveHistoryResult.Error) {
        historyError = result.message
        if (result.unauthorized) _sessionExpiredEvent.emit(result.message)
    }

    private fun applyPageMeta(page: LeaveHistoryPage) {
        currentPage = page.currentPage
        historyCanLoadMore = page.canLoadMore
        historyTotal = page.total
    }

    private fun sendPendingSubmission() {
        val submission = pendingSubmission ?: return
        val idempotencyKey = pendingIdempotencyKey ?: return

        viewModelScope.launch {
            isSubmitting = true
            message = null
            isNetworkError = false
            try {
                when (val result = repository.submit(idempotencyKey, submission)) {
                    is LeaveSubmissionResult.Success -> {
                        receipt = result.receipt
                        hasSucceeded = true
                        pendingSubmission = null
                        pendingIdempotencyKey = null
                        message = "Pengajuan berhasil dikirim. Menunggu persetujuan admin."
                        refreshHistory(force = true)
                    }
                    is LeaveSubmissionResult.DefinitiveError -> {
                        pendingSubmission = null
                        pendingIdempotencyKey = null
                        message = result.message
                        if (result.unauthorized) _sessionExpiredEvent.emit(result.message)
                    }
                }
            } catch (exception: IOException) {
                message = NetworkErrors.message(exception)
                isNetworkError = true
            } catch (exception: CancellationException) {
                throw exception
            } finally {
                isSubmitting = false
            }
        }
    }

    private fun validate(submission: LeaveSubmission): String? {
        val fields = submission.fields
        if (fields.tipe_izin !in LEAVE_TYPES) return "Pilih tipe izin."
        if (fields.jenis_izin !in LEAVE_KINDS) return "Pilih jenis izin."
        if (fields.keterangan.isBlank()) return "Keterangan wajib diisi."
        if (fields.keterangan.length > MAX_DESCRIPTION_LENGTH) {
            return "Keterangan maksimal 500 karakter."
        }
        val startDate = parseDate(fields.tanggal) ?: return "Tanggal mulai tidak valid."
        if (fields.izin_lebih_dari_satu_hari) {
            val endDate = fields.tanggal_selesai?.let(::parseDate)
                ?: return "Tanggal selesai wajib diisi."
            if (!endDate.isAfter(startDate)) {
                return "Tanggal selesai harus setelah tanggal mulai."
            }
        }
        if (submission.document.bytes.isEmpty()) return "Dokumen wajib dilampirkan."
        if (submission.document.bytes.size > MAX_DOCUMENT_SIZE_BYTES) {
            return "Ukuran dokumen maksimal 5 MB."
        }
        if (submission.document.mimeType !in ALLOWED_DOCUMENT_MIME_TYPES) {
            return "Format dokumen harus JPG, JPEG, PNG, atau PDF."
        }
        return null
    }

    private fun parseDate(value: String): LocalDate? =
        try {
            LocalDate.parse(value)
        } catch (_: DateTimeParseException) {
            null
        }

    private fun String?.isAdminRole(): Boolean =
        this.equals("admin", ignoreCase = true) ||
            this.equals("administrator", ignoreCase = true)

    private companion object {
        const val HISTORY_REFRESH_INTERVAL_MILLIS = 5 * 60 * 1000L
        const val MAX_DESCRIPTION_LENGTH = 500
        const val MAX_DOCUMENT_SIZE_BYTES = 5 * 1024 * 1024
        val LEAVE_TYPES = setOf("izin_penuh", "tidak_absen_datang", "tidak_absen_pulang")
        val LEAVE_KINDS = setOf(
            "izin_sakit",
            "force_majeure",
            "tidak_masuk_kerja_dengan_keterangan",
            "perjalanan_dinas_dalam_kota",
            "perjalanan_dinas_luar_kota",
            "cuti",
            "diklat_dan_pelatihan"
        )
        val ALLOWED_DOCUMENT_MIME_TYPES = setOf(
            "image/jpeg",
            "image/png",
            "application/pdf"
        )
    }
}
