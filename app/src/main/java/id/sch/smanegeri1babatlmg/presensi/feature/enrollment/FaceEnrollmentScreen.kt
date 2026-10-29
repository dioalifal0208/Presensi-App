package id.sch.smanegeri1babatlmg.presensi.feature.enrollment

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import id.sch.smanegeri1babatlmg.presensi.core.ui.components.*
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import id.sch.smanegeri1babatlmg.presensi.feature.attendance.*
import id.sch.smanegeri1babatlmg.presensi.feature.dashboard.FaceState

@Composable
fun FaceEnrollmentScreen(onBack: () -> Unit, onSessionExpired: (String) -> Unit,
    viewModel: FaceEnrollmentViewModel = hiltViewModel()) {
    var capturing by remember { mutableStateOf(false) }
    LaunchedEffect(viewModel) { viewModel.sessionExpired.collect { onSessionExpired(it) } }
    BackHandler(enabled = capturing) { capturing = false }
    if (capturing) {
        FaceRecognitionScreen(
            onBackClick = { capturing = false },
            mode = FaceCaptureMode.Enrollment(),
            onEnrollmentCaptured = { capture -> capturing = false; viewModel.submit(capture) }
        )
        return
    }

    val phase = viewModel.phase
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, enabled = !viewModel.submitting) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
            }
            Spacer(Modifier.width(4.dp))
            Text("Daftarkan wajah", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
        }

        Spacer(Modifier.height(16.dp))
        if (phase == EnrollmentPhase.Loading) StatusCardSkeleton() else StatusCard(phase, viewModel.face)

        viewModel.errorMessage?.takeIf { phase != EnrollmentPhase.Submitting }?.let {
            Spacer(Modifier.height(12.dp))
            StatusBanner(it, StatusTone.Error, icon = Icons.Outlined.ErrorOutline)
        }

        if (phase == EnrollmentPhase.Ready) {
            Spacer(Modifier.height(12.dp))
            TipsCard()
        }

        Spacer(Modifier.height(24.dp))
        when (phase) {
            EnrollmentPhase.Ready -> AppPrimaryButton("Mulai ambil wajah", onClick = {
                viewModel.onCaptureStarted(); capturing = true
            }, enabled = viewModel.canCapture, icon = Icons.Outlined.PhotoCamera)
            EnrollmentPhase.Loading -> SkeletonBlock(Modifier.fillMaxWidth().height(52.dp), MaterialTheme.shapes.medium)
            EnrollmentPhase.Submitting -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.dp)
            }
            EnrollmentPhase.Pending -> {
                AppPrimaryButton("Kembali ke beranda", onClick = onBack)
                Spacer(Modifier.height(8.dp))
                RefreshButton(viewModel)
            }
            EnrollmentPhase.Approved -> AppPrimaryButton("Kembali ke beranda untuk presensi", onClick = onBack)
            EnrollmentPhase.LoadFailed, EnrollmentPhase.Unavailable -> {
                AppPrimaryButton("Coba lagi", onClick = viewModel::refresh, enabled = !viewModel.busy)
                Spacer(Modifier.height(8.dp))
                AppSecondaryButton("Kembali ke beranda", onClick = onBack)
            }
            EnrollmentPhase.UpdateRequired -> AppPrimaryButton("Kembali ke beranda", onClick = onBack)
        }
    }
}

/** Kerangka kartu status selama status wajah diperiksa ke server. */
@Composable
private fun StatusCardSkeleton() {
    AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(24.dp)) {
        Column(
            Modifier.fillMaxWidth().semantics { contentDescription = "Memeriksa status wajah" },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SkeletonBlock(Modifier.size(64.dp), MaterialTheme.shapes.medium)
            Spacer(Modifier.height(16.dp))
            SkeletonBlock(Modifier.fillMaxWidth(0.6f).height(18.dp))
            Spacer(Modifier.height(10.dp))
            SkeletonBlock(Modifier.fillMaxWidth(0.85f).height(13.dp))
            Spacer(Modifier.height(6.dp))
            SkeletonBlock(Modifier.fillMaxWidth(0.7f).height(13.dp))
        }
    }
}

