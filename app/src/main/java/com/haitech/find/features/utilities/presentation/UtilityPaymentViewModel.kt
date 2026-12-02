package com.haitech.find.features.utilities.presentation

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
import com.haitech.find.features.transaction.domain.contract.OtpSession
import com.haitech.find.features.transaction.domain.usecase.RequestOtpUseCase
import com.haitech.find.features.utilities.domain.contract.BillInquiryResult
import com.haitech.find.features.utilities.domain.contract.MobileCarrier
import com.haitech.find.features.utilities.domain.contract.UtilityCategory
import com.haitech.find.features.utilities.domain.contract.UtilityPayRequest
import com.haitech.find.features.utilities.domain.contract.UtilityReceiptData
import com.haitech.find.features.utilities.domain.usecase.InquireUtilityBillUseCase
import com.haitech.find.features.utilities.domain.usecase.PayUtilityBillUseCase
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

/** State màn thanh toán tiện ích: nguồn tiền + mã KH + tra cứu + OTP + kết quả. */
data class UtilityPaymentUiState(
    val accountsState: UiState<List<BankAccount>> = UiState.Loading,
    val selectedSourceAccount: BankAccount? = null,
    val category: UtilityCategory? = null,
    val customerCode: String = "",
    val codeError: String? = null,
    val selectedAmountVnd: Long? = null,
    val billInquiry: BillInquiryResult? = null,
    // Sprint 6 Dev B: nhà mạng cho nạp ĐT + ghế đã chọn cho vé phim
    val selectedCarrier: MobileCarrier = MobileCarrier.VIETTEL,
    val selectedSeats: Set<String> = emptySet(),
    // Biên lai sau thanh toán thành công — receipt screen đọc từ đây
    val lastReceipt: UtilityReceiptData? = null,
    val isInquiring: Boolean = false,
    val isOffline: Boolean = false,
    val isSubmitting: Boolean = false,
    val showOtpSheet: Boolean = false,
    val otpError: String? = null,
    val otpSession: OtpSession? = null,
    val balanceError: String? = null,
    val toastMessage: String? = null,
) {
    /** Số tiền phải trả: mệnh giá preset | vé phim = giá/vé × số ghế | hóa đơn. */
    val payableAmountVnd: Long
        get() =
            when {
                category == UtilityCategory.MOVIE_TICKET ->
                    (billInquiry?.ticketPriceVnd ?: billInquiry?.amount?.amountVnd ?: 0L) *
                        selectedSeats.size.coerceAtLeast(0)
                category?.isPresetAmount == true -> selectedAmountVnd ?: 0L
                else -> billInquiry?.amount?.amountVnd ?: 0L
            }

    val canProceedToOtp: Boolean
        get() {
            val balanceOk =
                selectedSourceAccount == null ||
                    payableAmountVnd <= selectedSourceAccount!!.balance.amountVnd
            val seatsOk = category != UtilityCategory.MOVIE_TICKET || selectedSeats.isNotEmpty()
            return category != null &&
                isCodeValid() &&
                payableAmountVnd > 0L &&
                seatsOk &&
                !isSubmitting &&
                !isInquiring &&
                balanceOk
        }

    /** providerName gửi server: mã nhà mạng cho top-up, tên đơn vị từ bill inquiry, fallback theo nhóm. */
    val resolvedProviderName: String
        get() =
            if (category == UtilityCategory.MOBILE_TOPUP) {
                selectedCarrier.code
            } else {
                billInquiry?.providerName
                    ?: when (category) {
                        UtilityCategory.ELECTRICITY -> "EVN"
                        UtilityCategory.WATER -> "Công ty nước"
                        UtilityCategory.MOBILE_TOPUP -> "Nhà mạng"
                        UtilityCategory.FLIGHT_TICKET -> "Hãng hàng không"
                        UtilityCategory.MOVIE_TICKET -> "Rạp chiếu phim"
                        UtilityCategory.HOTEL_BOOKING -> "Nền tảng đặt phòng"
                        UtilityCategory.ECOMMERCE -> "Sàn TMĐT"
                        null -> ""
                    }
            }

    fun isCodeValid(): Boolean {
        val code = customerCode.trim()
        if (code.isEmpty()) return false
        return if (category == UtilityCategory.MOBILE_TOPUP) {
            code.length == PHONE_LENGTH && code.all { it.isDigit() }
        } else {
            code.length >= MIN_CODE_LENGTH
        }
    }

    private companion object {
        const val PHONE_LENGTH = 10
        const val MIN_CODE_LENGTH = 6
    }
}

