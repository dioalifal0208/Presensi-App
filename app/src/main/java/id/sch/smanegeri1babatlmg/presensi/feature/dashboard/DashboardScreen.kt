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
import androidx.compose.foundation.border
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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

    val webSync = rememberWebSync()
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        GreetingHeader(
            viewModel.userName ?: if (viewModel.sessionError != null) "Beranda" else null,
            viewModel.userPhotoUrl
        )

        // Refresh starts below the identity header so the header stays fixed while pulling.
        PullToRefreshBox(
            isRefreshing = viewModel.isPullRefreshing,
            onRefresh = { webSync(); viewModel.pullToRefresh() },
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            // Peta mengisi sisa layar sampai di atas menu bawah: tinggi viewport dikurangi posisi peta di
            // dalam konten scroll (offset scroll ditambahkan agar tidak berubah saat digulir).
            val scrollState = rememberScrollState()
            val density = LocalDensity.current
            var viewportTopPx by remember { mutableFloatStateOf(0f) }
            var mapTopPx by remember { mutableStateOf<Float?>(null) }
            BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { viewportTopPx = it.positionInRoot().y }) {
            val viewportHeight = maxHeight
            val mapHeight = mapTopPx?.let { top ->
                (viewportHeight - with(density) { top.toDp() } - 12.dp).coerceAtLeast(MAP_MIN_HEIGHT)
            } ?: MAP_MIN_HEIGHT
            Column(
            // This scroll connection is required for PullToRefreshBox to receive downward drag
            // gestures. With the compact dashboard the content still fits in one screen.
            Modifier.fillMaxSize().verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally
            ) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when {
                        viewModel.sessionError != null && viewModel.isSessionLoading ->
                            StatusBanner(
                                message = viewModel.sessionError.orEmpty(), tone = StatusTone.Error,
                                title = "Data akun belum dapat dimuat", icon = Icons.Outlined.CloudOff,
                                action = { AppSecondaryButton("Coba lagi", onClick = viewModel::retrySession) }
                            )
                        viewModel.isSessionLoading && workcode == null -> AttendanceSkeletonCard()
                        viewModel.isLoadingWorkcode && workcode == null -> AttendanceSkeletonCard()
                        viewModel.workcodeError != null && workcode == null ->
                            StatusBanner(
                                message = viewModel.workcodeError.orEmpty(), tone = StatusTone.Error,
                                title = "Jadwal tidak dapat dimuat", icon = Icons.Outlined.CloudOff,
                                action = { AppSecondaryButton("Muat ulang", onClick = { viewModel.loadWorkcode(forceRefresh = true) }) }
                            )
                        workcode == null -> EmptyScheduleCard(viewModel.attendanceMessage)
                        else -> AttendanceCard(viewModel, workcode, onStartVerification = { requestingLocation = true })
                    }
                    // Penyegaran gagal tetapi data lama masih tampil: harus terlihat langsung, bukan di dialog,
                    // agar jadwal lama tidak dikira terbaru (mis. workcode baru dari admin belum masuk).
                    if (viewModel.workcodeError != null && workcode != null) {
                        StatusBanner(
                            message = viewModel.workcodeError.orEmpty(), tone = StatusTone.Warning,
                            title = "Data terbaru belum dapat dimuat", icon = Icons.Outlined.CloudOff,
                            action = { AppSecondaryButton("Muat ulang", onClick = { viewModel.loadWorkcode(forceRefresh = true) }) }
                        )
                    }
                    val hasNotice = viewModel.locationBlockedMessage != null || viewModel.updateRequired ||
                        viewModel.remainingWaitSeconds > 0 || viewModel.face?.isPending == true ||
                        viewModel.face?.needsEnrollment == true || viewModel.locationErrorMessage != null ||
                        viewModel.canRetry
                    var showingNotice by remember { mutableStateOf(false) }
                    if (hasNotice) {
                        AppSecondaryButton("Periksa status presensi", onClick = { showingNotice = true },
                            icon = Icons.Outlined.Info)
                    }
                    if (showingNotice) {
                        AlertDialog(
                            onDismissRequest = { showingNotice = false },
                            title = { Text("Status presensi") },
                            text = {
                                Column(Modifier.verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    StatusBanners(viewModel) { showingNotice = false; onEnrollFace() }
                                    if (!hasNotice) Text("Tidak ada kendala presensi.")
                                }
                            },
                            confirmButton = { TextButton(onClick = { showingNotice = false }) { Text("Tutup") } }
                        )
                    }
                    if (workcode?.latitude != null && workcode.longitude != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Lokasi presensi", style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.semantics { heading() })
                            AttendanceMapCard(
                                AttendanceArea(
                                    latitude = workcode.latitude, longitude = workcode.longitude,
                                    radiusMeters = (workcode.radiusMeters ?: 100).toDouble(),
                                    userLatitude = viewModel.currentLat, userLongitude = viewModel.currentLon
                                ), modifier = Modifier.fillMaxWidth().height(mapHeight).onGloballyPositioned {
                                    mapTopPx = it.positionInRoot().y - viewportTopPx + scrollState.value
                                }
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
}

/** Foto profil (bila sudah disetujui admin) atau inisial nama. */
@Composable
private fun ProfileAvatar(name: String?, photoUrl: String?) {
    val initialsContent: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(initials(name), style = MaterialTheme.typography.titleSmall, color = AppTheme.colors.ink2)
        }
    }
    Surface(
        modifier = Modifier.size(48.dp),
        shape = CircleShape,
        color = AppTheme.colors.surface2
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

/** Compact identity header; refresh remains available through pull-to-refresh. */
@Composable
private fun GreetingHeader(name: String?, photoUrl: String?) {
    val today = LocalDate.now(ZONA_WIB)
        .format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.forLanguageTag("id-ID")))
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (name == null) SkeletonBlock(Modifier.size(48.dp), CircleShape)
        else ProfileAvatar(name, photoUrl)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(greeting() + " · " + today, style = MaterialTheme.typography.bodySmall,
                color = AppTheme.colors.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (name == null) SkeletonBlock(Modifier.padding(top = 6.dp).fillMaxWidth(0.7f).height(20.dp))
            else Text(displayName(name), style = MaterialTheme.typography.titleMedium,
                color = AppTheme.colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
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

    AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        // Judul: nama workcode + jenis + status singkat. Penjelasan lengkap dari server tampil di bawah
        // slot waktu (bukan disembunyikan di dialog), jadi peserta langsung tahu kapan bisa presensi.
        val (statusText, statusTone) = when {
            completed -> "Selesai" to StatusTone.Success
            action != AttendanceAction.NONE -> "Dibuka" to StatusTone.Brand
            viewModel.sudahAbsenDatang -> "Menunggu pulang" to StatusTone.Info
            else -> "Ditutup" to StatusTone.Neutral
        }
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(workcode.namaWorkcode, style = MaterialTheme.typography.titleMedium,
                    color = AppTheme.colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() })
                Text(if (isDaily) "Work From Office" else "Acara",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            StatusPill(statusText, statusTone)
        }
        Spacer(Modifier.height(16.dp))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val stack = maxWidth < 300.dp || LocalDensity.current.fontScale > 1.3f
            if (isDaily && !stack) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TimeSlot("Datang", Icons.AutoMirrored.Outlined.Login, StatusTone.Success,
                        cleanSchedule(workcode.jamDatangDisplay, "Jam datang:"), viewModel.waktuHadir, Modifier.weight(1f),
                        active = action == AttendanceAction.ARRIVAL)
                    TimeSlot("Pulang", Icons.AutoMirrored.Outlined.Logout, StatusTone.Info,
                        cleanSchedule(workcode.jamPulangDisplay, "Jam pulang:"), viewModel.waktuPulang, Modifier.weight(1f),
                        active = action == AttendanceAction.DEPARTURE)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TimeSlot("Datang", Icons.AutoMirrored.Outlined.Login, StatusTone.Success,
                        cleanSchedule(workcode.jamDatangDisplay, "Jam datang:"), viewModel.waktuHadir, Modifier.fillMaxWidth(),
                        active = action == AttendanceAction.ARRIVAL)
                    if (isDaily) TimeSlot("Pulang", Icons.AutoMirrored.Outlined.Logout, StatusTone.Info,
                        cleanSchedule(workcode.jamPulangDisplay, "Jam pulang:"), viewModel.waktuPulang, Modifier.fillMaxWidth(),
                        active = action == AttendanceAction.DEPARTURE)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        AnimatedContent(
            targetState = Triple(viewModel.isSubmitting, action, completed),
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "attendance_action"
        ) { (submitting, currentAction, done) ->
            when {
                submitting -> AppPrimaryButton("Merekam presensi…", onClick = {}, loading = true)
                currentAction != AttendanceAction.NONE -> Column {
                    // Saat dibuka, pesan server hanya ada bila perlu perhatian (mis. sudah terlambat).
                    viewModel.attendanceMessage?.takeIf(String::isNotBlank)?.let { note ->
                        ClosedNotice(note, done = false, tone = StatusTone.Warning)
                        Spacer(Modifier.height(10.dp))
                    }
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
                            when {
                                viewModel.workcodeError != null -> "Muat ulang data untuk melanjutkan presensi."
                                viewModel.updateRequired -> "Perbarui aplikasi untuk melanjutkan."
                                viewModel.remainingWaitSeconds > 0 -> "Tunggu sebelum mencoba lagi."
                                else -> viewModel.face?.blockerMessage ?: "Tombol aktif setelah status wajah siap."
                            },
                            modifier = Modifier.fillMaxWidth(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                else -> ClosedNotice(
                    message = viewModel.attendanceMessage?.takeIf(String::isNotBlank)
                        ?: if (done) "Presensi hari ini sudah lengkap." else "Presensi belum dibuka saat ini.",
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
    modifier: Modifier = Modifier,
    active: Boolean = false
) {
    // Slot yang sedang dibuka diberi garis aksen agar terlihat mana yang bisa dipresensi sekarang.
    val border = if (active) Modifier.border(1.5.dp, AppTheme.colors.accent, MaterialTheme.shapes.medium) else Modifier
    Column(modifier.then(border).background(AppTheme.colors.surface2, MaterialTheme.shapes.medium).padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, tone, size = 24.dp)
            Spacer(Modifier.width(8.dp))
            SectionLabel(label)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            schedule.ifBlank { "—" },
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
            color = AppTheme.colors.ink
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
private fun ClosedNotice(message: String, done: Boolean, tone: StatusTone? = null) {
    val toneColors = tone?.colors()
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
        color = toneColors?.container ?: MaterialTheme.colorScheme.surfaceVariant) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (done) Icons.Outlined.TaskAlt else Icons.Outlined.Schedule,
                contentDescription = null,
                tint = toneColors?.content ?: if (done) AppTheme.status.success else MaterialTheme.colorScheme.onSurfaceVariant,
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
                            "Periksa ulang",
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
                    action = { AppPrimaryButton(if (face.status == "none") "Daftarkan wajah" else "Daftar ulang wajah", onClick = onEnrollFace) }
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
                            "Kirim ulang",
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
        banner()
    }
}

/** Kerangka kartu presensi selama sesi atau jadwal menunggu jawaban server. */
@Composable
private fun AttendanceSkeletonCard() {
    AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        SkeletonBlock(Modifier.width(110.dp).height(12.dp))
        Spacer(Modifier.height(10.dp))
        SkeletonBlock(Modifier.fillMaxWidth(0.7f).height(20.dp))
        Spacer(Modifier.height(18.dp))
        Row {
            SkeletonBlock(Modifier.weight(1f).height(52.dp))
            Spacer(Modifier.width(12.dp))
            SkeletonBlock(Modifier.weight(1f).height(52.dp))
        }
        Spacer(Modifier.height(18.dp))
        SkeletonBlock(Modifier.fillMaxWidth().height(48.dp))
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

private val MAP_MIN_HEIGHT = 260.dp

internal fun attendanceDisplayTime(value: String): String = runCatching {
    java.time.OffsetDateTime.parse(value)
        .atZoneSameInstant(ZONA_WIB)
        .format(DateTimeFormatter.ofPattern("HH:mm"))
}.getOrDefault("—")

internal val ZONA_WIB: ZoneId = ZoneId.of("Asia/Jakarta")
