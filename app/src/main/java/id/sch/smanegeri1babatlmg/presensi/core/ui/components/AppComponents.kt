package id.sch.smanegeri1babatlmg.presensi.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.sch.smanegeri1babatlmg.presensi.core.ui.theme.AppTheme
import id.sch.smanegeri1babatlmg.presensi.core.ui.theme.Neutral300
import id.sch.smanegeri1babatlmg.presensi.core.ui.theme.Neutral400

/** Nada status untuk banner, pill, dan ikon. Warnanya mengikuti tema terang/gelap. */
enum class StatusTone { Neutral, Brand, Info, Success, Warning, Error }

data class ToneColors(val content: Color, val container: Color)

@Composable
fun StatusTone.colors(): ToneColors {
    val status = AppTheme.status
    return when (this) {
        StatusTone.Neutral -> ToneColors(MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.surfaceVariant)
        StatusTone.Brand -> ToneColors(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
        StatusTone.Info -> ToneColors(status.info, status.infoSoft)
        StatusTone.Success -> ToneColors(status.success, status.successSoft)
        StatusTone.Warning -> ToneColors(status.warning, status.warningSoft)
        StatusTone.Error -> ToneColors(status.error, status.errorSoft)
    }
}

/** Bayangan netral tipis (web: shadow-soft / shadow-soft-lg). */
@Composable
fun Modifier.softShadow(shape: Shape, elevation: Dp = 4.dp): Modifier {
    val color = Color.Black.copy(alpha = 0.12f)
    return this.shadow(elevation, shape, clip = false, ambientColor = color, spotColor = color)
}

/** Bayangan hijau untuk tombol utama & ikon bergradien (web: shadow-dark). */
@Composable
fun Modifier.brandShadow(shape: Shape, elevation: Dp = 8.dp): Modifier {
    val color = AppTheme.decor.shadowColor
    return this.shadow(elevation, shape, clip = false, ambientColor = color, spotColor = color)
}

@Composable
private fun softBorder(): BorderStroke = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)

/** Kartu putih bergaris tipis dengan bayangan halus (web: .card-soft). */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = MaterialTheme.shapes.large
    val body: @Composable () -> Unit = { Column(Modifier.padding(contentPadding), content = content) }
    val cardModifier = modifier.softShadow(shape, 2.dp)
    if (onClick != null) {
        Surface(onClick = onClick, modifier = cardModifier, shape = shape, color = MaterialTheme.colorScheme.surface,
            border = softBorder(), content = body)
    } else {
        Surface(modifier = cardModifier, shape = shape, color = MaterialTheme.colorScheme.surface, border = softBorder(), content = body)
    }
}

/**
 * Blok header bergradien hijau sekolah dengan sudut bawah membulat (web: .page-hero / GuestLayout). Konten di dalamnya berwarna putih.
 * [extraBottom] memberi ruang agar kartu di bawahnya bisa "menumpuk" ke header.
 */
@Composable
fun GradientHeader(
    modifier: Modifier = Modifier,
    extraBottom: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)
    Box(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AppTheme.decor.gradient)
    ) {
        // Lingkaran samar sebagai dekorasi lembut. matchParentSize: dekorasi tidak ikut menentukan
        // tinggi header (tinggi mengikuti isi saja), kelebihannya terpotong oleh clip di atas.
        Box(Modifier.matchParentSize()) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 60.dp, y = (-40).dp)
                    .size(200.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f))
            )
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = (-50).dp, y = 50.dp)
                    .size(160.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.07f))
            )
        }
        // Bayangan tipis di belakang status bar: kontras ikon putih tetap terjaga, dan sebagian
        // ROM (mis. ColorOS) tidak lagi menganggap latarnya terang lalu memaksa ikon gelap.
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.22f), Color.Transparent)))
        )
        CompositionLocalProviderWhite {
            Column(
                Modifier
                    .statusBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 20.dp + extraBottom),
                content = content
            )
        }
    }
}

@Composable
private fun CompositionLocalProviderWhite(content: @Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(LocalContentColor provides Color.White, content = content)
}

/** Judul halaman, dengan subjudul opsional dan aksi di kanan. */
@Composable
fun ScreenTitle(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(2.dp))
            }
            Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        }
        trailing?.invoke()
    }
}

/** Kolom isian putih bergaris tipis, hijau saat fokus (web: .input-soft). */
@Composable
fun appFieldColors() = OutlinedTextFieldDefaults.colors(
    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
    unfocusedBorderColor = Neutral300,
    disabledBorderColor = MaterialTheme.colorScheme.outline,
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedPlaceholderColor = Neutral400,
    focusedPlaceholderColor = Neutral400
)

