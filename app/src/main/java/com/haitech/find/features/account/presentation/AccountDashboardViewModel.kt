package com.haitech.find.features.account.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haitech.find.core.common.UiState
import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.account.domain.contract.AccountRepository
import com.haitech.find.features.account.domain.contract.BankAccount
import com.haitech.find.features.auth.domain.usecase.GetCurrentUserUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AccountDashboardViewModel
    @Inject
    constructor(
        private val accountRepository: AccountRepository,
        private val getCurrentUserUseCase: GetCurrentUserUseCase,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow<UiState<List<BankAccount>>>(UiState.Loading)
        val uiState: StateFlow<UiState<List<BankAccount>>> = _uiState.asStateFlow()
        private val _userName = MutableStateFlow("bạn")
        val userName: StateFlow<String> = _userName.asStateFlow()

        init {
            loadAccounts()
            observeCurrentUser()
        }

        private fun observeCurrentUser() {
            viewModelScope.launch {
                getCurrentUserUseCase().collect { user ->
                    _userName.value = user?.fullName?.trim()?.takeIf { it.isNotEmpty() } ?: "bạn"
                }
            }
        }

        fun loadAccounts(userId: String = "") {
            viewModelScope.launch {
                // Resolve uid thật từ phiên đăng nhập — không hardcode id giả
                val targetUid =
                    userId.ifBlank { getCurrentUserUseCase().first()?.uid.orEmpty() }
                if (targetUid.isEmpty()) {
                    _uiState.value = UiState.Error(message = "Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại")
                    return@launch
                }
                _uiState.value = UiState.Loading
                accountRepository
                    .observeAccounts(targetUid)
                    .catch { exception ->
                        _uiState.value =
                            UiState.Error(
                                message = exception.localizedMessage ?: "Không thể kết nối đến máy chủ ngân hàng",
                            )
                    }
                    .collect { result ->
                        _uiState.value =
                            when (result) {
                                is FinDResult.Success ->
                                    if (result.data.isEmpty()) {
                                        UiState.Empty(
                                            message = "Bạn chưa có tài khoản ngân hàng nào.",
                                            ctaLabel = "Mở tài khoản ngay",
                                        )
                                    } else {
                                        UiState.Success(result.data)
                                    }
                                is FinDResult.Failure -> UiState.Error(message = result.error.toUiMessage())
                            }
                    }
            }
        }

        fun retry() {
            loadAccounts()
        }
    }

private fun FinDError.toUiMessage(): String =
    when (this) {
        FinDError.NetworkUnavailable -> "Mạng không khả dụng"
        FinDError.UnauthorizedRole -> "Bạn không có quyền thực hiện thao tác này"
        FinDError.InsufficientBalance -> "Số dư không đủ để thực hiện giao dịch"
        FinDError.InvalidOrExpiredOtp -> "Mã OTP không hợp lệ hoặc đã hết hạn"
        FinDError.InvalidTransactionPin -> "Mã PIN giao dịch không đúng"
        FinDError.OtpRateLimited -> "Bạn đã yêu cầu OTP quá nhiều lần, vui lòng thử lại sau"
        FinDError.EkycRequired -> "Bạn cần hoàn tất eKYC để tiếp tục"
        FinDError.DuplicateTransaction -> "Giao dịch trùng lặp đã bị chặn"
        is FinDError.PermissionDenied -> "Bạn không có quyền: $permission"
        is FinDError.Unknown -> message
    }

// Backward compatibility alias
typealias AccountViewModel = AccountDashboardViewModel
