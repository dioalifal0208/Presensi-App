package id.sch.smanegeri1babatlmg.presensi.feature.history

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val historyRepository: HistoryRepository
) : ViewModel() {

    var items by mutableStateOf<List<HistoryItem>>(emptyList())
        private set

    var isLoading by mutableStateOf(false)
        private set

    var isLoadingMore by mutableStateOf(false)
        private set

    /** Memuat ulang saat daftar sudah tampil (tarik ke bawah); daftar lama tetap terlihat. */
    var isRefreshing by mutableStateOf(false)
        private set

    var canLoadMore by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    private val _sessionExpiredEvent = MutableSharedFlow<String>()
    val sessionExpiredEvent: SharedFlow<String> = _sessionExpiredEvent.asSharedFlow()

    private var currentPage = 1
    private var lastLoadedAtMillis = 0L

    init {
        loadInitial()
    }

    fun loadInitial(forceRefresh: Boolean = false) {
        if (isLoading || isRefreshing) return
        if (!forceRefresh && items.isNotEmpty() &&
            System.currentTimeMillis() - lastLoadedAtMillis < HISTORY_REFRESH_INTERVAL_MILLIS
        ) return
        isLoading = items.isEmpty()
        isRefreshing = forceRefresh && items.isNotEmpty()
        viewModelScope.launch {
            errorMessage = null
            currentPage = 1
            when (val result = historyRepository.getHistory(currentPage)) {
                is HistoryResult.Success -> {
                    items = result.data.items
                    canLoadMore = result.data.canLoadMore
                    lastLoadedAtMillis = System.currentTimeMillis()
                }
                is HistoryResult.Error -> {
                    if (result.isUnauthorized) {
                        _sessionExpiredEvent.emit(result.message)
                    } else {
                        errorMessage = result.message
                    }
                }
            }
            isLoading = false
            isRefreshing = false
        }
    }

    fun loadMore() {
        if (isLoadingMore || !canLoadMore) return
        viewModelScope.launch {
            isLoadingMore = true
            val nextPage = currentPage + 1
            when (val result = historyRepository.getHistory(nextPage)) {
                is HistoryResult.Success -> {
                    items = items + result.data.items
                    canLoadMore = result.data.canLoadMore
                    currentPage = nextPage
                }
                is HistoryResult.Error -> {
                    if (result.isUnauthorized) {
                        _sessionExpiredEvent.emit(result.message)
                    } else {
                        // Keep the error message for snackbar if needed, 
                        // but do not overwrite list
                        errorMessage = result.message
                    }
                }
            }
            isLoadingMore = false
        }
    }

    private companion object {
        const val HISTORY_REFRESH_INTERVAL_MILLIS = 5 * 60 * 1000L
    }
}
