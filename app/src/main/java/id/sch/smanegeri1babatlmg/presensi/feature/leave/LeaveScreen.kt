package id.sch.smanegeri1babatlmg.presensi.feature.leave

import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.contentDescription
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import id.sch.smanegeri1babatlmg.presensi.feature.sync.rememberWebSync
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import id.sch.smanegeri1babatlmg.presensi.core.ui.components.appFieldColors
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.LeaveRequestFields
import id.sch.smanegeri1babatlmg.presensi.core.ui.components.*
import kotlinx.coroutines.flow.collectLatest
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class LeaveOption(val value: String, val label: String)

private val leaveTypeOptions = listOf(
    LeaveOption("izin_penuh", "Izin penuh"),
    LeaveOption("tidak_absen_datang", "Tidak absen datang"),
    LeaveOption("tidak_absen_pulang", "Tidak absen pulang")
)

private val leaveKindOptions = listOf(
    LeaveOption("izin_sakit", "Izin sakit"),
    LeaveOption("force_majeure", "Keadaan darurat (force majeure)"),
    LeaveOption("tidak_masuk_kerja_dengan_keterangan", "Tidak masuk kerja dengan keterangan"),
    LeaveOption("perjalanan_dinas_dalam_kota", "Perjalanan dinas dalam kota"),
    LeaveOption("perjalanan_dinas_luar_kota", "Perjalanan dinas luar kota"),
    LeaveOption("cuti", "Cuti"),
    LeaveOption("diklat_dan_pelatihan", "Diklat dan pelatihan")
)

