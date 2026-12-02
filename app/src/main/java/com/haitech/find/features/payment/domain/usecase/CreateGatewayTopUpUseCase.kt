package com.haitech.find.features.payment.domain.usecase

import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.Money
import com.haitech.find.features.payment.domain.contract.GatewayTopUpSession
import com.haitech.find.features.payment.domain.contract.PaymentGatewayRepository
import com.haitech.find.features.payment.domain.contract.PaymentProvider
import javax.inject.Inject

/** Validate số tiền + khởi tạo phiên nạp qua cổng Stripe/VNPay (idempotencyKey chống double-tap). */
class CreateGatewayTopUpUseCase
    @Inject
    constructor(
        private val paymentGatewayRepository: PaymentGatewayRepository,
    ) {
        suspend operator fun invoke(
            targetAccountId: String,
            provider: PaymentProvider,
            amount: Money,
            idempotencyKey: String,
            otpCode: String,
        ): FinDResult<GatewayTopUpSession> {
            if (targetAccountId.isBlank()) {
                return FinDResult.Failure(FinDError.Unknown("Chưa chọn tài khoản nhận tiền"))
            }
            if (amount.amountVnd < MIN_AMOUNT_VND) {
                return FinDResult.Failure(FinDError.Unknown("Số tiền nạp tối thiểu là 20.000 ₫"))
            }
            if (idempotencyKey.isBlank()) {
                return FinDResult.Failure(FinDError.Unknown("idempotencyKey không được để trống"))
            }
            return paymentGatewayRepository.createTopUpSession(
                targetAccountId = targetAccountId,
                provider = provider,
                amount = amount,
                idempotencyKey = idempotencyKey,
                otpCode = otpCode,
            )
        }

        private companion object {
            const val MIN_AMOUNT_VND = 20_000L
        }
    }
