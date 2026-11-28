package com.haitech.find.features.transaction.presentation.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haitech.find.core.common.UiState
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.toUiMessage
import com.haitech.find.features.transaction.domain.contract.PagedTransactions
import com.haitech.find.features.transaction.domain.contract.TransactionFilter
import com.haitech.find.features.transaction.domain.contract.TransactionItem
import com.haitech.find.features.transaction.domain.contract.TransactionType
import com.haitech.find.features.transaction.domain.usecase.GetTransactionHistoryUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TransactionHistoryViewModel
    @Inject
    constructor(
        private val getTransactionHistoryUseCase: GetTransactionHistoryUseCase,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow<UiState<List<TransactionItem>>>(UiState.Loading)
        val uiState: StateFlow<UiState<List<TransactionItem>>> = _uiState.asStateFlow()

        private val _filter = MutableStateFlow(TransactionFilter())
        val filter: StateFlow<TransactionFilter> = _filter.asStateFlow()

        private val _isLoadingMore = MutableStateFlow(false)
        val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

        private val _hasMore = MutableStateFlow(false)
        val hasMore: StateFlow<Boolean> = _hasMore.asStateFlow()

        private var nextCursorId: String? = null
        private var loadJob: Job? = null
        private val seenIds = mutableSetOf<String>()

        fun initFilter(accountId: String?) {
            _filter.update { it.copy(accountId = accountId) }
            refresh()
        }

        fun onSelectType(type: TransactionType?) {
            _filter.update { it.copy(type = type) }
            refresh()
        }

        fun applyDateRange(
            fromEpochMs: Long?,
            toEpochMs: Long?,
        ) {
            _filter.update { it.copy(fromEpochMs = fromEpochMs, toEpochMs = toEpochMs) }
            refresh()
        }

        fun clearFilters() {
            _filter.value = TransactionFilter(accountId = _filter.value.accountId)
            refresh()
        }

        fun refresh() {
            loadJob?.cancel()
            seenIds.clear()
            nextCursorId = null
            _hasMore.value = false
            loadFirstPage()
        }

        private fun loadFirstPage() {
            viewModelScope.launch {
                _uiState.value = UiState.Loading
                fetchPage(append = false)
            }
        }

        fun loadNextPage() {
            if (_isLoadingMore.value || !_hasMore.value || loadJob?.isActive == true) return
            loadJob =
                viewModelScope.launch {
                    fetchPage(append = true)
                }
        }

        private suspend fun fetchPage(append: Boolean) {
            _isLoadingMore.value = append
            when (val result = getTransactionHistoryUseCase(_filter.value, cursorId = nextCursorId)) {
                is FinDResult.Success -> handlePage(result.data, append)
                is FinDResult.Failure -> {
                    _isLoadingMore.value = false
                    _uiState.value = UiState.Error(message = result.error.toUiMessage())
                }
            }
            _isLoadingMore.value = false
        }

        private fun handlePage(
            page: PagedTransactions,
            append: Boolean,
        ) {
            // Deduplicate theo id — chống lặp bản ghi khi phân trang
            val newItems = page.items.filter { seenIds.add(it.id) }
            nextCursorId = page.nextCursorId
            _hasMore.value = page.hasMore && page.nextCursorId != null

            _uiState.value =
                if (append) {
                    val current = (_uiState.value as? UiState.Success)?.data.orEmpty()
                    val merged = current + newItems
                    if (merged.isEmpty()) UiState.Empty(message = "Không có giao dịch nào.") else UiState.Success(merged)
                } else {
                    if (newItems.isEmpty()) {
                        UiState.Empty(
                            message = "Không tìm thấy giao dịch phù hợp.",
                            ctaLabel = "Xóa bộ lọc",
                        )
                    } else {
                        UiState.Success(newItems)
                    }
                }
        }
    }
