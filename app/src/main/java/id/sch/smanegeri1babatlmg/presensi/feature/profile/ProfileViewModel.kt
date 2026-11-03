package id.sch.smanegeri1babatlmg.presensi.feature.profile

import id.sch.smanegeri1babatlmg.presensi.core.network.NetworkErrors
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.ImageLoader
import dagger.hilt.android.lifecycle.HiltViewModel
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.UserData
import id.sch.smanegeri1babatlmg.presensi.feature.auth.AuthRepository
import id.sch.smanegeri1babatlmg.presensi.feature.auth.AuthResult
import kotlinx.serialization.SerializationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    val imageLoader: ImageLoader
) : ViewModel() {
    var user by mutableStateOf<UserData?>(null)
        private set
    var photoState by mutableStateOf<ProfilePhotoState?>(null)
        private set
    var isLoading by mutableStateOf(false)
        private set
    var isSubmittingPhoto by mutableStateOf(false)
        private set
    var isLoggingOut by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var messageIsSuccess by mutableStateOf(false)
        private set

    private val _logoutEvent = MutableSharedFlow<Unit>()
    val logoutEvent = _logoutEvent.asSharedFlow()
    private val _sessionExpiredEvent = MutableSharedFlow<String>()
    val sessionExpiredEvent = _sessionExpiredEvent.asSharedFlow()
    private var lastProfileLoadedAtMillis = 0L

    init {
        loadProfile(forceRefresh = true)
    }

    fun loadProfile(forceRefresh: Boolean = false) {
        if (isLoading) return
        if (!forceRefresh && user != null && photoState != null &&
            System.currentTimeMillis() - lastProfileLoadedAtMillis < PROFILE_REFRESH_INTERVAL_MILLIS
        ) return
        isLoading = true
        viewModelScope.launch {
            message = null
            messageIsSuccess = false
            when (val result = authRepository.checkSession()) {
                is AuthResult.Success -> user = result.data
                is AuthResult.Error -> {
                    if (result.isUnauthorized) {
                        _sessionExpiredEvent.emit(result.message)
                        isLoading = false
                        return@launch
                    }
                    message = result.message
                }
            }

            try {
                photoState = profileRepository.loadPhotoState()
            } catch (exception: HttpException) {
                if (!handleRequestError(exception)) {
                    message = exception.toUserMessage()
                }
            } catch (exception: IOException) {
                message = exception.toUserMessage()
            } catch (exception: SerializationException) {
                message = "Respons profil dari server tidak dapat dibaca."
            }
            if (photoState != null && user != null) {
                lastProfileLoadedAtMillis = System.currentTimeMillis()
            }
            isLoading = false
        }
    }

    fun submitPhotoChange(upload: PhotoUpload) {
        if (isSubmittingPhoto || photoState?.hasPendingRequest == true) {
            upload.bytes.fill(0)
            return
        }
        isSubmittingPhoto = true
        viewModelScope.launch {
            message = null
            messageIsSuccess = false
            try {
                try {
                    val receipt = profileRepository.submitPhotoChange(upload)
                    photoState = (photoState ?: ProfilePhotoState(null, null, false)).copy(
                        hasPendingRequest = receipt.hasPendingRequest,
                        requestStatus = receipt.status
                    )
                } catch (exception: HttpException) {
                    if (!handleRequestError(exception)) message = exception.toUserMessage()
                    return@launch
                } catch (exception: IOException) {
                    message = exception.toUserMessage()
                    return@launch
                } catch (exception: SerializationException) {
                    message = "Respons pengajuan dari server tidak dapat dibaca."
                    return@launch
                } finally {
                    upload.bytes.fill(0)
                }

                message = "Pengajuan perubahan foto berhasil dikirim dan menunggu persetujuan admin."
                messageIsSuccess = true
                try {
                    photoState = profileRepository.loadPhotoState()
                } catch (exception: HttpException) {
                    if (!handleRequestError(exception)) {
                        message = "Pengajuan terkirim, tetapi statusnya belum dapat diperbarui."
                    }
                } catch (exception: IOException) {
                    message = "Pengajuan terkirim, tetapi statusnya belum dapat diperbarui."
                } catch (exception: SerializationException) {
                    message = "Pengajuan terkirim, tetapi statusnya belum dapat diperbarui."
                }
            } finally {
                isSubmittingPhoto = false
            }
        }
    }

    fun logout() {
        if (isLoggingOut) return
        viewModelScope.launch {
            isLoggingOut = true
            message = null
            messageIsSuccess = false
            when (val result = authRepository.logout()) {
                is AuthResult.Success -> _logoutEvent.emit(Unit)
                is AuthResult.Error -> message = result.message
            }
            isLoggingOut = false
        }
    }

    private suspend fun handleRequestError(exception: HttpException): Boolean {
        if (exception.code() == 401) {
            authRepository.clearSession()
            _sessionExpiredEvent.emit("Sesi berakhir. Silakan masuk kembali.")
            return true
        }
        return false
    }

    private fun Exception.toUserMessage(): String = when (this) {
        is HttpException -> when (code()) {
            413 -> "Ukuran foto melebihi batas server."
            422 -> "Foto tidak valid. Gunakan JPG, PNG, atau WEBP maksimal 5 MB."
            409 -> "Masih ada pengajuan foto yang menunggu persetujuan."
            else -> NetworkErrors.httpMessage(code(), "Permintaan gagal (HTTP ${code()}). Coba lagi.")
        }
        is IOException -> NetworkErrors.message(this)
        else -> "Gagal memuat data profil. Coba lagi."
    }

    private companion object {
        const val PROFILE_REFRESH_INTERVAL_MILLIS = 5 * 60 * 1000L
    }
}
