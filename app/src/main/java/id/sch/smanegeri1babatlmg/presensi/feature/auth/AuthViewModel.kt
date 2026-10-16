package id.sch.smanegeri1babatlmg.presensi.feature.auth

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.sch.smanegeri1babatlmg.presensi.BuildConfig
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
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

    private val _loginSuccessEvent = MutableSharedFlow<Unit>()
    val loginSuccessEvent: SharedFlow<Unit> = _loginSuccessEvent.asSharedFlow()

    fun updateLogin(value: String) {
        login = value
        errorMessage = null
    }

    fun updatePassword(value: String) {
        password = value
        errorMessage = null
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
            when (val result = authRepository.login(login, password)) {
                is AuthResult.Success -> {
                    // Check session after login
                    when (val sessionResult = authRepository.checkSession()) {
                        is AuthResult.Success -> {
                            _loginSuccessEvent.emit(Unit)
                        }
                        is AuthResult.Error -> {
                            authRepository.logout()
                            errorMessage = sessionResult.message
                        }
                    }
                }
                is AuthResult.Error -> {
                    errorMessage = result.message
                }
            }
            isLoading = false
        }
    }
}
