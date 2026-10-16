package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.sch.smanegeri1babatlmg.presensi.core.location.LocationProvider
import id.sch.smanegeri1babatlmg.presensi.core.location.LocationResult
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.AttendanceRequest
import id.sch.smanegeri1babatlmg.presensi.core.security.SecureDeviceStorage
import id.sch.smanegeri1babatlmg.presensi.feature.attendance.AttendanceRepository
import id.sch.smanegeri1babatlmg.presensi.feature.auth.AuthRepository
import id.sch.smanegeri1babatlmg.presensi.feature.auth.AuthResult
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject
import retrofit2.HttpException
import java.io.IOException
import java.time.Instant
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val workcodeRepository: WorkcodeRepository,
    private val locationProvider: LocationProvider,
    private val deviceStorage: SecureDeviceStorage,
    private val attendanceRepository: AttendanceRepository,
    private val fcmRegistrationRepository: FcmRegistrationRepository
) : ViewModel() {

    var userName by mutableStateOf<String?>(null)
        private set
    var isLoadingWorkcode by mutableStateOf(false)
        private set
    var workcode by mutableStateOf<WorkcodeDomainModel?>(null)
        private set
    var workcodeError by mutableStateOf<String?>(null)
        private set

    var sudahAbsenDatang by mutableStateOf(false)
        private set
    var sudahAbsenPulang by mutableStateOf(false)
        private set

    var isLoggingOut by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    var isLocationReady by mutableStateOf(false)
        private set
    var locationErrorMessage by mutableStateOf<String?>(null)
        private set
    var isSubmitting by mutableStateOf(false)
        private set
    var submitMessage by mutableStateOf<String?>(null)
        private set
    var isSubmitSuccess by mutableStateOf(false)
        private set

    var currentLat by mutableStateOf<Double?>(null)
        private set
    var currentLon by mutableStateOf<Double?>(null)
        private set
    var currentAcc by mutableStateOf<Float?>(null)
        private set

    private val _logoutEvent = MutableSharedFlow<Unit>()
    val logoutEvent: SharedFlow<Unit> = _logoutEvent.asSharedFlow()

    private val _sessionExpiredEvent = MutableSharedFlow<String>()
    val sessionExpiredEvent: SharedFlow<String> = _sessionExpiredEvent.asSharedFlow()
    private var workcodeRequestInFlight = false
    private var forceWorkcodeRefreshPending = false
    init {
        loadUser()
        loadWorkcode(isSilentRefresh = true, forceRefresh = true)
        viewModelScope.launch {
            WorkcodeUpdateSignal.updates.collect {
                loadWorkcode(isSilentRefresh = true, forceRefresh = true)
            }
        }
    }

    private fun loadUser() {
        viewModelScope.launch {
            when (val result = authRepository.checkSession()) {
                is AuthResult.Success -> {
                    val user = result.data
                    userName = user.name?.takeIf { it.isNotBlank() }
                        ?: user.username?.takeIf { it.isNotBlank() }
                                ?: user.participant?.nama?.takeIf { it.isNotBlank() }
                                ?: "Pengguna"
                }
                is AuthResult.Error -> {
                    if (result.isUnauthorized) _sessionExpiredEvent.emit(result.message)
                }
            }
        }
    }

    fun loadWorkcode(
        isSilentRefresh: Boolean = false,
        forceRefresh: Boolean = false
    ) {
        if (workcodeRequestInFlight) {
            if (forceRefresh) forceWorkcodeRefreshPending = true
            return
        }
        workcodeRequestInFlight = true
        viewModelScope.launch {
            // 🌟 PERBAIKAN: Hapus syarat '|| workcode == null' agar loading benar-benar dicegah saat mode senyap
            if (!isSilentRefresh) {
                isLoadingWorkcode = true
            }

            workcodeError = null

            try {
                when (val result = workcodeRepository.getActiveWorkcode(forceRefresh)) {
                    is WorkcodeResult.Success -> {
                        workcode = result.workcode
                        sudahAbsenDatang = result.sudahAbsenDatang
                        sudahAbsenPulang = result.sudahAbsenPulang
                    }
                    is WorkcodeResult.Error -> {
                        if (result.isUnauthorized) _sessionExpiredEvent.emit(result.message)
                        else if (workcode == null) workcodeError = result.message
                    }
                }
            } finally {
                workcodeRequestInFlight = false
                isLoadingWorkcode = false
                if (forceWorkcodeRefreshPending) {
                    forceWorkcodeRefreshPending = false
                    loadWorkcode(isSilentRefresh = true, forceRefresh = true)
                }
            }
        }
    }

    fun onAppForeground() {
        loadWorkcode(isSilentRefresh = true, forceRefresh = true)
        registerFcmToken()
        startAutomaticLocationTracking()
    }

    private fun registerFcmToken() {
        viewModelScope.launch {
            try {
                fcmRegistrationRepository.registerToken()
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                android.util.Log.w(TAG, "Unable to register FCM token; it will retry when the app opens.", exception)
            }
        }
    }

    fun logout() {
        if (isLoggingOut) return
        viewModelScope.launch {
            isLoggingOut = true
            errorMessage = null
            authRepository.logout()
            _logoutEvent.emit(Unit)
            isLoggingOut = false
        }
    }

    fun startAutomaticLocationTracking() {
        viewModelScope.launch {
            isLocationReady = false
            locationErrorMessage = null
            submitMessage = null
            when (val result = locationProvider.getCurrentLocation()) {
                is LocationResult.Success -> {
                    currentLat = result.latitude
                    currentLon = result.longitude
                    currentAcc = result.accuracy
                    isLocationReady = true
                }
                is LocationResult.Error -> locationErrorMessage = result.message
            }
        }
    }

    fun submitAttendance(faceVector: FloatArray) {
        if (isSubmitting) {
            faceVector.fill(0f)
            return
        }
        isSubmitting = true
        submitMessage = null
        isSubmitSuccess = false
        val deviceTimestamp = Instant.now().toString()
        val idempotencyKey = UUID.randomUUID().toString()
        var faceDescriptor: List<Float>? = faceVector.toList()
        faceVector.fill(0f)

        viewModelScope.launch {
            try {
                when (val locResult = locationProvider.getCurrentLocation()) {
                    is LocationResult.Success -> {
                        currentLat = locResult.latitude
                        currentLon = locResult.longitude
                        currentAcc = locResult.accuracy
                    }
                    is LocationResult.Error -> {
                        submitMessage = locResult.message
                        return@launch
                    }
                }

                var deviceId = deviceStorage.getDeviceId().firstOrNull()
                if (deviceId.isNullOrBlank()) {
                    deviceId = UUID.randomUUID().toString()
                    deviceStorage.saveDeviceId(deviceId)
                }

                val request = AttendanceRequest(
                    latitude = currentLat,
                    longitude = currentLon,
                    accuracy = currentAcc,
                    installationId = deviceId,
                    deviceTimestamp = deviceTimestamp,
                    faceDescriptor = faceDescriptor
                )
                val result = attendanceRepository.submitAttendance(idempotencyKey, request)

                result.onSuccess { response ->
                    isSubmitSuccess = true
                    if (sudahAbsenDatang) {
                        sudahAbsenPulang = true
                    } else {
                        sudahAbsenDatang = true
                    }
                    submitMessage = response.data?.message ?: "Presensi berhasil dicatat."
                    loadWorkcode(isSilentRefresh = true, forceRefresh = true)
                }

                result.onFailure { e ->
                    isSubmitSuccess = false
                    when {
                        e is HttpException && e.code() == 401 -> {
                            authRepository.clearSession()
                            _sessionExpiredEvent.emit("Sesi Anda telah berakhir. Silakan login kembali.")
                        }
                        e is HttpException -> {
                            submitMessage = parseErrorMessage(e)
                        }
                        e is IOException -> submitMessage = "Koneksi bermasalah. Silakan lakukan pemindaian ulang untuk mencoba lagi."
                        else -> submitMessage = "Gagal mengirim presensi. Silakan lakukan pemindaian ulang."
                    }
                }
            } finally {
                faceDescriptor = null
                isSubmitting = false
            }
        }
    }

    private fun parseErrorMessage(exception: HttpException): String {
        return try {
            val errorBodyStr = exception.response()?.errorBody()?.string()
            if (!errorBodyStr.isNullOrBlank()) {
                val jsonObject = JSONObject(errorBodyStr)
                jsonObject.optString("message", "Gagal melakukan presensi (Error ${exception.code()})")
            } else "Kesalahan server (Error ${exception.code()})"
        } catch (e: Exception) {
            "Kesalahan saat membaca respons server."
        }
    }

    private companion object {
        const val TAG = "DashboardViewModel"
    }
}
