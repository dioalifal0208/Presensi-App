package id.sch.smanegeri1babatlmg.presensi.feature.history

import id.sch.smanegeri1babatlmg.presensi.core.network.dto.HistoryItemDto
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.HistoryMetaDto
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.HistoryResponse
import id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider
import id.sch.smanegeri1babatlmg.presensi.feature.auth.FakeSecureTokenStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {

    private lateinit var fakeApi: FakeHistoryApi
    private lateinit var fakeStorage: FakeSecureTokenStorage
    private lateinit var tokenProvider: AuthTokenProvider
    private lateinit var repository: HistoryRepositoryImpl
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        fakeApi = FakeHistoryApi()
        fakeStorage = FakeSecureTokenStorage()
        tokenProvider = AuthTokenProvider()
        repository = HistoryRepositoryImpl(fakeApi, fakeStorage, tokenProvider)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun loadInitial_success_updatesItemsAndCanLoadMore() = runTest {
        val dto = HistoryItemDto(id = 1)
        fakeApi.historyResult = Result.success(
            HistoryResponse("success", listOf(dto), HistoryMetaDto(1, 2, 15, 20))
        )
        val viewModel = HistoryViewModel(repository)
        
        // init triggers loadInitial
        testDispatcher.scheduler.advanceUntilIdle()

        assertFalse(viewModel.isLoading)
        assertNull(viewModel.errorMessage)
        assertEquals(1, viewModel.items.size)
        assertTrue(viewModel.canLoadMore)
    }

    @Test
    fun loadMore_success_appendsItems() = runTest {
        val dto1 = HistoryItemDto(id = 1)
        fakeApi.historyResult = Result.success(
            HistoryResponse("success", listOf(dto1), HistoryMetaDto(1, 2, 15, 20))
        )
        val viewModel = HistoryViewModel(repository)
        testDispatcher.scheduler.advanceUntilIdle()

        val dto2 = HistoryItemDto(id = 2)
        fakeApi.historyResult = Result.success(
            HistoryResponse("success", listOf(dto2), HistoryMetaDto(2, 2, 15, 20))
        )
        
        viewModel.loadMore()
        testDispatcher.scheduler.advanceUntilIdle()

        assertFalse(viewModel.isLoadingMore)
        assertEquals(2, viewModel.items.size)
        assertFalse(viewModel.canLoadMore)
    }

    @Test
    fun loadInitial_networkError_showsErrorMessage() = runTest {
        fakeApi.historyResult = Result.failure(IOException())
        val viewModel = HistoryViewModel(repository)
        
        testDispatcher.scheduler.advanceUntilIdle()

        assertFalse(viewModel.isLoading)
        assertEquals("Tidak dapat terhubung ke server.", viewModel.errorMessage)
        assertTrue(viewModel.items.isEmpty())
    }
}
