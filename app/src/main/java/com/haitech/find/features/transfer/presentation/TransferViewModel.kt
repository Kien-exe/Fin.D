package com.haitech.find.features.transfer.presentation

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
import com.haitech.find.features.ekyc.domain.FaceVerifyTokenStore
import com.haitech.find.features.transaction.domain.contract.INTERNAL_BANK_CODE
import com.haitech.find.features.transaction.domain.contract.TransferInitiation
import com.haitech.find.features.transaction.domain.usecase.ConfirmTransferUseCase
import com.haitech.find.features.transaction.domain.usecase.InitiateTransferUseCase
import com.haitech.find.features.transaction.domain.usecase.RequestOtpUseCase
import com.haitech.find.features.transaction.domain.usecase.SetTransactionPinUseCase
import com.haitech.find.features.transfer.domain.contract.BankInfo
import com.haitech.find.features.transfer.domain.contract.RecentRecipient
import com.haitech.find.features.transfer.domain.usecase.GetRecentRecipientsUseCase
import com.haitech.find.features.transfer.domain.usecase.GetSupportedBanksUseCase
import com.haitech.find.features.transfer.domain.usecase.LookupRecipientUseCase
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

data class TransferUiState(
    val accountsState: UiState<List<BankAccount>> = UiState.Loading,
    val selectedSourceAccount: BankAccount? = null,
    val isInternalTransfer: Boolean = true,
    val recentRecipients: List<RecentRecipient> = emptyList(),
    val supportedBanks: List<BankInfo> = emptyList(),
    val selectedBankCode: String = "",
    val recipientAccountNumber: String = "",
    val resolvedRecipientName: String? = null,
    val recipientBankCode: String = "",
    val recipientBankShortName: String = "",
    val isLookingUpRecipient: Boolean = false,
    val recipientError: String? = null,
    val amountInput: String = "",
    val amountError: String? = null,
    val note: String = "",
    val isOffline: Boolean = false,
    val isSubmitting: Boolean = false,
    val showOtpSheet: Boolean = false,
    val otpError: String? = null,
    // Bước step-up: PIN giao dịch 6 số (server verify trong requestOtp).
    // pinSheetIsSetup = true khi user chưa cài PIN → sheet hiển thị chế độ đặt PIN.
    val showPinSheet: Boolean = false,
    val pinSheetIsSetup: Boolean = false,
    val pinError: String? = null,
    val devOtpCode: String? = null,
    // Phiên chuyển tiền đang chờ OTP (từ initiateTransfer) + kết quả validate server
    val pendingTxnId: String? = null,
    val pendingInitiation: TransferInitiation? = null,
    // GD >= 20tr bắt buộc quét mặt (verifyHighValueFace) trước khi initiateTransfer
    val requiresFaceVerification: Boolean = false,
    val receipt: TransferReceiptData? = null,
    val toastMessage: String? = null,
)

/**
 * ViewModel flow Chuyển tiền 5 bước: Nguồn → Người nhận → Xác nhận → OTP → Biên lai.
 * Pipeline backend Sprint 4 Dev B: `initiateTransfer` (tạo txnId + validate server)
 * → `requestOtp(txnId)` → `confirmTransfer(txnId, otp, idempotencyKey)`.
 * `idempotencyKey` chỉ gắn ở confirmTransfer (chống double-submit); OTP gắn txnId.
 */
