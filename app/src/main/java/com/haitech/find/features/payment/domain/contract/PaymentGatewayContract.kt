package com.haitech.find.features.payment.domain.contract

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.Money
import kotlinx.coroutines.flow.Flow

enum class PaymentProvider(
    val displayName: String,
    val feeVnd: Long,
) {
    VNPAY("VNPay QR / Thẻ nội địa", 0L),
    STRIPE("Stripe (Thẻ Visa / Mastercard)", 3_300L),
}

enum class PaymentStatus { SUCCESS, PENDING, FAILED }

data class GatewayTopUpSession(
    val sessionId: String,
    val provider: PaymentProvider,
    val checkoutUrlOrClientSecret: String,
    val amount: Money,
    val fee: Money,
    val totalCharge: Money,
)

data class PaymentResultData(
    val txId: String,
    val provider: PaymentProvider,
    val status: PaymentStatus,
    val targetAccountNumber: String,
    val amount: Money,
    val fee: Money,
    val timestampMs: Long,
    val failureReason: String? = null,
)

/** Trạng thái phiên nạp realtime từ `payment_sessions/{sessionId}`. */
data class PaymentSessionState(
    val status: PaymentStatus,
    // null khi session còn PENDING (chưa có kết quả)
    val result: PaymentResultData? = null,
)

interface PaymentGatewayRepository {
    suspend fun createTopUpSession(
        targetAccountId: String,
        provider: PaymentProvider,
        amount: Money,
        idempotencyKey: String,
        otpCode: String,
    ): FinDResult<GatewayTopUpSession>

    /**
     * Lắng nghe realtime `payment_sessions/{sessionId}` — webhook Stripe/VNPay
     * (hoặc dev simulator trên Emulator) cập nhật status → phát PaymentResultData.
     * emit null result khi session chưa kết thúc (PENDING).
     */
    fun observePaymentSession(sessionId: String): Flow<FinDResult<PaymentSessionState>>

    /**
     * CHỈ Emulator: giả lập callback cổng thanh toán (Stripe/VNPay thật không
     * gọi được từ máy local). Production backend reject.
     */
    suspend fun simulatePaymentCallback(
        sessionId: String,
        success: Boolean,
    ): FinDResult<Unit>
}
