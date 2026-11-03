package id.sch.smanegeri1babatlmg.presensi.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.luminance
import id.sch.smanegeri1babatlmg.presensi.R
import id.sch.smanegeri1babatlmg.presensi.core.ui.theme.AppSpacing
import id.sch.smanegeri1babatlmg.presensi.core.ui.theme.AppSizes
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.sch.smanegeri1babatlmg.presensi.core.ui.theme.AppTheme

/** Nada status untuk banner, pill, dan ikon. Warnanya mengikuti tema terang/gelap. */
enum class StatusTone { Neutral, Brand, Info, Success, Warning, Error }

data class ToneColors(val content: Color, val container: Color)

@Composable
fun StatusTone.colors(): ToneColors {
    val status = AppTheme.status
    val c = AppTheme.colors
    return when (this) {
        StatusTone.Neutral -> ToneColors(c.ink2, c.surface2)
        StatusTone.Brand -> ToneColors(c.accent, c.accentSoft)
        StatusTone.Info -> ToneColors(status.info, status.infoSoft)
        StatusTone.Success -> ToneColors(status.success, status.successSoft)
        StatusTone.Warning -> ToneColors(status.warning, status.warningSoft)
        StatusTone.Error -> ToneColors(status.error, status.errorSoft)
    }
}

/** Kartu polos bergaris tipis tanpa bayangan (web: Card). */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(AppSpacing.lg),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = MaterialTheme.shapes.large
    val border = BorderStroke(1.dp, AppTheme.colors.line)
    val body: @Composable () -> Unit = { Column(Modifier.padding(contentPadding), content = content) }
    if (onClick != null) {
        Surface(onClick = onClick, modifier = modifier, shape = shape, color = AppTheme.colors.surface, border = border, content = body)
    } else {
        Surface(modifier = modifier, shape = shape, color = AppTheme.colors.surface, border = border, content = body)
    }
}

/**
 * Kepala halaman polos di atas latar aplikasi: menjaga jarak status bar, lalu judul besar dengan
 * subjudul/eyebrow opsional dan aksi di kanan (web: PageHeader).
 */
@Composable
fun AppHeader(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    subtitle: String? = null,
    titleLoading: Boolean = false,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            eyebrow?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
            }
            if (titleLoading) {
                SkeletonBlock(Modifier.padding(vertical = 4.dp).fillMaxWidth(0.6f).height(26.dp))
            } else {
                Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium, color = AppTheme.colors.ink)
            }
            subtitle?.let {
                Spacer(Modifier.height(2.dp))
                Text(it, style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.ink2)
            }
        }
        trailing?.let {
            Spacer(Modifier.width(12.dp))
            it()
        }
    }
}

/** Balok placeholder berdenyut untuk skeleton loading; warnanya ikut token (terang/gelap). */
@Composable
fun SkeletonBlock(modifier: Modifier = Modifier, shape: Shape = MaterialTheme.shapes.small) {
    val pulse by rememberInfiniteTransition(label = "skeleton").animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "skeletonAlpha"
    )
    Box(modifier.graphicsLayer { alpha = pulse }.background(AppTheme.colors.line, shape))
}

/** Kerangka satu kartu daftar (riwayat presensi/izin): blok tanggal, dua baris teks, dan pil status. */
@Composable
fun SkeletonListCard(modifier: Modifier = Modifier) {
    AppCard(modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SkeletonBlock(Modifier.size(width = 52.dp, height = 58.dp), MaterialTheme.shapes.small)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                SkeletonBlock(Modifier.fillMaxWidth(0.65f).height(16.dp))
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SkeletonBlock(Modifier.width(64.dp).height(12.dp))
                    Spacer(Modifier.width(14.dp))
                    SkeletonBlock(Modifier.width(64.dp).height(12.dp))
                    Spacer(Modifier.weight(1f))
                    SkeletonBlock(Modifier.width(56.dp).height(22.dp), RoundedCornerShape(50))
                }
            }
        }
    }
}

/**
 * Daftar kerangka pengganti spinner saat memuat. Saat ada kendala (gagal muat, server lambat), [notice]
 * (biasanya StatusBanner + tombol coba lagi) tampil di atas kerangka yang diredupkan, jadi tata letak tetap utuh.
 * Bisa di-scroll supaya tarik-ke-bawah di PullToRefreshBox tetap jalan.
 */
@Composable
fun SkeletonList(
    modifier: Modifier = Modifier,
    count: Int = 5,
    contentPadding: PaddingValues = PaddingValues(AppSpacing.md),
    notice: (@Composable () -> Unit)? = null
) {
    val loadingLabel = stringResource(R.string.ui_loading)
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        notice?.invoke()
        Column(
            Modifier.alpha(if (notice != null) 0.5f else 1f).semantics { contentDescription = loadingLabel },
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) { repeat(count) { SkeletonListCard() } }
    }
}

/** Judul bagian dalam halaman, dengan subjudul opsional dan aksi di kanan. */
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
                Text(it, style = MaterialTheme.typography.labelMedium, color = AppTheme.colors.ink2)
                Spacer(Modifier.height(2.dp))
            }
            Text(title, style = MaterialTheme.typography.headlineMedium, color = AppTheme.colors.ink)
        }
        trailing?.invoke()
    }
}

