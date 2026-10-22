package id.sch.smanegeri1babatlmg.presensi.core.location

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority
import id.sch.smanegeri1babatlmg.presensi.core.ui.components.LightStatusBarIcons
import id.sch.smanegeri1babatlmg.presensi.core.ui.theme.AppTheme
import id.sch.smanegeri1babatlmg.presensi.core.ui.openAppSettings

/** Syarat lokasi untuk memakai aplikasi: izin lokasi presisi diberikan dan layanan lokasi HP menyala. */
enum class LocationStatus { NoPermission, Disabled, Ready }

fun Context.currentLocationStatus(): LocationStatus {
    val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    if (!fine) return LocationStatus.NoPermission
    val manager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
    return if (LocationManagerCompat.isLocationEnabled(manager)) LocationStatus.Ready else LocationStatus.Disabled
}

/**
 * Status lokasi yang selalu terbaru: diperbarui saat layanan lokasi dinyalakan/dimatikan
 * (termasuk lewat panel quick settings yang tidak menjeda aplikasi) dan saat aplikasi kembali aktif.
 */
@Composable
fun rememberLocationStatus(): MutableState<LocationStatus> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val status = remember { mutableStateOf(context.currentLocationStatus()) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) { status.value = context.currentLocationStatus() }
        }
        val filter = IntentFilter().apply {
            addAction(LocationManager.PROVIDERS_CHANGED_ACTION)
            addAction(LocationManager.MODE_CHANGED_ACTION)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) status.value = context.currentLocationStatus()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return status
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Layar penahan penuh: aplikasi tidak bisa dipakai sampai izin lokasi presisi diberikan dan lokasi HP aktif. */
@Composable
fun LocationGateScreen(status: LocationStatus, onStatusChanged: () -> Unit) {
    val context = LocalContext.current
    var permanentlyDenied by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result[Manifest.permission.ACCESS_FINE_LOCATION] != true) {
            permanentlyDenied = context.findActivity()?.let {
                !ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.ACCESS_FINE_LOCATION)
            } ?: false
        }
        onStatusChanged()
    }
    val enableLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { onStatusChanged() }

    fun requestPermission() {
        permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    fun enableLocation() {
        // Dialog satu ketuk dari Google Play Services; bila tidak tersedia, buka pengaturan lokasi sistem.
        val request = LocationSettingsRequest.Builder()
            .addLocationRequest(LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 10_000L).build())
            .setAlwaysShow(true)
            .build()
        LocationServices.getSettingsClient(context).checkLocationSettings(request)
            .addOnSuccessListener { onStatusChanged() }
            .addOnFailureListener { error ->
                val opened = (error as? ResolvableApiException)?.let {
                    runCatching { enableLauncher.launch(IntentSenderRequest.Builder(it.resolution).build()) }.isSuccess
                } ?: false
                if (!opened) runCatching { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
            }
    }

    // Minta izin otomatis sekali saat layar penahan pertama kali muncul.
    LaunchedEffect(Unit) { if (status == LocationStatus.NoPermission) requestPermission() }

    BackHandler { context.findActivity()?.finish() }
    LightStatusBarIcons()

    val noPermission = status == LocationStatus.NoPermission
    Box(
        Modifier
            .fillMaxSize()
            .background(AppTheme.decor.gradient)
            // Menelan sentuhan agar layar di belakangnya tidak bisa disentuh.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .systemBarsPadding()
            .padding(horizontal = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(Modifier.size(96.dp), shape = CircleShape, color = Color.White, shadowElevation = 12.dp) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (noPermission) Icons.Outlined.MyLocation else Icons.Outlined.LocationOff,
                        contentDescription = null,
                        tint = AppTheme.decor.gradientStart,
                        modifier = Modifier.size(44.dp)
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            Text(
                if (noPermission) "Izinkan Akses Lokasi" else "Aktifkan Lokasi",
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(10.dp))
            Text(
                when {
                    !noPermission -> "Lokasi (GPS) di HP Anda belum aktif. Nyalakan lokasi untuk melanjutkan ke aplikasi presensi."
                    permanentlyDenied -> "Izin lokasi ditolak. Buka pengaturan aplikasi, pilih Izin > Lokasi, lalu pilih \"Izinkan\" dengan lokasi akurat (presisi) aktif."
                    else -> "Aplikasi presensi membutuhkan izin lokasi akurat (presisi) untuk memastikan Anda berada di area presensi."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(32.dp))
            when {
                !noPermission -> GateButton("Aktifkan Lokasi", onClick = ::enableLocation, icon = Icons.Outlined.MyLocation)
                permanentlyDenied -> GateButton("Buka Pengaturan Aplikasi", onClick = { context.openAppSettings() }, icon = Icons.Outlined.Settings)
                else -> GateButton("Izinkan Lokasi", onClick = ::requestPermission, icon = Icons.Outlined.MyLocation)
            }
        }
    }
}

/** Tombol putih kapsul agar terbaca di atas latar gradien (dipakai juga layar Perbarui Aplikasi). */
@Composable
internal fun GateButton(text: String, onClick: () -> Unit, icon: ImageVector) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(56.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = AppTheme.decor.gradientStart)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}
