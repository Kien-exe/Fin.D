package com.haitech.find.features.ekyc.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haitech.find.core.common.UiState
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.toUiMessage
import com.haitech.find.features.ekyc.domain.contract.EkycQueueItem
import com.haitech.find.features.ekyc.domain.usecase.ApproveCustomersEkycUseCase
import com.haitech.find.features.ekyc.domain.usecase.ObserveEkycQueueUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** ViewModel hàng đợi eKYC của Officer: Data Table + bulk select + duyệt hàng loạt. */
@HiltViewModel
class OfficerEkycQueueViewModel
    @Inject
    constructor(
        private val observeEkycQueueUseCase: ObserveEkycQueueUseCase,
        private val approveCustomersEkycUseCase: ApproveCustomersEkycUseCase,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow<UiState<List<EkycQueueItem>>>(UiState.Loading)
        val uiState: StateFlow<UiState<List<EkycQueueItem>>> = _uiState.asStateFlow()

        private val _selectedIds = MutableStateFlow<Set<String>>(emptySet())
        val selectedIds: StateFlow<Set<String>> = _selectedIds.asStateFlow()

        private val _toastMessage = MutableStateFlow<String?>(null)
        val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

        private var queueJob: kotlinx.coroutines.Job? = null

        init {
            loadQueue()
        }

        fun loadQueue() {
            queueJob?.cancel()
            queueJob =
                viewModelScope.launch {
                    observeEkycQueueUseCase().collect { result ->
                        _uiState.value =
                            when (result) {
                                is FinDResult.Success ->
                                    if (result.data.isEmpty()) {
                                        UiState.Empty("Không có hồ sơ eKYC nào trong hàng đợi")
                                    } else {
                                        UiState.Success(result.data)
                                    }
                                is FinDResult.Failure -> UiState.Error(result.error.toUiMessage())
                            }
                    }
                }
        }

        fun toggleSelect(customerUid: String) {
            _selectedIds.value =
                if (customerUid in _selectedIds.value) {
                    _selectedIds.value - customerUid
                } else {
                    _selectedIds.value + customerUid
                }
        }

        fun toggleSelectAll(queue: List<EkycQueueItem>) {
            val queueIds = queue.map { it.customerUid }.toSet()
            _selectedIds.value =
                if (_selectedIds.value.containsAll(queueIds)) {
                    _selectedIds.value - queueIds
                } else {
                    _selectedIds.value + queueIds
                }
        }

        fun approveSelected() {
            val uids = _selectedIds.value.toList()
            if (uids.isEmpty()) return
            viewModelScope.launch {
                when (val result = approveCustomersEkycUseCase(uids)) {
                    is FinDResult.Success -> {
                        _selectedIds.value = emptySet()
                        _toastMessage.value = "Đã duyệt ${uids.size} hồ sơ eKYC"
                        loadQueue()
                    }
                    is FinDResult.Failure -> _toastMessage.value = result.error.toUiMessage()
                }
            }
        }

        fun clearToast() {
            _toastMessage.value = null
        }
    }
