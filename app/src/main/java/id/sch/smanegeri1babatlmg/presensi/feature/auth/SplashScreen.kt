package id.sch.smanegeri1babatlmg.presensi.feature.auth

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import id.sch.smanegeri1babatlmg.presensi.core.ui.components.SchoolLogo
import id.sch.smanegeri1babatlmg.presensi.core.ui.theme.AppTheme

/** Layar pembuka singkat: logo, nama aplikasi, dan indikator memuat di atas latar aplikasi. */
@Composable
fun SplashScreen() {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) { alpha.animateTo(1f, animationSpec = tween(durationMillis = 400)) }

    Box(
        modifier = Modifier.fillMaxSize().background(AppTheme.colors.app),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.alpha(alpha.value)) {
            SchoolLogo(size = 96.dp)
            Spacer(Modifier.height(20.dp))
            Text("Presensi SMABA", style = MaterialTheme.typography.headlineMedium, color = AppTheme.colors.ink)
            Spacer(Modifier.height(4.dp))
            Text("SMA Negeri 1 Babat", style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.ink2)
        }

        CircularProgressIndicator(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 48.dp)
                .size(22.dp)
                .alpha(alpha.value),
            color = AppTheme.colors.accent,
            strokeWidth = 2.dp
        )
    }
}
