package com.haitech.find.features.payment.presentation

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
import com.haitech.find.features.payment.domain.contract.GatewayTopUpSession
import com.haitech.find.features.payment.domain.contract.PaymentProvider
import com.haitech.find.features.payment.domain.contract.PaymentResultData
import com.haitech.find.features.payment.domain.usecase.ConfirmGatewayTopUpUseCase
import com.haitech.find.features.payment.domain.usecase.CreateGatewayTopUpUseCase
import com.haitech.find.features.transaction.domain.contract.OtpSession
import com.haitech.find.features.transaction.domain.usecase.RequestOtpUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

/** State gộp màn Nạp qua cổng: tài khoản + provider + số tiền + phiên OTP + kết quả. */
data class GatewayTopUpUiState(
    val accountsState: UiState<List<BankAccount>> = UiState.Loading,
    val selectedAccount: BankAccount? = null,
    val selectedProvider: PaymentProvider = PaymentProvider.VNPAY,
    val amountInput: String = "",
    val amountError: String? = null,
    val isOffline: Boolean = false,
    val isSubmitting: Boolean = false,
    val showOtpSheet: Boolean = false,
    val otpError: String? = null,
    val otpSession: OtpSession? = null,
    val activeSession: GatewayTopUpSession? = null,
    val paymentResult: PaymentResultData? = null,
    val toastMessage: String? = null,
)

/**
 * Flow Nạp tiền qua cổng: chọn TK + provider → `createTopUpSession` →
 * `requestOtp(sessionId)` → `confirmTopUpWithOtp(sessionId, otp, idempotencyKey)`.
 * `idempotencyKey` sinh 1 lần/phiên chống double-tap; OTP gắn sessionId.
 */
