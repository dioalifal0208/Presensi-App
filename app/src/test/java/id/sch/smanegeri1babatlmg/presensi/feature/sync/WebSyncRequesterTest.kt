package id.sch.smanegeri1babatlmg.presensi.feature.sync

import id.sch.smanegeri1babatlmg.presensi.core.network.api.SyncApi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Response
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class WebSyncRequesterTest {
    private var now = 0L
    private var calls = 0
    private var failing = false
    private val api = object : SyncApi {
        override suspend fun requestWebSync(): Response<Unit> {
            calls++
            if (failing) throw IOException("offline")
            return Response.success(Unit)
        }
    }
    private val scope = TestScope(StandardTestDispatcher())
    private val requester = WebSyncRequester(api, scope) { now }

    @Test
    fun repeatedPullsWithinCooldownSendOnce() {
        requester.request()
        now += 2_000
        requester.request()
        scope.advanceUntilIdle()

        assertEquals(1, calls)

        now += WebSyncRequester.COOLDOWN_MILLIS
        requester.request()
        scope.advanceUntilIdle()

        assertEquals(2, calls)
    }

    @Test
    fun networkFailureIsSwallowed() {
        failing = true

        requester.request()
        scope.advanceUntilIdle()

        assertEquals(1, calls)
    }
}
