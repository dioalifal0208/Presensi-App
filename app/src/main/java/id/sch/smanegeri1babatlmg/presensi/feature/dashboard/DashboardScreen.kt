package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

import android.Manifest
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil.compose.SubcomposeAsyncImage
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.sch.smanegeri1babatlmg.presensi.feature.sync.rememberWebSync
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import id.sch.smanegeri1babatlmg.presensi.core.ui.LocationPermissionDialog
import id.sch.smanegeri1babatlmg.presensi.core.location.LocationStatus
import id.sch.smanegeri1babatlmg.presensi.core.location.rememberLocationStatus
import id.sch.smanegeri1babatlmg.presensi.core.ui.components.*
import id.sch.smanegeri1babatlmg.presensi.core.ui.theme.AppTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onLogoutSuccess: () -> Unit,
    onSessionExpired: (String) -> Unit = {},
    onVerifyFace: () -> Unit = {},
    onEnrollFace: () -> Unit = {},
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current

    val snackbarHostState = remember { SnackbarHostState() }
    var requestingLocation by remember { mutableStateOf(false) }
    if (requestingLocation) LocationPermissionDialog(
        onGranted = {
            requestingLocation = false
            viewModel.startAutomaticLocationTracking()
            viewModel.prepareAttendance()
        },
        onDismiss = { requestingLocation = false }
    )
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    // Ambil ulang lokasi begitu lokasi HP baru dinyalakan/diizinkan, tanpa menunggu aplikasi dibuka ulang.
    val locationStatus by rememberLocationStatus()
    var lastLocationStatus by remember { mutableStateOf(locationStatus) }
    LaunchedEffect(locationStatus) {
        if (locationStatus == LocationStatus.Ready && lastLocationStatus != LocationStatus.Ready) viewModel.startAutomaticLocationTracking()
        lastLocationStatus = locationStatus
    }
    LaunchedEffect(viewModel) { viewModel.attendanceVerificationEvent.collect { onVerifyFace() } }
    LaunchedEffect(viewModel) { viewModel.enrollmentEvent.collect { onEnrollFace() } }

    LaunchedEffect(lifecycleOwner, viewModel) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.onAppForeground()
            val hasLocationPermission =
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (hasLocationPermission) viewModel.startAutomaticLocationTracking()
            snapshotFlow { viewModel.snapshot }.collectLatest {
                while (true) {
                    delay(viewModel.nextPollDelayMillis)
                    viewModel.loadWorkcode(isSilentRefresh = true, forceRefresh = true)
                }
            }
        }
    }

    LaunchedEffect(viewModel) { viewModel.logoutEvent.collectLatest { onLogoutSuccess() } }
    LaunchedEffect(viewModel) { viewModel.sessionExpiredEvent.collectLatest { message -> onSessionExpired(message) } }
    LaunchedEffect(viewModel.submitMessage) {
        viewModel.submitMessage?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.dismissSubmitMessage()
        }
    }

    val workcode = viewModel.workcode

    LightStatusBarIcons()

    // Satu layar tanpa scroll: header ringkas, kartu presensi menumpuk ke header,
    // lalu peta mengisi sisa ruang (disembunyikan bila ruangnya terlalu sempit).
    val density = LocalDensity.current
    var headerHeight by remember { mutableStateOf(0.dp) }

    val webSync = rememberWebSync()
    // Tarik ke bawah: muat ulang status presensi dan minta halaman admin web ikut memuat ulang.
    PullToRefreshBox(
        isRefreshing = viewModel.isPullRefreshing,
        onRefresh = { webSync(); viewModel.pullToRefresh() },
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // Tinggi dikunci = layar: isi tidak bisa di-scroll (peta tetap mengisi sisa ruang),
            // tetapi gestur tarik ke bawah tetap diteruskan ke PullToRefreshBox.
            Box(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).height(maxHeight)) {
                GradientHeader(
                    modifier = Modifier.onSizeChanged { headerHeight = with(density) { it.height.toDp() } },
                    extraBottom = HEADER_OVERLAP
                ) {
                    GreetingHeader(viewModel.userName, viewModel.userPhotoUrl)
                }

                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(top = (headerHeight - HEADER_OVERLAP).coerceAtLeast(0.dp))
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 12.dp)
                ) {
                    AppearAnimation(0) {
                        when {
                            viewModel.isLoadingWorkcode && workcode == null -> LoadingCard()
                            viewModel.workcodeError != null && workcode == null -> AppCard(Modifier.fillMaxWidth()) {
                                StatusBanner(
                                    message = viewModel.workcodeError.orEmpty(),
                                    tone = StatusTone.Error,
                                    title = "Jadwal tidak dapat dimuat",
                                    icon = Icons.Outlined.CloudOff,
                                    action = { AppSecondaryButton("Muat Ulang", onClick = { viewModel.loadWorkcode(forceRefresh = true) }) }
                                )
                            }
                            workcode == null -> EmptyScheduleCard(viewModel.attendanceMessage)
                            else -> AttendanceCard(
                                viewModel = viewModel,
                                workcode = workcode,
                                onStartVerification = { requestingLocation = true }
                            )
                        }
                    }

                    AppearAnimation(1) { Column { StatusBanners(viewModel, onEnrollFace) } }

                    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                        if (workcode?.latitude != null && workcode.longitude != null && maxHeight >= MIN_MAP_CARD_HEIGHT) {
                            AppearAnimation(2, Modifier.fillMaxSize().padding(top = 12.dp)) {
                                AttendanceMapCard(
                                    AttendanceArea(
                                        latitude = workcode.latitude,
                                        longitude = workcode.longitude,
                                        radiusMeters = (workcode.radiusMeters ?: 100).toDouble(),
                                        userLatitude = viewModel.currentLat,
                                        userLongitude = viewModel.currentLon
                                    ),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)
        )
    }
}