@HiltViewModel
class GatewayTopUpViewModel
    @Inject
    constructor(
        private val accountRepository: AccountRepository,
        private val getCurrentUserUseCase: GetCurrentUserUseCase,
        private val createGatewayTopUpUseCase: CreateGatewayTopUpUseCase,
        private val confirmGatewayTopUpUseCase: ConfirmGatewayTopUpUseCase,
        private val requestOtpUseCase: RequestOtpUseCase,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(GatewayTopUpUiState())
        val uiState: StateFlow<GatewayTopUpUiState> = _uiState.asStateFlow()

        private var accountsJob: Job? = null
        private var initialized = false
        private var idempotencyKey: String = ""

        fun init() {
            if (initialized) return
            initialized = true
            accountsJob =
                viewModelScope.launch {
                    val uid = getCurrentUserUseCase().first()?.uid
                    if (uid == null) {
                        _uiState.update {
                            it.copy(
                                accountsState = UiState.Error("Phiên đăng nhập đã hết hạn"),
                                isOffline = true,
                            )
                        }
                        return@launch
                    }
                    accountRepository.observeAccounts(uid).collect { result ->
                        _uiState.update { state ->
                            when (result) {
                                is FinDResult.Success -> {
                                    val accounts = result.data
                                    state.copy(
                                        accountsState = UiState.Success(accounts),
                                        selectedAccount =
                                            state.selectedAccount ?: accounts.firstOrNull(),
                                        isOffline = false,
                                    )
                                }
                                is FinDResult.Failure ->
                                    state.copy(
                                        accountsState = UiState.Error(result.error.toUiMessage()),
                                        isOffline = result.error is FinDError.NetworkUnavailable,
                                    )
                            }
                        }
                    }
                }
        }

        fun retryLoadAccounts() = init()

        fun onSelectProvider(provider: PaymentProvider) {
            _uiState.update { it.copy(selectedProvider = provider) }
        }

        fun onAmountChange(value: String) {
            val digits = value.filter { it.isDigit() }
            _uiState.update { it.copy(amountInput = digits, amountError = null) }
        }

        /** Bước 1→2: tạo phiên top-up trên cổng → xin OTP gắn sessionId → mở sheet. */
        fun initiateGatewayTopUp() {
            val state = _uiState.value
            val account =
                state.selectedAccount ?: run {
                    _uiState.update { it.copy(toastMessage = "Chưa chọn tài khoản nhận tiền") }
                    return
                }
            val amountVnd = state.amountInput.toLongOrNull() ?: 0L
            if (amountVnd < MIN_AMOUNT_VND) {
                _uiState.update { it.copy(amountError = "Số tiền nạp tối thiểu là 20.000 ₫") }
                return
            }
            if (state.isSubmitting) return
            if (idempotencyKey.isBlank()) {
                idempotencyKey = UUID.randomUUID().toString()
            }

            viewModelScope.launch {
                _uiState.update { it.copy(isSubmitting = true, amountError = null, otpError = null) }
                when (
                    val result =
                        createGatewayTopUpUseCase(
                            targetAccountId = account.id,
                            provider = state.selectedProvider,
                            amount = Money(amountVnd),
                            idempotencyKey = idempotencyKey,
                        )
                ) {
                    is FinDResult.Success -> {
                        _uiState.update { it.copy(activeSession = result.data) }
                        requestOtpInternal(result.data.sessionId)
                    }
                    is FinDResult.Failure ->
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                amountError = result.error.toUiMessage(),
                                isOffline = result.error is FinDError.NetworkUnavailable,
                            )
                        }
                }
            }
        }

        fun resendOtp() {
            val sessionId = _uiState.value.activeSession?.sessionId ?: return
            requestOtpInternal(sessionId)
        }

        private fun requestOtpInternal(sessionId: String) {
            viewModelScope.launch {
                _uiState.update { it.copy(isSubmitting = true, otpError = null) }
                when (val result = requestOtpUseCase(txSessionId = sessionId)) {
                    is FinDResult.Success ->
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                showOtpSheet = true,
                                otpError = null,
                                otpSession =
                                    OtpSession(
                                        expiresAtEpochMs = result.data.expiresAtEpochMs,
                                        devOtpCode = result.data.devOtpCode,
                                    ),
                            )
                        }
                    is FinDResult.Failure ->
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                showOtpSheet = false,
                                activeSession = null,
                                toastMessage = result.error.toUiMessage(),
                                isOffline = result.error is FinDError.NetworkUnavailable,
                            )
                        }
                }
            }
        }

        fun confirmGatewayTopUp(
            otpCode: String,
            onPaymentFinished: (PaymentResultData) -> Unit,
        ) {
            val state = _uiState.value
            val session = state.activeSession ?: return
            if (state.isSubmitting || otpCode.length != OTP_LENGTH) return

            viewModelScope.launch {
                _uiState.update { it.copy(isSubmitting = true, otpError = null) }
                when (
                    val result =
                        confirmGatewayTopUpUseCase(
                            sessionId = session.sessionId,
                            otpCode = otpCode,
                            idempotencyKey = idempotencyKey,
                        )
                ) {
                    is FinDResult.Success -> {
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                showOtpSheet = false,
                                activeSession = null,
                                otpSession = null,
                                paymentResult = result.data,
                            )
                        }
                        // Phiên mới → key mới cho lần nạp tiếp theo
                        idempotencyKey = ""
                        onPaymentFinished(result.data)
                    }
                    is FinDResult.Failure -> {
                        val isOtpError =
                            result.error is FinDError.InvalidOrExpiredOtp ||
                                result.error is FinDError.OtpRateLimited
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                otpError = if (isOtpError) result.error.toUiMessage() else null,
                                toastMessage = if (isOtpError) null else result.error.toUiMessage(),
                                isOffline = result.error is FinDError.NetworkUnavailable,
                            )
                        }
                    }
                }
            }
        }

        fun dismissOtpSheet() {
            if (!_uiState.value.isSubmitting) {
                _uiState.update { it.copy(showOtpSheet = false, otpError = null) }
            }
        }

        fun clearPaymentResult() {
            _uiState.update { it.copy(paymentResult = null) }
        }

        fun clearToast() {
            _uiState.update { it.copy(toastMessage = null) }
        }

        private companion object {
            const val OTP_LENGTH = 6
            const val MIN_AMOUNT_VND = 20_000L
        }
    }
