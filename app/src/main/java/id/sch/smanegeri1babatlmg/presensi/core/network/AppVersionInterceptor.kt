package id.sch.smanegeri1babatlmg.presensi.core.network

import id.sch.smanegeri1babatlmg.presensi.BuildConfig
import id.sch.smanegeri1babatlmg.presensi.core.update.AppUpdateRequirement
import id.sch.smanegeri1babatlmg.presensi.core.update.AppUpdateGate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject

/**
 * Mengirim versi aplikasi di setiap request agar server bisa menolak versi lama (426 app_update_required)
 * dan admin melihat versi tiap peserta. Penolakan itu menyalakan AppUpdateGate.
 */
class AppVersionInterceptor internal constructor(
    private val versionCode: Int,
    private val versionName: String,
    private val onUpdateRequired: (AppUpdateRequirement) -> Unit
) : Interceptor {
    @Inject constructor() : this(BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME, AppUpdateGate::require)

    private val json = Json { ignoreUnknownKeys = true }

    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(
            chain.request().newBuilder()
                .header("X-App-Version-Code", versionCode.toString())
                .header("X-App-Version-Name", versionName)
                .build()
        )
        if (response.code == 426) {
            // peekBody tidak menghabiskan body, jadi pemanggil tetap bisa membaca pesannya sendiri.
            val root = runCatching { json.parseToJsonElement(response.peekBody(64 * 1024).string()) as? JsonObject }.getOrNull()
            if (root.string("code") == CODE_UPDATE_REQUIRED) {
                val data = root?.get("data") as? JsonObject
                onUpdateRequired(
                    AppUpdateRequirement(
                        message = root.string("message") ?: "Versi aplikasi Anda sudah usang. Perbarui aplikasi untuk melanjutkan.",
                        updateUrl = data.string("update_url")
                    )
                )
            }
        }
        return response
    }

    private fun JsonObject?.string(key: String): String? =
        (this?.get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf(String::isNotBlank)

    companion object {
        const val CODE_UPDATE_REQUIRED = "app_update_required"
    }
}
