package id.sch.smanegeri1babatlmg.presensi.core.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = JatimBluePrimary,
    onPrimary = JatimBlueOnPrimary,
    primaryContainer = JatimBluePrimaryContainer,
    onPrimaryContainer = JatimBlueOnPrimaryContainer,
    
    secondary = JatimGreenSecondary,
    onSecondary = JatimGreenOnSecondary,
    secondaryContainer = JatimGreenSecondaryContainer,
    onSecondaryContainer = JatimGreenOnSecondaryContainer,
    
    tertiary = JatimYellowTertiary,
    onTertiary = JatimYellowOnTertiary,
    tertiaryContainer = JatimYellowTertiaryContainer,
    onTertiaryContainer = JatimYellowOnTertiaryContainer,
    
    error = JatimRedError,
    onError = JatimRedOnError,
    errorContainer = JatimRedErrorContainer,
    onErrorContainer = JatimRedOnErrorContainer,
    
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark
)

private val LightColorScheme = lightColorScheme(
    primary = JatimBluePrimary,
    onPrimary = JatimBlueOnPrimary,
    primaryContainer = JatimBluePrimaryContainer,
    onPrimaryContainer = JatimBlueOnPrimaryContainer,
    
    secondary = JatimGreenSecondary,
    onSecondary = JatimGreenOnSecondary,
    secondaryContainer = JatimGreenSecondaryContainer,
    onSecondaryContainer = JatimGreenOnSecondaryContainer,
    
    tertiary = JatimYellowTertiary,
    onTertiary = JatimYellowOnTertiary,
    tertiaryContainer = JatimYellowTertiaryContainer,
    onTertiaryContainer = JatimYellowOnTertiaryContainer,
    
    error = JatimRedError,
    onError = JatimRedOnError,
    errorContainer = JatimRedErrorContainer,
    onErrorContainer = JatimRedOnErrorContainer,
    
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight
)

@Composable
fun Presensi_smaba_mobileTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color is available on Android 12+
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
