package id.sch.smanegeri1babatlmg.presensi.core.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

fun Context.openAppSettings() {
    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
}

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

@Composable
fun LocationPermissionDialog(onGranted: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var denied by remember { mutableStateOf(false) }
    var permanent by remember { mutableStateOf(false) }
    val permissions = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result[Manifest.permission.ACCESS_FINE_LOCATION] == true) onGranted()
        else {
            denied = true
            permanent = context.activity()?.let {
                !ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.ACCESS_FINE_LOCATION)
            } ?: false
        }
    }
    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) onGranted()
        else launcher.launch(permissions)
    }
    if (denied) AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Izin Lokasi Presisi") },
        text = { Text("Lokasi presisi diperlukan saat presensi. Aktifkan GPS dan izinkan lokasi presisi aplikasi.") },
        confirmButton = {
            TextButton(onClick = {
                if (permanent) { context.openAppSettings(); onDismiss() } else launcher.launch(permissions)
            }) { Text(if (permanent) "Buka App Settings" else "Izinkan Lokasi") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
