package id.sch.smanegeri1babatlmg.presensi.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.sch.smanegeri1babatlmg.presensi.core.location.LocationProvider // 🌟 Import LocationProvider
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed class SplashEvent {
    object NavigateToLogin : SplashEvent()
    data class NavigateToLoginWithMessage(val message: String) : SplashEvent()
    object NavigateToDashboard : SplashEvent()
}

@HiltViewModel
class SplashViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val locationProvider: LocationProvider // 🌟 PERBAIKAN: Suntikkan Pemantau Lokasi
) : ViewModel() {

    private val _splashEvent = MutableSharedFlow<SplashEvent>()
    val splashEvent = _splashEvent.asSharedFlow()

    init {
        checkSession()
    }

    private fun checkSession() {
        viewModelScope.launch {
            // 🌟 PERBAIKAN: "Panaskan" antena GPS di latar belakang tanpa menunggu hasilnya
            // Hasilnya akan disimpan secara otomatis di dalam cache memori HP (Fused Location)
            async { locationProvider.getCurrentLocation() }

            // Ambil sesi API bersamaan dengan animasi
            val sessionDeferred = async { authRepository.checkSession() }

            delay(1500)

            when (val result = sessionDeferred.await()) {
                is AuthResult.Success -> {
                    _splashEvent.emit(SplashEvent.NavigateToDashboard)
                }
                is AuthResult.Error -> {
                    // Hanya 401 / tanpa token yang mengeluarkan pengguna. Gagal jaringan atau server (mis. saat
                    // pertama dibuka setelah update APK) tetap masuk beranda; beranda mencoba /me lagi sendiri.
                    if (result.isUnauthorized) {
                        _splashEvent.emit(SplashEvent.NavigateToLoginWithMessage(result.message))
                    } else {
                        _splashEvent.emit(SplashEvent.NavigateToDashboard)
                    }
                }
            }
        }
    }
}