private const val MAX_LEAVE_DOCUMENT_BYTES = 5 * 1024 * 1024
private val apiDateFormatter = DateTimeFormatter.ISO_LOCAL_DATE
private val displayDateFormatter = DateTimeFormatter.ofPattern("dd MMMM yyyy", Locale.forLanguageTag("id-ID"))
private val leaveStatusFilters = listOf(
    null to "Semua",
    "pending" to "Menunggu",
    "approved" to "Disetujui",
    "rejected" to "Ditolak"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaveScreen(
    onSessionExpired: (String) -> Unit,
    viewModel: LeaveViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var selectedTab by rememberSaveable { mutableStateOf(0) }
    var selectedType by remember { mutableStateOf<LeaveOption?>(null) }
    var selectedKind by remember { mutableStateOf<LeaveOption?>(null) }
    var description by remember { mutableStateOf("") }
    var startDate by remember { mutableStateOf<LocalDate?>(null) }
    var endDate by remember { mutableStateOf<LocalDate?>(null) }
    var multiDay by remember { mutableStateOf(false) }
    var document by remember { mutableStateOf<LeaveDocument?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    val formLocked = viewModel.isSubmitting || viewModel.canRetry

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                document = readLeaveDocument(context, uri)
                localError = null
            } catch (exception: InvalidLeaveDocumentException) {
                localError = exception.message
            } catch (exception: IOException) {
                localError = "Dokumen tidak dapat dibaca. Silakan pilih kembali."
            } catch (exception: SecurityException) {
                localError = "Aplikasi tidak dapat mengakses dokumen tersebut."
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.sessionExpiredEvent.collectLatest(onSessionExpired)
    }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshHistory()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AppHeader(
            title = if (viewModel.isAdmin) "Riwayat izin" else "Izin",
            subtitle = when {
                viewModel.isAdmin -> "Daftar pengajuan peserta (hanya baca)"
                selectedTab == 1 -> "Status pengajuan izin Anda"
                else -> "Ajukan izin beserta dokumen pendukung"
            }
        )
        if (!viewModel.isAdmin && !viewModel.isRoleLoading && viewModel.roleError == null) {
            SegmentedTabs(
                options = listOf("Ajukan", "Riwayat"),
                selected = selectedTab,
                onSelected = { selectedTab = it },
                modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp)
            )
        }

        when {
            viewModel.isRoleLoading -> LeaveFormSkeleton()
            viewModel.roleError != null -> LeaveFormSkeleton(notice = {
                StatusBanner(
                    message = viewModel.roleError.orEmpty(),
                    tone = StatusTone.Error,
                    title = "Data akun tidak dapat dimuat",
                    icon = Icons.Outlined.CloudOff,
                    action = { AppSecondaryButton("Coba Lagi", onClick = viewModel::loadRole) }
                )
            })
            viewModel.isAdmin -> LeaveHistoryContent(Modifier.fillMaxSize(), viewModel, admin = true)
            selectedTab == 1 -> LeaveHistoryContent(Modifier.fillMaxSize(), viewModel, admin = false)
            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (viewModel.hasSucceeded) {
                    val receipt = viewModel.receipt
                    LeaveSuccessCard(
                        status = receipt?.status_approval ?: "pending",
                        requestId = receipt?.id,
                        onViewHistory = { selectedTab = 1 },
                        onNewRequest = {
                            selectedType = null
                            selectedKind = null
                            description = ""
                            startDate = null
                            endDate = null
                            multiDay = false
                            document = null
                            localError = null
                            viewModel.clearSuccess()
                        }
                    )
                } else LeaveFormCard(
                    selectedType = selectedType,
                    onTypeSelected = { selectedType = it },
                    selectedKind = selectedKind,
                    onKindSelected = { selectedKind = it },
                    description = description,
                    onDescriptionChanged = {
                        description = it.take(500)
                        localError = null
                    },
                    startDate = startDate,
                    endDate = endDate,
                    multiDay = multiDay,
                    onMultiDayChanged = {
                        multiDay = it
                        if (!it) endDate = null
                        localError = null
                    },
                    onStartDateClick = { showStartDatePicker = true },
                    onEndDateClick = { showEndDatePicker = true },
                    document = document,
                    onDocumentClick = {
                        localError = null
                        documentPicker.launch(arrayOf("image/jpeg", "image/png", "application/pdf"))
                    },
                    locked = formLocked,
                    localError = localError,
                    message = viewModel.message,
                    isNetworkError = viewModel.isNetworkError,
                    isSubmitting = viewModel.isSubmitting,
                    canRetry = viewModel.canRetry,
                    onRetry = viewModel::retry,
                    onEditAfterFailure = {
                        viewModel.discardRetry()
                        localError = null
                    },
                    onSubmit = {
                        localError = null
                        val chosenDocument = document
                        val chosenType = selectedType
                        val chosenKind = selectedKind
                        val chosenStartDate = startDate
                        val chosenEndDate = endDate
                        if (chosenDocument == null) {
                            localError = "Dokumen wajib dilampirkan."
                        } else if (chosenType == null) {
                            localError = "Tipe izin wajib dipilih."
                        } else if (chosenKind == null) {
                            localError = "Jenis izin wajib dipilih."
                        } else if (description.isBlank()) {
                            localError = "Keterangan wajib diisi."
                        } else if (chosenStartDate == null) {
                            localError = "Tanggal wajib dipilih."
                        } else if (multiDay && chosenEndDate == null) {
                            localError = "Tanggal selesai wajib dipilih."
                        } else {
                            viewModel.submit(
                                LeaveSubmission(
                                    fields = LeaveRequestFields(
                                        tipe_izin = chosenType.value,
                                        jenis_izin = chosenKind.value,
                                        keterangan = description.trim(),
                                        tanggal = chosenStartDate.format(apiDateFormatter),
                                        izin_lebih_dari_satu_hari = multiDay,
                                        tanggal_selesai = if (multiDay) chosenEndDate?.format(apiDateFormatter) else null
                                    ),
                                    document = chosenDocument
                                )
                            )
                        }
                    }
                )
            }
        }
    }

    if (showStartDatePicker) {
        LeaveDatePickerDialog(
            title = if (multiDay) "Tanggal Mulai" else "Tanggal",
            initialDate = startDate,
            onDismiss = { showStartDatePicker = false },
            onDateSelected = {
                startDate = it
                if (endDate?.isAfter(it) != true) endDate = null
                showStartDatePicker = false
            }
        )
    }
    if (showEndDatePicker) {
        LeaveDatePickerDialog(
            title = "Tanggal Selesai",
            initialDate = endDate,
            minimumDate = startDate?.plusDays(1),
            onDismiss = { showEndDatePicker = false },
            onDateSelected = {
                endDate = it
                showEndDatePicker = false
            }
        )
    }
}

