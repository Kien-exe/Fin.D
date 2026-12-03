package com.haitech.find.features.account.presentation.officer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haitech.find.core.common.UiState
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.toUiMessage
import com.haitech.find.features.account.domain.contract.AccountRepository
import com.haitech.find.features.account.domain.contract.BankAccount
import com.haitech.find.features.account.domain.usecase.UpdateSavingInterestRateUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Officer điều chỉnh lãi suất SAVING: load toàn bộ tài khoản tiết kiệm,
 * hỗ trợ chọn đơn/bulk và áp dụng lãi suất mới qua [UpdateSavingInterestRateUseCase].
 */
@HiltViewModel
class OfficerInterestRateViewModel
    @Inject
    constructor(
        private val accountRepository: AccountRepository,
        private val updateSavingInterestRateUseCase: UpdateSavingInterestRateUseCase,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow<UiState<List<BankAccount>>>(UiState.Loading)
        val uiState: StateFlow<UiState<List<BankAccount>>> = _uiState.asStateFlow()

        private val _selectedAccountIds = MutableStateFlow<Set<String>>(emptySet())
        val selectedAccountIds: StateFlow<Set<String>> = _selectedAccountIds.asStateFlow()

        private val _feedback = MutableStateFlow<String?>(null)
        val feedback: StateFlow<String?> = _feedback.asStateFlow()

        private val _isApplying = MutableStateFlow(false)
        val isApplying: StateFlow<Boolean> = _isApplying.asStateFlow()

        init {
            loadSavingAccounts()
        }

        fun loadSavingAccounts() {
            viewModelScope.launch {
                _uiState.value = UiState.Loading
                accountRepository
                    .observeSavingAccounts()
                    .catch { exception ->
                        _uiState.value =
                            UiState.Error(
                                message = exception.localizedMessage ?: "Không thể tải danh sách lãi suất",
                            )
                    }
                    .collect { result ->
                        _uiState.value =
                            when (result) {
                                is FinDResult.Success ->
                                    if (result.data.isEmpty()) {
                                        UiState.Empty(message = "Chưa có tài khoản tiết kiệm nào.")
                                    } else {
                                        UiState.Success(result.data)
                                    }
                                is FinDResult.Failure -> UiState.Error(message = result.error.toUiMessage())
                            }
                    }
            }
        }

        fun toggleSelect(accountId: String) {
            _selectedAccountIds.update { current ->
                if (accountId in current) current - accountId else current + accountId
            }
        }

        fun selectSingle(accountId: String) {
            _selectedAccountIds.value = setOf(accountId)
        }

        fun toggleSelectAll(accounts: List<BankAccount>) {
            val allIds = accounts.map { it.id }.toSet()
            _selectedAccountIds.update { current ->
                if (current.containsAll(allIds)) current - allIds else current + allIds
            }
        }

        fun clearSelection() {
            _selectedAccountIds.value = emptySet()
        }

        /** Áp dụng cùng 1 mức lãi suất mới cho toàn bộ tài khoản đang chọn (bulk). */
        fun applyNewRateToSelected(newRatePercent: Double) {
            val targets = _selectedAccountIds.value
            if (targets.isEmpty() || _isApplying.value) return
            viewModelScope.launch {
                _isApplying.value = true
                var successCount = 0
                var firstError: String? = null
                targets.forEach { accountId ->
                    when (val result = updateSavingInterestRateUseCase(accountId, newRatePercent)) {
                        is FinDResult.Success -> successCount++
                        is FinDResult.Failure -> if (firstError == null) firstError = result.error.toUiMessage()
                    }
                }
                _isApplying.value = false
                _feedback.value =
                    firstError?.let { "Thành công $successCount/${targets.size}. Lỗi đầu tiên: $it" }
                        ?: "Đã cập nhật lãi suất cho $successCount tài khoản"
                _selectedAccountIds.value = emptySet()
            }
        }

        fun consumeFeedback() {
            _feedback.value = null
        }
    }
