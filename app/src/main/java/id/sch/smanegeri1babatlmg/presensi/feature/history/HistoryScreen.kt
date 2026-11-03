package id.sch.smanegeri1babatlmg.presensi.feature.history

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import id.sch.smanegeri1babatlmg.presensi.feature.sync.rememberWebSync
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import id.sch.smanegeri1babatlmg.presensi.core.ui.components.*
import kotlinx.coroutines.flow.collectLatest
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val IndonesianLocale = Locale("id", "ID")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    onSessionExpired: (String) -> Unit,
    viewModel: HistoryViewModel = hiltViewModel()
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val sections = remember(viewModel.items) { historySections(viewModel.items) }
    val summary = remember(viewModel.items) { HistorySummary.of(viewModel.items) }
    var expandedItemKey by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(sections) {
        val visibleKeys = sections.flatMap { section -> section.groups }.map { it.key }.toSet()
        if (expandedItemKey != null && expandedItemKey !in visibleKeys) {
            expandedItemKey = null
        }
    }

    LaunchedEffect(Unit) {
        viewModel.sessionExpiredEvent.collectLatest { message -> onSessionExpired(message) }
    }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.loadInitial()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AppHeader(
            title = "Riwayat",
            subtitle = if (viewModel.items.isEmpty()) "Catatan kehadiran Anda" else "${viewModel.items.size} catatan dimuat"
        )
        // Ringkasan: satu baris angka, masing-masing dengan label (bukan warna saja).
        Row(Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Angka belum diketahui (memuat/gagal muat tanpa data): kerangka, bukan 0 yang menyesatkan.
            val pending = viewModel.items.isEmpty() && (viewModel.isLoading || viewModel.errorMessage != null)
            SummaryChip("Hadir", summary.present, StatusTone.Success, Modifier.weight(1f), pending)
            SummaryChip("Izin/sakit", summary.excused, StatusTone.Info, Modifier.weight(1f), pending)
            SummaryChip("Alpha", summary.absent, StatusTone.Error, Modifier.weight(1f), pending)
        }

        val webSync = rememberWebSync()
        PullToRefreshBox(
            isRefreshing = viewModel.isRefreshing,
            onRefresh = { webSync(); viewModel.loadInitial(forceRefresh = true) },
            modifier = Modifier.fillMaxSize()
        ) {
            when {
                viewModel.isLoading && viewModel.items.isEmpty() -> SkeletonList()

                viewModel.errorMessage != null && viewModel.items.isEmpty() -> SkeletonList(notice = {
                    StatusBanner(
                        message = viewModel.errorMessage.orEmpty(),
                        tone = StatusTone.Error,
                        title = "Riwayat tidak dapat dimuat",
                        icon = Icons.Outlined.CloudOff,
                        action = { AppSecondaryButton("Coba lagi", onClick = { viewModel.loadInitial(forceRefresh = true) }) }
                    )
                })

                viewModel.items.isEmpty() -> HistoryMessage(
                    icon = Icons.Outlined.History,
                    tone = StatusTone.Info,
                    title = "Belum ada riwayat",
                    message = "Presensi yang sudah tercatat akan muncul di sini."
                )

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    sections.forEach { section ->
                        item(key = "month-${section.key}") {
                            SectionLabel(section.title, Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp))
                        }
                        items(section.groups, key = { it.key }) { group ->
                            HistoryRecordCard(
                                group = group,
                                expanded = expandedItemKey == group.key,
                                onToggle = {
                                    expandedItemKey = if (expandedItemKey == group.key) null else group.key
                                }
                            )
                        }
                    }

                    if (viewModel.canLoadMore) {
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

@Composable
private fun SummaryChip(label: String, value: Int, tone: StatusTone, modifier: Modifier = Modifier, pending: Boolean = false) {
    AppCard(modifier, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
        if (pending) SkeletonBlock(Modifier.padding(vertical = 4.dp).width(28.dp).height(22.dp))
        else Text("$value", style = MaterialTheme.typography.titleLarge, color = if (value > 0) tone.colors().content else MaterialTheme.colorScheme.onSurface)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun HistoryRecordCard(
    group: HistoryWorkcodeGroup,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val record = group.records.first()
    val date = record.localDate()
    val tone = record.status.statusTone()
    val isAcara = group.category == "Acara"
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "history_card_chevron"
    )

    AppCard(
        modifier = Modifier.fillMaxWidth().animateContentSize(),
        onClick = onToggle,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DateBlock(date, tone)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    group.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TimeChip(Icons.AutoMirrored.Outlined.Login, if (isAcara) "Presensi" else "Datang", timeOnly(record.waktuHadir))
                    if (!isAcara) {
                        Spacer(Modifier.width(14.dp))
                        TimeChip(Icons.AutoMirrored.Outlined.Logout, "Pulang", timeOnly(record.waktuPulang))
                    }
                    Spacer(Modifier.weight(1f))
                    StatusPill(group.category, StatusTone.Neutral)
                }
            }
            Icon(
                Icons.Outlined.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp).rotate(chevronRotation)
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                Modifier.fillMaxWidth().padding(top = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                if (isAcara) {
                    HistoryDetailRow("Nama workcode", group.title)
                    HistoryDetailRow("Kategori", group.category)
                    HistoryDetailRow(
                        "Tanggal presensi",
                        date?.format(DateTimeFormatter.ofPattern("d MMMM yyyy", IndonesianLocale))
                            ?: "Tanggal tidak tersedia"
                    )
                    HistoryDetailRow("Status", record.status)
                    HistoryDetailRow("Waktu presensi", timeOnly(record.waktuHadir))
                } else {
                    Text("Riwayat harian", style = MaterialTheme.typography.titleSmall)
                    HistoryDetailRow("Nama workcode", group.title)
                    group.records.forEach { daily ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Column(
                                Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                HistoryDetailRow(
                                    "Tanggal",
                                    daily.localDate()?.format(DateTimeFormatter.ofPattern("d MMMM yyyy", IndonesianLocale))
                                        ?: "Tanggal tidak tersedia"
                                )
                                HistoryDetailRow("Jam datang", timeOnly(daily.waktuHadir))
                                HistoryDetailRow("Jam pulang", timeOnly(daily.waktuPulang))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryDetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.9f)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1.1f),
            textAlign = TextAlign.End
        )
    }
}

/** Blok tanggal: angka hari besar + nama hari, berwarna lembut sesuai status. */
@Composable
private fun DateBlock(date: LocalDate?, tone: StatusTone) {
    val colors = tone.colors()
    Surface(Modifier.size(width = 52.dp, height = 58.dp), shape = MaterialTheme.shapes.small, color = colors.container) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(
                date?.dayOfMonth?.toString() ?: "–",
                style = MaterialTheme.typography.titleLarge,
                color = colors.content
            )
            Text(
                date?.format(DateTimeFormatter.ofPattern("EEE", IndonesianLocale)) ?: "",
                style = MaterialTheme.typography.labelSmall,
                color = colors.content
            )
        }
    }
}

