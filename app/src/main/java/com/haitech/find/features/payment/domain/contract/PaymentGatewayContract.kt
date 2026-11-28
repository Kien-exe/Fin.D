package com.haitech.find.features.payment.domain.contract

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.Money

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

interface PaymentGatewayRepository {
    suspend fun createTopUpSession(
        targetAccountId: String,
        provider: PaymentProvider,
        amount: Money,
        idempotencyKey: String,
    ): FinDResult<GatewayTopUpSession>

    suspend fun confirmTopUpWithOtp(
        sessionId: String,
        otpCode: String,
        idempotencyKey: String,
    ): FinDResult<PaymentResultData>
}