/** Label bagian kecil. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, modifier = modifier, style = MaterialTheme.typography.labelMedium, color = color)
}

/** Tombol utama bergradien hijau (web: .btn-brand). [containerColor] mengganti gradien dengan warna solid. */
@Composable
fun AppPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
    containerColor: Color? = null
) {
    val active = enabled && !loading
    val decor = AppTheme.decor
    val background = when {
        !active -> Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
        containerColor != null -> Modifier.background(containerColor)
        else -> Modifier.background(decor.horizontalGradient)
    }
    val contentColor = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
    Button(
        onClick = onClick,
        enabled = active,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .then(if (active) Modifier.brandShadow(MaterialTheme.shapes.small, 6.dp) else Modifier),
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            contentColor = contentColor,
            disabledContentColor = contentColor
        ),
        contentPadding = PaddingValues(0.dp),
        elevation = null
    ) {
        Row(
            Modifier.fillMaxSize().clip(MaterialTheme.shapes.small).then(background).padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (loading) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = contentColor)
                Spacer(Modifier.width(10.dp))
            } else if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Tombol sekunder bergaris hijau (web: .btn-soft). */
@Composable
fun AppSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(52.dp),
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            disabledContainerColor = MaterialTheme.colorScheme.surface,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        border = BorderStroke(1.dp, if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
        elevation = null
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/** Ikon dalam kotak bersudut berwarna lembut sesuai nada (web: ikon kartu KPI). */
@Composable
fun IconTile(icon: ImageVector, tone: StatusTone, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val colors = tone.colors()
    Surface(modifier.size(size), shape = RoundedCornerShape(size * 0.25f), color = colors.container) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = colors.content, modifier = Modifier.size(size * 0.5f))
        }
    }
}

/** Label status kecil (web: .pill). */
@Composable
fun StatusPill(text: String, tone: StatusTone, modifier: Modifier = Modifier) {
    val colors = tone.colors()
    Surface(
        modifier,
        shape = MaterialTheme.shapes.extraSmall,
        color = colors.container,
        border = BorderStroke(1.dp, colors.content.copy(alpha = 0.18f))
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.content
        )
    }
}

/** Kotak pesan lembut bergaris (web: bg-*-50 border-*-200): ikon, judul, isi, dan aksi opsional. */
@Composable
fun StatusBanner(
    message: String,
    tone: StatusTone,
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: ImageVector? = null,
    action: (@Composable () -> Unit)? = null
) {
    val colors = tone.colors()
    Surface(
        modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = colors.container,
        border = BorderStroke(1.dp, colors.content.copy(alpha = 0.2f))
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                if (icon != null) {
                    Surface(Modifier.size(36.dp), shape = MaterialTheme.shapes.small, color = colors.content.copy(alpha = 0.12f)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(icon, contentDescription = null, tint = colors.content, modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                }
                Column(Modifier.weight(1f).padding(top = if (icon != null) 2.dp else 0.dp)) {
                    title?.let {
                        Text(it, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(2.dp))
                    }
                    Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f))
                }
            }
            action?.let {
                Spacer(Modifier.height(14.dp))
                it()
            }
        }
    }
}

/**
 * Animasi masuk ringan (fade + geser naik), bertahap menurut [index]. Hanya diputar sekali:
 * statusnya disimpan (rememberSaveable), jadi kembali ke layar lewat tab tidak memutarnya lagi.
 */
@Composable
fun AppearAnimation(index: Int = 0, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    var played by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val state = remember { MutableTransitionState(played).apply { targetState = true } }
    androidx.compose.runtime.LaunchedEffect(Unit) { played = true }
    AnimatedVisibility(
        visibleState = state,
        modifier = modifier,
        enter = fadeIn(tween(420, delayMillis = index * 70)) +
            slideInVertically(tween(420, delayMillis = index * 70)) { it / 6 }
    ) { content() }
}

/**
 * Ikon status bar terang selama layar ini tampil (layar dengan latar gradien di belakang status bar).
 * Memakai penghitung agar transisi antar dua layar gradien (mis. splash → beranda) tidak saling
 * mengembalikan pengaturan: ikon kembali mengikuti tema hanya setelah layar gradien terakhir ditutup.
 */
@Composable
fun LightStatusBarIcons() {
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(view) {
        val window = (view.context as? android.app.Activity)?.window ?: return@DisposableEffect onDispose { }
        val controller = androidx.core.view.WindowCompat.getInsetsController(window, view)
        LightStatusBarRequests.count++
        controller.isAppearanceLightStatusBars = false
        onDispose {
            LightStatusBarRequests.count--
            if (LightStatusBarRequests.count == 0) controller.isAppearanceLightStatusBars = true
        }
    }
}

internal object LightStatusBarRequests {
    var count = 0
}