@Composable
private fun TimeChip(icon: ImageVector, label: String, time: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(5.dp))
        Text(time, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun HistoryMessage(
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
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        action?.let {
            Spacer(Modifier.height(20.dp))
            it()
        }
    }
}

// ---------------------------------------------------------------------
// Pengelompokan & format
// ---------------------------------------------------------------------

private data class HistoryWorkcodeGroup(
    val key: String,
    val title: String,
    val category: String,
    val records: List<HistoryItem>
)

private data class HistorySection(val key: String, val title: String, val groups: List<HistoryWorkcodeGroup>)

/** Kelompok per bulan dan workcode, mengikuti urutan dari server (terbaru dulu). */
private fun historySections(items: List<HistoryItem>): List<HistorySection> {
    val groupsByWorkcode = linkedMapOf<String, HistoryWorkcodeGroup>()
    items.forEach { item ->
        val groupKey = item.historyWorkcodeKey()
        val existing = groupsByWorkcode[groupKey]
        groupsByWorkcode[groupKey] = if (existing == null) {
            item.toHistoryWorkcodeGroup(groupKey)
        } else {
            existing.copy(records = existing.records + item)
        }
    }

    val sections = linkedMapOf<String, HistorySection>()
    groupsByWorkcode.values.forEach { group ->
        val date = group.records.firstOrNull()?.localDate()
        val sectionKey = date?.let { "${it.year}-${it.monthValue}" } ?: "lainnya"
        val sectionTitle = date?.format(DateTimeFormatter.ofPattern("MMMM yyyy", IndonesianLocale))
            ?.replaceFirstChar { it.titlecase(IndonesianLocale) } ?: "Tanggal tidak tersedia"
        val existingSection = sections[sectionKey]
        sections[sectionKey] = if (existingSection == null) {
            HistorySection(sectionKey, sectionTitle, listOf(group))
        } else {
            existingSection.copy(groups = existingSection.groups + group)
        }
    }
    return sections.values.toList()
}

private fun HistoryItem.historyWorkcodeKey(): String =
    workcodeId?.let { "id:$it" } ?: "name:${title.trim().lowercase(Locale.ROOT)}|category:${kategori.historyCategory()}"

private fun HistoryItem.toHistoryWorkcodeGroup(key: String) = HistoryWorkcodeGroup(
    key = key,
    title = title,
    category = kategori.historyCategory(),
    records = listOf(this)
)

private data class HistorySummary(val present: Int, val excused: Int, val absent: Int) {
    companion object {
        fun of(items: List<HistoryItem>) = HistorySummary(
            present = items.count { it.status.equals("Hadir", ignoreCase = true) },
            excused = items.count { it.status.equals("Izin", ignoreCase = true) || it.status.equals("Sakit", ignoreCase = true) },
            absent = items.count { it.status.equals("Alpha", ignoreCase = true) }
        )
    }
}

private fun String.statusTone(): StatusTone = when (lowercase()) {
    "hadir" -> StatusTone.Success
    "izin", "sakit" -> StatusTone.Info
    "alpha" -> StatusTone.Error
    "lupa absen" -> StatusTone.Warning
    else -> StatusTone.Neutral
}

private fun HistoryItem.localDate(): LocalDate? =
    tanggalPresensi?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

private fun timeOnly(value: String): String =
    if (value == "-") "–" else value.substringAfterLast(", ", value)

private fun String?.historyCategory(): String {
    val category = this.orEmpty().trim().lowercase(Locale.ROOT).replace('-', '_').replace(' ', '_')
    return when {
        category == "wfo" ||
            category == "harian" ||
            category == "reguler" ||
            category.contains("work_from_office") -> "WFO"
        category == "acara" ||
            category == "event" ||
            category.contains("kegiatan") ||
            category.contains("24_jam") ||
            category == "24jam" ||
            category == "workcode" -> "Acara"
        else -> "Acara"
    }
}
