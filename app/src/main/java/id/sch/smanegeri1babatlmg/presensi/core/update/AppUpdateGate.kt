package id.sch.smanegeri1babatlmg.presensi.core.update

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Info dari respons 426 app_update_required: versi aplikasi ini di bawah versi minimum server. */
data class AppUpdateRequirement(val message: String, val updateUrl: String?)

/**
 * Dinyalakan AppVersionInterceptor dari request mana pun; AppNavigation lalu menahan seluruh aplikasi
 * di layar "Perbarui aplikasi". Tidak pernah dimatikan: setelah APK baru terpasang, proses aplikasi dimulai ulang.
 */
object AppUpdateGate {
    private val _requirement = MutableStateFlow<AppUpdateRequirement?>(null)
    val requirement: StateFlow<AppUpdateRequirement?> = _requirement.asStateFlow()

    fun require(requirement: AppUpdateRequirement) {
        _requirement.value = requirement
    }
}
