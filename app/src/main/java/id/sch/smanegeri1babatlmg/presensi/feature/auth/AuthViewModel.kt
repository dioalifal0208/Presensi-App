package id.sch.smanegeri1babatlmg.presensi.feature.auth

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.sch.smanegeri1babatlmg.presensi.BuildConfig
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    var login by mutableStateOf("")
        private set

    var password by mutableStateOf("")
        private set

    var isLoading by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    /** Akun terkunci ke HP lain: layar login menampilkan panel pindah perangkat. */
    var deviceLock by mutableStateOf<DeviceLockInfo?>(null)
        private set

    var changeReason by mutableStateOf("")
        private set

    var isSubmittingChange by mutableStateOf(false)
        private set

    var changeError by mutableStateOf<String?>(null)
        private set

    /** Login otomatis sedang dicoba ulang selama pengajuan pindah perangkat menunggu admin. */
    var isCheckingApproval by mutableStateOf(false)
        private set

    val currentDeviceModel: String get() = authRepository.currentDeviceModel

    private val _loginSuccessEvent = MutableSharedFlow<Unit>()
    val loginSuccessEvent: SharedFlow<Unit> = _loginSuccessEvent.asSharedFlow()

    private var approvalPolling: Job? = null

    fun updateLogin(value: String) {
        login = value
        errorMessage = null
    }

    fun updatePassword(value: String) {
        password = value
        errorMessage = null
    }

    fun updateChangeReason(value: String) {
        changeReason = value.take(500)
        changeError = null
    }

    fun onLoginClick() {
        if (login.isBlank() || password.isBlank()) {
            errorMessage = "Harap isi semua kolom."
            return
        }

        if (password.startsWith(" ") || password.endsWith(" ")) {
            errorMessage = "Password tidak boleh diawali atau diakhiri spasi."
            return
        }

        isLoading = true
        errorMessage = null

        if (BuildConfig.DEBUG) {
            try {
                Log.d("AuthDebug", "login length: ${login.length}, password length: ${password.length}")
            } catch (_: Throwable) {
                // Ignore Android Log exception in unit tests
            }
        }

        viewModelScope.launch {
            attemptLogin(silent = false)
            isLoading = false
        }
    }

    /**
     * @param silent percobaan otomatis saat menunggu persetujuan pindah perangkat: kegagalan
     * jaringan tidak ditampilkan dan status kunci yang sama tidak mengulang animasi layar.
     */
    private suspend fun attemptLogin(silent: Boolean) {
        when (val result = authRepository.login(login, password)) {
            is AuthResult.Success -> {
                // Jangan cancel(): percobaan ini bisa berjalan DI DALAM loop pengecekan itu sendiri.
                // deviceLock = null menghentikan loop dengan sendirinya.
                approvalPolling = null
                deviceLock = null
                when (val sessionResult = authRepository.checkSession()) {
                    is AuthResult.Success -> _loginSuccessEvent.emit(Unit)
                    is AuthResult.Error -> {
                        authRepository.logout()
                        errorMessage = sessionResult.message
                    }
                }
            }
            is AuthResult.Error -> when {
                result.deviceLock != null -> {
                    deviceLock = result.deviceLock
                    errorMessage = null
                    if (result.deviceLock.isPending) startApprovalPolling() else stopApprovalPolling()
                }
                silent -> Unit
                else -> {
                    stopApprovalPolling()
                    deviceLock = null
                    errorMessage = result.message
                }
            }
        }
    }

    fun submitDeviceChange() {
        val reason = changeReason.trim()
        if (reason.length < 5) {
            changeError = "Tuliskan alasan pindah perangkat (minimal 5 karakter)."
            return
        }
        if (isSubmittingChange) return
        isSubmittingChange = true
        changeError = null
        viewModelScope.launch {
            when (val result = authRepository.requestDeviceChange(login, password, reason)) {
                is DeviceChangeResult.Submitted -> {
                    deviceLock = deviceLock?.copy(
                        code = DeviceLockInfo.CODE_PENDING,
                        message = result.message,
                        requestStatus = "pending",
                        rejectionReason = null
                    )
                    startApprovalPolling()
                }
                DeviceChangeResult.AlreadyAllowed -> {
                    isLoading = true
                    attemptLogin(silent = false)
                    isLoading = false
                }
                is DeviceChangeResult.Error -> changeError = result.message
            }
            isSubmittingChange = false
        }
    }

    /** Tombol "Periksa sekarang" saat menunggu persetujuan. */
    fun checkApprovalNow() {
        if (isCheckingApproval) return
        viewModelScope.launch {
            isCheckingApproval = true
            attemptLogin(silent = true)
            isCheckingApproval = false
        }
    }

    /** Kembali ke formulir login (mis. salah akun). */
    fun dismissDeviceLock() {
        stopApprovalPolling()
        deviceLock = null
        changeError = null
    }

    /**
     * Admin menyetujui dari web: login berikutnya di HP ini langsung berhasil. Kredensial hanya
     * disimpan di memori selama layar ini terbuka, jadi pengecekan berhenti saat ViewModel dibuang.
     */
    private fun startApprovalPolling() {
        if (approvalPolling?.isActive == true) return
        approvalPolling = viewModelScope.launch {
            while (isActive && deviceLock?.isPending == true) {
                delay(APPROVAL_POLL_MILLIS)
                isCheckingApproval = true
                attemptLogin(silent = true)
                isCheckingApproval = false
            }
        }
    }

    private fun stopApprovalPolling() {
        approvalPolling?.cancel()
        approvalPolling = null
        isCheckingApproval = false
    }

    private companion object {
        const val APPROVAL_POLL_MILLIS = 30_000L
    }
}
