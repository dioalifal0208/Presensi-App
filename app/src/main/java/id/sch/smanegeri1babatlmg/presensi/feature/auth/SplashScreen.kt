package id.sch.smanegeri1babatlmg.presensi.feature.auth

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import id.sch.smanegeri1babatlmg.presensi.R
import id.sch.smanegeri1babatlmg.presensi.core.ui.components.LightStatusBarIcons
import id.sch.smanegeri1babatlmg.presensi.core.ui.theme.AppTheme
import kotlinx.coroutines.launch

@Composable
fun SplashScreen() {
    val scale = remember { Animatable(0.8f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(key1 = true) {
        launch { scale.animateTo(1f, animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing)) }
        launch { alpha.animateTo(1f, animationSpec = tween(durationMillis = 700)) }
    }

    LightStatusBarIcons()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.decor.gradient),
        contentAlignment = Alignment.Center
    ) {
        // Lingkaran samar sebagai dekorasi lembut.
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = 90.dp, y = (-60).dp)
                .size(280.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
        )
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .offset(x = (-80).dp, y = 80.dp)
                .size(240.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.06f))
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.alpha(alpha.value)
        ) {
            Surface(
                modifier = Modifier.size(132.dp).scale(scale.value),
                shape = CircleShape,
                color = Color.White,
                shadowElevation = 12.dp
            ) {
                Image(
                    painter = painterResource(id = R.drawable.logo_smaba),
                    contentDescription = "Logo SMA Negeri 1 Babat",
                    modifier = Modifier.padding(14.dp)
                )
            }

            Spacer(modifier = Modifier.height(28.dp))
            Text("Presensi SMABA", style = MaterialTheme.typography.headlineMedium, color = Color.White)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "SMA Negeri 1 Babat",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.8f)
            )
        }

        CircularProgressIndicator(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 48.dp)
                .size(22.dp)
                .alpha(alpha.value),
            color = Color.White,
            strokeWidth = 2.dp
        )
    }
}
