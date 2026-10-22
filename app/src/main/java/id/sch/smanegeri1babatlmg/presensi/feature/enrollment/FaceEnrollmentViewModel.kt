package id.sch.smanegeri1babatlmg.presensi.feature.enrollment

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.sch.smanegeri1babatlmg.presensi.feature.attendance.*
import id.sch.smanegeri1babatlmg.presensi.feature.auth.AuthRepository
import id.sch.smanegeri1babatlmg.presensi.feature.dashboard.*
import id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Tampilan layar pendaftaran wajah, diturunkan dari status wajah server (/me/state). */
enum class EnrollmentPhase { Loading, Ready, Submitting, Pending, Approved, Unavailable, UpdateRequired, LoadFailed }

@HiltViewModel
class FaceEnrollmentViewModel @Inject constructor(
    private val repository: FaceEnrollmentRepository,
    private val state: AttendanceStateRepository,
    private val auth: AuthRepository,
    private val tokens: AuthTokenProvider
) : ViewModel() {
    var face by mutableStateOf<FaceState?>(null); private set
    var refreshing by mutableStateOf(false); private set
    var submitting by mutableStateOf(false); private set
    var updateRequired by mutableStateOf(false); private set
    var loadFailed by mutableStateOf(false); private set
    /** Hanya untuk kegagalan; status sukses/menunggu/disetujui ditampilkan oleh [phase]. */
    var errorMessage by mutableStateOf<String?>(null); private set
    private val expired = Channel<String>(Channel.BUFFERED)
    val sessionExpired = expired.receiveAsFlow()

    val busy: Boolean get() = refreshing || submitting

    val phase: EnrollmentPhase
        get() {
            val current = face
            return when {
                submitting -> EnrollmentPhase.Submitting
                updateRequired -> EnrollmentPhase.UpdateRequired
                current == null -> if (loadFailed) EnrollmentPhase.LoadFailed else EnrollmentPhase.Loading
                current.ready -> EnrollmentPhase.Approved
                current.isPending -> EnrollmentPhase.Pending
                current.canEnroll -> EnrollmentPhase.Ready
                else -> EnrollmentPhase.Unavailable
            }
        }

    val canCapture: Boolean get() = phase == EnrollmentPhase.Ready && !busy

    init {
        // Push FCM (mis. admin menyetujui) memperbarui snapshot ini tanpa perlu menekan "Periksa Status".
        viewModelScope.launch {
            state.state.collect { snapshot -> snapshot?.face?.let { face = it } }
        }
        refresh()
    }

    fun refresh() {
        if (busy) return
        refreshing = true
        viewModelScope.launch {
            try { refreshState() } finally { refreshing = false }
        }
    }

    /** Dipanggil saat kamera dibuka: pesan gagal sebelumnya tidak relevan lagi. */
    fun onCaptureStarted() { errorMessage = null }

    private suspend fun refreshState() {
        when (val result = state.refresh()) {
            is AttendanceStateResult.Success -> {
                loadFailed = false
                result.state.face?.let { face = it }
            }
            is AttendanceStateResult.Error -> {
                loadFailed = face == null
                errorMessage = result.message
                if (result.isUnauthorized) { auth.clearSession(); expired.send(result.message) }
            }
        }
    }

    fun submit(capture: FaceEnrollmentCapture) {
        if (!canCapture) { capture.erase(); return }
        submitting = true
        errorMessage = null
        val generation = tokens.generation
        viewModelScope.launch {
            try {
                val result = repository.submitEnrollment(capture.descriptors, capture.photoJpeg, FACE_MODEL_ID)
                if (generation != tokens.generation) return@launch
                when (result) {
                    is FaceEnrollmentOutcome.Submitted -> Unit
                    is FaceEnrollmentOutcome.Unauthorized -> {
                        auth.clearSession(); state.clear(); expired.send(result.message); return@launch
                    }
                    is FaceEnrollmentOutcome.ModelMismatch -> { updateRequired = true; errorMessage = result.message }
                    else -> errorMessage = result.message
                }
                refreshState()
            } finally {
                capture.erase(); submitting = false
            }
        }
    }

    private fun FaceEnrollmentCapture.erase() {
        descriptors.forEach { it.fill(0f) }; photoJpeg.fill(0)
    }
}
