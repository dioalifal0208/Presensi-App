package id.sch.smanegeri1babatlmg.presensi.core.network

import okhttp3.Interceptor
import okhttp3.Response
import java.util.UUID
import javax.inject.Inject

class IdempotencyKeyInterceptor @Inject constructor() : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.method != "POST" ||
            request.header(IDEMPOTENCY_HEADER) != null ||
            request.url.encodedPath.isExemptPostPath()
        ) {
            return chain.proceed(request)
        }

        val requestWithKey = request.newBuilder()
            .header(IDEMPOTENCY_HEADER, UUID.randomUUID().toString())
            .build()
        return chain.proceed(requestWithKey)
    }

    private fun String.isExemptPostPath(): Boolean {
        val path = trimEnd('/')
        return path.endsWith("/auth/login") ||
            path.endsWith("/auth/logout") ||
            path.endsWith("/fcm/register") ||
            path.endsWith("/fcm/unregister")
    }

    private companion object {
        const val IDEMPOTENCY_HEADER = "Idempotency-Key"
    }
}
