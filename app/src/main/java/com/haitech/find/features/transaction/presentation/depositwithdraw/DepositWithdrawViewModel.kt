package com.haitech.find.features.transaction.presentation.depositwithdraw

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haitech.find.core.common.UiState
import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.Money
import com.haitech.find.core.domain.toUiMessage
import com.haitech.find.features.account.domain.contract.AccountRepository
import com.haitech.find.features.account.domain.contract.BankAccount
import com.haitech.find.features.auth.domain.usecase.GetCurrentUserUseCase
import com.haitech.find.features.transaction.domain.contract.TransactionRepository
import com.haitech.find.features.transaction.domain.contract.TransactionType
import com.haitech.find.features.transaction.domain.contract.TransferRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

enum class DepositWithdrawStep { FORM, OTP }

@HiltViewModel
class DepositWithdrawViewModel
    @Inject
    constructor(
        private val accountRepository: AccountRepository,
        private val transactionRepository: TransactionRepository,
        private val getCurrentUserUseCase: GetCurrentUserUseCase,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow<UiState<BankAccount>>(UiState.Loading)
        val uiState: StateFlow<UiState<BankAccount>> = _uiState.asStateFlow()

        private val _step = MutableStateFlow(DepositWithdrawStep.FORM)
        val step: StateFlow<DepositWithdrawStep> = _step.asStateFlow()

        private val _amountInput = MutableStateFlow("")
        val amountInput: StateFlow<String> = _amountInput.asStateFlow()

        private val _amountError = MutableStateFlow<String?>(null)
        val amountError: StateFlow<String?> = _amountError.asStateFlow()

        private val _otpError = MutableStateFlow<String?>(null)
        val otpError: StateFlow<String?> = _otpError.asStateFlow()

        private val _isSubmitting = MutableStateFlow(false)
        val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

        private val _isSuccess = MutableStateFlow(false)
        val isSuccess: StateFlow<Boolean> = _isSuccess.asStateFlow()

        /** Toast message (FinDToastHost tự ẩn sau 3s). */
        private val _toastMessage = MutableStateFlow<String?>(null)
        val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

        /** Mã OTP debug — CHỈ có giá trị khi function chạy trên Emulator. */
        private val _devOtpCode = MutableStateFlow<String?>(null)
        val devOtpCode: StateFlow<String?> = _devOtpCode.asStateFlow()

        private var accountId: String = ""
        private var isDeposit: Boolean = true
        private var account: BankAccount? = null
        private var loadJob: Job? = null

        /** idempotencyKey sinh 1 lần mỗi phiên giao dịch — chống double-spending khi retry/mạng chập chờn. */
        private var idempotencyKey: String = UUID.randomUUID().toString()

        fun loadAccount(
            targetAccountId: String,
            deposit: Boolean,
        ) {
            accountId = targetAccountId
            isDeposit = deposit
            loadJob?.cancel()
            loadJob =
                viewModelScope.launch {
                    val uid = getCurrentUserUseCase().first()?.uid
                    if (uid == null) {
                        _uiState.value = UiState.Error(message = "Phiên đăng nhập đã hết hạn")
                        return@launch
                    }
                    _uiState.value = UiState.Loading
                    accountRepository.observeAccounts(uid).collect { result ->
                        _uiState.value =
                            when (result) {
                                is FinDResult.Success -> {
                                    val found = result.data.firstOrNull { it.id == accountId }
                                    account = found
                                    if (found == null) {
                                        UiState.Error(message = "Không tìm thấy tài khoản")
                                    } else {
                                        UiState.Success(found)
                                    }
                                }
                                is FinDResult.Failure -> UiState.Error(message = result.error.toUiMessage())
                            }
                    }
                }
        }

        fun onAmountChange(value: String) {
            // Chỉ cho phép chữ số
            val digits = value.filter { it.isDigit() }
            _amountInput.value = digits
            _amountError.value = null
        }

        /** Validate số tiền + số dư, sau đó gọi requestOtp và mở bước OTP. */
        fun proceedToOtp() {
            val current = account ?: return
            val amountVnd = _amountInput.value.toLongOrNull() ?: 0L
            when {
                amountVnd < MIN_AMOUNT_VND -> {
                    _amountError.value = "Số tiền tối thiểu là ${MIN_AMOUNT_VND / 1_000} nghìn ₫"
                    return
                }
                !isDeposit && amountVnd > current.balance.amountVnd -> {
                    _amountError.value = "Số dư không đủ (còn ${current.balance.formatVnd()})"
                    return
                }
            }
            if (_isSubmitting.value) return
            viewModelScope.launch {
                _isSubmitting.value = true
                when (val result = transactionRepository.requestOtp(idempotencyKey)) {
                    is FinDResult.Success -> {
                        _isSubmitting.value = false
                        _otpError.value = null
                        _devOtpCode.value = result.data.devOtpCode
                        _step.value = DepositWithdrawStep.OTP
                    }
                    is FinDResult.Failure -> {
                        _isSubmitting.value = false
                        showError(result.error, isOtpPhase = false)
                    }
                }
            }
        }

        fun confirmTransaction(otpCode: String) {
            val current = account ?: return
            if (_isSubmitting.value || otpCode.length != OTP_LENGTH) return
            val amountVnd = _amountInput.value.toLongOrNull() ?: return
            viewModelScope.launch {
                _isSubmitting.value = true
                val request =
                    TransferRequest(
                        // DEPOSIT/WITHDRAW đều thao tác trên chính tài khoản này
                        // (function `executeAtomicTransaction` đọc `fromAccountId` = docId accounts).
                        fromAccountId = current.id,
                        toAccountNumber = current.accountNumber,
                        amount = Money(amountVnd),
                        type = if (isDeposit) TransactionType.DEPOSIT else TransactionType.WITHDRAW,
                        note = if (isDeposit) "Nạp tiền mặt" else "Rút tiền mặt",
                        otpCode = otpCode,
                        idempotencyKey = idempotencyKey,
                    )
                when (val result = transactionRepository.executeAtomicTransaction(request)) {
                    is FinDResult.Success -> {
                        _isSubmitting.value = false
                        _isSuccess.value = true
                        _toastMessage.value = "Giao dịch thành công!"
                        _devOtpCode.value = null
                        // Phiên mới → key mới cho giao dịch tiếp theo
                        idempotencyKey = UUID.randomUUID().toString()
                    }
                    is FinDResult.Failure -> {
                        _isSubmitting.value = false
                        showError(result.error, isOtpPhase = true)
                    }
                }
            }
        }

        fun onResendOtp() {
            if (_isSubmitting.value) return
            viewModelScope.launch {
                _isSubmitting.value = true
                when (val result = transactionRepository.requestOtp(idempotencyKey)) {
                    is FinDResult.Success -> {
                        _isSubmitting.value = false
                        _devOtpCode.value = result.data.devOtpCode
                    }
                    is FinDResult.Failure -> {
                        _isSubmitting.value = false
                        _otpError.value = result.error.toUiMessage()
                    }
                }
            }
        }

        /** Lỗi OTP/rate-limit hiển thị trong Bottom Sheet; lỗi khác → Toast. */
        private fun showError(
            error: FinDError,
            isOtpPhase: Boolean,
        ) {
            val isOtpError =
                error is FinDError.InvalidOrExpiredOtp || error is FinDError.OtpRateLimited
            when {
                isOtpPhase && isOtpError -> _otpError.value = error.toUiMessage()
                isOtpPhase -> _toastMessage.value = error.toUiMessage()
                else -> _amountError.value = error.toUiMessage()
            }
        }

        fun clearToast() {
            _toastMessage.value = null
        }

        fun dismissOtp() {
            if (_isSubmitting.value) return
            _step.value = DepositWithdrawStep.FORM
            _otpError.value = null
        }

        fun resetForm() {
            _isSuccess.value = false
            _toastMessage.value = null
            _devOtpCode.value = null
            _amountInput.value = ""
            _amountError.value = null
            _step.value = DepositWithdrawStep.FORM
        }

        private companion object {
            const val OTP_LENGTH = 6
            const val MIN_AMOUNT_VND = 10_000L
        }
    }
