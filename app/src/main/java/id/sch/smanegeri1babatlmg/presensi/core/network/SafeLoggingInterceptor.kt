package id.sch.smanegeri1babatlmg.presensi.core.network

import okhttp3.Interceptor
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor

/** Metadata only: no URLs, headers, bodies, exception messages, credentials or biometric data. */
class SafeLoggingInterceptor(
    private val debug: Boolean,
    private val logger: HttpLoggingInterceptor.Logger = HttpLoggingInterceptor.Logger.DEFAULT
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        if (debug) logger.log("HTTP ${chain.request().method}: ${response.code}")
        return response
    }
}
