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
import com.haitech.find.features.payment.domain.usecase.CreateGatewayTopUpUseCase
import com.haitech.find.features.payment.domain.usecase.ObservePaymentSessionUseCase
import com.haitech.find.features.payment.domain.usecase.SimulatePaymentCallbackUseCase
import com.haitech.find.features.transaction.domain.usecase.RequestOtpUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

/** State gộp màn Nạp qua cổng: tài khoản + provider + số tiền + phiên thanh toán + kết quả. */
data class GatewayTopUpUiState(
    val accountsState: UiState<List<BankAccount>> = UiState.Loading,
    val selectedAccount: BankAccount? = null,
    val selectedProvider: PaymentProvider = PaymentProvider.VNPAY,
    val amountInput: String = "",
    val amountError: String? = null,
    val isOffline: Boolean = false,
    val isSubmitting: Boolean = false,
    val isWaitingGateway: Boolean = false,
    val activeSession: GatewayTopUpSession? = null,
    val paymentResult: PaymentResultData? = null,
    val toastMessage: String? = null,
    // Bước OTP 2FA trước khi tạo phiên nạp (server verify trong createPaymentTopUp)
    val showOtpSheet: Boolean = false,
    val otpError: String? = null,
    val devOtpCode: String? = null,
)

/**
 * Flow Nạp tiền qua cổng (Sprint 5 Dev B): chọn TK + provider →
 * `createPaymentTopUp` → mở checkout (Stripe client_secret / VNPay URL) →
 * lắng nghe realtime `payment_sessions/{sessionId}` chờ webhook/IPN.
 * Trên Emulator (checkoutRef `emulator://...`) tự gọi devSimulatePaymentCallback.
 */
@HiltViewModel
class GatewayTopUpViewModel
    @Inject
    constructor(
        private val accountRepository: AccountRepository,
        private val getCurrentUserUseCase: GetCurrentUserUseCase,
        private val createGatewayTopUpUseCase: CreateGatewayTopUpUseCase,
        private val observePaymentSessionUseCase: ObservePaymentSessionUseCase,
        private val simulatePaymentCallbackUseCase: SimulatePaymentCallbackUseCase,
        private val requestOtpUseCase: RequestOtpUseCase,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(GatewayTopUpUiState())
        val uiState: StateFlow<GatewayTopUpUiState> = _uiState.asStateFlow()

        private var accountsJob: Job? = null
        private var sessionJob: Job? = null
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

        /**
         * Bước 1: validate → `requestOtp(idempotencyKey)` → mở sheet OTP 6 số.
         * OTP được server verify trong `createPaymentTopUp` (txSessionId = idempotencyKey).
         */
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
            if (state.isSubmitting || state.isWaitingGateway || state.showOtpSheet) return
            if (idempotencyKey.isBlank()) {
                idempotencyKey = UUID.randomUUID().toString()
            }

            viewModelScope.launch {
                _uiState.update { it.copy(isSubmitting = true, amountError = null, otpError = null) }
                when (val result = requestOtpUseCase(idempotencyKey)) {
                    is FinDResult.Success ->
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                showOtpSheet = true,
                                devOtpCode = result.data.devOtpCode,
                            )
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

        /** Bước 2: xác nhận OTP → `createPaymentTopUp` → lắng nghe realtime session. */
        fun confirmTopUpWithOtp(otpCode: String) {
            val state = _uiState.value
            val account = state.selectedAccount ?: return
            val amountVnd = state.amountInput.toLongOrNull() ?: return
            if (state.isSubmitting) return

            viewModelScope.launch {
                _uiState.update { it.copy(isSubmitting = true, otpError = null) }
                when (
                    val result =
                        createGatewayTopUpUseCase(
                            targetAccountId = account.id,
                            provider = state.selectedProvider,
                            amount = Money(amountVnd),
                            idempotencyKey = idempotencyKey,
                            otpCode = otpCode,
                        )
                ) {
                    is FinDResult.Success -> {
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                showOtpSheet = false,
                                isWaitingGateway = true,
                                activeSession = result.data,
                            )
                        }
                        observeSession(result.data.sessionId)
                        maybeSimulateEmulatorCallback(result.data)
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

        fun resendTopUpOtp() {
            viewModelScope.launch {
                when (val result = requestOtpUseCase(idempotencyKey)) {
                    is FinDResult.Success ->
                        _uiState.update { it.copy(devOtpCode = result.data.devOtpCode, otpError = null) }
                    is FinDResult.Failure ->
                        _uiState.update { it.copy(otpError = result.error.toUiMessage()) }
                }
            }
        }

        fun dismissOtpSheet() {
            _uiState.update { it.copy(showOtpSheet = false, otpError = null, devOtpCode = null) }
        }

        /** Hủy chờ thanh toán (user đóng màn / back) — session vẫn PENDING phía server. */
        fun cancelWaiting() {
            sessionJob?.cancel()
            sessionJob = null
            _uiState.update {
                it.copy(isWaitingGateway = false, activeSession = null)
            }
        }

        private fun observeSession(sessionId: String) {
            sessionJob?.cancel()
            sessionJob =
                viewModelScope.launch {
                    observePaymentSessionUseCase(sessionId).collect { result ->
                        when (result) {
                            is FinDResult.Success -> {
                                val state = result.data
                                if (state.result != null) {
                                    _uiState.update {
                                        it.copy(
                                            isWaitingGateway = false,
                                            activeSession = null,
                                            paymentResult = state.result,
                                        )
                                    }
                                    sessionJob?.cancel()
                                }
                            }
                            is FinDResult.Failure -> {
                                _uiState.update {
                                    it.copy(
                                        isWaitingGateway = false,
                                        activeSession = null,
                                        toastMessage = result.error.toUiMessage(),
                                    )
                                }
                                sessionJob?.cancel()
                            }
                        }
                    }
                }
        }

        /**
         * Emulator/Fake không có Stripe/VNPay thật → checkoutRef `emulator://...`
         * (functions emulator) hoặc `sandbox://...` (Fake repo). Tự giả lập callback
         * SUCCESS sau 1.5s để demo E2E (FAILED test thủ công qua devSimulatePaymentCallback).
         */
        private fun maybeSimulateEmulatorCallback(session: GatewayTopUpSession) {
            val ref = session.checkoutUrlOrClientSecret
            if (!ref.startsWith(EMULATOR_CHECKOUT_PREFIX) && !ref.startsWith(SANDBOX_CHECKOUT_PREFIX)) return
            viewModelScope.launch {
                delay(EMULATOR_SIMULATE_DELAY_MS)
                simulatePaymentCallbackUseCase(session.sessionId, success = true)
            }
        }

        fun clearPaymentResult() {
            _uiState.update { it.copy(paymentResult = null) }
            idempotencyKey = ""
        }

        fun clearToast() {
            _uiState.update { it.copy(toastMessage = null) }
        }

        private companion object {
            const val MIN_AMOUNT_VND = 20_000L
            const val EMULATOR_CHECKOUT_PREFIX = "emulator://"
            const val SANDBOX_CHECKOUT_PREFIX = "sandbox://"
            const val EMULATOR_SIMULATE_DELAY_MS = 1_500L
        }
    }
