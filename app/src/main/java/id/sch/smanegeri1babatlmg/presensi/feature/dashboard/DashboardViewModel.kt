package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.sch.smanegeri1babatlmg.presensi.core.location.LocationProvider
import id.sch.smanegeri1babatlmg.presensi.core.location.CleanLocationIntegrityChecker
import id.sch.smanegeri1babatlmg.presensi.core.location.LocationIntegrityChecker
import id.sch.smanegeri1babatlmg.presensi.feature.attendance.PrecheckResult
import id.sch.smanegeri1babatlmg.presensi.core.location.LocationResult
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AttendanceRequest
import id.sch.smanegeri1babatlmg.presensi.core.security.*
import id.sch.smanegeri1babatlmg.presensi.feature.attendance.*
import id.sch.smanegeri1babatlmg.presensi.feature.auth.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import java.time.Instant
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val stateRepository: AttendanceStateRepository,
    private val locationProvider: LocationProvider,
    private val deviceStorage: SecureDeviceStorage,
    private val attendanceRepository: AttendanceRepository,
    private val fcmRegistrationRepository: FcmRegistrationRepository,
    private val tokenProvider: AuthTokenProvider = AuthTokenProvider(),
    private val integrityChecker: LocationIntegrityChecker = CleanLocationIntegrityChecker
) : ViewModel() {
    /** Anti fake GPS: alasan presensi diblokir server (lokasi palsu, aplikasi fake GPS, root/hooking). */
    var locationBlockedMessage by mutableStateOf<String?>(null); private set
    private var currentIsMock = false
    var snapshot by mutableStateOf<AttendanceState?>(null); private set
    var userName by mutableStateOf<String?>(null); private set
    /** URL foto bertanda tangan dari /me; hanya terisi bila foto/wajah peserta sudah disetujui admin. */
    var userPhotoUrl by mutableStateOf<String?>(null); private set
    /** Sesi belum terkonfirmasi server (/me belum berhasil sekali pun): beranda menampilkan skeleton. */
    val isSessionLoading get() = userName == null
    var sessionError by mutableStateOf<String?>(null); private set
    var isLoadingWorkcode by mutableStateOf(false); private set
    var workcodeError by mutableStateOf<String?>(null); private set
    var isLoggingOut by mutableStateOf(false); private set
    var errorMessage by mutableStateOf<String?>(null); private set
    var isSubmitting by mutableStateOf(false); private set
    var isPreparingAttendance by mutableStateOf(false); private set
    var submitMessage by mutableStateOf<String?>(null); private set
    var isSubmitSuccess by mutableStateOf(false); private set
    var isLocationReady by mutableStateOf(false); private set
    var locationErrorMessage by mutableStateOf<String?>(null); private set
    var currentLat by mutableStateOf<Double?>(null); private set
    var currentLon by mutableStateOf<Double?>(null); private set
    var currentAcc by mutableStateOf<Float?>(null); private set
    var remainingWaitSeconds by mutableStateOf(0); private set
    var updateRequired by mutableStateOf(false); private set
    var canRetry by mutableStateOf(false); private set
    /** Indikator tarik-ke-bawah di beranda (terpisah dari pemuatan pertama dan polling diam-diam). */
    var isPullRefreshing by mutableStateOf(false); private set
    val workcode get() = snapshot?.dashboard?.workcode
    val attendanceAction get() = snapshot?.dashboard?.attendanceAction ?: AttendanceAction.NONE
    val attendanceMessage get() = snapshot?.dashboard?.attendanceMessage
    val waktuHadir get() = snapshot?.dashboard?.waktuHadir
    val waktuPulang get() = snapshot?.dashboard?.waktuPulang
    val sudahAbsenDatang get() = snapshot?.dashboard?.sudahAbsenDatang == true
    val sudahAbsenPulang get() = snapshot?.dashboard?.sudahAbsenPulang == true
    val face get() = snapshot?.face
    val isFaceAttendanceAvailable get() = face?.ready == true && face?.model == FACE_MODEL_ID && face?.locked != true &&
        remainingWaitSeconds == 0 && !updateRequired && workcodeError == null
    val nextPollDelayMillis get() = RefreshPolicy.nextDelayMillis(snapshot, System.currentTimeMillis())

    private val logout = Channel<Unit>(Channel.BUFFERED)
    val logoutEvent = logout.receiveAsFlow()
    private val expired = Channel<String>(Channel.BUFFERED)
    val sessionExpiredEvent = expired.receiveAsFlow()
    private val verification = Channel<Unit>(Channel.BUFFERED)
    val attendanceVerificationEvent = verification.receiveAsFlow()
    private val enrollment = Channel<Unit>(Channel.BUFFERED)
    val enrollmentEvent = enrollment.receiveAsFlow()
    private var pending: Pair<String, AttendanceRequest>? = null
    private var pendingGeneration = -1L
    private var countdown: Job? = null
    private var refreshJob: Job? = null
    private var refreshPending = false
    private var submitJob: Job? = null
    private var lastFace: FaceState? = null
    private var lastFaceKey: String? = null
    private var userRefreshJob: Job? = null
    private var userLoadedAtMillis = 0L
    private var expirationSent = false

    init {
        viewModelScope.launch {
            stateRepository.state.collect { value ->
                snapshot = value
                if (value == null) { discardRetry(); return@collect }
                val f = value.face
                if (f !== lastFace) {
                    lastFace = f
                    if (f?.locked == true) startCountdown(f.retryAfterSeconds ?: 60)
                }
                // Wajah baru disetujui/ditolak/dihapus: foto profil di /me ikut berubah.
                val faceKey = "${f?.status}|${f?.ready}"
                if (lastFaceKey != null && faceKey != lastFaceKey) refreshUser()
                lastFaceKey = faceKey
            }
        }
        viewModelScope.launch {
            stateRepository.error.collect { failure ->
                workcodeError = failure?.message
                if (failure?.isUnauthorized == true) expireSession(failure.message)
            }
        }
        refreshUser(loadStateAfter = true)
    }

    /** Muat nama & foto profil dari /me (foto juga berubah saat admin menyetujui pengajuan foto). */
    private fun refreshUser(loadStateAfter: Boolean = false) {
        if (userRefreshJob?.isActive == true) return
        userRefreshJob = viewModelScope.launch {
            var retryDelay = SESSION_RETRY_START_MILLIS
            while (true) {
                when (val result = withTimeoutOrNull(20_000) { authRepository.checkSession() }
                    ?: AuthResult.Error("Server belum merespons. Periksa koneksi internet lalu coba lagi.")) {
                    is AuthResult.Success -> {
                        sessionError = null
                        val user = result.data
                        userName = user.name?.takeIf(String::isNotBlank)
                            ?: user.username?.takeIf(String::isNotBlank)
                            ?: user.participant?.nama?.takeIf(String::isNotBlank) ?: "Pengguna"
                        userPhotoUrl = user.participant?.photo_url?.takeIf(String::isNotBlank)
                        userLoadedAtMillis = System.currentTimeMillis()
                        if (loadStateAfter) loadWorkcode(forceRefresh = true)
                        return@launch
                    }
                    is AuthResult.Error -> {
                        if (result.isUnauthorized) { expireSession(result.message); return@launch }
                        // Sesi sudah pernah termuat: cukup tunggu penyegaran berikutnya. Belum pernah (mis. jaringan
                        // belum siap saat dibuka pertama kali): tampilkan error sambil mencoba lagi.
                        if (!isSessionLoading) return@launch
                        sessionError = result.message
                        delay(retryDelay)
                        retryDelay = (retryDelay * 2).coerceAtMost(SESSION_RETRY_MAX_MILLIS)
                    }
                }
            }
        }
    }

    /** Manual retry interrupts backoff; a transient failure must not clear the session. */
    fun retrySession() {
        userRefreshJob?.cancel()
        userRefreshJob = null
        sessionError = null
        refreshUser(loadStateAfter = true)
    }

    fun loadWorkcode(isSilentRefresh: Boolean = false, forceRefresh: Boolean = false) {
        if (refreshJob?.isActive == true) { if (forceRefresh) refreshPending = true; return }
        refreshJob = viewModelScope.launch {
            do {
                refreshPending = false
                isLoadingWorkcode = !isSilentRefresh && snapshot == null
                try { refreshState(if (forceRefresh) 0 else 2_000) }
                finally { isLoadingWorkcode = false }
            } while (refreshPending)
        }
    }

    private suspend fun refreshState(minInterval: Long = 0): Boolean =
        when (val result = stateRepository.refresh(minInterval)) {
            is AttendanceStateResult.Success -> {
                snapshot = result.state; workcodeError = null; true
            }
            is AttendanceStateResult.Error -> {
                workcodeError = result.message
                if (result.isUnauthorized) expireSession(result.message)
                false
            }
        }

    fun pullToRefresh() {
        if (isPullRefreshing) return
        if (isSessionLoading && sessionError != null) retrySession()
        isPullRefreshing = true
        viewModelScope.launch {
            try {
                loadWorkcode(isSilentRefresh = true, forceRefresh = true)
                refreshJob?.join()
            } finally {
                isPullRefreshing = false
            }
        }
    }

    fun onAppForeground() {
        loadWorkcode(isSilentRefresh = true, forceRefresh = true)
        // URL foto bertanda tangan berlaku 60 menit. Ambil ulang hanya bila sudah lewat setengahnya:
        // URL baru = unduh ulang foto, jadi jangan dilakukan setiap kali kembali ke beranda.
        if (snapshot != null && System.currentTimeMillis() - userLoadedAtMillis > USER_REFRESH_INTERVAL_MILLIS) refreshUser()
    }

    fun prepareAttendance() {
        if (isPreparingAttendance || isSubmitting || remainingWaitSeconds > 0 || updateRequired) return
        discardRetry()
        isPreparingAttendance = true
        viewModelScope.launch {
            try {
                if (!refreshState()) return@launch
                when {
                    face?.needsEnrollment == true -> enrollment.send(Unit)
                    face?.isPending == true -> submitMessage = "Data wajah menunggu persetujuan admin."
                    !isFaceAttendanceAvailable -> submitMessage = face?.blockerMessage ?: "Presensi wajah belum tersedia."
                    workcode == null || attendanceAction == AttendanceAction.NONE ->
                        submitMessage = attendanceMessage ?: "Presensi belum tersedia saat ini."
                    else -> if (passesLocationPrecheck()) verification.send(Unit)
                }
            } finally { isPreparingAttendance = false }
        }
    }

    /**
     * Anti fake GPS sebelum kamera dibuka: sinyal integritas dikirim ke server, yang memutuskan dan
     * mencatat percobaan curang untuk admin. Presensi final memeriksa ulang dengan aturan yang sama.
     */
    private suspend fun passesLocationPrecheck(): Boolean {
        if (!fetchLocation()) return false
        val integrity = integrityChecker.collect(currentIsMock)
        return when (val result = attendanceRepository.precheck(integrity, currentAcc)) {
            PrecheckResult.Allowed -> { locationBlockedMessage = null; true }
            is PrecheckResult.Blocked -> { locationBlockedMessage = result.message; false }
            is PrecheckResult.Failed -> {
                if (result.unauthorized) expireSession(result.message) else submitMessage = result.message
                false
            }
        }
    }

    fun startAutomaticLocationTracking() { viewModelScope.launch { fetchLocation() } }

    private suspend fun fetchLocation(): Boolean {
        isLocationReady = false; locationErrorMessage = null
        return when (val result = locationProvider.getCurrentLocation()) {
            is LocationResult.Success -> {
                currentLat = result.latitude; currentLon = result.longitude; currentAcc = result.accuracy
                currentIsMock = result.isMock
                isLocationReady = true; true
            }
            is LocationResult.Error -> { locationErrorMessage = result.message; submitMessage = result.message; false }
        }
    }

    fun submitAttendance(faceVector: FloatArray, photoJpeg: ByteArray? = null) {
        if (isSubmitting || faceVector.size != 128 || faceVector.any { !it.isFinite() } || !isFaceAttendanceAvailable) {
            faceVector.fill(0f)
            photoJpeg?.fill(0)
            submitMessage = "Data wajah atau status presensi belum valid. Muat ulang lalu pindai kembali."
            return
        }
        val owned = faceVector.copyOf()
        faceVector.fill(0f)
        // Retry memakai request yang sama, jadi foto ikut dibekukan sebagai data URL di sini.
        val faceCapture = photoJpeg?.let { "data:image/jpeg;base64," + java.util.Base64.getEncoder().encodeToString(it) }
        photoJpeg?.fill(0)
        discardRetry(); isSubmitting = true
        val generation = tokenProvider.generation
        submitJob = viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                if (!fetchLocation() || tokenProvider.generation != generation) return@launch
                val installationId = deviceStorage.getOrCreateInstallationId()
                pending = UUID.randomUUID().toString() to AttendanceRequest(
                    latitude = currentLat, longitude = currentLon, accuracy = currentAcc,
                    installationId = installationId, deviceTimestamp = Instant.now().toString(),
                    faceDescriptor = owned.toList(), faceModel = FACE_MODEL_ID, faceCapture = faceCapture,
                    locationIntegrity = integrityChecker.collect(currentIsMock)
                )
                pendingGeneration = generation
                sendPending()
            } finally { owned.fill(0f); isSubmitting = false }
        }
    }

    fun retryAttendance() {
        if (!canRetry || isSubmitting || remainingWaitSeconds > 0 || pendingGeneration != tokenProvider.generation) return
        isSubmitting = true
        submitJob = viewModelScope.launch {
            try { sendPending() } finally { isSubmitting = false }
        }
    }

    private suspend fun sendPending() {
        val attempt = pending ?: return
        val outcome = attendanceRepository.submitAttendance(attempt.first, attempt.second)
        if (pendingGeneration != tokenProvider.generation) { discardRetry(); return }
        isSubmitSuccess = outcome is AttendanceOutcome.Success
        submitMessage = outcome.message
        canRetry = outcome is AttendanceOutcome.Network || outcome is AttendanceOutcome.RateLimited
        when (outcome) {
            is AttendanceOutcome.Unauthorized -> { expireSession(outcome.message); return }
            is AttendanceOutcome.FaceLocked -> startCountdown(outcome.retryAfterSeconds ?: 60)
            is AttendanceOutcome.RateLimited -> startCountdown(outcome.retryAfterSeconds)
            is AttendanceOutcome.FaceModelMismatch, is AttendanceOutcome.AppUpdateRequired -> updateRequired = true
            is AttendanceOutcome.FakeGpsDetected -> locationBlockedMessage = outcome.message
            else -> Unit
        }
        if (!canRetry) discardRetry()
        if (outcome !is AttendanceOutcome.RateLimited) refreshState()
        if (outcome.needsEnrollment) enrollment.send(Unit)
    }

    private fun startCountdown(seconds: Int) {
        countdown?.cancel()
        val deadline = System.nanoTime() / 1_000_000 + seconds.coerceAtLeast(0) * 1000L
        countdown = viewModelScope.launch {
            do {
                remainingWaitSeconds = ((deadline - System.nanoTime() / 1_000_000 + 999) / 1000).toInt().coerceAtLeast(0)
                if (remainingWaitSeconds > 0) delay(250)
            } while (remainingWaitSeconds > 0)
            loadWorkcode(isSilentRefresh = true, forceRefresh = true)
        }
    }

    fun discardRetry() { pending = null; canRetry = false; pendingGeneration = -1 }
    fun dismissSubmitMessage() { submitMessage = null }
    private suspend fun expireSession(message: String) {
        if (expirationSent) return
        expirationSent = true
        discardRetry(); countdown?.cancel()
        stateRepository.clear(); authRepository.clearSession(); expired.send(message)
    }
    fun logout() {
        if (isLoggingOut) return
        isLoggingOut = true
        submitJob?.cancel(); countdown?.cancel(); userRefreshJob?.cancel(); discardRetry()
        viewModelScope.launch {
            try { authRepository.logout(); stateRepository.clear(); logout.send(Unit) }
            finally { isLoggingOut = false }
        }
    }
    override fun onCleared() {
        pending = null
        logout.close(); expired.close(); verification.close(); enrollment.close()
        super.onCleared()
    }

    private companion object {
        const val USER_REFRESH_INTERVAL_MILLIS = 30 * 60 * 1000L
        const val SESSION_RETRY_START_MILLIS = 2_000L
        const val SESSION_RETRY_MAX_MILLIS = 15_000L
    }
}
