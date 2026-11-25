package com.haitech.find.features.account.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haitech.find.core.common.UiState
import com.haitech.find.features.account.domain.model.BankAccount
import com.haitech.find.features.account.domain.repository.AccountRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AccountDashboardViewModel @Inject constructor(
    private val accountRepository: AccountRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<UiState<List<BankAccount>>>(UiState.Loading)
    val uiState: StateFlow<UiState<List<BankAccount>>> = _uiState.asStateFlow()

    init {
        loadAccounts()
    }

    fun loadAccounts(userId: String = "current_user") {
        viewModelScope.launch {
            _uiState.value = UiState.Loading
            accountRepository.observeAccounts(userId)
                .catch { exception ->
                    _uiState.value = UiState.Error(
                        message = exception.localizedMessage ?: "Không thể kết nối đến máy chủ ngân hàng"
                    )
                }
                .collect { result ->
                    result.fold(
                        onSuccess = { accounts ->
                            if (accounts.isEmpty()) {
                                _uiState.value = UiState.Empty(
                                    message = "Bạn chưa có tài khoản ngân hàng nào.",
                                    ctaLabel = "Mở tài khoản ngay"
                                )
                            } else {
                                _uiState.value = UiState.Success(accounts)
                            }
                        },
                        onFailure = { error ->
                            _uiState.value = UiState.Error(
                                message = error.localizedMessage ?: "Đã xảy ra lỗi khi tải danh sách tài khoản"
                            )
                        }
                    )
                }
        }
    }

    fun retry() {
        loadAccounts()
    }
}

// Backward compatibility alias
typealias AccountViewModel = AccountDashboardViewModel

