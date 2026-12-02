package com.haitech.find.features.payment.domain.usecase

import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.payment.domain.contract.PaymentGatewayRepository
import javax.inject.Inject

/** Giả lập callback cổng thanh toán — CHỈ dùng trên Emulator để demo. */
class SimulatePaymentCallbackUseCase
    @Inject
    constructor(
        private val paymentGatewayRepository: PaymentGatewayRepository,
    ) {
        suspend operator fun invoke(
            sessionId: String,
            success: Boolean,
        ): FinDResult<Unit> {
            if (sessionId.isBlank()) {
                return FinDResult.Failure(FinDError.Unknown("Phiên thanh toán không hợp lệ"))
            }
            return paymentGatewayRepository.simulatePaymentCallback(sessionId, success)
        }
    }