/** Warna kolom isian: latar kartu, garis tegas (≥ 3:1), hijau saat fokus (web: Input). */
@Composable
fun appFieldColors(): TextFieldColors {
    val c = AppTheme.colors
    return OutlinedTextFieldDefaults.colors(
        unfocusedContainerColor = c.surface,
        focusedContainerColor = c.surface,
        disabledContainerColor = c.surface2,
        unfocusedBorderColor = c.lineStrong,
        disabledBorderColor = c.line,
        focusedBorderColor = c.accent,
        unfocusedPlaceholderColor = c.ink3,
        focusedPlaceholderColor = c.ink3,
        unfocusedLeadingIconColor = c.ink2,
        focusedLeadingIconColor = c.ink2,
    )
}

/** Label bagian kecil. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, color: Color = AppTheme.colors.ink2) {
    Text(text, modifier = modifier, style = MaterialTheme.typography.labelMedium, color = color)
}

/** Tombol utama hijau solid (web: Button primary). [containerColor] mengganti warnanya (mis. merah untuk aksi berbahaya). */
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
    val c = AppTheme.colors
    val loadingLabel = stringResource(R.string.ui_loading)
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.fillMaxWidth().heightIn(min = AppSizes.buttonMinHeight),
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor ?: c.accent,
            contentColor = containerColor?.let(::contrastingContentColor) ?: c.accentInk,
            disabledContainerColor = c.surface2,
            disabledContentColor = c.ink2
        ),
        contentPadding = PaddingValues(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
        elevation = null
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(AppSizes.progress).semantics { stateDescription = loadingLabel }, strokeWidth = 2.dp, color = c.ink2)
            Spacer(Modifier.width(10.dp))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

/** Tombol sekunder bergaris netral (web: Button secondary). */
@Composable
fun AppSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val c = AppTheme.colors
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = AppSizes.buttonMinHeight),
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = c.surface,
            contentColor = c.ink,
            disabledContainerColor = c.surface,
            disabledContentColor = c.ink3
        ),
        contentPadding = PaddingValues(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
        border = BorderStroke(1.dp, if (enabled) c.lineStrong else c.line)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

/** Ikon dalam lingkaran berwarna lembut sesuai nada. */
@Composable
fun IconTile(icon: ImageVector, tone: StatusTone, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val colors = tone.colors()
    Surface(modifier.size(size), shape = androidx.compose.foundation.shape.CircleShape, color = colors.container) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = colors.content, modifier = Modifier.size(size * 0.5f))
        }
    }
}

/** Label status kecil: warna + (opsional) ikon + teks, tidak bergantung pada warna saja (web: StatusPill). */
@Composable
fun StatusPill(text: String, tone: StatusTone, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val colors = tone.colors()
    Surface(modifier, shape = MaterialTheme.shapes.extraSmall, color = colors.container) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = colors.content, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium, color = colors.content)
        }
    }
}

/** Kotak pesan bergaris tipis dengan latar lembut: ikon, judul, isi, dan aksi opsional. */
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
        border = BorderStroke(1.dp, colors.content.copy(alpha = 0.25f))
    ) {
        Column(Modifier.padding(AppSpacing.md)) {
            Row(verticalAlignment = Alignment.Top) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = colors.content, modifier = Modifier.padding(top = 1.dp).size(20.dp))
                    Spacer(Modifier.width(12.dp))
                }
                Column(Modifier.weight(1f)) {
                    title?.let {
                        Text(it, style = MaterialTheme.typography.titleSmall, color = AppTheme.colors.ink)
                        Spacer(Modifier.height(2.dp))
                    }
                    Text(message, style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.ink)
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
 * Ikut mati bila "Hapus animasi" aktif di pengaturan aksesibilitas HP.
 */
@Composable
fun AppearAnimation(index: Int = 0, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    var played by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val state = remember { MutableTransitionState(played).apply { targetState = true } }
    androidx.compose.runtime.LaunchedEffect(Unit) { played = true }
    AnimatedVisibility(
        visibleState = state,
        modifier = modifier,
        enter = fadeIn(tween(320, delayMillis = index * 60)) +
            slideInVertically(tween(320, delayMillis = index * 60)) { it / 12 }
    ) { content() }
}

/**
 * Ikon status bar terang selama layar ini tampil (layar yang selalu gelap, mis. kamera).
 * Memakai penghitung agar transisi antar dua layar gelap tidak saling mengembalikan pengaturan:
 * ikon kembali mengikuti tema hanya setelah layar gelap terakhir ditutup.
 */
@Composable
fun LightStatusBarIcons() {
    val view = androidx.compose.ui.platform.LocalView.current
    val darkTheme = isSystemInDarkTheme()
    androidx.compose.runtime.DisposableEffect(view, darkTheme) {
        val window = (view.context as? android.app.Activity)?.window ?: return@DisposableEffect onDispose { }
        val controller = androidx.core.view.WindowCompat.getInsetsController(window, view)
        LightStatusBarRequests.count++
        controller.isAppearanceLightStatusBars = false
        onDispose {
            LightStatusBarRequests.count--
            if (LightStatusBarRequests.count == 0) controller.isAppearanceLightStatusBars = !darkTheme
        }
    }
}

internal object LightStatusBarRequests {
    var count = 0
}

/** Choose the higher-contrast foreground for explicitly supplied button colors. */
private fun contrastingContentColor(background: Color): Color =
    if (background.luminance() > 0.179f) Color.Black else Color.White