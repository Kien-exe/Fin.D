package com.haitech.find.features.officer.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haitech.find.core.common.UiState
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.toUiMessage
import com.haitech.find.features.officer.domain.contract.CustomerSummary
import com.haitech.find.features.officer.domain.contract.CustomerProfileChangeRequest
import com.haitech.find.features.officer.domain.contract.OfficerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OfficerViewModel
    @Inject
    constructor(
        private val officerRepository: OfficerRepository,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow<UiState<List<CustomerSummary>>>(UiState.Loading)
        val uiState: StateFlow<UiState<List<CustomerSummary>>> = _uiState.asStateFlow()

        private val _selectedCustomerIds = MutableStateFlow<Set<String>>(emptySet())
        val selectedCustomerIds: StateFlow<Set<String>> = _selectedCustomerIds.asStateFlow()
        private val _profileChangeRequests = MutableStateFlow<List<CustomerProfileChangeRequest>>(emptyList())
        val profileChangeRequests: StateFlow<List<CustomerProfileChangeRequest>> = _profileChangeRequests.asStateFlow()
        private val _requestFeedback = MutableStateFlow<String?>(null)
        val requestFeedback: StateFlow<String?> = _requestFeedback.asStateFlow()

        init {
            loadCustomers()
            observeProfileChangeRequests()
        }

        private fun observeProfileChangeRequests() {
            viewModelScope.launch {
                officerRepository.observeProfileChangeRequests()
                    .catch { exception -> _requestFeedback.value = exception.localizedMessage }
                    .collect { result ->
                        when (result) {
                            is FinDResult.Success -> _profileChangeRequests.value = result.data
                            is FinDResult.Failure -> _requestFeedback.value = result.error.toUiMessage()
                        }
                    }
            }
        }

        fun processProfileChangeRequest(requestId: String, approve: Boolean) {
            viewModelScope.launch {
                when (val result = officerRepository.processProfileChangeRequest(requestId, approve)) {
                    is FinDResult.Success ->
                        _requestFeedback.value = if (approve) "Đã duyệt yêu cầu cập nhật hồ sơ" else "Đã từ chối yêu cầu"
                    is FinDResult.Failure -> _requestFeedback.value = result.error.toUiMessage()
                }
            }
        }

        fun consumeRequestFeedback() {
            _requestFeedback.value = null
        }

        fun loadCustomers() {
            viewModelScope.launch {
                _uiState.value = UiState.Loading
                officerRepository
                    .observeCustomers()
                    .catch { exception ->
                        _uiState.value =
                            UiState.Error(
                                message = exception.localizedMessage ?: "Không thể tải danh sách khách hàng",
                            )
                    }
                    .collect { result ->
                        _uiState.value =
                            when (result) {
                                is FinDResult.Success ->
                                    if (result.data.isEmpty()) {
                                        UiState.Empty(
                                            message = "Chưa có khách hàng nào.",
                                            ctaLabel = "Tạo khách hàng đầu tiên",
                                        )
                                    } else {
                                        UiState.Success(result.data)
                                    }
                                is FinDResult.Failure -> UiState.Error(message = result.error.toUiMessage())
                            }
                    }
            }
        }

        fun toggleSelect(customerId: String) {
            _selectedCustomerIds.update { current ->
                if (customerId in current) current - customerId else current + customerId
            }
        }

        fun toggleSelectAll(customers: List<CustomerSummary>) {
            val allIds = customers.map { it.uid }.toSet()
            _selectedCustomerIds.update { current ->
                if (allIds.isNotEmpty() && current.containsAll(allIds)) {
                    current - allIds
                } else {
                    current + allIds
                }
            }
        }

        fun clearSelection() {
            _selectedCustomerIds.value = emptySet()
        }
    }
