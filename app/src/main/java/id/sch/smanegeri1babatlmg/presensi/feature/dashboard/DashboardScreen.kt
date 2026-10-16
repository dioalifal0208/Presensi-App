package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import kotlinx.coroutines.flow.collectLatest
import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.cos
import kotlin.math.ln

// PASTIKAN INI SESUAI DENGAN PACKAGE ANDA
import id.sch.smanegeri1babatlmg.presensi.R

@Composable
fun DashboardScreen(
    onLogoutSuccess: () -> Unit,
    onSessionExpired: (String) -> Unit = {},
    onNavigateToScanner: (isPulang: Boolean) -> Unit,
    faceDescriptor: FloatArray? = null,
    clearFaceDescriptor: () -> Unit = {},
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.onAppForeground()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            viewModel.onAppForeground()
        }
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(viewModel) {
        viewModel.logoutEvent.collectLatest { onLogoutSuccess() }
    }

    LaunchedEffect(viewModel) {
        viewModel.sessionExpiredEvent.collectLatest { message -> onSessionExpired(message) }
    }

    LaunchedEffect(faceDescriptor) {
        if (faceDescriptor != null && faceDescriptor.isNotEmpty()) {
            try {
                viewModel.submitAttendance(faceDescriptor)
            } finally {
                // Do not retain biometric data in navigation or Compose state.
                clearFaceDescriptor()
            }
        }
    }

    LaunchedEffect(viewModel.submitMessage) {
        viewModel.submitMessage?.let { pesan ->
            Toast.makeText(context, pesan, Toast.LENGTH_LONG).show()
        }
    }

    val isLocationReady = viewModel.isLocationReady
    val locationError = viewModel.locationErrorMessage
    val activeWorkcode = viewModel.workcode

    if (!isLocationReady && locationError != null) {
        ErrorLocationScreen(locationError) { viewModel.startAutomaticLocationTracking() }
        return
    }

    // 🌟 FULL SCREEN IMMERSIVE MAP DENGAN BOTTOM SHEET GAYA MODERN
    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        // --- 1. LAYER DASAR: PETA (FULL SCREEN) ---
        // Peta sekarang benar-benar membentang penuh tanpa padding apapun
        MapSectionFullScreen(
            userLat = viewModel.currentLat,
            userLon = viewModel.currentLon,
            workcodeLat = activeWorkcode?.latitude ?: -7.1121,
            workcodeLon = activeWorkcode?.longitude ?: 112.1643,
            radiusMeters = activeWorkcode?.radiusMeters?.toDouble() ?: 100.0
        )

        // --- 2. KARTU ATAS (Top Card) ---
        // Desain ala aplikasi navigasi (menggantung dari atas)
        FloatingHeaderCard(
            nama = viewModel.userName ?: "Memuat...",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(16.dp)
        )

        // --- 3. BOTTOM SHEET (Panel Bawah) ---
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .shadow(
                    elevation = 20.dp,
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                ),
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
                Spacer(modifier = Modifier.height(20.dp))

                WorkcodeContent(
                    isLoading = viewModel.isLoadingWorkcode,
                    error = viewModel.workcodeError,
                    workcode = activeWorkcode,
                    onRetry = { viewModel.loadWorkcode() }
                )

                Spacer(modifier = Modifier.height(20.dp))

                AnimatedVisibility(
                    visible = activeWorkcode != null && isLocationReady,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    if (viewModel.isSubmitting) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Merekam data...",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    } else if (activeWorkcode != null) {
                        AttendanceButtonSection(
                            kategoriWorkcode = activeWorkcode.kategori,
                            jamDatangMulai = activeWorkcode.jamDatangMulai,
                            jamDatangSelesai = activeWorkcode.jamDatangSelesai,
                            jamPulangMulai = activeWorkcode.jamPulangMulai,
                            jamPulangSelesai = activeWorkcode.jamPulangSelesai,
                            sudahAbsenDatang = viewModel.sudahAbsenDatang,
                            sudahAbsenPulang = viewModel.sudahAbsenPulang,
                            onDatangClick = { onNavigateToScanner(false) },
                            onPulangClick = { onNavigateToScanner(true) }
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------
// KOMPONEN UI UX
// ---------------------------------------------------------------------

@Composable
private fun FloatingHeaderCard(nama: String, modifier: Modifier = Modifier) {
    val tanggalSekarang = remember {
        LocalDate.now(ZONA_WIB).format(
            DateTimeFormatter.ofPattern("EEEE, dd MMM yyyy", Locale("id", "ID"))
        )
    }

    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(46.dp),
                shape = RoundedCornerShape(15.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(25.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = nama,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = tanggalSekarang,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun MapSectionFullScreen(userLat: Double?, userLon: Double?, workcodeLat: Double, workcodeLon: Double, radiusMeters: Double) {
    if (userLat != null && userLon != null) {
        val workcodeLocation = LatLng(workcodeLat, workcodeLon)
        val userLocation = LatLng(userLat, userLon)
        val cameraPositionState = rememberCameraPositionState()
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val mapWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
            val mapHeightPx = with(LocalDensity.current) { maxHeight.toPx() }
            val mapViewportPx = minOf(mapWidthPx, mapHeightPx)
            val targetZoom = remember(workcodeLat, radiusMeters, mapViewportPx) {
                attendanceMapZoom(workcodeLat, radiusMeters, mapViewportPx)
            }

            LaunchedEffect(workcodeLat, workcodeLon, targetZoom) {
                cameraPositionState.animate(
                    update = CameraUpdateFactory.newLatLngZoom(workcodeLocation, targetZoom),
                    durationMs = 1000
                )
            }

            GoogleMap(
                modifier = Modifier.fillMaxSize(),
                cameraPositionState = cameraPositionState,
                uiSettings = MapUiSettings(
                    zoomControlsEnabled = false,
                    mapToolbarEnabled = false,
                    scrollGesturesEnabled = false,
                    zoomGesturesEnabled = true,
                    tiltGesturesEnabled = false,
                    rotationGesturesEnabled = false
                )
            ) {
                Circle(
                    center = workcodeLocation,
                    radius = radiusMeters,
                    fillColor = Color(0x330000FF),
                    strokeColor = Color(0xFF0000FF),
                    strokeWidth = 2f
                )
                Marker(state = MarkerState(position = workcodeLocation), title = "Pusat Presensi")
                Marker(
                    state = MarkerState(position = userLocation),
                    title = "Lokasi Anda",
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_BLUE)
                )
            }
        }
    } else {
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFFE0E0E0)), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(modifier = Modifier.padding(bottom = 12.dp))
                Text("Menyiapkan Peta...", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
            }
        }
    }
}