@Composable
private fun StatusCard(phase: EnrollmentPhase, face: FaceState?) {
    val (icon, tone, title, body) = when (phase) {
        EnrollmentPhase.Loading -> StatusContent(Icons.Outlined.Face, StatusTone.Neutral, "Memeriksa status wajah…",
            "Mohon tunggu sebentar.")
        EnrollmentPhase.Ready -> StatusContent(Icons.Outlined.Face, StatusTone.Brand, readyTitle(face), readyBody(face))
        EnrollmentPhase.Submitting -> StatusContent(Icons.Outlined.CloudUpload, StatusTone.Neutral, "Mengirim data wajah…",
            "Jangan tutup aplikasi sampai proses selesai.")
        EnrollmentPhase.Pending -> StatusContent(Icons.Outlined.HourglassTop, StatusTone.Warning, "Menunggu persetujuan admin",
            "Data wajah Anda sudah terkirim. Status di aplikasi berubah otomatis begitu admin menyetujui, tanpa perlu membuka ulang aplikasi.")
        EnrollmentPhase.Approved -> StatusContent(Icons.Outlined.CheckCircle, StatusTone.Success, "Wajah sudah disetujui",
            "Data wajah Anda aktif. Anda sudah bisa presensi wajah dari Beranda saat jadwal presensi dibuka.")
        EnrollmentPhase.Unavailable -> StatusContent(Icons.Outlined.Info, StatusTone.Warning, "Pendaftaran belum bisa dilakukan",
            face?.blockerMessage ?: "Status wajah Anda belum memungkinkan pendaftaran. Hubungi admin bila berlanjut.")
        EnrollmentPhase.UpdateRequired -> StatusContent(Icons.Outlined.SystemUpdate, StatusTone.Error, "Perbarui aplikasi",
            "Versi aplikasi ini belum sesuai dengan server. Perbarui aplikasi lalu daftarkan wajah lagi.")
        EnrollmentPhase.LoadFailed -> StatusContent(Icons.Outlined.CloudOff, StatusTone.Error, "Status wajah tidak dapat dimuat",
            "Periksa koneksi internet lalu coba lagi.")
    }

    AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(24.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            IconTile(icon, tone, size = 64.dp)
            Spacer(Modifier.height(16.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

private data class StatusContent(val icon: ImageVector, val tone: StatusTone, val title: String, val body: String)

private fun readyTitle(face: FaceState?) = when (face?.blockerStatus) {
    FaceState.STATUS_REJECTED -> "Daftarkan ulang wajah Anda"
    FaceState.STATUS_REENROLL -> "Perbarui data wajah Anda"
    else -> "Daftarkan wajah Anda"
}

private fun readyBody(face: FaceState?) = when (face?.blockerStatus) {
    FaceState.STATUS_REJECTED -> "Pendaftaran sebelumnya ditolak admin. Ambil ulang wajah Anda agar bisa presensi wajah."
    FaceState.STATUS_REENROLL -> "Data wajah lama Anda berasal dari versi aplikasi sebelumnya dan tidak lagi kompatibel. Ambil ulang wajah Anda."
    else -> "Wajah Anda dipakai untuk presensi di aplikasi dan di web. Aplikasi mengambil 5 sampel wajah, lalu admin menyetujuinya."
}

@Composable
private fun TipsCard() {
    AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Text("Agar berhasil", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(8.dp))
        Tip(Icons.Outlined.LightMode, "Cari tempat dengan cahaya cukup dan tidak membelakangi lampu.")
        Tip(Icons.Outlined.Face, "Lepas masker dan kacamata gelap, hadapkan wajah lurus ke kamera.")
        Tip(Icons.Outlined.PhotoCamera, "Tahan HP setinggi wajah dan diam sampai 5 sampel terkumpul.")
    }
}

@Composable
private fun Tip(icon: ImageVector, text: String) {
    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun RefreshButton(viewModel: FaceEnrollmentViewModel) {
    TextButton(onClick = viewModel::refresh, enabled = !viewModel.busy, modifier = Modifier.fillMaxWidth().height(48.dp)) {
        if (viewModel.refreshing) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
        }
        Text("Periksa status sekarang")
    }
}
