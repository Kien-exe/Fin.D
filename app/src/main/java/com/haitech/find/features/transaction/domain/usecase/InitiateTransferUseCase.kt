package com.haitech.find.features.transaction.domain.usecase

import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.Money
import com.haitech.find.features.transaction.domain.contract.INTERNAL_BANK_CODE
import com.haitech.find.features.transaction.domain.contract.TransactionRepository
import com.haitech.find.features.transaction.domain.contract.TransactionType
import com.haitech.find.features.transaction.domain.contract.TransferInitiation
import com.haitech.find.features.transaction.domain.contract.TransferRequest
import javax.inject.Inject

/**
 * Bước 1 pipeline chuyển tiền: validate + tạo transfer_intent chờ OTP.
 * Trả về [TransferInitiation] chứa txnId — dùng làm txSessionId cho requestOtp
 * và tham số txnId cho confirmTransfer.
 */
class InitiateTransferUseCase
    @Inject
    constructor(
        private val transactionRepository: TransactionRepository,
    ) {
        suspend operator fun invoke(
            fromAccountId: String,
            toAccountNumber: String,
            bankCode: String,
            amount: Money,
            note: String,
            faceVerifyToken: String? = null,
        ): FinDResult<TransferInitiation> {
            if (fromAccountId.isBlank() || toAccountNumber.isBlank()) {
                return FinDResult.Failure(FinDError.Unknown("Thông tin tài khoản nguồn/đích không hợp lệ"))
            }
            if (amount.amountVnd < MIN_AMOUNT_VND) {
                return FinDResult.Failure(FinDError.Unknown("Số tiền chuyển tối thiểu là 10.000 ₫"))
            }
            val normalizedBank = bankCode.ifBlank { INTERNAL_BANK_CODE }
            val request =
                TransferRequest(
                    fromAccountId = fromAccountId,
                    toAccountNumber = toAccountNumber.trim(),
                    amount = amount,
                    type =
                        if (normalizedBank == INTERNAL_BANK_CODE) {
                            TransactionType.INTERNAL_TRANSFER
                        } else {
                            TransactionType.EXTERNAL_TRANSFER
                        },
                    note = note.trim(),
                    bankCode = normalizedBank,
                    faceVerifyToken = faceVerifyToken,
                    // initiate không cần idempotency — gắn ở confirmTransfer
                    idempotencyKey = "",
                )
            return transactionRepository.initiateTransfer(request)
        }

        private companion object {
            const val MIN_AMOUNT_VND = 10_000L
        }
    }
