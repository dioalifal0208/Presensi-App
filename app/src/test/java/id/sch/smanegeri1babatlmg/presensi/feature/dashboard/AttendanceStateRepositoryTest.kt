package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

import id.sch.smanegeri1babatlmg.presensi.core.network.api.WorkcodeApi
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.*
import id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider
import id.sch.smanegeri1babatlmg.presensi.feature.auth.FakeSecureTokenStorage
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import okhttp3.Headers
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceStateRepositoryTest {
    private fun body() = MeStateResponse("success", MeStateData(
        state_version = "v1", workcode_aktif = WorkcodeData(1, "Harian", "harian"),
        face = FaceStateDto(status = "approved", ready = true)))
    private fun notModified(): Response<MeStateResponse> = Response.error("".toResponseBody(),
        okhttp3.Response.Builder().request(Request.Builder().url("http://localhost/me/state").build())
            .protocol(Protocol.HTTP_1_1).code(304).message("Not Modified").build())

    @Test fun conditional304KeepsSnapshotAndDoesNotCallLegacyEndpoint() = runTest {
        val tags = mutableListOf<String?>()
        val api = object : WorkcodeApi by FakeWorkcodeApi() {
            override suspend fun getMeState(ifNoneMatch: String?, installationId: String?): Response<MeStateResponse> {
                tags += ifNoneMatch
                return if (tags.size == 1) Response.success(body(), Headers.headersOf("ETag", "\"v1\"")) else notModified()
            }
            override suspend fun getActiveWorkcode(): WorkcodeResponse = error("Legacy endpoint must not be used")
        }
        val storage = FakeSecureTokenStorage().also { it.saveToken("A") }
        val tokens = AuthTokenProvider().also { it.token = "A" }
        var time = 100L
        val repo = AttendanceStateRepositoryImpl(api, storage, tokens) { time }
        repo.refresh()
        val before = repo.state.value!!
        time = 200L
        val result = repo.refresh()
        assertTrue((result as AttendanceStateResult.Success).notModified)
        assertEquals(before.dashboard, repo.state.value!!.dashboard)
        assertSame(before.face, repo.state.value!!.face)
        assertEquals(listOf(null, "\"v1\""), tags)
    }
    @Test fun unexpected304RetriesWithoutETag() = runTest {
        var calls = 0
        val api = object : WorkcodeApi by FakeWorkcodeApi() {
            override suspend fun getMeState(ifNoneMatch: String?, installationId: String?): Response<MeStateResponse> {
                assertNull(ifNoneMatch)
                return if (++calls == 1) notModified() else Response.success(body())
            }
        }
        val storage = FakeSecureTokenStorage().also { it.saveToken("A") }
        val repo = AttendanceStateRepositoryImpl(api, storage, AuthTokenProvider())
        assertTrue(repo.refresh() is AttendanceStateResult.Success)
        assertEquals(2, calls)
    }
    @Test fun lateResponseCannotPublishIntoAnotherAccount() = runTest {
        val started = CompletableDeferred<Unit>(); val release = CompletableDeferred<Unit>()
        val tokens = AuthTokenProvider().also { it.token = "A" }
        val storage = FakeSecureTokenStorage().also { it.saveToken("A") }
        val api = object : WorkcodeApi by FakeWorkcodeApi() {
            override suspend fun getMeState(ifNoneMatch: String?, installationId: String?): Response<MeStateResponse> {
                started.complete(Unit); release.await(); return Response.success(body())
            }
        }
        val repo = AttendanceStateRepositoryImpl(api, storage, tokens)
        val request = async { repo.refresh() }
        started.await()
        tokens.token = "B"; storage.saveToken("B"); release.complete(Unit)
        assertTrue(request.await() is AttendanceStateResult.Error)
        assertNull(repo.state.value)
        assertEquals("B", tokens.token)
    }
    @Test fun failureKeepsLastStateBut404NeverFallsBack() = runTest {
        var failure = false
        val api = object : WorkcodeApi by FakeWorkcodeApi() {
            override suspend fun getMeState(ifNoneMatch: String?, installationId: String?) =
                if (!failure) Response.success(body()) else Response.error(404, "{}".toResponseBody())
            override suspend fun getActiveWorkcode(): WorkcodeResponse = error("Unexpected fallback")
        }
        val storage = FakeSecureTokenStorage().also { it.saveToken("A") }
        val tokens = AuthTokenProvider().also { it.token = "A" }
        val repo = AttendanceStateRepositoryImpl(api, storage, tokens)
        repo.refresh(); val old = repo.state.value
        failure = true
        assertTrue(repo.refresh() is AttendanceStateResult.Error)
        assertSame(old, repo.state.value)
        assertNotNull(repo.error.value)
        tokens.token = null
        assertNull(repo.state.value)
    }
}
