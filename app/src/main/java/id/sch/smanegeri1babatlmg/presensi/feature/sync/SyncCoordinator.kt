package id.sch.smanegeri1babatlmg.presensi.feature.sync

import id.sch.smanegeri1babatlmg.presensi.feature.dashboard.AttendanceStateRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import id.sch.smanegeri1babatlmg.presensi.core.security.SessionNotice
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random

data class SyncEvent(val sequence: Long, val type: String, val reason: String?) {
    fun concerns(vararg reasons: String): Boolean = reason != null && reason in reasons
}
interface AppVisibility { val isForeground: Boolean }
interface BackgroundStateRefresher { fun enqueueRefresh() }

/** Push is an invalidation hint only. No payload field can update the server snapshot. */
class SyncCoordinator(
    private val stateRepository: AttendanceStateRepository,
    private val visibility: AppVisibility,
    private val backgroundRefresher: BackgroundStateRefresher,
    private val scope: CoroutineScope,
    // Pesan topic sampai ke semua HP sekaligus: tunda acak agar satu sekolah tidak memuat ulang bersamaan.
    private val topicJitterMillis: () -> Long = { Random.nextLong(0, MAX_TOPIC_JITTER_MILLIS + 1) }
) {
    private val sequence = AtomicLong()
    private val _events = MutableStateFlow<SyncEvent?>(null)
    val events = _events.asStateFlow()
    val latestSequence get() = sequence.get()
    private var refreshJob: Job? = null
    private var pending = false

    fun onRemoteMessage(data: Map<String, String>, fromTopic: Boolean = false) {
        val type = data["type"] ?: return
        val reason = data["reason"]
        if (type == TYPE_SESSION_REVOKED) {
            // Admin memindahkan/mereset kunci perangkat: token HP ini sudah dicabut di server.
            // Muat ulang status sekarang supaya 401 langsung membawa pengguna ke login dengan pesan jelas.
            SessionNotice.post(reason)
            _events.value = SyncEvent(sequence.incrementAndGet(), type, reason)
            if (visibility.isForeground) requestRefresh() else backgroundRefresher.enqueueRefresh()
            return
        }
        if (type != TYPE_WORKCODE_SYNC &&
            !(type == TYPE_STATE_CHANGED && reason in STATE_REASONS)) return
        _events.value = SyncEvent(sequence.incrementAndGet(), type, reason)
        when {
            !visibility.isForeground -> backgroundRefresher.enqueueRefresh()
            fromTopic -> scope.launch {
                delay(topicJitterMillis())
                requestRefresh()
            }
            else -> requestRefresh()
        }
    }

    @Synchronized private fun requestRefresh() {
        pending = true
        if (refreshJob?.isActive == true) return
        refreshJob = scope.launch(start = CoroutineStart.LAZY) {
            try {
                while (takePending()) {
                    stateRepository.refresh()
                }
            } finally { finishRefresh() }
        }
        refreshJob?.start()
    }
    @Synchronized private fun takePending(): Boolean {
        if (!pending) return false
        pending = false
        return true
    }
    @Synchronized private fun finishRefresh() {
        refreshJob = null
        if (pending) requestRefresh()
    }
    fun onAppForeground() { requestRefresh() }
    @Synchronized fun cancel() {
        pending = false
        refreshJob?.cancel()
        stateRepository.clear()
    }
    companion object {
        const val TYPE_STATE_CHANGED = "state_changed"
        const val TYPE_WORKCODE_SYNC = "workcode_sync"
        const val TYPE_SESSION_REVOKED = "session_revoked"
        const val MAX_TOPIC_JITTER_MILLIS = 15_000L
        // Sama dengan FcmService::STATE_REASONS di backend.
        val STATE_REASONS = setOf("face", "attendance", "photo", "leave", "workcode")
    }
}
