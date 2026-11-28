package com.haitech.find.features.transaction.domain.usecase

import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.transaction.domain.contract.TransactionRepository
import javax.inject.Inject

/**
 * Bước 3 pipeline chuyển tiền: verify OTP (gắn txnId) + idempotencyKey +
 * Firestore transaction nguyên tử. Trả về txId giao dịch.
 */
class ConfirmTransferUseCase
    @Inject
    constructor(
        private val transactionRepository: TransactionRepository,
    ) {
        suspend operator fun invoke(
            txnId: String,
            otpCode: String,
            idempotencyKey: String,
        ): FinDResult<String> {
            if (txnId.isBlank()) {
                return FinDResult.Failure(FinDError.Unknown("Phiên chuyển tiền không hợp lệ"))
            }
            if (otpCode.length != OTP_CODE_LENGTH) {
                return FinDResult.Failure(FinDError.InvalidOrExpiredOtp)
            }
            if (idempotencyKey.isBlank()) {
                return FinDResult.Failure(FinDError.Unknown("idempotencyKey không được để trống"))
            }
            return transactionRepository.confirmTransfer(
                txnId = txnId,
                otpCode = otpCode.trim(),
                idempotencyKey = idempotencyKey,
            )
        }

        private companion object {
            const val OTP_CODE_LENGTH = 6
        }
    }
