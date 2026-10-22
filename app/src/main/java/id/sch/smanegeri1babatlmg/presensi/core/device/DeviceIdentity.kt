package id.sch.smanegeri1babatlmg.presensi.core.device

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Identitas HP untuk kunci perangkat (satu akun peserta = satu HP).
 *
 * Memakai ANDROID_ID: tetap sama saat aplikasi diinstal ulang, berubah setelah reset pabrik.
 * IMEI tidak dipakai karena tidak bisa dibaca aplikasi biasa sejak Android 10. Server hanya
 * menyimpan HMAC-nya, dan nilainya tidak boleh dicatat ke log.
 */
interface DeviceIdentity {
    /** ANDROID_ID, atau null bila tidak tersedia. */
    val deviceId: String?

    /** Merek + model untuk ditampilkan ke admin, mis. "Realme RMX2061". */
    val deviceModel: String
}

/** Dipakai di unit test dan saat identitas tidak tersedia. */
object NoDeviceIdentity : DeviceIdentity {
    override val deviceId: String? = null
    override val deviceModel: String = ""
}

@Singleton
class AndroidDeviceIdentity @Inject constructor(
    @ApplicationContext private val context: Context
) : DeviceIdentity {

    @get:SuppressLint("HardwareIds") // ANDROID_ID memang dipakai sebagai pengenal perangkat untuk kunci akun.
    override val deviceId: String?
        get() = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            ?.trim()
            ?.takeIf { it.length >= 8 && it.all { c -> c.isLetterOrDigit() || c in "._:-" } }

    override val deviceModel: String
        get() {
            val manufacturer = Build.MANUFACTURER.orEmpty().trim()
            val model = Build.MODEL.orEmpty().trim()
            val name = if (model.startsWith(manufacturer, ignoreCase = true)) model else "$manufacturer $model"
            return name.trim().replaceFirstChar { it.uppercase() }.take(100)
        }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DeviceIdentityModule {
    @Binds
    abstract fun bindDeviceIdentity(impl: AndroidDeviceIdentity): DeviceIdentity
}
