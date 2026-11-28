package com.haitech.find.features.payment.data.repository

import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.Money
import com.haitech.find.features.payment.domain.contract.GatewayTopUpSession
import com.haitech.find.features.payment.domain.contract.PaymentGatewayRepository
import com.haitech.find.features.payment.domain.contract.PaymentProvider
import com.haitech.find.features.payment.domain.contract.PaymentResultData
import com.haitech.find.features.payment.domain.contract.PaymentStatus
import kotlinx.coroutines.delay
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Mock cổng thanh toán VNPay/Stripe cho demo Dev A.
 * Sprint 5 Dev B sẽ nối backend thật (tạo checkout session + webhook/callback).
 * Session lưu in-memory để confirmTopUpWithOtp trả đúng thông tin ban đầu.
 */
@Singleton
class FakePaymentGatewayRepositoryImpl
    @Inject
    constructor() : PaymentGatewayRepository {
        private data class StoredSession(
            val targetAccountId: String,
            val provider: PaymentProvider,
            val amount: Money,
            val fee: Money,
        )

        private val sessions = ConcurrentHashMap<String, StoredSession>()

        override suspend fun createTopUpSession(
            targetAccountId: String,
            provider: PaymentProvider,
            amount: Money,
            idempotencyKey: String,
        ): FinDResult<GatewayTopUpSession> {
            delay(500) // Giả lập gọi cổng thanh toán
            if (targetAccountId.isBlank() || amount.amountVnd <= 0L) {
                return FinDResult.Failure(FinDError.Unknown("Thông tin phiên nạp không hợp lệ"))
            }
            val sessionId = "sess_${UUID.randomUUID().toString().take(12)}"
            val fee = Money(provider.feeVnd)
            sessions[sessionId] = StoredSession(targetAccountId, provider, amount, fee)
            return FinDResult.Success(
                GatewayTopUpSession(
                    sessionId = sessionId,
                    provider = provider,
                    // Mock checkout URL — Dev B sẽ trả URL Stripe/VNPay thật
                    checkoutUrlOrClientSecret = "https://pay.find.vn/checkout/$sessionId",
                    amount = amount,
                    fee = fee,
                    totalCharge = Money(amount.amountVnd + provider.feeVnd),
                ),
            )
        }

        override suspend fun confirmTopUpWithOtp(
            sessionId: String,
            otpCode: String,
            idempotencyKey: String,
        ): FinDResult<PaymentResultData> {
            delay(700) // Giả lập xác nhận với cổng
            val session =
                sessions[sessionId]
                    ?: return FinDResult.Failure(FinDError.Unknown("Phiên thanh toán không tồn tại hoặc đã hết hạn"))
            if (otpCode.length != OTP_LENGTH) {
                return FinDResult.Failure(FinDError.InvalidOrExpiredOtp)
            }
            sessions.remove(sessionId)
            return FinDResult.Success(
                PaymentResultData(
                    txId = "TXN-${UUID.randomUUID().toString().take(8).uppercase()}",
                    provider = session.provider,
                    status = PaymentStatus.SUCCESS,
                    // accountId của Firestore trùng accountNumber — đủ cho màn kết quả demo
                    targetAccountNumber = session.targetAccountId,
                    amount = session.amount,
                    fee = session.fee,
                    timestampMs = System.currentTimeMillis(),
                ),
            )
        }

        private companion object {
            const val OTP_LENGTH = 6
        }
    }
