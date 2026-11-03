package id.sch.smanegeri1babatlmg.presensi.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// Sudut sedang seperti web (rounded-md / lg / xl), sedikit dibesarkan untuk sentuhan jari.
val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),  // pill status (rounded-md)
    small = RoundedCornerShape(12.dp),       // input, chip, tombol
    medium = RoundedCornerShape(12.dp),     // banner, kartu kecil (rounded-lg)
    large = RoundedCornerShape(16.dp),      // kartu utama (rounded-xl)
    extraLarge = RoundedCornerShape(24.dp)  // sheet, dialog, header (rounded-2xl)
)
