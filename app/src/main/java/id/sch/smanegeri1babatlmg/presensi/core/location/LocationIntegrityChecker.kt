package id.sch.smanegeri1babatlmg.presensi.core.location

import android.app.AppOpsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.LocationIntegrityDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Anti fake GPS: mengumpulkan sinyal integritas lokasi dari HP. Aplikasi TIDAK memutuskan sendiri;
 * sinyal dikirim ke server (POST attendance/precheck dan attendance) yang menolak dan mencatatnya.
 */
interface LocationIntegrityChecker {
    /** @param locationIsMock flag mock dari titik lokasi yang dipakai untuk presensi. */
    suspend fun collect(locationIsMock: Boolean): LocationIntegrityDto
}

/** Dipakai di unit test: tidak ada indikasi apa pun. */
object CleanLocationIntegrityChecker : LocationIntegrityChecker {
    override suspend fun collect(locationIsMock: Boolean) = LocationIntegrityDto(isMock = locationIsMock)
}

@Singleton
class AndroidLocationIntegrityChecker @Inject constructor(
    @ApplicationContext private val context: Context
) : LocationIntegrityChecker {

    override suspend fun collect(locationIsMock: Boolean): LocationIntegrityDto = withContext(Dispatchers.IO) {
        val installedFakeApps = KNOWN_FAKE_GPS_APPS.filterKeys(::isInstalled)
        LocationIntegrityDto(
            isMock = locationIsMock,
            mockAppActive = installedFakeApps.keys.any(::isMockLocationApp),
            fakeApps = installedFakeApps.values.distinct(),
            rooted = isRooted(),
            hooking = hasHookingFramework(),
            developerOptions = developerOptionsEnabled(),
            deviceModel = deviceModel()
        )
    }

    private fun isInstalled(packageName: String): Boolean = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(packageName, 0)
        }
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    /** Aplikasi yang dipilih di Opsi Pengembang > "Pilih aplikasi lokasi palsu" punya izin AppOps mock_location. */
    private fun isMockLocationApp(packageName: String): Boolean = try {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val uid = context.packageManager.getApplicationInfo(packageName, 0).uid
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_MOCK_LOCATION, uid, packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_MOCK_LOCATION, uid, packageName)
        }
        mode == AppOpsManager.MODE_ALLOWED
    } catch (_: Exception) {
        false
    }

    private fun isRooted(): Boolean {
        val suFound = SU_PATHS.any { File(it).exists() }
        val rootApp = ROOT_APPS.any(::isInstalled)
        val testKeys = Build.TAGS?.contains("test-keys") == true
        return suFound || rootApp || testKeys
    }

    private fun hasHookingFramework(): Boolean {
        if (HOOKING_APPS.any(::isInstalled)) return true
        // Xposed/LSPosed menyuntikkan kelasnya ke proses aplikasi yang di-hook.
        val xposedLoaded = runCatching {
            Class.forName("de.robv.android.xposed.XposedBridge", false, ClassLoader.getSystemClassLoader())
        }.isSuccess
        if (xposedLoaded) return true
        val stackHooked = Throwable().stackTrace.any { it.className.contains("de.robv.android.xposed") }
        if (stackHooked) return true
        return runCatching {
            File("/proc/${Process.myPid()}/maps").useLines { lines ->
                lines.any { line -> HOOKING_LIBRARY_MARKERS.any { line.contains(it, ignoreCase = true) } }
            }
        }.getOrDefault(false)
    }

    private fun deviceModel(): String {
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        val name = if (model.startsWith(manufacturer, ignoreCase = true)) model else "$manufacturer $model"
        return name.trim().replaceFirstChar { it.uppercase() }.take(100)
    }

    private fun developerOptionsEnabled(): Boolean =
        Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1

    companion object {
        /**
         * Aplikasi fake GPS populer (paket → nama tampil). Daftar yang sama dideklarasikan di
         * <queries> AndroidManifest agar terlihat di Android 11+. Perbarui keduanya bersamaan.
         */
        val KNOWN_FAKE_GPS_APPS: Map<String, String> = linkedMapOf(
            "com.lexa.fakegps" to "Fake GPS Location",
            "com.incorporateapps.fakegps.fre" to "Fake GPS (Incorporate Apps)",
            "com.incorporateapps.fakegps_route" to "Fake GPS Route",
            "com.blogspot.newapphorizons.fakegps" to "Fake GPS Location (Hola)",
            "com.theappninjas.fakegpsjoystick" to "Fake GPS Joystick",
            "com.theappninjas.gpsjoystick" to "GPS JoyStick",
            "com.fakegps.mock" to "Fake GPS Mock",
            "com.rosteam.gpsemulator" to "GPS Emulator",
            "com.gsmartstudio.fakegps" to "Fake GPS (GSmart)",
            "com.mock.location.changer" to "Mock Location Changer",
            "com.lkr.fakelocation" to "Fake Location",
            "com.just4funtools.fakegpslocationprofessional" to "Fake GPS Location Professional",
            "com.usefullapps.fakegpslocationpro" to "Fake GPS Location Pro",
            "com.divi.fakeGPS" to "Fake GPS (Divi)",
            "com.evezzon.fakegps" to "Fake GPS (Evezzon)",
            "com.hopefactory2021.fakegpslocation" to "Fake GPS Location (Hope)",
            "ru.gavrikov.mocklocations" to "Mock Locations",
            "com.pe.fakegps" to "Fake GPS",
            "com.marlon.floating.fake.location" to "Floating Fake Location",
            "com.dvr.fakegps" to "Fake GPS (DVR)",
            "fake.gps.location" to "Fake GPS Location (Free)",
            "com.locationchanger" to "Location Changer",
            "com.fakelocation.go" to "Fake Location Go",
            "com.tim.apps.mockgps" to "Mock GPS",
            "org.hola.gpslocation" to "Hola Fake GPS",
            "com.xposedfakegps" to "Fake GPS (Xposed)",
            "com.excean.gspace" to "GSpace",
            "com.lexa.fakegpsdonate" to "Fake GPS Location Donate"
        )

        private val ROOT_APPS = listOf(
            "com.topjohnwu.magisk",
            "io.github.huskydg.magisk",
            "io.github.vvb2060.magisk",
            "me.weishu.kernelsu",
            "eu.chainfire.supersu",
            "com.koushikdutta.superuser",
            "com.noshufou.android.su",
            "com.kingroot.kinguser"
        )

        private val HOOKING_APPS = listOf(
            "de.robv.android.xposed.installer",
            "org.lsposed.manager",
            "io.github.lsposed.manager",
            "org.meowcat.edxposed.manager",
            "com.solohsu.android.edxp.manager",
            "top.canyie.dreamland.manager"
        )

        private val HOOKING_LIBRARY_MARKERS = listOf("XposedBridge", "lspd", "liblspd", "edxp", "libriru", "zygisk", "frida")

        private val SU_PATHS = listOf(
            "/system/bin/su", "/system/xbin/su", "/sbin/su", "/system/sbin/su",
            "/vendor/bin/su", "/su/bin/su", "/data/local/xbin/su", "/data/local/bin/su",
            "/system/app/Superuser.apk", "/data/adb/magisk", "/data/adb/ksu"
        )
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class LocationIntegrityModule {
    @Binds
    abstract fun bindLocationIntegrityChecker(impl: AndroidLocationIntegrityChecker): LocationIntegrityChecker
}