@HiltViewModel
@Suppress("LongParameterList", "TooManyFunctions") // VM điều phối nhiều usecase domain — chấp nhận được
class TransferViewModel
    @Inject
    constructor(
        private val accountRepository: AccountRepository,
        private val getCurrentUserUseCase: GetCurrentUserUseCase,
        private val getRecentRecipientsUseCase: GetRecentRecipientsUseCase,
        private val getSupportedBanksUseCase: GetSupportedBanksUseCase,
        private val lookupRecipientUseCase: LookupRecipientUseCase,
        private val requestOtpUseCase: RequestOtpUseCase,
        private val initiateTransferUseCase: InitiateTransferUseCase,
        private val confirmTransferUseCase: ConfirmTransferUseCase,
        private val setTransactionPinUseCase: SetTransactionPinUseCase,
        private val faceVerifyTokenStore: FaceVerifyTokenStore,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(TransferUiState())
        val uiState: StateFlow<TransferUiState> = _uiState.asStateFlow()

        private var lookupJob: Job? = null
        private var initialized = false
        private var idempotencyKey: String = ""

        // Cache trạng thái PIN (null = chưa load) + PIN vừa nhập cho phiên hiện tại
        private var transactionPinSet: Boolean? = null
        private var pendingPin: String? = null

        fun init() {
            if (initialized) return
            initialized = true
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
                                    selectedSourceAccount =
                                        state.selectedSourceAccount
                                            ?: accounts.firstOrNull(),
                                    isOffline = false,
                                )
                            }
                            is FinDResult.Failure ->
                                state.copy(
                                    accountsState =
                                        UiState.Error(result.error.toUiMessage()),
                                    isOffline = result.error is FinDError.NetworkUnavailable,
                                )
                        }
                    }
                }
            }
            viewModelScope.launch {
                val uid = getCurrentUserUseCase().first()?.uid ?: return@launch
                getRecentRecipientsUseCase(uid).collect { result ->
                    if (result is FinDResult.Success) {
                        _uiState.update { it.copy(recentRecipients = result.data) }
                    }
                }
            }
            viewModelScope.launch {
                when (val result = getSupportedBanksUseCase()) {
                    is FinDResult.Success ->
                        _uiState.update {
                            it.copy(
                                supportedBanks = result.data,
                                selectedBankCode = it.selectedBankCode.ifBlank { result.data.firstOrNull()?.code.orEmpty() },
                            )
                        }
                    is FinDResult.Failure -> Unit
                }
            }
        }

        fun retryLoadInitialData() = init()

        fun onSelectSourceAccount(account: BankAccount) {
            _uiState.update { it.copy(selectedSourceAccount = account) }
        }

        fun onSelectTransferMode(isInternal: Boolean) {
            _uiState.update {
                it.copy(
                    isInternalTransfer = isInternal,
                    recipientBankCode =
                        if (isInternal) INTERNAL_BANK_CODE else it.selectedBankCode,
                    resolvedRecipientName = null,
                )
            }
        }

        fun onSelectBank(bank: BankInfo) {
            _uiState.update {
                it.copy(
                    selectedBankCode = bank.code,
                    recipientBankCode = bank.code,
                    resolvedRecipientName = null,
                )
            }
            scheduleLookup()
        }

        fun onRecipientAccountChange(value: String) {
            val digits = value.filter { it.isDigit() }
            _uiState.update {
                it.copy(
                    recipientAccountNumber = digits,
                    recipientError = null,
                    resolvedRecipientName = null,
                )
            }
            scheduleLookup()
        }

        fun onSelectRecentRecipient(recipient: RecentRecipient) {
            _uiState.update {
                it.copy(
                    isInternalTransfer = recipient.isInternal,
                    recipientAccountNumber = recipient.accountNumber,
                    resolvedRecipientName = recipient.accountName,
                    recipientBankCode = recipient.bankCode,
                    recipientBankShortName = recipient.bankShortName,
                    recipientError = null,
                )
            }
        }

        fun onAmountChange(value: String) {
            val digits = value.filter { it.isDigit() }
            _uiState.update { it.copy(amountInput = digits, amountError = null) }
        }

        fun onNoteChange(value: String) {
            _uiState.update { it.copy(note = value) }
        }

        /** Validate trước khi sang màn xác nhận. Trả về true nếu hợp lệ. */
        fun validateBeforeConfirm(): Boolean {
            val state = _uiState.value
            val source = state.selectedSourceAccount
            val amount = state.amountInput.toLongOrNull() ?: 0L
            val amountError =
                when {
                    source == null -> "Không tìm thấy tài khoản nguồn"
                    amount < MIN_AMOUNT_VND -> "Số tiền tối thiểu là 10.000 ₫"
                    amount > source.balance.amountVnd ->
                        "Số dư không đủ (còn ${source.balance.formatVnd()})"
                    else -> null
                }
            val recipientError =
                when {
                    amountError != null -> null
                    state.recipientAccountNumber == source?.accountNumber ->
                        "Không thể chuyển tiền cho chính tài khoản nguồn"
                    state.resolvedRecipientName == null && !state.isLookingUpRecipient ->
                        "Vui lòng chờ tra cứu tên chủ tài khoản"
                    else -> null
                }
            if (amountError == null && recipientError == null) return true
            _uiState.update { it.copy(amountError = amountError, recipientError = recipientError) }
            return false
        }

        /** Bước 3→4: initiateTransfer (server validate + tạo txnId) → requestOtp(txnId) → mở Bottom Sheet. */
        fun proceedToOtp() {
            if (!validateBeforeConfirm()) return
            if (_uiState.value.isSubmitting) return
            // GD >= 20tr: bắt buộc faceVerifyToken từ verifyHighValueFace trước —
            // nếu chưa quét mặt thì báo UI điều hướng sang màn camera.
            val amount = _uiState.value.amountInput.toLongOrNull() ?: 0L
            if (amount >= HIGH_VALUE_VERIFY_THRESHOLD_VND && faceVerifyTokenStore.peek() == null) {
                _uiState.update { it.copy(requiresFaceVerification = true) }
                return
            }
            if (idempotencyKey.isBlank()) {
                idempotencyKey = UUID.randomUUID().toString()
            }
            // Step-up cuối trước pipeline: PIN giao dịch do user tự cài trong Hồ sơ.
            // Sheet PIN sẽ gọi onTransactionPinSubmit → initiateTransfer → requestOtp(pin).
            viewModelScope.launch {
                if (transactionPinSet == null) {
                    transactionPinSet =
                        getCurrentUserUseCase().first()?.transactionPinSet == true
                }
                _uiState.update {
                    it.copy(
                        showPinSheet = true,
                        pinSheetIsSetup = transactionPinSet != true,
                        pinError = null,
                    )
                }
            }
        }

        /** Sheet PIN submit: chế độ cài đặt → setTransactionPin trước, sau đó đi tiếp pipeline. */
        fun onTransactionPinSubmit(pin: String) {
            val state = _uiState.value
            if (state.isSubmitting || pin.length != PIN_LENGTH) return
            if (state.pinSheetIsSetup) {
                viewModelScope.launch {
                    _uiState.update { it.copy(isSubmitting = true, pinError = null) }
                    when (val result = setTransactionPinUseCase(pin)) {
                        is FinDResult.Success -> {
                            transactionPinSet = true
                            _uiState.update {
                                it.copy(isSubmitting = false, pinSheetIsSetup = false)
                            }
                            continueWithPin(pin)
                        }
                        is FinDResult.Failure ->
                            _uiState.update {
                                it.copy(
                                    isSubmitting = false,
                                    pinError = result.error.toUiMessage(),
                                )
                            }
                    }
                }
            } else {
                continueWithPin(pin)
            }
        }

        private fun continueWithPin(pin: String) {
            pendingPin = pin
            val txnId = _uiState.value.pendingTxnId
            if (txnId != null) {
                // Đã initiate từ lần nhập PIN trước (sai PIN) — xin lại OTP cho cùng phiên
                requestOtpInternal(txnId, pin, pinStage = true)
            } else {
                initiateThenRequestOtp()
            }
        }

        fun dismissPinSheet() {
            if (!_uiState.value.isSubmitting) {
                _uiState.update { it.copy(showPinSheet = false, pinError = null) }
            }
        }

        /** Gọi sau khi màn hình đã điều hướng sang camera xác thực mặt. */
        fun onFaceVerifyNavigationHandled() {
            _uiState.update { it.copy(requiresFaceVerification = false) }
        }

        fun resendOtp() {
            val txnId = _uiState.value.pendingTxnId
            if (txnId != null) {
                // Đã có intent — xin lại OTP cho đúng phiên (server rate-limit 30s)
                requestOtpInternal(txnId)
            } else {
                proceedToOtp()
            }
        }

        private fun initiateThenRequestOtp() {
            val state = _uiState.value
            val source = state.selectedSourceAccount ?: return
            val amount = state.amountInput.toLongOrNull() ?: return
            val bankCode =
                state.recipientBankCode.ifBlank {
                    if (state.isInternalTransfer) INTERNAL_BANK_CODE else state.selectedBankCode
                }
            // Token chỉ consume khi thật sự gọi initiate (server mark used 1 lần)
            val faceVerifyToken =
                if (amount >= HIGH_VALUE_VERIFY_THRESHOLD_VND) faceVerifyTokenStore.consume() else null

            viewModelScope.launch {
                _uiState.update { it.copy(isSubmitting = true, otpError = null) }
                when (
                    val result =
                        initiateTransferUseCase(
                            fromAccountId = source.id,
                            toAccountNumber = state.recipientAccountNumber,
                            bankCode = bankCode,
                            amount = Money(amount),
                            note = state.note,
                            faceVerifyToken = faceVerifyToken,
                        )
                ) {
                    is FinDResult.Success -> {
                        _uiState.update {
                            it.copy(
                                pendingTxnId = result.data.txnId,
                                pendingInitiation = result.data,
                            )
                        }
                        requestOtpInternal(result.data.txnId, pendingPin, pinStage = true)
                    }
                    is FinDResult.Failure ->
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                toastMessage = result.error.toUiMessage(),
                                isOffline = result.error is FinDError.NetworkUnavailable,
                            )
                        }
                }
            }
        }

        private fun requestOtpInternal(
            txnId: String,
            transactionPin: String? = null,
            pinStage: Boolean = false,
        ) {
            viewModelScope.launch {
                _uiState.update { it.copy(isSubmitting = true, otpError = null, pinError = null) }
                when (
                    val result =
                        requestOtpUseCase(
                            txSessionId = txnId,
                            transactionPin = transactionPin,
                            requireTransactionPin = true,
                        )
                ) {
                    is FinDResult.Success ->
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                showPinSheet = false,
                                showOtpSheet = true,
                                otpError = null,
                                devOtpCode = result.data.devOtpCode,
                            )
                        }
                    is FinDResult.Failure ->
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                showOtpSheet = false,
                                // Lỗi ở bước PIN → báo inline trong sheet PIN, giữ sheet mở
                                pinError = if (pinStage) result.error.toUiMessage() else it.pinError,
                                toastMessage = if (pinStage) null else result.error.toUiMessage(),
                                isOffline = result.error is FinDError.NetworkUnavailable,
                            )
                        }
                }
            }
        }

        fun confirmWithOtp(otpCode: String) {
            val state = _uiState.value
            val txnId = state.pendingTxnId ?: return
            if (state.isSubmitting || otpCode.length != OTP_LENGTH) return
            val amount = state.amountInput.toLongOrNull() ?: return
            val initiation = state.pendingInitiation

            viewModelScope.launch {
                _uiState.update { it.copy(isSubmitting = true, otpError = null) }
                val note = state.note.ifBlank { "Chuyển tiền Fin.D" }
                when (
                    val result =
                        confirmTransferUseCase(
                            txnId = txnId,
                            otpCode = otpCode,
                            idempotencyKey = idempotencyKey,
                        )
                ) {
                    is FinDResult.Success -> {
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                showOtpSheet = false,
                                showPinSheet = false,
                                pinError = null,
                                devOtpCode = null,
                                pendingTxnId = null,
                                pendingInitiation = null,
                                receipt =
                                    buildReceipt(
                                        txId = result.data,
                                        amount = Money(amount),
                                        state = state,
                                        initiation = initiation,
                                        note = note,
                                    ),
                            )
                        }
                        // Phiên mới → key mới + intent mới cho giao dịch tiếp theo
                        idempotencyKey = ""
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

        fun clearReceipt() {
            _uiState.update { it.copy(receipt = null) }
        }

        /** Báo lỗi step-up auth (vân tay/PIN) lên Toast — không đi vào pipeline OTP. */
        fun notifyAuthError(message: String) {
            _uiState.update { it.copy(toastMessage = message) }
        }

        fun clearToast() {
            _uiState.update { it.copy(toastMessage = null) }
        }

        private fun buildReceipt(
            txId: String,
            amount: Money,
            state: TransferUiState,
            initiation: TransferInitiation?,
            note: String,
        ): TransferReceiptData =
            TransferReceiptData(
                txId = txId,
                amount = amount,
                recipientName =
                    initiation?.recipientName
                        ?: state.resolvedRecipientName.orEmpty(),
                recipientAccountNumber = state.recipientAccountNumber,
                bankShortName =
                    initiation?.bankShortName
                        ?: state.recipientBankShortName,
                note = note,
                timestampMs = System.currentTimeMillis(),
                feeVnd = initiation?.feeVnd ?: 0L,
            )

        /** Debounce 400ms tra cứu tên chủ TK — hủy job cũ, chỉ tra khi đủ số TK. */
        private fun scheduleLookup() {
            lookupJob?.cancel()
            val state = _uiState.value
            val accountNumber = state.recipientAccountNumber
            if (accountNumber.length < MIN_ACCOUNT_LENGTH) return
            if (accountNumber == state.selectedSourceAccount?.accountNumber) {
                _uiState.update { it.copy(recipientError = "Không thể chuyển tiền cho chính tài khoản nguồn") }
                return
            }
            lookupJob =
                viewModelScope.launch {
                    delay(LOOKUP_DEBOUNCE_MS)
                    _uiState.update { it.copy(isLookingUpRecipient = true) }
                    val bankCode =
                        if (state.isInternalTransfer) INTERNAL_BANK_CODE else state.selectedBankCode
                    if (bankCode.isBlank()) {
                        _uiState.update { it.copy(isLookingUpRecipient = false) }
                        return@launch
                    }
                    when (
                        val result = lookupRecipientUseCase(bankCode = bankCode, accountNumber = accountNumber)
                    ) {
                        is FinDResult.Success ->
                            _uiState.update {
                                it.copy(
                                    isLookingUpRecipient = false,
                                    resolvedRecipientName = result.data.accountName,
                                    recipientBankShortName =
                                        result.data.bankCode.let { code ->
                                            BANK_SHORT_NAMES[code] ?: code
                                        },
                                )
                            }
                        is FinDResult.Failure ->
                            _uiState.update {
                                it.copy(
                                    isLookingUpRecipient = false,
                                    resolvedRecipientName = null,
                                    recipientError = result.error.toUiMessage(),
                                )
                            }
                    }
                }
        }

        private companion object {
            const val OTP_LENGTH = 6
            const val PIN_LENGTH = 6
            const val MIN_AMOUNT_VND = 10_000L
            const val HIGH_VALUE_VERIFY_THRESHOLD_VND = 20_000_000L
            const val MIN_ACCOUNT_LENGTH = 10
            const val LOOKUP_DEBOUNCE_MS = 400L
            const val INTERNAL_BANK_CODE = "FIND"
            val BANK_SHORT_NAMES =
                mapOf(
                    "FIND" to "Fin.D",
                    "VCB" to "Vietcombank",
                    "BIDV" to "BIDV",
                    "TCB" to "Techcombank",
                    "OCB" to "OCB",
                    "MBB" to "MB Bank",
                )
        }
    }
