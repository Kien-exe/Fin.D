package com.haitech.find.features.transfer.domain.usecase

import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.transfer.domain.contract.RecipientLookupResult
import com.haitech.find.features.transfer.domain.contract.RecipientRepository
import javax.inject.Inject

/** Tra cứu tên chủ tài khoản nội bộ / liên ngân hàng trước khi chuyển tiền. */
class LookupRecipientUseCase
    @Inject
    constructor(
        private val recipientRepository: RecipientRepository,
    ) {
        suspend operator fun invoke(
            bankCode: String,
            accountNumber: String,
        ): FinDResult<RecipientLookupResult> {
            val normalized = accountNumber.trim()
            if (normalized.length < MIN_ACCOUNT_LENGTH || !normalized.all { it.isDigit() }) {
                return FinDResult.Failure(FinDError.Unknown("Số tài khoản không hợp lệ"))
            }
            return recipientRepository.lookupAccountHolder(bankCode, normalized)
        }

        private companion object {
            const val MIN_ACCOUNT_LENGTH = 6
        }
    }
