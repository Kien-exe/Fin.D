package com.haitech.find.features.payment.domain.usecase

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.payment.domain.contract.PaymentGatewayRepository
import com.haitech.find.features.payment.domain.contract.PaymentSessionState
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Lắng nghe realtime trạng thái phiên nạp (webhook/IPN hoặc simulator). */
class ObservePaymentSessionUseCase
    @Inject
    constructor(
        private val paymentGatewayRepository: PaymentGatewayRepository,
    ) {
        operator fun invoke(sessionId: String): Flow<FinDResult<PaymentSessionState>> =
            paymentGatewayRepository.observePaymentSession(sessionId)
    }
