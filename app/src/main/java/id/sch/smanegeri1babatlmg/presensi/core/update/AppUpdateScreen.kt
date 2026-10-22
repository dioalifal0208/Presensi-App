package id.sch.smanegeri1babatlmg.presensi.core.update

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import id.sch.smanegeri1babatlmg.presensi.BuildConfig
import id.sch.smanegeri1babatlmg.presensi.core.location.GateButton
import id.sch.smanegeri1babatlmg.presensi.core.ui.components.LightStatusBarIcons
import id.sch.smanegeri1babatlmg.presensi.core.ui.theme.AppTheme

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Layar penahan penuh: versi aplikasi ini sudah tidak diterima server dan harus diperbarui. */
@Composable
fun AppUpdateScreen(requirement: AppUpdateRequirement) {
    val context = LocalContext.current

    BackHandler { context.findActivity()?.finish() }
    LightStatusBarIcons()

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
                    Icon(Icons.Outlined.SystemUpdate, contentDescription = null, tint = AppTheme.decor.gradientStart, modifier = Modifier.size(44.dp))
                }
            }
            Spacer(Modifier.height(24.dp))
            Text("Perbarui Aplikasi", style = MaterialTheme.typography.headlineSmall, color = Color.White, textAlign = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            Text(
                requirement.message,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(32.dp))
            if (requirement.updateUrl != null) {
                GateButton("Unduh Versi Terbaru", icon = Icons.Outlined.Download, onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(requirement.updateUrl))) }
                })
            } else {
                Text(
                    "Hubungi admin untuk mendapatkan versi terbaru.",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "Versi terpasang: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.7f)
            )
        }
    }
}
