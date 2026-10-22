package id.sch.smanegeri1babatlmg.presensi.core.network

import id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider
import id.sch.smanegeri1babatlmg.presensi.core.security.SecureTokenStorage
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import id.sch.smanegeri1babatlmg.presensi.BuildConfig
import okhttp3.HttpUrl.Companion.toHttpUrl

class AuthInterceptor internal constructor(
    private val tokenProvider: AuthTokenProvider,
    private val tokenStorage: SecureTokenStorage,
    private val base: okhttp3.HttpUrl
) : Interceptor {
    @Inject constructor(provider: AuthTokenProvider, storage: SecureTokenStorage) :
        this(provider, storage, BuildConfig.API_BASE_URL.toHttpUrl())
    override fun intercept(chain: Interceptor.Chain): Response {
        val token = tokenProvider.token?.takeIf(String::isNotBlank)
            ?: runBlocking { tokenStorage.getToken().firstOrNull() }
                ?.takeIf(String::isNotBlank)
                ?.also { tokenProvider.token = it }
        val requestBuilder = chain.request()
            .newBuilder()
            .header("Accept", "application/json")
        val destination = chain.request().url
        if (!token.isNullOrBlank() && destination.scheme == base.scheme &&
            destination.host == base.host && destination.port == base.port) {
            requestBuilder.header("Authorization", "Bearer $token")
        } else {
            requestBuilder.removeHeader("Authorization")
        }
        return chain.proceed(requestBuilder.build())
    }
}
