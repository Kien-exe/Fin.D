package com.haitech.find.features.transaction.domain.usecase

import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.Money
import com.haitech.find.features.transaction.domain.contract.TransactionRepository
import com.haitech.find.features.transaction.domain.contract.TransactionType
import com.haitech.find.features.transaction.domain.contract.TransferRequest
import javax.inject.Inject

class ExecuteTransferUseCase
    @Inject
    constructor(
        private val transactionRepository: TransactionRepository,
    ) {
        suspend operator fun invoke(
            fromAccountId: String,
            toAccountNumber: String,
            amount: Money,
            type: TransactionType,
            note: String,
            otpCode: String,
            idempotencyKey: String,
        ): FinDResult<String> {
            if (fromAccountId.isBlank() || toAccountNumber.isBlank()) {
                return FinDResult.Failure(FinDError.Unknown("Thông tin tài khoản nguồn/đích không hợp lệ"))
            }
            if (amount.amountVnd <= 0L) {
                return FinDResult.Failure(FinDError.Unknown("Số tiền phải lớn hơn 0"))
            }
            if (otpCode.length != OTP_CODE_LENGTH) {
                return FinDResult.Failure(FinDError.InvalidOrExpiredOtp)
            }
            if (idempotencyKey.isBlank()) {
                return FinDResult.Failure(FinDError.Unknown("idempotencyKey không được để trống"))
            }
            val request =
                TransferRequest(
                    fromAccountId = fromAccountId,
                    toAccountNumber = toAccountNumber.trim(),
                    amount = amount,
                    type = type,
                    note = note.trim(),
                    otpCode = otpCode.trim(),
                    idempotencyKey = idempotencyKey,
                )
            return transactionRepository.executeAtomicTransaction(request)
        }

        private companion object {
            const val OTP_CODE_LENGTH = 6
        }
    }