/** Foto profil (bila sudah disetujui admin) atau inisial nama. */
@Composable
private fun ProfileAvatar(name: String?, photoUrl: String?) {
    val initialsContent: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(initials(name), style = MaterialTheme.typography.titleSmall, color = Color.White)
        }
    }
    Surface(
        modifier = Modifier.size(48.dp),
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.18f),
        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.85f))
    ) {
        if (photoUrl == null) {
            initialsContent()
        } else {
            SubcomposeAsyncImage(
                model = photoUrl,
                contentDescription = "Foto profil",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
                loading = { initialsContent() },
                error = { initialsContent() }
            )
        }
    }
}

/** Kartu presensi menumpuk ke header gradien sejauh ini. */
private val HEADER_OVERLAP = 40.dp

/** Di bawah tinggi ini peta tidak berguna, jadi kartunya disembunyikan (layar kecil/banyak banner). */
private val MIN_MAP_CARD_HEIGHT = 132.dp

@Composable
private fun GreetingHeader(name: String?, photoUrl: String?) {
    val today = remember {
        LocalDate.now(ZONA_WIB).format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale("id", "ID")))
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        SchoolLogo(size = 48.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "${greeting()} \u00b7 $today",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                name?.let(::displayName) ?: "Memuat\u2026",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(12.dp))
        ProfileAvatar(name, photoUrl)
    }
}

