package id.sch.smanegeri1babatlmg.presensi.feature.enrollment

import id.sch.smanegeri1babatlmg.presensi.core.ui.theme.Smaba600
import id.sch.smanegeri1babatlmg.presensi.core.ui.theme.StatusError
import id.sch.smanegeri1babatlmg.presensi.core.ui.theme.StatusSuccess
import id.sch.smanegeri1babatlmg.presensi.core.ui.theme.StatusWarning
import androidx.activity.compose.BackHandler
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

private val ColorPending = StatusWarning
private val ColorApproved = StatusSuccess
private val ColorError = StatusError
private val ColorAction = Smaba600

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
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, enabled = !viewModel.submitting) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
            }
            Spacer(Modifier.width(4.dp))
            Text("Pendaftaran Wajah", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(24.dp))
        StatusCard(phase, viewModel.face)

        viewModel.errorMessage?.takeIf { phase != EnrollmentPhase.Submitting }?.let {
            Spacer(Modifier.height(12.dp))
            ErrorCard(it)
        }

        if (phase == EnrollmentPhase.Ready) {
            Spacer(Modifier.height(16.dp))
            TipsCard()
        }

        Spacer(Modifier.height(24.dp))
        when (phase) {
            EnrollmentPhase.Ready -> PrimaryButton("Mulai Pengambilan Wajah", ColorAction, enabled = viewModel.canCapture) {
                viewModel.onCaptureStarted(); capturing = true
            }
            EnrollmentPhase.Submitting, EnrollmentPhase.Loading -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            EnrollmentPhase.Pending -> {
                PrimaryButton("Kembali ke Beranda", ColorAction, onClick = onBack)
                Spacer(Modifier.height(8.dp))
                RefreshButton(viewModel)
            }
            EnrollmentPhase.Approved -> PrimaryButton("Kembali ke Beranda untuk Presensi", ColorApproved, onClick = onBack)
            EnrollmentPhase.LoadFailed, EnrollmentPhase.Unavailable -> {
                PrimaryButton("Coba Lagi", ColorAction, enabled = !viewModel.busy, onClick = viewModel::refresh)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(8.dp)) {
                    Text("Kembali ke Beranda")
                }
            }
            EnrollmentPhase.UpdateRequired -> PrimaryButton("Kembali ke Beranda", ColorAction, onClick = onBack)
        }
    }
}

@Composable
private fun StatusCard(phase: EnrollmentPhase, face: FaceState?) {
    val (icon, color, title, body) = when (phase) {
        EnrollmentPhase.Loading -> StatusContent(Icons.Outlined.Face, ColorAction, "Memeriksa status wajah…",
            "Mohon tunggu sebentar.")
        EnrollmentPhase.Ready -> StatusContent(Icons.Outlined.Face, ColorAction, readyTitle(face), readyBody(face))
        EnrollmentPhase.Submitting -> StatusContent(Icons.Outlined.CloudUpload, ColorAction, "Mengirim data wajah…",
            "Jangan tutup aplikasi sampai proses selesai.")
        EnrollmentPhase.Pending -> StatusContent(Icons.Outlined.HourglassTop, ColorPending, "Menunggu persetujuan admin",
            "Data wajah Anda sudah terkirim. Status di aplikasi akan berubah otomatis begitu admin menyetujui, tanpa perlu membuka ulang aplikasi.")
        EnrollmentPhase.Approved -> StatusContent(Icons.Outlined.CheckCircle, ColorApproved, "Wajah sudah disetujui",
            "Data wajah Anda aktif. Anda sudah bisa melakukan presensi wajah dari Beranda saat jadwal presensi dibuka.")
        EnrollmentPhase.Unavailable -> StatusContent(Icons.Outlined.Info, ColorPending, "Pendaftaran belum bisa dilakukan",
            face?.blockerMessage ?: "Status wajah Anda belum memungkinkan pendaftaran. Hubungi admin bila berlanjut.")
        EnrollmentPhase.UpdateRequired -> StatusContent(Icons.Outlined.SystemUpdate, ColorError, "Perbarui aplikasi",
            "Versi aplikasi ini belum sesuai dengan server. Perbarui aplikasi lalu daftarkan wajah lagi.")
        EnrollmentPhase.LoadFailed -> StatusContent(Icons.Outlined.CloudOff, ColorError, "Status wajah tidak dapat dimuat",
            "Periksa koneksi internet lalu coba lagi.")
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        shadowElevation = 8.dp
    ) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(Modifier.size(72.dp), shape = RoundedCornerShape(12.dp), color = color.copy(alpha = 0.16f)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(38.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center)
        }
    }
}

private data class StatusContent(val icon: ImageVector, val color: Color, val title: String, val body: String)

private fun readyTitle(face: FaceState?) = when (face?.blockerStatus) {
    FaceState.STATUS_REJECTED -> "Daftarkan ulang wajah Anda"
    FaceState.STATUS_REENROLL -> "Perbarui data wajah Anda"
    else -> "Daftarkan wajah Anda"
}

private fun readyBody(face: FaceState?) = when (face?.blockerStatus) {
    FaceState.STATUS_REJECTED -> "Pendaftaran sebelumnya ditolak admin. Ambil ulang wajah Anda agar bisa presensi wajah."
    FaceState.STATUS_REENROLL -> "Data wajah lama Anda berasal dari versi aplikasi sebelumnya dan tidak lagi kompatibel. Ambil ulang wajah Anda."
    else -> "Wajah Anda dipakai untuk presensi di aplikasi dan di web. Aplikasi akan mengambil 5 sampel wajah, lalu admin menyetujuinya."
}

@Composable
private fun TipsCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("Agar berhasil", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(10.dp))
            Tip(Icons.Outlined.LightMode, "Cari tempat dengan cahaya cukup dan tidak membelakangi lampu.")
            Tip(Icons.Outlined.Face, "Lepas masker dan kacamata gelap, hadapkan wajah lurus ke kamera.")
            Tip(Icons.Outlined.PhotoCamera, "Tahan HP setinggi wajah dan diam sampai 5 sampel terkumpul.")
        }
    }
}

@Composable
private fun Tip(icon: ImageVector, text: String) {
    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ErrorCard(message: String) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(8.dp), color = ColorError.copy(alpha = 0.14f)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = ColorError, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun PrimaryButton(text: String, color: Color, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = color),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth().height(56.dp)
    ) {
        Text(text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
private fun RefreshButton(viewModel: FaceEnrollmentViewModel) {
    TextButton(onClick = viewModel::refresh, enabled = !viewModel.busy, modifier = Modifier.fillMaxWidth()) {
        if (viewModel.refreshing) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
        }
        Text("Periksa Status Sekarang")
    }
}
