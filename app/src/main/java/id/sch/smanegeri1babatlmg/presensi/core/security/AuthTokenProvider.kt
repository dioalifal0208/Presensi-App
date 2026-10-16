package id.sch.smanegeri1babatlmg.presensi.core.security

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthTokenProvider @Inject constructor() {
    @Volatile
    var token: String? = null
}