@Composable
private fun AttendanceCard(
    viewModel: DashboardViewModel,
    workcode: WorkcodeDomainModel,
    onStartVerification: () -> Unit
) {
    val action = viewModel.attendanceAction
    val completed = viewModel.sudahAbsenPulang || (viewModel.sudahAbsenDatang && workcode.kategori != "harian")
    val isDaily = workcode.kategori == "harian"

    AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SectionLabel("Presensi hari ini")
                Spacer(Modifier.height(2.dp))
                Text(workcode.namaWorkcode, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(12.dp))
            when {
                completed -> StatusPill("Selesai", StatusTone.Success)
                action != AttendanceAction.NONE -> StatusPill("Dibuka", StatusTone.Info)
                else -> StatusPill("Ditutup", StatusTone.Neutral)
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            TimeSlot("Datang", Icons.AutoMirrored.Outlined.Login, StatusTone.Success,
                cleanSchedule(workcode.jamDatangDisplay, "Jam datang:"), viewModel.waktuHadir, Modifier.weight(1f))
            if (isDaily) {
                VerticalDivider(Modifier.padding(horizontal = 14.dp), color = MaterialTheme.colorScheme.outline)
                TimeSlot("Pulang", Icons.AutoMirrored.Outlined.Logout, StatusTone.Warning,
                    cleanSchedule(workcode.jamPulangDisplay, "Jam pulang:"), viewModel.waktuPulang, Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(16.dp))
        AnimatedContent(
            targetState = Triple(viewModel.isSubmitting, action, completed),
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "attendance_action"
        ) { (submitting, currentAction, done) ->
            when {
                submitting -> AppPrimaryButton("Merekam presensi…", onClick = {}, loading = true)
                currentAction != AttendanceAction.NONE -> Column {
                    AppPrimaryButton(
                        text = if (viewModel.isPreparingAttendance) "Memeriksa lokasi…"
                        else viewModel.snapshot?.dashboard?.attendanceActionLabel?.takeIf(String::isNotBlank)
                            ?: currentAction.label.orEmpty(),
                        onClick = onStartVerification,
                        enabled = viewModel.isFaceAttendanceAvailable,
                        loading = viewModel.isPreparingAttendance
                    )
                    if (!viewModel.isFaceAttendanceAvailable) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Tombol aktif setelah status wajah siap.",
                            modifier = Modifier.fillMaxWidth(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                else -> ClosedNotice(
                    message = viewModel.attendanceMessage ?: if (done) "Presensi hari ini sudah lengkap." else "Belum ada jadwal presensi yang dibuka.",
                    done = done
                )
            }
        }
    }
}

@Composable
private fun TimeSlot(
    label: String,
    icon: ImageVector,
    tone: StatusTone,
    schedule: String,
    recorded: String?,
    modifier: Modifier = Modifier
) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, tone, size = 36.dp)
            Spacer(Modifier.width(8.dp))
            SectionLabel(label)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            schedule.ifBlank { "—" },
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(6.dp))
        if (recorded != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = AppTheme.status.success, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("Tercatat ${attendanceDisplayTime(recorded)}", style = MaterialTheme.typography.bodySmall, color = AppTheme.status.success)
            }
        } else {
            Text("Belum tercatat", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ClosedNotice(message: String, done: Boolean) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (done) Icons.Outlined.TaskAlt else Icons.Outlined.Schedule,
                contentDescription = null,
                tint = if (done) AppTheme.status.success else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Pesan kondisi khusus di bawah kartu presensi (wajah, lokasi, kunci, update, kirim ulang). */
@Composable
private fun StatusBanners(viewModel: DashboardViewModel, onEnrollFace: () -> Unit) {
    val face = viewModel.face
    val banners = buildList<@Composable () -> Unit> {
        // Anti fake GPS: paling atas, karena presensi tidak mungkin dilakukan sampai penyebabnya dihilangkan.
        viewModel.locationBlockedMessage?.let { message ->
            add {
                StatusBanner(
                    message,
                    StatusTone.Error,
                    title = "Presensi diblokir",
                    icon = Icons.Outlined.GpsOff,
                    action = {
                        AppSecondaryButton(
                            "Periksa Ulang",
                            onClick = viewModel::prepareAttendance,
                            enabled = !viewModel.isPreparingAttendance
                        )
                    }
                )
            }
        }
        when {
            viewModel.updateRequired -> add {
                StatusBanner("Versi aplikasi ini sudah tidak didukung. Perbarui aplikasi untuk melanjutkan presensi.",
                    StatusTone.Error, title = "Perbarui aplikasi", icon = Icons.Outlined.SystemUpdate)
            }
            viewModel.remainingWaitSeconds > 0 -> add {
                StatusBanner("Coba lagi dalam ${viewModel.remainingWaitSeconds} detik.", StatusTone.Warning,
                    title = "Presensi wajah dijeda", icon = Icons.Outlined.Timer)
            }
            face?.isPending == true -> add {
                StatusBanner("Data wajah Anda sedang ditinjau admin. Tombol presensi aktif otomatis setelah disetujui.",
                    StatusTone.Warning, title = "Menunggu persetujuan wajah", icon = Icons.Outlined.HourglassTop)
            }
            face?.needsEnrollment == true -> add {
                StatusBanner(
                    face.blockerMessage ?: "Daftarkan wajah Anda untuk mulai presensi.",
                    StatusTone.Info,
                    title = if (face.status == "none") "Wajah belum terdaftar" else "Perlu daftar ulang wajah",
                    icon = Icons.Outlined.Face,
                    action = { AppPrimaryButton(if (face.status == "none") "Daftarkan Wajah" else "Daftarkan Ulang Wajah", onClick = onEnrollFace) }
                )
            }
        }
        viewModel.locationErrorMessage?.let { message ->
            add { StatusBanner(message, StatusTone.Error, title = "Lokasi belum tersedia", icon = Icons.Outlined.LocationOff) }
        }
        if (viewModel.canRetry) add {
            StatusBanner(
                "Permintaan presensi terakhir belum sampai ke server.",
                StatusTone.Error,
                title = "Gagal mengirim",
                icon = Icons.Outlined.CloudOff,
                action = {
                    Column {
                        AppPrimaryButton(
                            "Kirim Ulang",
                            onClick = viewModel::retryAttendance,
                            enabled = !viewModel.isSubmitting && viewModel.remainingWaitSeconds == 0
                        )
                        TextButton(onClick = viewModel::discardRetry, modifier = Modifier.fillMaxWidth()) { Text("Batalkan") }
                    }
                }
            )
        }
    }
    banners.forEach { banner ->
        Spacer(Modifier.height(12.dp))
        banner()
    }
}

@Composable
private fun LoadingCard() {
    AppCard(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(Modifier.size(26.dp), strokeWidth = 2.dp)
        }
    }
}

@Composable
private fun EmptyScheduleCard(message: String?) {
    AppCard(Modifier.fillMaxWidth()) {
        IconTile(Icons.Outlined.EventBusy, StatusTone.Neutral)
        Spacer(Modifier.height(14.dp))
        Text("Tidak ada jadwal aktif", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            message ?: "Belum ada workcode yang dibuka untuk Anda saat ini.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun greeting(now: LocalTime = LocalTime.now(ZONA_WIB)): String = when (now.hour) {
    in 4..10 -> "Selamat pagi"
    in 11..14 -> "Selamat siang"
    in 15..17 -> "Selamat sore"
    else -> "Selamat malam"
}

/** "TAHEERA NOVARINA" → "Taheera Novarina"; nama campuran huruf dibiarkan apa adanya. */
private fun displayName(name: String): String {
    val trimmed = name.trim().trimEnd('.')
    if (trimmed != trimmed.uppercase()) return trimmed
    return trimmed.lowercase(Locale("id", "ID")).split(' ').joinToString(" ") { word ->
        word.replaceFirstChar { it.titlecase(Locale("id", "ID")) }
    }
}

private fun initials(name: String?): String =
    name?.split(' ')?.filter { it.isNotBlank() }?.take(2)?.joinToString("") { it.first().uppercase() }?.ifBlank { null } ?: "?"

private fun cleanSchedule(display: String, prefix: String): String =
    display.replace(prefix, "", ignoreCase = true).replace(".", ":").replace("-", "–").trim()

internal fun attendanceDisplayTime(value: String): String = runCatching {
    java.time.OffsetDateTime.parse(value)
        .atZoneSameInstant(ZONA_WIB)
        .format(DateTimeFormatter.ofPattern("HH:mm"))
}.getOrDefault("—")

internal val ZONA_WIB: ZoneId = ZoneId.of("Asia/Jakarta")
