package id.sch.smanegeri1babatlmg.presensi.core.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// Hanya tema terang, sama dengan web (web tidak punya mode gelap).
private val LightColorScheme = lightColorScheme(
    primary = Smaba600,
    onPrimary = Color.White,
    primaryContainer = Smaba50,
    onPrimaryContainer = Smaba700,
    secondary = Smaba500,
    onSecondary = Color.White,
    secondaryContainer = Smaba100,
    onSecondaryContainer = Smaba800,
    tertiary = StatusWarning,
    onTertiary = Color.White,
    tertiaryContainer = StatusWarningSoft,
    onTertiaryContainer = StatusWarning,
    error = StatusError,
    onError = Color.White,
    errorContainer = StatusErrorSoft,
    onErrorContainer = StatusError,
    background = Canvas,
    onBackground = Neutral900,
    surface = Color.White,
    onSurface = Neutral800,
    surfaceVariant = Neutral100,
    onSurfaceVariant = Neutral500,
    surfaceContainer = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainerHigh = Neutral100,
    surfaceContainerHighest = Neutral200,
    surfaceContainerLowest = Color.White,
    surfaceBright = Color.White,
    surfaceDim = Neutral200,
    surfaceTint = Color.White,
    outline = Neutral200,
    outlineVariant = Neutral200,
    inverseSurface = Neutral800,
    inverseOnSurface = Color.White,
    inversePrimary = Smaba400,
    scrim = Neutral900
)

/** Warna status (berhasil/menunggu/gagal/info). */
@Immutable
data class AppStatusColors(
    val success: Color,
    val successSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val error: Color,
    val errorSoft: Color,
    val info: Color,
    val infoSoft: Color
)

/** Gradien hijau sekolah dan bayangan lembut, sama dengan `bg-brand-gradient` / `shadow-dark` di web. */
@Immutable
data class AppDecor(
    val gradientStart: Color,
    val gradientEnd: Color,
    val shadowColor: Color,
    val isDark: Boolean
) {
    /** Gradien atas → bawah (web: linear-gradient(195deg, #4db855, #2f9338)) untuk header & ikon. */
    val gradient: Brush get() = Brush.verticalGradient(listOf(gradientStart, gradientEnd))
    /** Gradien kiri → kanan (web: brand-gradient-x) untuk tombol. */
    val horizontalGradient: Brush get() = Brush.horizontalGradient(listOf(gradientEnd, gradientStart))
}

private val LightStatusColors = AppStatusColors(
    success = StatusSuccess, successSoft = StatusSuccessSoft,
    warning = StatusWarning, warningSoft = StatusWarningSoft,
    error = StatusError, errorSoft = StatusErrorSoft,
    info = StatusInfo, infoSoft = StatusInfoSoft
)

private val LightDecor = AppDecor(Smaba500, Smaba600, Smaba600.copy(alpha = 0.35f), isDark = false)

val LocalAppStatusColors = staticCompositionLocalOf { LightStatusColors }
val LocalAppDecor = staticCompositionLocalOf { LightDecor }

object AppTheme {
    val status: AppStatusColors
        @Composable get() = LocalAppStatusColors.current
    val decor: AppDecor
        @Composable get() = LocalAppDecor.current
}

@Composable
fun Presensi_smaba_mobileTheme(content: @Composable () -> Unit) {
    val colorScheme = LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = Color.Transparent.toArgb()
            window.navigationBarColor = colorScheme.surface.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = id.sch.smanegeri1babatlmg.presensi.core.ui.components.LightStatusBarRequests.count == 0
                isAppearanceLightNavigationBars = true
            }
        }
    }

    CompositionLocalProvider(
        LocalAppStatusColors provides LightStatusColors,
        LocalAppDecor provides LightDecor
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