private fun attendanceMapZoom(latitude: Double, radiusMeters: Double, mapViewportPx: Float): Float {
    val safeRadiusMeters = radiusMeters.coerceAtLeast(1.0)
    val safeViewportPx = mapViewportPx.coerceAtLeast(1f)
    val desiredCircleDiameterPx = safeViewportPx * 0.24
    val metersPerPixel = (safeRadiusMeters * 2) / desiredCircleDiameterPx
    val latitudeScale = cos(Math.toRadians(latitude)).coerceAtLeast(0.01)
    val zoom = ln(156543.03392 * latitudeScale / metersPerPixel) / ln(2.0)
    return zoom.toFloat().coerceIn(2f, 19f)
}

// Berubah dari WorkcodeCard (kotak bayangan) menjadi konten isi BottomSheet
@Composable
private fun WorkcodeContent(
    isLoading: Boolean,
    error: String?,
    workcode: WorkcodeDomainModel?,
    onRetry: () -> Unit
) {
    val digitalFont = FontFamily(Font(R.font.digital_font))

    Crossfade(
        targetState = Triple(isLoading, error, workcode),
        animationSpec = tween(300),
        label = "workcode_anim"
    ) { (loading, err, data) ->
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            when {
                loading -> CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    strokeWidth = 2.dp
                )

                err != null -> Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(onClick = onRetry) { Text("Muat Ulang") }
                }

                data != null -> {
                    val jamDatang = data.jamDatangDisplay
                        .replace("Jam datang:", "", ignoreCase = true)
                        .replace(".", ":")
                        .trim()
                    val jamPulang = data.jamPulangDisplay
                        .replace("Jam pulang:", "", ignoreCase = true)
                        .replace(".", ":")
                        .trim()

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.WorkOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .padding(8.dp)
                                        .size(18.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Workcode",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = data.namaWorkcode,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ScheduleTimeCard(
                                label = "Jam Datang",
                                time = jamDatang,
                                digitalFont = digitalFont,
                                modifier = Modifier.weight(1f)
                            )
                            ScheduleTimeCard(
                                label = "Jam Pulang",
                                time = jamPulang,
                                digitalFont = digitalFont,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                else -> Text(
                    text = "Belum ada jadwal aktif.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ScheduleTimeCard(
    label: String,
    time: String,
    digitalFont: FontFamily,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.AccessTime,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = time,
                fontFamily = digitalFont,
                fontSize = 19.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ErrorLocationScreen(error: String, onRetry: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = "📍", fontSize = 72.sp, modifier = Modifier.padding(bottom = 16.dp))
        Text(text = "Akses Lokasi Dibutuhkan", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = error, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
        Spacer(modifier = Modifier.height(32.dp))
        Button(onClick = onRetry, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text("Coba Lagi") }
    }
}

// ---------------------------------------------------------------------
// ENGINE LOGIKA ASLI ANDA
// ---------------------------------------------------------------------

@Composable
fun AttendanceButtonSection(kategoriWorkcode: String, jamDatangMulai: String?, jamDatangSelesai: String?, jamPulangMulai: String?, jamPulangSelesai: String?, sudahAbsenDatang: Boolean, sudahAbsenPulang: Boolean, onDatangClick: () -> Unit, onPulangClick: () -> Unit) {
    var waktuSekarang by remember { mutableStateOf(LocalTime.now(ZONA_WIB)) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(1000)
            waktuSekarang = LocalTime.now(ZONA_WIB)
        }
    }
    val isWaktuDatang = isWaktuAktif(jamDatangMulai, jamDatangSelesai, waktuSekarang)
    val isWaktuPulang = isWaktuAktif(jamPulangMulai, jamPulangSelesai, waktuSekarang)

    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        when (kategoriWorkcode.trim().lowercase(Locale.ROOT)) {
            "harian" -> {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) { // Jarak tombol lebih solid
                    if (isWaktuDatang && !sudahAbsenDatang) AttendanceButton("Datang", Color(0xFF16A34A), Modifier.weight(1f), onDatangClick)
                    if (isWaktuPulang && sudahAbsenDatang && !sudahAbsenPulang) AttendanceButton("Pulang", Color(0xFF2563EB), Modifier.weight(1f), onPulangClick)
                }
                if (!isWaktuDatang && !isWaktuPulang && !sudahAbsenDatang && !sudahAbsenPulang) {
                    Spacer(modifier = Modifier.height(12.dp)); StatusText("Belum masuk jam presensi.")
                }
                else if (sudahAbsenDatang && sudahAbsenPulang) {
                    Spacer(modifier = Modifier.height(12.dp)); StatusText("Anda sudah menyelesaikan presensi hari ini.")
                }
                else if (sudahAbsenDatang && !isWaktuPulang && !sudahAbsenPulang) {
                    Spacer(modifier = Modifier.height(12.dp)); StatusText("Menunggu jam pulang dibuka.")
                }
            }
            "kegiatan" -> {
                if (!sudahAbsenDatang) AttendanceButton("Hadir Kegiatan", Color(0xFF16A34A), Modifier.fillMaxWidth(), onDatangClick)
                else { Spacer(modifier = Modifier.height(12.dp)); StatusText("Anda sudah tercatat hadir pada kegiatan ini.") }
            }
            "24_jam" -> {
                if (!sudahAbsenDatang) AttendanceButton("Lapor Kehadiran Shift", Color(0xFF2563EB), Modifier.fillMaxWidth(), onDatangClick)
                else { Spacer(modifier = Modifier.height(12.dp)); StatusText("Anda sudah melaporkan kehadiran shift untuk hari ini.") }
            }
            else -> StatusText("Kategori Workcode tidak dikenali.")
        }
    }
}

