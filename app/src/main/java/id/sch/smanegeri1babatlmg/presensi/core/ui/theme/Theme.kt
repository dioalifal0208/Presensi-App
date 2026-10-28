package id.sch.smanegeri1babatlmg.presensi.core.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import id.sch.smanegeri1babatlmg.presensi.core.ui.components.LightStatusBarRequests

/** Material ColorScheme dipetakan dari token, agar komponen Material bawaan ikut sistem warna yang sama. */
private fun AppColors.toScheme(dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent,
        onPrimary = accentInk,
        primaryContainer = accentSoft,
        onPrimaryContainer = accent,
        inversePrimary = accent,
        secondary = accent,
        onSecondary = accentInk,
        secondaryContainer = accentSoft,
        onSecondaryContainer = accent,
        tertiary = izin,
        onTertiary = surface,
        tertiaryContainer = izinSoft,
        onTertiaryContainer = izin,
        background = app,
        onBackground = ink,
        surface = surface,
        onSurface = ink,
        surfaceVariant = surface2,
        onSurfaceVariant = ink2,
        surfaceTint = Color.Transparent,
        inverseSurface = ink,
        inverseOnSurface = app,
        error = alpha,
        onError = surface,
        errorContainer = alphaSoft,
        onErrorContainer = alpha,
        outline = lineStrong,
        outlineVariant = line,
        scrim = Color.Black,
        surfaceBright = surface,
        surfaceDim = app,
        surfaceContainerLowest = surface,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = surface2,
        surfaceContainerHighest = surface2,
    )
}

/** Warna status (hadir/terlambat/izin/alpha) dengan latar lembutnya. */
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

private fun AppColors.toStatus() = AppStatusColors(
    success = hadir, successSoft = hadirSoft,
    warning = telat, warningSoft = telatSoft,
    error = alpha, errorSoft = alphaSoft,
    info = izin, infoSoft = izinSoft
)

val LocalAppColors = staticCompositionLocalOf { LightAppColors }
val LocalAppStatusColors = staticCompositionLocalOf { LightAppColors.toStatus() }

object AppTheme {
    val colors: AppColors
        @Composable get() = LocalAppColors.current
    val status: AppStatusColors
        @Composable get() = LocalAppStatusColors.current
}

/** Tema aplikasi: terang atau gelap mengikuti pengaturan HP (tanpa pengaturan tema sendiri). */
@Composable
fun Presensi_smaba_mobileTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (darkTheme) DarkAppColors else LightAppColors
    val colorScheme = colors.toScheme(darkTheme)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = Color.Transparent.toArgb()
            window.navigationBarColor = colors.surface.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                // Layar yang selalu gelap (kamera) meminta ikon terang lewat LightStatusBarIcons().
                isAppearanceLightStatusBars = !darkTheme && LightStatusBarRequests.count == 0
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalAppColors provides colors,
        LocalAppStatusColors provides colors.toStatus()
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
