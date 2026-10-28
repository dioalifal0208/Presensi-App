package id.sch.smanegeri1babatlmg.presensi.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Token warna, sama persis dengan web (resources/css/tokens.css). Satu warna satu arti:
 * hijau SMABA = aksi utama & status hadir. Kontras teks ≥ 4.5:1 di terang dan gelap.
 */
@Immutable
data class AppColors(
    val app: Color,          // latar halaman
    val surface: Color,      // kartu
    val surface2: Color,     // isian lembut, hover
    val ink: Color,          // teks utama
    val ink2: Color,         // teks sekunder
    val ink3: Color,         // keterangan, placeholder
    val line: Color,         // garis pemisah
    val lineStrong: Color,   // border kontrol (≥ 3:1)
    val accent: Color,       // aksi utama
    val accentInk: Color,    // teks di atas accent
    val accentSoft: Color,
    val hadir: Color, val hadirSoft: Color,
    val telat: Color, val telatSoft: Color,
    val izin: Color, val izinSoft: Color,
    val alpha: Color, val alphaSoft: Color,
)

val LightAppColors = AppColors(
    app = Color(0xFFF6F7F5),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFEEF0ED),
    ink = Color(0xFF1B1F1C),
    ink2 = Color(0xFF4B544E),
    ink3 = Color(0xFF69716B),
    line = Color(0xFFDFE3DF),
    lineStrong = Color(0xFF808982),
    accent = Color(0xFF26742E),
    accentInk = Color(0xFFFFFFFF),
    accentSoft = Color(0xFFE7F3E8),
    hadir = Color(0xFF26742E), hadirSoft = Color(0xFFE7F3E8),
    telat = Color(0xFFA8530B), telatSoft = Color(0xFFFBEFE2),
    izin = Color(0xFF1F5FBF), izinSoft = Color(0xFFE8EEFA),
    alpha = Color(0xFFB42318), alphaSoft = Color(0xFFFBEAEA),
)

val DarkAppColors = AppColors(
    app = Color(0xFF121513),
    surface = Color(0xFF1B201C),
    surface2 = Color(0xFF252B26),
    ink = Color(0xFFE9ECE9),
    ink2 = Color(0xFFA3ACA5),
    ink3 = Color(0xFF8A938C),
    line = Color(0xFF323A34),
    lineStrong = Color(0xFF707972),
    accent = Color(0xFF5CC466),
    accentInk = Color(0xFF0B2B10),
    accentSoft = Color(0xFF1D3320),
    hadir = Color(0xFF5CC466), hadirSoft = Color(0xFF1D3320),
    telat = Color(0xFFF0A04B), telatSoft = Color(0xFF3A2A17),
    izin = Color(0xFF7CB0FF), izinSoft = Color(0xFF1A2A45),
    alpha = Color(0xFFF97066), alphaSoft = Color(0xFF3D1D1B),
)

/*
 * Warna tetap untuk lapisan di atas video kamera & peta (selalu gelap/terang, tidak ikut tema).
 */
val OverlaySuccess = Color(0xFF5CC466)
val OverlayWarning = Color(0xFFF0A04B)
val OverlayError = Color(0xFFF97066)
val OverlayScrim = Color(0xFF121513)
val MapAccent = Color(0xFF26742E)
