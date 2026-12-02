package com.haitech.find.features.payment.data.repository

import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.Money
import com.haitech.find.features.payment.domain.contract.GatewayTopUpSession
import com.haitech.find.features.payment.domain.contract.PaymentGatewayRepository
import com.haitech.find.features.payment.domain.contract.PaymentProvider
import com.haitech.find.features.payment.domain.contract.PaymentResultData
import com.haitech.find.features.payment.domain.contract.PaymentSessionState
import com.haitech.find.features.payment.domain.contract.PaymentStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Mock cổng thanh toán VNPay/Stripe cho demo Dev A (không cần backend).
 * Sprint 5 Dev B: FirebasePaymentGatewayRepositoryImpl thay thế khi chạy
 * Emulator/Production — session thật do webhook/IPN cập nhật.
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
        private val sessionStates = ConcurrentHashMap<String, MutableStateFlow<PaymentSessionState>>()

        override suspend fun createTopUpSession(
            targetAccountId: String,
            provider: PaymentProvider,
            amount: Money,
            idempotencyKey: String,
            otpCode: String,
        ): FinDResult<GatewayTopUpSession> {
            delay(500) // Giả lập gọi cổng thanh toán
            if (targetAccountId.isBlank() || amount.amountVnd <= 0L || otpCode.length != 6) {
                return FinDResult.Failure(FinDError.Unknown("Thông tin phiên nạp không hợp lệ"))
            }
            val sessionId = "sess_${UUID.randomUUID().toString().take(12)}"
            val fee = Money(provider.feeVnd)
            sessions[sessionId] = StoredSession(targetAccountId, provider, amount, fee)
            sessionStates[sessionId] = MutableStateFlow(PaymentSessionState(PaymentStatus.PENDING))
            return FinDResult.Success(
                GatewayTopUpSession(
                    sessionId = sessionId,
                    provider = provider,
                    // sandbox:// → ViewModel tự giả lập callback (không mở browser được)
                    checkoutUrlOrClientSecret = "sandbox://topup/$sessionId",
                    amount = amount,
                    fee = fee,
                    totalCharge = Money(amount.amountVnd + provider.feeVnd),
                ),
            )
        }

        override fun observePaymentSession(sessionId: String): Flow<FinDResult<PaymentSessionState>> {
            val stateFlow =
                sessionStates[sessionId]
                    ?: return kotlinx.coroutines.flow.flowOf(
                        FinDResult.Failure(FinDError.Unknown("Phiên thanh toán không tồn tại hoặc đã hết hạn")),
                    )
            return stateFlow.map { FinDResult.Success(it) }
        }

        override suspend fun simulatePaymentCallback(
            sessionId: String,
            success: Boolean,
        ): FinDResult<Unit> {
            delay(400)
            val session =
                sessions[sessionId]
                    ?: return FinDResult.Failure(FinDError.Unknown("Phiên thanh toán không tồn tại"))
            val stateFlow = sessionStates[sessionId] ?: return FinDResult.Failure(FinDError.Unknown("Phiên không hợp lệ"))

            val result =
                PaymentResultData(
                    txId = "TXN-${UUID.randomUUID().toString().take(8).uppercase()}",
                    provider = session.provider,
                    status = if (success) PaymentStatus.SUCCESS else PaymentStatus.FAILED,
                    targetAccountNumber = session.targetAccountId,
                    amount = session.amount,
                    fee = session.fee,
                    timestampMs = System.currentTimeMillis(),
                    failureReason = if (success) null else "Thẻ bị từ chối (giả lập)",
                )
            stateFlow.value =
                PaymentSessionState(
                    status = result.status,
                    result = result,
                )
            return FinDResult.Success(Unit)
        }
    }
