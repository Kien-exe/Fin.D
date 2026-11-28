package com.haitech.find.features.account.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haitech.find.core.common.UiState
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.toUiMessage
import com.haitech.find.features.account.domain.contract.AccountRepository
import com.haitech.find.features.account.domain.contract.BankAccount
import com.haitech.find.features.auth.domain.usecase.GetCurrentUserUseCase
import com.haitech.find.features.transaction.domain.contract.TransactionItem
import com.haitech.find.features.transaction.domain.usecase.ObserveRecentTransactionsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Dữ liệu màn chi tiết realtime: tài khoản + giao dịch gần nhất. */
data class AccountDetailWithHistory(
    val account: BankAccount,
    val recentTransactions: List<TransactionItem>,
)

/**
 * Tải chi tiết 1 tài khoản theo [accountId] từ danh sách tài khoản của user hiện tại.
 * Dùng chung cho 3 màn Checking/Saving/Mortgage detail.
 */
@HiltViewModel
class AccountDetailViewModel
    @Inject
    constructor(
        private val accountRepository: AccountRepository,
        private val getCurrentUserUseCase: GetCurrentUserUseCase,
        private val observeRecentTransactionsUseCase: ObserveRecentTransactionsUseCase,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow<UiState<BankAccount>>(UiState.Loading)
        val uiState: StateFlow<UiState<BankAccount>> = _uiState.asStateFlow()

        private val _detailWithHistoryState =
            MutableStateFlow<UiState<AccountDetailWithHistory>>(UiState.Loading)
        val detailWithHistoryState: StateFlow<UiState<AccountDetailWithHistory>> =
            _detailWithHistoryState.asStateFlow()

        private var loadedAccountId: String? = null
        private var collectJob: Job? = null
        private var realtimeJob: Job? = null

        fun loadAccount(accountId: String) {
            if (loadedAccountId == accountId && collectJob?.isActive == true) return
            loadedAccountId = accountId
            collectJob?.cancel()
            collectJob =
                viewModelScope.launch {
                    val uid = getCurrentUserUseCase().first()?.uid
                    if (uid == null) {
                        _uiState.value = UiState.Error(message = "Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại")
                        return@launch
                    }
                    _uiState.value = UiState.Loading
                    accountRepository
                        .observeAccounts(uid)
                        .catch { exception ->
                            _uiState.value =
                                UiState.Error(
                                    message = exception.localizedMessage ?: "Không thể tải thông tin tài khoản",
                                )
                        }
                        .collect { result ->
                            _uiState.value =
                                when (result) {
                                    is FinDResult.Success -> {
                                        val account = result.data.firstOrNull { it.id == accountId }
                                        if (account == null) {
                                            UiState.Error(message = "Không tìm thấy tài khoản")
                                        } else {
                                            UiState.Success(account)
                                        }
                                    }
                                    is FinDResult.Failure -> UiState.Error(message = result.error.toUiMessage())
                                }
                        }
                }
        }

        /**
         * Realtime: combine `observeAccounts` (số dư tức thì sau mỗi giao dịch)
         * + `observeRecentTransactions` (dòng lịch sử mới nhất) cho màn Checking.
         */
        fun observeAccountAndRecentHistory(accountId: String) {
            if (realtimeJob?.isActive == true && loadedAccountId == accountId) return
            realtimeJob?.cancel()
            collectJob?.cancel()
            loadedAccountId = accountId
            realtimeJob =
                viewModelScope.launch {
                    val uid = getCurrentUserUseCase().first()?.uid
                    if (uid == null) {
                        _detailWithHistoryState.value =
                            UiState.Error(message = "Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại")
                        return@launch
                    }
                    _detailWithHistoryState.value = UiState.Loading

                    combine(
                        accountRepository.observeAccounts(uid),
                        observeRecentTransactionsUseCase(accountId),
                    ) { accountsResult, txResult ->
                        when {
                            accountsResult is FinDResult.Failure ->
                                UiState.Error(message = accountsResult.error.toUiMessage())
                            txResult is FinDResult.Failure ->
                                UiState.Error(message = txResult.error.toUiMessage())
                            else -> {
                                val account =
                                    (accountsResult as FinDResult.Success).data
                                        .firstOrNull { it.id == accountId }
                                if (account == null) {
                                    UiState.Error(message = "Không tìm thấy tài khoản")
                                } else {
                                    val txs =
                                        (txResult as FinDResult.Success).data
                                    UiState.Success(
                                        AccountDetailWithHistory(
                                            account = account,
                                            recentTransactions = txs,
                                        ),
                                    )
                                }
                            }
                        }
                    }.catch { exception ->
                        _detailWithHistoryState.value =
                            UiState.Error(
                                message = exception.localizedMessage ?: "Không thể tải thông tin tài khoản",
                            )
                    }.collect { _detailWithHistoryState.value = it }
                }
        }
    }