@Composable
private fun AttendanceButton(text: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    // Tombol dihitamkan atau dibuat gaya solid tegas
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = color),
        shape = RoundedCornerShape(16.dp), // Lebih bulat, senada dengan panel bawah
        modifier = modifier.height(56.dp)
    ) {
        Text(text = text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
private fun StatusText(text: String) {
    Text(text = text, color = Color.Gray, fontSize = 13.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Medium)
}

private val ZONA_WIB: ZoneId = ZoneId.of("Asia/Jakarta")

fun isWaktuAktif(waktuMulai: String?, waktuSelesai: String?, sekarang: LocalTime = LocalTime.now(ZONA_WIB)): Boolean {
    if (waktuMulai.isNullOrBlank() || waktuSelesai.isNullOrBlank()) return false
    val mulai = parseWaktu(waktuMulai) ?: return false
    val selesai = parseWaktu(waktuSelesai) ?: return false
    return if (selesai.isBefore(mulai)) !sekarang.isBefore(mulai) || !sekarang.isAfter(selesai) else !sekarang.isBefore(mulai) && !sekarang.isAfter(selesai)
}

private fun parseWaktu(waktu: String): LocalTime? {
    return try { LocalTime.parse(waktu.trim()) } catch (_: DateTimeException) { null }
}
