package id.sch.smanegeri1babatlmg.presensi.feature.leave

import id.sch.smanegeri1babatlmg.presensi.core.network.dto.LeaveRequestFields
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.LeaveRequestReceipt
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.UserData
import id.sch.smanegeri1babatlmg.presensi.feature.auth.AuthRepository
import id.sch.smanegeri1babatlmg.presensi.feature.auth.AuthResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class LeaveViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var repository: FakeLeaveRepository
    private lateinit var authRepository: FakeAuthRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository = FakeLeaveRepository()
        authRepository = FakeAuthRepository()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun historyLoadingAndSuccess_updatesLoadingAndItems() = runTest {
        val historyDeferred = CompletableDeferred<LeaveHistoryResult>()
        repository.historyHandler = { _, _ -> historyDeferred.await() }
        val viewModel = LeaveViewModel(repository, authRepository)

        runCurrent()
        assertTrue(viewModel.isHistoryLoading)

        historyDeferred.complete(
            LeaveHistoryResult.Success(
                LeaveHistoryPage(
                    items = listOf(historyItem()),
                    currentPage = 1,
                    lastPage = 1,
                    total = 1
                )
            )
        )
        advanceUntilIdle()

        assertFalse(viewModel.isHistoryLoading)
        assertEquals(1, viewModel.historyItems.size)
        assertEquals("Presensi Harian", viewModel.historyItems.single().workcodeName)
    }

    @Test
    fun submitSuccess_setsPendingReceiptAndRefreshesHistory() = runTest {
        repository.submitResult = LeaveSubmissionResult.Success(
            LeaveRequestReceipt(
                id = 42,
                tipe_izin = "izin_penuh",
                jenis_izin = "izin_sakit",
                tanggal = "2026-10-01",
                izin_lebih_dari_satu_hari = false,
                keterangan = "Sakit",
                status_approval = "pending",
                has_dokumen = true
            )
        )
        val viewModel = LeaveViewModel(repository, authRepository)
        advanceUntilIdle()

        viewModel.submit(validSubmission())
        advanceUntilIdle()

        assertTrue(viewModel.hasSucceeded)
        assertEquals("pending", viewModel.receipt?.status_approval)
        assertEquals(2, repository.historyCalls)
        assertFalse(viewModel.canRetry)
    }

    @Test
    fun invalidSubmission_showsValidationWithoutRequest() = runTest {
        val viewModel = LeaveViewModel(repository, authRepository)
        advanceUntilIdle()

        viewModel.submit(validSubmission(description = " "))
        advanceUntilIdle()

        assertEquals("Keterangan wajib diisi.", viewModel.message)
        assertTrue(repository.submittedKeys.isEmpty())
    }

    @Test
    fun http422_showsBackendMessageAndDoesNotOfferRetry() = runTest {
        repository.submitResult = LeaveSubmissionResult.DefinitiveError(
            message = "Tanggal izin bertumpang tindih.",
            httpCode = 422
        )
        val viewModel = LeaveViewModel(repository, authRepository)
        advanceUntilIdle()

        viewModel.submit(validSubmission())
        advanceUntilIdle()

        assertEquals("Tanggal izin bertumpang tindih.", viewModel.message)
        assertFalse(viewModel.canRetry)
    }

    @Test
    fun http403_showsAccessErrorAndDoesNotOfferRetry() = runTest {
        repository.submitResult = LeaveSubmissionResult.DefinitiveError(
            message = "Akun bukan peserta.",
            httpCode = 403
        )
        val viewModel = LeaveViewModel(repository, authRepository)
        advanceUntilIdle()

        viewModel.submit(validSubmission())
        advanceUntilIdle()

        assertEquals("Akun bukan peserta.", viewModel.message)
        assertFalse(viewModel.canRetry)
    }

    @Test
    fun networkFailure_retryReusesIdempotencyKey() = runTest {
        repository.submitHandler = { _, attempt ->
            if (attempt == 1) throw IOException("network")
            LeaveSubmissionResult.Success(null)
        }
        val viewModel = LeaveViewModel(repository, authRepository)
        advanceUntilIdle()

        viewModel.submit(validSubmission())
        advanceUntilIdle()
        assertTrue(viewModel.canRetry)
        val firstKey = repository.submittedKeys.first()

        viewModel.retry()
        advanceUntilIdle()

        assertEquals(listOf(firstKey, firstKey), repository.submittedKeys)
        assertTrue(viewModel.hasSucceeded)
        assertFalse(viewModel.canRetry)
    }

    @Test
    fun newSubmissionAfterSuccessUsesNewIdempotencyKey() = runTest {
        val viewModel = LeaveViewModel(repository, authRepository)
        advanceUntilIdle()
        viewModel.submit(validSubmission())
        advanceUntilIdle()
        viewModel.clearSuccess()
        viewModel.submit(validSubmission())
        advanceUntilIdle()

        assertEquals(2, repository.submittedKeys.size)
        assertTrue(repository.submittedKeys[0] != repository.submittedKeys[1])
    }

    private fun validSubmission(description: String = "Sakit") = LeaveSubmission(
        fields = LeaveRequestFields(
            tipe_izin = "izin_penuh",
            jenis_izin = "izin_sakit",
            keterangan = description,
            tanggal = "2026-10-01",
            izin_lebih_dari_satu_hari = false
        ),
        document = LeaveDocument(
            bytes = byteArrayOf(1, 2, 3),
            fileName = "surat.pdf",
            mimeType = "application/pdf"
        )
    )

    private fun historyItem() = LeaveHistoryItem(
        id = 1,
        type = "izin_penuh",
        kind = "izin_sakit",
        startDate = "2026-10-01",
        isMultiDay = false,
        endDate = null,
        description = "Sakit",
        status = "pending",
        hasDocument = true,
        participantName = "Peserta",
        participantId = "123",
        workcodeName = "Presensi Harian"
    )

    private class FakeLeaveRepository : LeaveRepository {
        var historyCalls = 0
        var historyHandler: suspend (Int, LeaveHistoryFilter) -> LeaveHistoryResult =
            { page, _ ->
                LeaveHistoryResult.Success(
                    LeaveHistoryPage(emptyList(), page, page, 0)
                )
            }
        var submitResult: LeaveSubmissionResult =
            LeaveSubmissionResult.Success(null)
        var submitHandler: suspend (String, Int) -> LeaveSubmissionResult =
            { _, _ -> submitResult }
        val submittedKeys = mutableListOf<String>()

        private var submitAttempt = 0

        override suspend fun submit(
            idempotencyKey: String,
            submission: LeaveSubmission
        ): LeaveSubmissionResult {
            submittedKeys += idempotencyKey
            submitAttempt++
            return submitHandler(idempotencyKey, submitAttempt)
        }

        override suspend fun getHistory(
            page: Int,
            filter: LeaveHistoryFilter
        ): LeaveHistoryResult {
            historyCalls++
            return historyHandler(page, filter)
        }
    }

    private class FakeAuthRepository : AuthRepository {
        override suspend fun login(login: String, password: String): AuthResult<Unit> =
            AuthResult.Success(Unit)

        override suspend fun checkSession(): AuthResult<UserData> =
            AuthResult.Success(UserData(id = 1, role = "participant"))

        override suspend fun logout(): AuthResult<Unit> = AuthResult.Success(Unit)

        override suspend fun hasToken(): Boolean = true

        override suspend fun clearSession() = Unit
    }
}
