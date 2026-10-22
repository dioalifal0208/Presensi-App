package id.sch.smanegeri1babatlmg.presensi.feature.sync

import id.sch.smanegeri1babatlmg.presensi.feature.dashboard.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SyncCoordinatorTest {
    @Test fun filtersPushAndFetchesAuthoritativeStateInForeground() = runTest {
        val state = FakeState()
        val visibility = object : AppVisibility { override val isForeground = true }
        var workers = 0
        val sync = SyncCoordinator(state, visibility, object : BackgroundStateRefresher {
            override fun enqueueRefresh() { workers++ }
        }, backgroundScope)
        sync.onRemoteMessage(mapOf("type" to "unknown"))
        sync.onRemoteMessage(mapOf("type" to "state_changed", "reason" to "untrusted"))
        assertEquals(0L, sync.latestSequence)
        sync.onRemoteMessage(mapOf("type" to "state_changed", "reason" to "face", "ready" to "true"))
        runCurrent()
        assertEquals(1, state.calls)
        assertNull(state.state.value)
        assertEquals(0, workers)
        sync.onAppForeground(); runCurrent()
        assertEquals(2, state.calls)
    }
    @Test fun backgroundPushUsesWorkerWithoutApplyingPayload() = runTest {
        val state = FakeState()
        var workers = 0
        val sync = SyncCoordinator(state, object : AppVisibility { override val isForeground = false },
            object : BackgroundStateRefresher { override fun enqueueRefresh() { workers++ } }, backgroundScope)
        sync.onRemoteMessage(mapOf("type" to "workcode_sync"))
        runCurrent()
        assertEquals(1, workers); assertEquals(0, state.calls)
    }
    @Test fun topicPushInForegroundIsJitteredButPerUserPushIsImmediate() = runTest {
        val state = FakeState()
        val sync = SyncCoordinator(state, object : AppVisibility { override val isForeground = true },
            object : BackgroundStateRefresher { override fun enqueueRefresh() {} }, backgroundScope,
            topicJitterMillis = { 5_000L })
        sync.onRemoteMessage(mapOf("type" to "workcode_sync"), fromTopic = true)
        runCurrent()
        assertEquals(0, state.calls)
        advanceTimeBy(5_001); runCurrent()
        assertEquals(1, state.calls)
        sync.onRemoteMessage(mapOf("type" to "state_changed", "reason" to "workcode"))
        runCurrent()
        assertEquals(2, state.calls)
    }
    @Test fun concurrentSignalsCoalesceAndGetFollowupRefresh() = runTest {
        val state = FakeState()
        val release = CompletableDeferred<Unit>()
        state.block = release
        val sync = SyncCoordinator(state, object : AppVisibility { override val isForeground = true },
            object : BackgroundStateRefresher { override fun enqueueRefresh() {} }, backgroundScope)
        sync.onAppForeground(); runCurrent()
        repeat(5) { sync.onRemoteMessage(mapOf("type" to "state_changed", "reason" to "attendance")) }
        assertEquals(1, state.calls)
        state.block = null; release.complete(Unit); runCurrent()
        assertEquals(2, state.calls)
    }
    private class FakeState : AttendanceStateRepository {
        override val state = MutableStateFlow<AttendanceState?>(null)
        override val error = MutableStateFlow<AttendanceStateResult.Error?>(null)
        var calls = 0
        var block: CompletableDeferred<Unit>? = null
        override suspend fun refresh(minIntervalMillis: Long): AttendanceStateResult {
            calls++; block?.await()
            return AttendanceStateResult.Error("offline")
        }
        override fun clear() { state.value = null }
    }
}
