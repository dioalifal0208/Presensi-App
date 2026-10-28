package id.sch.smanegeri1babatlmg.presensi.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import id.sch.smanegeri1babatlmg.presensi.core.ui.theme.AppTheme
import androidx.compose.ui.unit.dp
import id.sch.smanegeri1babatlmg.presensi.R

/** Bingkai dan ruang tepi konsisten tanpa memotong lambang sekolah. */
@Composable
fun SchoolLogo(modifier: Modifier = Modifier, size: Dp = 52.dp) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(size * 0.26f),
        color = Color.White,
        border = BorderStroke(1.dp, AppTheme.colors.line)
    ) {
        Image(
            painter = painterResource(R.drawable.logo_smaba),
            contentDescription = "Logo SMA Negeri 1 Babat",
            contentScale = ContentScale.Fit,
            modifier = Modifier.padding(size * 0.14f)
        )
    }
}
