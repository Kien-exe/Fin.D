package com.haitech.find.features.transaction.domain.contract

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.Money

enum class TransactionType {
    DEPOSIT,
    WITHDRAW,
    INTERNAL_TRANSFER,
    EXTERNAL_TRANSFER,
    UTILITY_BILL,
    PHONE_TOPUP,
    BOOKING_ECOMMERCE,
}

data class TransferRequest(
    val fromAccountId: String,
    val toAccountNumber: String,
    val amount: Money,
    val type: TransactionType,
    val note: String,
    // Chỉ bắt buộc khi execute/confirm; initiateTransfer bỏ qua (OTP xin sau)
    val otpCode: String = "",
    // Mã ngân hàng đích: "FIND" nội bộ hoặc "VCB"/"BIDV"/... liên ngân hàng
    val bankCode: String = INTERNAL_BANK_CODE,
    // Bắt buộc khi amount >= 20tr: token từ verifyHighValueFace (TTL 3 phút, dùng 1 lần)
    val faceVerifyToken: String? = null,
    // UUID sinh 1 lần cho mỗi phiên giao dịch (chống Double Spending)
    val idempotencyKey: String,
)

/** Phiên OTP do server cấp: thời điểm hết hạn + mã dev (chỉ Emulator, debug). */
data class OtpSession(
    val expiresAtEpochMs: Long,
    val devOtpCode: String? = null,
)

/** Kết quả initiateTransfer: phiên giao dịch chờ OTP + thông tin phí/người nhận. */
data class TransferInitiation(
    val txnId: String,
    val recipientName: String,
    val bankShortName: String,
    val feeVnd: Long,
    val totalDebitVnd: Long,
)

interface TransactionRepository {
    /**
     * Xin mã OTP cho phiên giao dịch [txSessionId] (= idempotencyKey, hoặc txnId khi transfer).
     * [requireTransactionPin] = true (chỉ flow chuyển tiền): server bắt buộc PIN giao dịch
     * đã cài trong Hồ sơ trước khi phát hành OTP; kết quả verify cache theo txSessionId
     * nên resend không cần nhập lại.
     */
    suspend fun requestOtp(
        txSessionId: String,
        transactionPin: String? = null,
        requireTransactionPin: Boolean = false,
    ): FinDResult<OtpSession>

    /** Cài/đổi mã PIN giao dịch 6 số (lưu hash phía server). */
    suspend fun setTransactionPin(pin: String): FinDResult<Unit>

    /** Trả về txId sau khi giao dịch nguyên tử (atomic) thành công. */
    suspend fun executeAtomicTransaction(request: TransferRequest): FinDResult<String>

    /**
     * Bước 1 pipeline chuyển tiền: validate + tạo `transfer_intents/{txnId}`.
     * Dùng cho INTERNAL_TRANSFER / EXTERNAL_TRANSFER (Sprint 4).
     */
    suspend fun initiateTransfer(request: TransferRequest): FinDResult<TransferInitiation>

    /**
     * Bước 3 pipeline chuyển tiền: verify OTP (gắn txnId) + idempotencyKey
     * + Firestore transaction nguyên tử. Trả về txId giao dịch.
     */
    suspend fun confirmTransfer(
        txnId: String,
        otpCode: String,
        idempotencyKey: String,
    ): FinDResult<String>
}

const val INTERNAL_BANK_CODE = "FIND"