/**
 * Flow thanh toán tiện ích (Sprint 6 Dev A): chọn nguồn → nhập mã →
 * (preset: chọn mệnh giá | bill: tra cứu hóa đơn) → `requestOtp` →
 * `OtpVerificationBottomSheet` → `payUtility` → receipt.
 * activeIdempotencyKey sinh mới mỗi lần initiate (resend giữ nguyên) —
 * gắn cả requestOtp lẫn payUtility (txSessionId == idempotencyKey).
 */
@HiltViewModel
class UtilityPaymentViewModel
    @Inject
    constructor(
        private val accountRepository: AccountRepository,
        private val getCurrentUserUseCase: GetCurrentUserUseCase,
        private val inquireUtilityBillUseCase: InquireUtilityBillUseCase,
        private val payUtilityBillUseCase: PayUtilityBillUseCase,
        private val requestOtpUseCase: RequestOtpUseCase,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(UtilityPaymentUiState())
        val uiState: StateFlow<UtilityPaymentUiState> = _uiState.asStateFlow()

        private var accountsJob: Job? = null
        private var initialized = false
        private var activeIdempotencyKey: String = ""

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
                                        selectedSourceAccount =
                                            state.selectedSourceAccount ?: accounts.firstOrNull(),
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

        /** Gọi khi vào màn với category từ route — reset form về trạng thái sạch. */
        fun initCategory(category: UtilityCategory) {
            _uiState.update {
                it.copy(
                    category = category,
                    customerCode = "",
                    codeError = null,
                    selectedAmountVnd = null,
                    billInquiry = null,
                    selectedSeats = emptySet(),
                    lastReceipt = null,
                    otpSession = null,
                    balanceError = null,
                    otpError = null,
                )
            }
        }

        fun onCustomerCodeChange(value: String) {
            _uiState.update {
                it.copy(
                    customerCode = value,
                    codeError = null,
                    // Đổi mã → hóa đơn tra cứu trước đó không còn hợp lệ
                    billInquiry = if (it.category?.isPresetAmount == true) it.billInquiry else null,
                    balanceError = null,
                )
            }
        }

        fun onSelectCarrier(carrier: MobileCarrier) {
            _uiState.update { it.copy(selectedCarrier = carrier) }
        }

        fun onToggleSeat(seat: String) {
            _uiState.update { state ->
                val seats =
                    if (seat in state.selectedSeats) {
                        state.selectedSeats - seat
                    } else {
                        state.selectedSeats + seat
                    }
                state.copy(selectedSeats = seats, balanceError = null)
            }
        }

        fun onSelectPresetAmount(amountVnd: Long) {
            _uiState.update {
                it.copy(
                    selectedAmountVnd = amountVnd,
                    balanceError = null,
                    billInquiry = null,
                )
            }
        }

        /** Tra cứu hóa đơn cho nhóm ELECTRICITY/WATER/ECOMMERCE (không preset). */
        fun inquireBill() {
            val state = _uiState.value
            val category = state.category ?: return
            if (category.isPresetAmount) return
            val code = state.customerCode.trim()
            if (!state.isCodeValid()) {
                _uiState.update { it.copy(codeError = "Mã không hợp lệ, vui lòng kiểm tra lại") }
                return
            }
            if (state.isInquiring) return

            viewModelScope.launch {
                _uiState.update { it.copy(isInquiring = true, codeError = null, balanceError = null) }
                when (val result = inquireUtilityBillUseCase(category, code)) {
                    is FinDResult.Success ->
                        _uiState.update {
                            it.copy(
                                isInquiring = false,
                                billInquiry = result.data,
                                balanceError = checkBalance(result.data.amount.amountVnd),
                            )
                        }
                    is FinDResult.Failure ->
                        _uiState.update {
                            it.copy(
                                isInquiring = false,
                                billInquiry = null,
                                codeError = result.error.toUiMessage(),
                                isOffline = result.error is FinDError.NetworkUnavailable,
                            )
                        }
                }
            }
        }

        /**
         * Bước 1: validate → check số dư → sinh `activeIdempotencyKey` mới →
         * `requestOtp(txSessionId = activeIdempotencyKey)` → mở sheet OTP.
         * Key này truyền khớp 100% vào `payUtility` ở bước 2 (server verify OTP Dev B).
         */
        fun initiateUtilityOtp() {
            val state = _uiState.value
            if (state.isSubmitting || state.showOtpSheet || state.selectedSourceAccount == null) return
            val payable = state.payableAmountVnd
            when {
                payable <= 0L -> {
                    _uiState.update {
                        it.copy(codeError = "Vui lòng tra cứu hoặc chọn mệnh giá hợp lệ.")
                    }
                    return
                }
                payable > state.selectedSourceAccount!!.balance.amountVnd -> {
                    _uiState.update { it.copy(balanceError = "Số dư tài khoản không đủ để thanh toán.") }
                    return
                }
                !state.isCodeValid() -> {
                    _uiState.update { it.copy(codeError = "Mã không hợp lệ, vui lòng kiểm tra lại") }
                    return
                }
            }

            // Mỗi phiên thanh toán mới = 1 idempotencyKey mới (resend giữ nguyên key cũ)
            activeIdempotencyKey = UUID.randomUUID().toString()
            requestOtpInternal()
        }

        /** Gửi lại OTP — tái dùng `activeIdempotencyKey` để server không coi là phiên mới. */
        fun resendUtilityOtp() {
            if (activeIdempotencyKey.isBlank()) {
                activeIdempotencyKey = UUID.randomUUID().toString()
            }
            requestOtpInternal()
        }

        private fun requestOtpInternal() {
            viewModelScope.launch {
                _uiState.update { it.copy(isSubmitting = true, otpError = null, balanceError = null) }
                when (val result = requestOtpUseCase(txSessionId = activeIdempotencyKey)) {
                    is FinDResult.Success ->
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                showOtpSheet = true,
                                otpSession = result.data,
                                otpError = null,
                            )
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

        /** Bước 2: xác nhận OTP → `payUtility` (idempotencyKey khớp requestOtp) → receipt. */
        fun confirmUtilityPayment(
            otpCode: String,
            onReceiptReady: (UtilityReceiptData) -> Unit,
        ) {
            val state = _uiState.value
            val category = state.category ?: return
            val account = state.selectedSourceAccount ?: return
            val amountVnd = state.payableAmountVnd
            if (amountVnd <= 0L || state.isSubmitting) return

            viewModelScope.launch {
                _uiState.update { it.copy(isSubmitting = true, otpError = null) }
                when (
                    val result =
                        payUtilityBillUseCase(
                            UtilityPayRequest(
                                fromAccountId = account.id,
                                category = category,
                                customerCode = state.customerCode.trim(),
                                providerName = state.resolvedProviderName,
                                amount = Money(amountVnd),
                                otpCode = otpCode,
                                idempotencyKey = activeIdempotencyKey,
                                selectedSeats = state.selectedSeats.toList(),
                            ),
                        )
                ) {
                    is FinDResult.Success -> {
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                showOtpSheet = false,
                                lastReceipt = result.data,
                                toastMessage = "Thanh toán tiện ích thành công!",
                            )
                        }
                        onReceiptReady(result.data)
                    }
                    is FinDResult.Failure -> {
                        val msg = result.error.toUiMessage()
                        val isOtpError =
                            result.error is FinDError.InvalidOrExpiredOtp ||
                                result.error is FinDError.OtpRateLimited
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                // Lỗi OTP → giữ sheet + báo inline; lỗi khác (trùng ghế/hóa đơn
                                // đã trả/thiếu số dư) → đóng sheet + Toast cảnh báo
                                otpError = if (isOtpError) msg else null,
                                showOtpSheet = isOtpError,
                                toastMessage = if (!isOtpError) msg else null,
                                isOffline = result.error is FinDError.NetworkUnavailable,
                            )
                        }
                    }
                }
            }
        }

        fun dismissOtpSheet() {
            _uiState.update { it.copy(showOtpSheet = false, otpError = null, otpSession = null) }
        }

        fun clearToast() {
            _uiState.update { it.copy(toastMessage = null) }
        }

        /** Xóa phiên thanh toán sau khi về trang chủ từ biên lai. */
        fun clearSession() {
            _uiState.update { it.copy(lastReceipt = null, otpSession = null) }
            activeIdempotencyKey = ""
        }

        private fun checkBalance(amountVnd: Long): String? {
            val account = _uiState.value.selectedSourceAccount ?: return null
            return if (amountVnd > account.balance.amountVnd) {
                "Số dư khả dụng không đủ cho giao dịch này"
            } else {
                null
            }
        }
    }
