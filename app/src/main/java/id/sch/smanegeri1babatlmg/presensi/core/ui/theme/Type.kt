package id.sch.smanegeri1babatlmg.presensi.core.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import id.sch.smanegeri1babatlmg.presensi.R

// Inter, sama dengan web (SIL OFL 1.1, lisensi di assets/licenses). Satu file variable font untuk semua bobot.
@OptIn(ExperimentalTextApi::class)
private fun inter(weight: FontWeight) = Font(
    R.font.inter,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
)

val Inter = FontFamily(
    inter(FontWeight.Normal),
    inter(FontWeight.Medium),
    inter(FontWeight.SemiBold),
    inter(FontWeight.Bold),
    inter(FontWeight.ExtraBold)
)

private fun style(weight: FontWeight, size: Int, lineHeight: Int, letterSpacing: Double = 0.0) = TextStyle(
    fontFamily = Inter,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = letterSpacing.sp
)

// Tenang seperti web: judul tebal sedang dan rapat, isi lega, label kecil sedikit renggang.
val AppTypography = Typography(
    displaySmall = style(FontWeight.Bold, 32, 38, -0.6),
    headlineLarge = style(FontWeight.Bold, 28, 34, -0.5),
    headlineMedium = style(FontWeight.Bold, 24, 30, -0.4),
    headlineSmall = style(FontWeight.SemiBold, 20, 26, -0.3),
    titleLarge = style(FontWeight.SemiBold, 18, 24, -0.2),
    titleMedium = style(FontWeight.SemiBold, 16, 22),
    titleSmall = style(FontWeight.SemiBold, 14, 20),
    bodyLarge = style(FontWeight.Normal, 16, 24),
    bodyMedium = style(FontWeight.Normal, 14, 21),
    bodySmall = style(FontWeight.Normal, 12, 17),
    labelLarge = style(FontWeight.SemiBold, 15, 20, -0.1),
    labelMedium = style(FontWeight.Medium, 13, 18, 0.1),
    labelSmall = style(FontWeight.SemiBold, 11, 14, 0.6)
)
