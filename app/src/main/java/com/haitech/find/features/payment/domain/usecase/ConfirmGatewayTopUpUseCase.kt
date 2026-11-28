package com.haitech.find.features.payment.domain.usecase

import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.payment.domain.contract.PaymentGatewayRepository
import com.haitech.find.features.payment.domain.contract.PaymentResultData
import javax.inject.Inject

/** Xác nhận hoàn tất nạp tiền sau 2FA OTP / callback cổng thanh toán. */
class ConfirmGatewayTopUpUseCase
    @Inject
    constructor(
        private val paymentGatewayRepository: PaymentGatewayRepository,
    ) {
        suspend operator fun invoke(
            sessionId: String,
            otpCode: String,
            idempotencyKey: String,
        ): FinDResult<PaymentResultData> {
            if (sessionId.isBlank()) {
                return FinDResult.Failure(FinDError.Unknown("Phiên thanh toán không hợp lệ"))
            }
            if (otpCode.length != OTP_CODE_LENGTH) {
                return FinDResult.Failure(FinDError.InvalidOrExpiredOtp)
            }
            if (idempotencyKey.isBlank()) {
                return FinDResult.Failure(FinDError.Unknown("idempotencyKey không được để trống"))
            }
            return paymentGatewayRepository.confirmTopUpWithOtp(
                sessionId = sessionId,
                otpCode = otpCode.trim(),
                idempotencyKey = idempotencyKey,
            )
        }

        private companion object {
            const val OTP_CODE_LENGTH = 6
        }
    }
