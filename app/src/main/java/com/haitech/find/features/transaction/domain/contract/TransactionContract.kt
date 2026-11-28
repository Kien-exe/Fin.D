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
    val otpCode: String,
    // UUID sinh 1 lần cho mỗi phiên giao dịch (chống Double Spending)
    val idempotencyKey: String,
)

interface TransactionRepository {
    /** Trả về epoch ms thời điểm hết hạn của OTP. */
    suspend fun requestOtp(txSessionId: String): FinDResult<Long>

    /** Trả về txId sau khi giao dịch nguyên tử (atomic) thành công. */
    suspend fun executeAtomicTransaction(request: TransferRequest): FinDResult<String>
}
