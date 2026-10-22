package id.sch.smanegeri1babatlmg.presensi.core.network

import id.sch.smanegeri1babatlmg.presensi.core.network.dto.ApiErrorBody
import kotlinx.serialization.json.Json
import retrofit2.HttpException

/**
 * Error HTTP yang sudah dibaca dari body JSON backend: {status, message, retry_after_seconds}.
 * Body hanya dibaca sekali; jangan pernah mencatat (log) isi body karena bisa memuat data pribadi.
 */
data class ApiError(
    val httpCode: Int,
    val status: String?,
    val message: String?,
    val retryAfterSeconds: Int?
)

object ApiErrorParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun parse(exception: HttpException): ApiError {
        val response = exception.response()
        val body = runCatching { response?.errorBody()?.string() }.getOrNull()
        return parse(
            httpCode = exception.code(),
            body = body,
            retryAfterHeader = response?.headers()?.get("Retry-After")
        )
    }

    fun parse(httpCode: Int, body: String?, retryAfterHeader: String? = null): ApiError {
        val parsed = body
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { json.decodeFromString(ApiErrorBody.serializer(), it) }.getOrNull() }
        return ApiError(
            httpCode = httpCode,
            status = parsed?.status?.trim()?.takeIf { it.isNotEmpty() },
            message = parsed?.message?.trim()?.takeIf { it.isNotEmpty() },
            retryAfterSeconds = parsed?.retryAfterSeconds?.takeIf { it >= 0 }
                ?: retryAfterHeader?.trim()?.let { header ->
                    header.toIntOrNull()?.coerceAtLeast(0) ?: runCatching {
                        val date = java.time.ZonedDateTime.parse(header, java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME)
                        java.time.Duration.between(java.time.Instant.now(), date.toInstant()).seconds
                            .coerceIn(0, Int.MAX_VALUE.toLong()).toInt()
                    }.getOrNull()
                }
        )
    }
}