/** Pilihan tab di atas header gradien. */
@Composable
private fun SegmentedTabs(options: List<String>, selected: Int, onSelected: (Int) -> Unit, modifier: Modifier = Modifier) {
    // Kontrol segmen (web: Segmented): latar lembut, pilihan aktif berupa "kartu" di atasnya.
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant) {
        Row(Modifier.padding(4.dp).selectableGroup()) {
            options.forEachIndexed { index, label ->
                val active = index == selected
                Surface(
                    selected = active,
                    onClick = { onSelected(index) },
                    modifier = Modifier.weight(1f).height(40.dp).semantics { role = Role.Tab },
                    shape = MaterialTheme.shapes.small,
                    color = if (active) MaterialTheme.colorScheme.surface else Color.Transparent
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LeaveHistoryContent(
    modifier: Modifier,
    viewModel: LeaveViewModel,
    admin: Boolean
) {
    var participantIdDraft by remember { mutableStateOf(viewModel.participantFilter) }
    Column(modifier) {
        if (admin) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                leaveStatusFilters.forEach { (value, label) ->
                    FilterChip(
                        selected = viewModel.selectedStatusFilter == value,
                        onClick = { viewModel.updateStatusFilter(value) },
                        label = { Text(label) },
                        shape = MaterialTheme.shapes.small
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = participantIdDraft,
                    onValueChange = { participantIdDraft = it.filter(Char::isDigit) },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Filter ID peserta") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    colors = softFieldColors()
                )
                FilledTonalButton(
                    onClick = { viewModel.updateParticipantFilter(participantIdDraft) },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.height(54.dp)
                ) { Text("Terapkan") }
            }
        }

        val webSync = rememberWebSync()
        PullToRefreshBox(
            isRefreshing = viewModel.isRefreshingHistory,
            onRefresh = { webSync(); viewModel.refreshHistory(force = true) },
            modifier = Modifier.fillMaxSize()
        ) {
            when {
                viewModel.isHistoryLoading && viewModel.historyItems.isEmpty() ->
                    SkeletonList(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = if (admin) 0.dp else 16.dp, bottom = 24.dp))
                viewModel.historyError != null && viewModel.historyItems.isEmpty() -> SkeletonList(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = if (admin) 0.dp else 16.dp, bottom = 24.dp),
                    notice = {
                        StatusBanner(
                            message = viewModel.historyError.orEmpty(),
                            tone = StatusTone.Error,
                            title = "Riwayat izin tidak dapat dimuat",
                            icon = Icons.Outlined.CloudOff,
                            action = { AppSecondaryButton("Coba Lagi", onClick = { viewModel.refreshHistory(force = true) }) }
                        )
                    }
                )
                viewModel.historyHasLoaded && viewModel.historyItems.isEmpty() -> CenteredMessage(
                    icon = Icons.AutoMirrored.Outlined.EventNote,
                    tone = StatusTone.Info,
                    title = "Belum ada pengajuan izin",
                    message = if (admin) "Pengajuan peserta akan muncul di sini." else "Pengajuan izin Anda akan muncul di sini.",
                    action = { AppSecondaryButton("Perbarui", onClick = { viewModel.refreshHistory(force = true) }) }
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = if (admin) 0.dp else 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    viewModel.historyError?.let { error ->
                        item(key = "error") { StatusBanner(error, StatusTone.Error, icon = Icons.Outlined.ErrorOutline) }
                    }
                    items(viewModel.historyItems, key = { it.id }) { item ->
                        LeaveHistoryCard(item = item, admin = admin)
                    }
                    if (viewModel.historyCanLoadMore) {
                        item(key = "load-more") {
                            if (viewModel.isLoadingMore) {
                                SkeletonListCard()
                            } else {
                                Box(Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.Center) {
                                    AppSecondaryButton("Muat lebih banyak", onClick = viewModel::loadMore)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Kerangka tab + formulir izin selama peran akun dimuat; [notice] tampil di atasnya saat ada kendala. */
@Composable
private fun LeaveFormSkeleton(notice: (@Composable () -> Unit)? = null) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        notice?.invoke()
        Column(
            Modifier.alpha(if (notice != null) 0.5f else 1f).semantics { contentDescription = "Memuat" },
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SkeletonBlock(Modifier.fillMaxWidth().height(44.dp), MaterialTheme.shapes.medium)
            AppCard(Modifier.fillMaxWidth()) {
                repeat(3) { index ->
                    if (index > 0) Spacer(Modifier.height(16.dp))
                    SkeletonBlock(Modifier.width(96.dp).height(12.dp))
                    Spacer(Modifier.height(8.dp))
                    SkeletonBlock(Modifier.fillMaxWidth().height(52.dp), MaterialTheme.shapes.small)
                }
                Spacer(Modifier.height(16.dp))
                SkeletonBlock(Modifier.width(96.dp).height(12.dp))
                Spacer(Modifier.height(8.dp))
                SkeletonBlock(Modifier.fillMaxWidth().height(96.dp), MaterialTheme.shapes.small)
            }
            SkeletonBlock(Modifier.fillMaxWidth().height(52.dp), MaterialTheme.shapes.medium)
        }
    }
}

@Composable
private fun LeaveHistoryCard(item: LeaveHistoryItem, admin: Boolean) {
    val tone = item.status.leaveStatusTone()
    AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(item.status.leaveStatusIcon(), tone, size = 42.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.kind.displayLeaveValue(),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    item.startDate.toDisplayDate() +
                        if (item.isMultiDay && !item.endDate.isNullOrBlank()) " – ${item.endDate.toDisplayDate()}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            StatusPill(item.status.displayLeaveStatus(), tone)
        }
        if (admin) {
            Spacer(Modifier.height(10.dp))
            Text(
                buildString {
                    append(item.participantName?.takeIf(String::isNotBlank) ?: "Peserta")
                    item.participantId?.takeIf(String::isNotBlank)?.let { append(" · $it") }
                },
                style = MaterialTheme.typography.labelLarge
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StatusPill(item.type.displayLeaveValue(), StatusTone.Neutral)
            item.workcodeName?.takeIf(String::isNotBlank)?.let {
                StatusPill(it, StatusTone.Neutral, Modifier.weight(1f, fill = false))
            }
        }
        if (item.description.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                item.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (admin) {
            Spacer(Modifier.height(6.dp))
            Text(
                if (item.hasDocument) "Lampiran tersedia" else "Tanpa lampiran",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun String.leaveStatusTone(): StatusTone = when (lowercase(Locale.ROOT)) {
    "approved" -> StatusTone.Success
    "rejected" -> StatusTone.Error
    else -> StatusTone.Warning
}

private fun String.leaveStatusIcon(): ImageVector = when (lowercase(Locale.ROOT)) {
    "approved" -> Icons.Outlined.TaskAlt
    "rejected" -> Icons.Outlined.Block
    else -> Icons.Outlined.HourglassTop
}

@Composable
private fun CenteredMessage(
    icon: ImageVector,
    tone: StatusTone,
    title: String,
    message: String,
    action: (@Composable () -> Unit)? = null
) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        IconTile(icon, tone, size = 64.dp)
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        action?.let {
            Spacer(Modifier.height(20.dp))
            it()
        }
    }
}

@Composable
private fun LeaveFormCard(
    selectedType: LeaveOption?,
    onTypeSelected: (LeaveOption) -> Unit,
    selectedKind: LeaveOption?,
    onKindSelected: (LeaveOption) -> Unit,
    description: String,
    onDescriptionChanged: (String) -> Unit,
    startDate: LocalDate?,
    endDate: LocalDate?,
    multiDay: Boolean,
    onMultiDayChanged: (Boolean) -> Unit,
    onStartDateClick: () -> Unit,
    onEndDateClick: () -> Unit,
    document: LeaveDocument?,
    onDocumentClick: () -> Unit,
    locked: Boolean,
    localError: String?,
    message: String?,
    isNetworkError: Boolean,
    isSubmitting: Boolean,
    canRetry: Boolean,
    onRetry: () -> Unit,
    onEditAfterFailure: () -> Unit,
    onSubmit: () -> Unit
) {
    AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            FieldLabel("Tipe izin")
            LeaveDropdown(
                placeholder = "Pilih tipe izin",
                selected = selectedType,
                options = leaveTypeOptions,
                enabled = !locked,
                onSelected = onTypeSelected
            )
            FieldLabel("Jenis izin")
            LeaveDropdown(
                placeholder = "Pilih jenis izin",
                selected = selectedKind,
                options = leaveKindOptions,
                enabled = !locked,
                onSelected = onKindSelected
            )

            FieldLabel("Keterangan", trailing = "${description.length}/500")
            OutlinedTextField(
                value = description,
                onValueChange = onDescriptionChanged,
                modifier = Modifier.fillMaxWidth(),
                enabled = !locked,
                placeholder = { Text("Tuliskan alasan pengajuan izin") },
                minLines = 3,
                maxLines = 5,
                shape = MaterialTheme.shapes.small,
                colors = softFieldColors()
            )

            FieldLabel(if (multiDay) "Tanggal mulai" else "Tanggal")
            PickerField(
                icon = Icons.Outlined.CalendarMonth,
                text = startDate?.format(displayDateFormatter) ?: "Pilih tanggal",
                placeholder = startDate == null,
                enabled = !locked,
                onClick = onStartDateClick
            )

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Lebih dari 1 hari", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Aktifkan untuk izin beberapa hari berturut-turut",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = multiDay,
                    onCheckedChange = onMultiDayChanged,
                    enabled = !locked,
                    colors = SwitchDefaults.colors(
                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        uncheckedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )
            }

            if (multiDay) {
                FieldLabel("Tanggal selesai")
                PickerField(
                    icon = Icons.Outlined.EventAvailable,
                    text = endDate?.format(displayDateFormatter) ?: "Pilih tanggal selesai",
                    placeholder = endDate == null,
                    enabled = !locked,
                    onClick = onEndDateClick
                )
            }

            FieldLabel("Dokumen pendukung")
            DocumentPicker(document = document, enabled = !locked, onClick = onDocumentClick)

            (localError ?: message)?.let {
                StatusBanner(
                    it,
                    if (isNetworkError && localError == null) StatusTone.Warning else StatusTone.Error,
                    icon = if (isNetworkError && localError == null) Icons.Outlined.WifiOff else Icons.Outlined.ErrorOutline
                )
            }

            if (canRetry) {
                AppSecondaryButton("Ubah Data Pengajuan", onClick = onEditAfterFailure, enabled = !isSubmitting)
            }
            AppPrimaryButton(
                text = when {
                    isSubmitting -> "Mengirim pengajuan…"
                    canRetry -> "Coba Lagi"
                    else -> "Kirim Pengajuan"
                },
                onClick = if (canRetry) onRetry else onSubmit,
                enabled = canRetry || !locked,
                loading = isSubmitting,
                icon = Icons.AutoMirrored.Outlined.Send
            )
        }
    }
}

@Composable
private fun FieldLabel(text: String, trailing: String? = null) {
    Row(Modifier.fillMaxWidth().padding(bottom = 0.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        trailing?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun softFieldColors() = appFieldColors()

/** Kolom yang bisa diketuk (tanggal) dengan gaya sama seperti kolom teks lembut. */
@Composable
private fun PickerField(icon: ImageVector, text: String, placeholder: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(54.dp),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (enabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                text,
                style = MaterialTheme.typography.bodyLarge,
                color = if (placeholder) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun DocumentPicker(document: LeaveDocument?, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTile(
                if (document == null) Icons.Outlined.UploadFile else Icons.Outlined.Description,
                if (document == null) StatusTone.Info else StatusTone.Success,
                size = 40.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    document?.fileName ?: "Pilih dokumen",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (document == null) "JPG, PNG, atau PDF · maks. 5 MB" else "Ketuk untuk mengganti dokumen",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LeaveDropdown(
    placeholder: String,
    selected: LeaveOption?,
    options: List<LeaveOption>,
    enabled: Boolean,
    onSelected: (LeaveOption) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { if (enabled) expanded = !expanded }
    ) {
        OutlinedTextField(
            value = selected?.label.orEmpty(),
            onValueChange = {},
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = enabled),
            enabled = enabled,
            readOnly = true,
            placeholder = { Text(placeholder) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            shape = MaterialTheme.shapes.small,
            colors = softFieldColors(),
            singleLine = true
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = MaterialTheme.shapes.medium
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    onClick = {
                        onSelected(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun LeaveSuccessCard(
    status: String?,
    requestId: Long?,
    onViewHistory: () -> Unit,
    onNewRequest: () -> Unit
) {
    AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(24.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            IconTile(Icons.Outlined.TaskAlt, StatusTone.Success, size = 72.dp)
            Spacer(Modifier.height(16.dp))
            Text("Pengajuan berhasil dikirim", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                text = listOfNotNull(
                    requestId?.let { "Nomor pengajuan #$it" },
                    status?.let {
                        if (it.equals("pending", ignoreCase = true)) "Menunggu persetujuan admin" else it.displayLeaveStatus()
                    }
                ).joinToString(" · ").ifBlank { "Pengajuan Anda sedang diproses." },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            AppPrimaryButton("Lihat Riwayat Izin", onClick = onViewHistory)
            Spacer(Modifier.height(10.dp))
            AppSecondaryButton("Buat Pengajuan Baru", onClick = onNewRequest)
        }
    }
}

private fun String.displayLeaveValue(): String = when (this) {
    "izin_penuh" -> "Izin penuh"
    "tidak_absen_datang" -> "Tidak absen datang"
    "tidak_absen_pulang" -> "Tidak absen pulang"
    "izin_sakit" -> "Izin sakit"
    "force_majeure" -> "Keadaan darurat"
    "tidak_masuk_kerja_dengan_keterangan" -> "Tidak masuk kerja dengan keterangan"
    "perjalanan_dinas_dalam_kota" -> "Perjalanan dinas dalam kota"
    "perjalanan_dinas_luar_kota" -> "Perjalanan dinas luar kota"
    "diklat_dan_pelatihan" -> "Diklat dan pelatihan"
    else -> replace('_', ' ').replaceFirstChar { it.uppercase(Locale.forLanguageTag("id-ID")) }
}

private fun String.toDisplayDate(): String =
    runCatching { LocalDate.parse(this).format(displayDateFormatter) }.getOrDefault(this)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LeaveDatePickerDialog(
    title: String,
    initialDate: LocalDate?,
    minimumDate: LocalDate? = null,
    onDismiss: () -> Unit,
    onDateSelected: (LocalDate) -> Unit
) {
    val initialMillis = initialDate?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialMillis,
        selectableDates = object : androidx.compose.material3.SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val selected = Instant.ofEpochMilli(utcTimeMillis)
                    .atZone(ZoneOffset.UTC)
                    .toLocalDate()
                return minimumDate == null || !selected.isBefore(minimumDate)
            }
        }
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        onDateSelected(
                            Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                        )
                    }
                },
                enabled = pickerState.selectedDateMillis != null
            ) {
                Text("Pilih")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    ) {
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 24.dp, top = 20.dp)
            )
            DatePicker(state = pickerState)
        }
    }
}

private fun String.displayLeaveStatus(): String = when (lowercase(Locale.ROOT)) {
    "pending" -> "Menunggu"
    "approved" -> "Disetujui"
    "rejected" -> "Ditolak"
    else -> replace('_', ' ').replaceFirstChar { it.uppercase(Locale.forLanguageTag("id-ID")) }
}

private class InvalidLeaveDocumentException(message: String) : Exception(message)

private fun readLeaveDocument(context: Context, uri: Uri): LeaveDocument {
    val displayName = context.contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null
    )?.use { cursor: Cursor ->
        if (cursor.moveToFirst()) {
            cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
        } else {
            null
        }
    } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "dokumen"
    val extension = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
    val extensionMimeType = when (extension) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "pdf" -> "application/pdf"
        else -> null
    }
    val providedMimeType = context.contentResolver.getType(uri)
        ?.substringBefore(';')
        ?.lowercase(Locale.ROOT)
        ?.let { if (it == "image/jpg") "image/jpeg" else it }
    val allowedMimeTypes = setOf("image/jpeg", "image/png", "application/pdf")
    if (extensionMimeType != null &&
        providedMimeType in allowedMimeTypes &&
        extensionMimeType != providedMimeType
    ) {
        throw InvalidLeaveDocumentException("Format file tidak sesuai dengan tipe dokumen.")
    }
    val mimeType = extensionMimeType
        ?: providedMimeType?.takeIf { it in allowedMimeTypes }
        ?: throw InvalidLeaveDocumentException("Format dokumen harus JPG, JPEG, PNG, atau PDF.")
    val safeFileName = if (extensionMimeType != null) {
        displayName
    } else {
        "dokumen.${mimeType.substringAfter('/')}"
    }
    val source = context.contentResolver.openInputStream(uri)
        ?: throw IOException("Dokumen tidak dapat dibuka.")
    val output = ByteArrayOutputStream()
    source.use { input ->
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            if (total > MAX_LEAVE_DOCUMENT_BYTES) {
                throw InvalidLeaveDocumentException("Ukuran dokumen maksimal 5 MB.")
            }
            output.write(buffer, 0, count)
        }
    }
    if (output.size() == 0) throw InvalidLeaveDocumentException("Dokumen tidak boleh kosong.")
    return LeaveDocument(output.toByteArray(), safeFileName, mimeType)
}
