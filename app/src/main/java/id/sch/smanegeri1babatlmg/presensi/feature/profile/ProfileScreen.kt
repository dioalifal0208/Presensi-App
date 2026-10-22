package id.sch.smanegeri1babatlmg.presensi.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.SubcomposeAsyncImage
import id.sch.smanegeri1babatlmg.presensi.core.ui.components.*
import id.sch.smanegeri1babatlmg.presensi.core.ui.theme.AppTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    name: String,
    photoUrl: String?,
    username: String?,
    email: String?,
    participantId: String?,
    faceStatus: String?,
    hasPendingPhotoRequest: Boolean,
    photoRequestStatus: String? = null,
    isLoading: Boolean,
    isSubmittingPhoto: Boolean,
    isLoggingOut: Boolean,
    imageLoader: ImageLoader,
    isFeedbackSuccess: Boolean,
    errorMessage: String?,
    onPhotoSelected: (PhotoUpload) -> Unit,
    onLogout: () -> Unit,
    canEnrollFace: Boolean = false,
    onEnrollFace: () -> Unit = {},
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {}
) {
    var showingCamera by remember { mutableStateOf(false) }
    var confirmingLogout by remember { mutableStateOf(false) }
    if (showingCamera) {
        ProfilePhotoCameraScreen(
            onCancel = { showingCamera = false },
            onCaptured = { photo ->
                showingCamera = false
                onPhotoSelected(photo)
            }
        )
        return
    }

    LightStatusBarIcons()

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
    ) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            GradientHeader {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(4.dp))
                    ProfilePhoto(name, photoUrl, imageLoader)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        name,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    participantId?.takeIf(String::isNotBlank)?.let {
                        Text("NIP $it", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
                    }
                    Spacer(Modifier.height(10.dp))
                    FaceStatusBadge(faceStatus, hasPendingPhotoRequest)
                }
            }

            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (canEnrollFace) {
                    StatusBanner(
                        message = "Daftarkan wajah Anda agar bisa melakukan presensi wajah dari aplikasi.",
                        tone = StatusTone.Info,
                        title = "Wajah belum siap dipakai",
                        icon = Icons.Outlined.Face,
                        action = {
                            AppPrimaryButton("Daftarkan Wajah", onClick = onEnrollFace, enabled = !isLoading && !isSubmittingPhoto)
                        }
                    )
                }

                when {
                    hasPendingPhotoRequest -> StatusBanner(
                        "Foto baru Anda sedang ditinjau admin. Foto lama tetap dipakai sampai disetujui.",
                        StatusTone.Warning, title = "Pengajuan foto menunggu persetujuan", icon = Icons.Outlined.HourglassTop
                    )
                    photoRequestStatus == "rejected" -> StatusBanner(
                        "Pengajuan foto terakhir ditolak admin. Anda bisa mengajukan foto lain.",
                        StatusTone.Error, title = "Pengajuan foto ditolak", icon = Icons.Outlined.ErrorOutline
                    )
                }

                AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
                    // Username peserta biasanya sama dengan NIP: tampilkan sekali saja.
                    val showUsername = !username.isNullOrBlank() && username != participantId
                    if (showUsername) {
                        ProfileInfoRow(Icons.Outlined.Person, "Username", username.orEmpty())
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    }
                    if (!participantId.isNullOrBlank()) {
                        ProfileInfoRow(Icons.Outlined.Badge, "NIP", participantId)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    }
                    ProfileInfoRow(Icons.Outlined.Email, "Email", email?.takeIf(String::isNotBlank) ?: "Belum diisi")
                }

                errorMessage?.takeIf(String::isNotBlank)?.let {
                    StatusBanner(
                        it,
                        if (isFeedbackSuccess) StatusTone.Success else StatusTone.Error,
                        icon = if (isFeedbackSuccess) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline
                    )
                }

                Spacer(Modifier.height(4.dp))
                AppSecondaryButton(
                    text = when {
                        isSubmittingPhoto -> "Mengirim pengajuan…"
                        hasPendingPhotoRequest -> "Menunggu Persetujuan Admin"
                        else -> "Ubah Foto"
                    },
                    onClick = { showingCamera = true },
                    enabled = !isLoading && !isSubmittingPhoto && !hasPendingPhotoRequest,
                    icon = Icons.Outlined.CameraAlt
                )
                LogoutButton(isLoggingOut = isLoggingOut, onClick = { confirmingLogout = true })
            }
        }
    }

    if (confirmingLogout) {
        AlertDialog(
            onDismissRequest = { confirmingLogout = false },
            icon = { Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null) },
            title = { Text("Keluar dari aplikasi?") },
            text = { Text("Anda perlu masuk kembali untuk melakukan presensi.") },
            confirmButton = {
                TextButton(onClick = { confirmingLogout = false; onLogout() }) {
                    Text("Keluar", color = AppTheme.status.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmingLogout = false }) { Text("Batal") } },
            shape = MaterialTheme.shapes.extraLarge
        )
    }
}

@Composable
private fun ProfilePhoto(name: String, photoUrl: String?, imageLoader: ImageLoader) {
    val initials = name.split(' ').filter(String::isNotBlank).take(2).joinToString("") { it.first().uppercase() }.ifBlank { "?" }
    val initialsContent: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(initials, fontSize = 36.sp, style = MaterialTheme.typography.headlineMedium, color = Color.White)
        }
    }
    Surface(
        modifier = Modifier.size(104.dp),
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.18f),
        border = BorderStroke(3.dp, Color.White),
        shadowElevation = 8.dp
    ) {
        if (photoUrl.isNullOrBlank()) {
            initialsContent()
        } else {
            SubcomposeAsyncImage(
                model = photoUrl,
                imageLoader = imageLoader,
                contentDescription = "Foto profil $name",
                modifier = Modifier.fillMaxSize().clip(CircleShape),
                contentScale = ContentScale.Crop,
                loading = { initialsContent() },
                error = { initialsContent() }
            )
        }
    }
}

@Composable
private fun FaceStatusBadge(faceStatus: String?, pendingPhoto: Boolean) {
    val (icon, text) = when {
        faceStatus == "approved" -> Icons.Outlined.VerifiedUser to "Wajah terverifikasi"
        faceStatus == "pending" -> Icons.Outlined.HourglassTop to "Wajah menunggu persetujuan"
        faceStatus == "rejected" -> Icons.Outlined.ErrorOutline to "Pendaftaran wajah ditolak"
        pendingPhoto -> Icons.Outlined.HourglassTop to "Foto menunggu persetujuan"
        else -> Icons.Outlined.Face to "Wajah belum terdaftar"
    }
    Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.18f)) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(text, style = MaterialTheme.typography.labelMedium, color = Color.White)
        }
    }
}

@Composable
private fun ProfileInfoRow(icon: ImageVector, label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        IconTile(icon, StatusTone.Brand, size = 38.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun LogoutButton(isLoggingOut: Boolean, onClick: () -> Unit) {
    val error = AppTheme.status.error
    Button(
        onClick = onClick,
        enabled = !isLoggingOut,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.buttonColors(containerColor = AppTheme.status.errorSoft, contentColor = error),
        border = BorderStroke(1.dp, error.copy(alpha = 0.3f)),
        elevation = null
    ) {
        if (isLoggingOut) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = error)
            Spacer(Modifier.width(10.dp))
            Text("Keluar…", style = MaterialTheme.typography.labelLarge)
        } else {
            Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Keluar", style = MaterialTheme.typography.labelLarge)
        }
    }
}
