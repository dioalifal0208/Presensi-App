package id.sch.smanegeri1babatlmg.presensi.feature.leave

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.LeaveRequestFields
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
    var selectedTab by remember { mutableStateOf(0) }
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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = when {
                                viewModel.isAdmin -> "Riwayat Perizinan"
                                selectedTab == 1 -> "Riwayat Izin"
                                else -> "Pengajuan Izin"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (viewModel.isAdmin) {
                                "Daftar pengajuan peserta (hanya baca)"
                            } else if (selectedTab == 1) {
                                "Daftar pengajuan izin Anda"
                            } else {
                                "Lengkapi data dan dokumen pendukung"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        when {
            viewModel.isRoleLoading -> Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            viewModel.roleError != null -> Column(
                modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = viewModel.roleError.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
                OutlinedButton(onClick = viewModel::loadRole) {
                    Text("Coba Lagi")
                }
            }
            viewModel.isAdmin -> LeaveHistoryContent(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                viewModel = viewModel,
                admin = true
            )
            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Ajukan Izin") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Riwayat Izin") }
                    )
                }
                if (selectedTab == 1) {
                    LeaveHistoryContent(
                        modifier = Modifier.fillMaxSize(),
                        viewModel = viewModel,
                        admin = false
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp)
                            .padding(top = 8.dp, bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        LeaveIntroCard()

                        if (viewModel.hasSucceeded) {
                            val receipt = viewModel.receipt
                            LeaveSuccessCard(
                                status = receipt?.status_approval ?: "pending",
                                requestId = receipt?.id,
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
                                documentPicker.launch(
                                    arrayOf("image/jpeg", "image/png", "application/pdf")
                                )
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
                                                tanggal_selesai = if (multiDay) {
                                                    chosenEndDate?.format(apiDateFormatter)
                                                } else {
                                                    null
                                                }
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

@Composable
private fun LeaveHistoryContent(
    modifier: Modifier,
    viewModel: LeaveViewModel,
    admin: Boolean
) {
    var participantIdDraft by remember { mutableStateOf(viewModel.participantFilter) }
    Column(
        modifier = modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (admin) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Filter status",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    leaveStatusFilters.forEach { (value, label) ->
                        val selected = viewModel.selectedStatusFilter == value
                        androidx.compose.material3.FilterChip(
                            selected = selected,
                            onClick = { viewModel.updateStatusFilter(value) },
                            label = { Text(label) }
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = participantIdDraft,
                    onValueChange = { participantIdDraft = it.filter(Char::isDigit) },
                    modifier = Modifier.weight(1f),
                    label = { Text("ID peserta") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
                Button(
                    onClick = { viewModel.updateParticipantFilter(participantIdDraft) },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Terapkan")
                }
            }
        }

        Text(
            text = if (admin) "Riwayat Perizinan" else "Riwayat Izin",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        when {
            viewModel.isHistoryLoading && viewModel.historyItems.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            viewModel.historyError != null && viewModel.historyItems.isEmpty() -> Column(
                modifier = Modifier.fillMaxWidth().padding(top = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = viewModel.historyError.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
                OutlinedButton(onClick = { viewModel.refreshHistory(force = true) }) {
                    Text("Coba Lagi")
                }
            }
            viewModel.historyHasLoaded && viewModel.historyItems.isEmpty() -> Box(
                modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Belum ada pengajuan izin.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = { viewModel.refreshHistory(force = true) }) {
                        Text("Perbarui")
                    }
                }
            }
            else -> {
                if (viewModel.historyError != null) {
                    Text(
                        text = viewModel.historyError.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                val density = LocalDensity.current
                val refreshConnection = remember(viewModel, density) {
                    object : NestedScrollConnection {
                        private var pullDistance = 0f
                        private val refreshThreshold = with(density) { 72.dp.toPx() }

                        override fun onPostScroll(
                            consumed: Offset,
                            available: Offset,
                            source: NestedScrollSource
                        ): Offset {
                            if (available.y > 0f && consumed.y == 0f) {
                                pullDistance += available.y
                                if (pullDistance >= refreshThreshold) {
                                    pullDistance = 0f
                                    viewModel.refreshHistory(force = true)
                                }
                            } else if (available.y < 0f) {
                                pullDistance = 0f
                            }
                            return Offset.Zero
                        }
                    }
                }
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .nestedScroll(refreshConnection),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        bottom = 20.dp
                    )
                ) {
                    if (viewModel.isRefreshingHistory) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Text("  Memperbarui riwayat")
                            }
                        }
                    }
                    items(viewModel.historyItems, key = { it.id }) { item ->
                        LeaveHistoryCard(item = item, admin = admin)
                    }
                    if (viewModel.historyCanLoadMore) {
                        item {
                            OutlinedButton(
                                onClick = viewModel::loadMore,
                                enabled = !viewModel.isLoadingMore,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (viewModel.isLoadingMore) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text("Muat lebih banyak")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaveHistoryCard(item: LeaveHistoryItem, admin: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.workcodeName?.takeIf(String::isNotBlank) ?: "Pengajuan Izin",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusContainer(item.status)
                ) {
                    Text(
                        text = item.status.displayLeaveStatus(),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        color = statusContent(item.status),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            if (admin) {
                Text(
                    text = buildString {
                        append(item.participantName?.takeIf(String::isNotBlank) ?: "Peserta")
                        item.participantId?.takeIf(String::isNotBlank)?.let {
                            append(" · $it")
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
            }
            LeaveHistoryDetail("Tanggal", item.startDate.toDisplayDate() +
                if (item.isMultiDay && !item.endDate.isNullOrBlank()) {
                    " - ${item.endDate.toDisplayDate()}"
                } else {
                    ""
                })
            LeaveHistoryDetail("Tipe", item.type.displayLeaveValue())
            LeaveHistoryDetail("Jenis izin", item.kind.displayLeaveValue())
            Text(
                text = item.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (admin) {
                LeaveHistoryDetail(
                    "Lampiran",
                    if (item.hasDocument) "Tersedia" else "Tidak tersedia"
                )
            }
        }
    }
}

@Composable
private fun LeaveHistoryDetail(label: String, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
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

@Composable
private fun statusContainer(status: String) = when (status.lowercase(Locale.ROOT)) {
    "approved" -> MaterialTheme.colorScheme.primaryContainer
    "rejected" -> MaterialTheme.colorScheme.errorContainer
    else -> MaterialTheme.colorScheme.tertiaryContainer
}

@Composable
private fun statusContent(status: String) = when (status.lowercase(Locale.ROOT)) {
    "approved" -> MaterialTheme.colorScheme.onPrimaryContainer
    "rejected" -> MaterialTheme.colorScheme.onErrorContainer
    else -> MaterialTheme.colorScheme.onTertiaryContainer
}

@Composable
private fun LeaveIntroCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.EventNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(10.dp).size(24.dp)
                )
            }
            Column(modifier = Modifier.padding(start = 14.dp)) {
                Text(
                    text = "Formulir Izin",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Ajukan izin dengan mengisi informasi dan melampirkan dokumen pendukung.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
            }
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            LeaveDropdown(
                label = "Tipe Izin",
                placeholder = "Pilih tipe izin",
                selected = selectedType,
                options = leaveTypeOptions,
                enabled = !locked,
                onSelected = onTypeSelected
            )
            LeaveDropdown(
                label = "Jenis Izin",
                placeholder = "Pilih jenis izin",
                selected = selectedKind,
                options = leaveKindOptions,
                enabled = !locked,
                onSelected = onKindSelected
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Keterangan",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = onDescriptionChanged,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !locked,
                    placeholder = { Text("Tuliskan alasan pengajuan izin") },
                    minLines = 3,
                    maxLines = 5,
                    supportingText = {
                        Text(
                            text = "${description.length}/500 karakter",
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.End
                        )
                    },
                    shape = RoundedCornerShape(14.dp)
                )
            }

            LeaveDateField(
                label = if (multiDay) "Tanggal Mulai" else "Tanggal",
                selectedDate = startDate,
                enabled = !locked,
                onClick = onStartDateClick
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = multiDay,
                    onCheckedChange = onMultiDayChanged,
                    enabled = !locked
                )
                Text(
                    text = "Izin lebih dari 1 hari",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (multiDay) {
                LeaveDateField(
                    label = "Tanggal Selesai",
                    selectedDate = endDate,
                    enabled = !locked,
                    onClick = onEndDateClick
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Dokumen Pendukung",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedButton(
                    onClick = onDocumentClick,
                    enabled = !locked,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AttachFile,
                        contentDescription = null
                    )
                    Text(
                        text = document?.fileName ?: "Pilih JPG, PNG, atau PDF (maks. 5 MB)",
                        modifier = Modifier.padding(start = 8.dp),
                        maxLines = 1
                    )
                }
            }

            (localError ?: message)?.let {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isNetworkError && localError == null) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    }
                ) {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isNetworkError && localError == null) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        },
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (canRetry) {
                OutlinedButton(
                    onClick = onEditAfterFailure,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Ubah data pengajuan")
                }
            }

            Button(
                onClick = if (canRetry) onRetry else onSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                enabled = !isSubmitting && (canRetry || !locked),
                shape = RoundedCornerShape(16.dp)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Text("  Mengirim pengajuan...")
                } else {
                    Text(
                        text = if (canRetry) "Coba Lagi" else "Kirim Pengajuan",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LeaveDropdown(
    label: String,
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
                .menuAnchor(
                    type = ExposedDropdownMenuAnchorType.PrimaryNotEditable,
                    enabled = enabled
                ),
            enabled = enabled,
            readOnly = true,
            label = { Text(label) },
            placeholder = { Text(placeholder) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            shape = RoundedCornerShape(14.dp)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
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
private fun LeaveDateField(
    label: String,
    selectedDate: LocalDate?,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.CalendarMonth,
                contentDescription = null
            )
            Text(
                text = selectedDate?.format(displayDateFormatter) ?: "Pilih tanggal",
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}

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

@Composable
private fun LeaveSuccessCard(
    status: String?,
    requestId: Long?,
    onNewRequest: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(16.dp).size(32.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Pengajuan berhasil dikirim",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = listOfNotNull(
                    requestId?.let { "Nomor pengajuan #$it" },
                    status?.let {
                        if (it.equals("pending", ignoreCase = true)) {
                            "Menunggu persetujuan admin"
                        } else {
                            it.displayLeaveStatus()
                        }
                    }
                ).joinToString(" · ").ifBlank { "Pengajuan Anda sedang diproses." },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onNewRequest,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Buat Pengajuan Baru")
            }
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
