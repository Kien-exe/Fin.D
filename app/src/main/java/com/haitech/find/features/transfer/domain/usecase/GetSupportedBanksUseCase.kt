package com.haitech.find.features.transfer.domain.usecase

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.transfer.domain.contract.BankInfo
import com.haitech.find.features.transfer.domain.contract.RecipientRepository
import javax.inject.Inject

/** Danh sách ngân hàng hỗ trợ chuyển khoản liên ngân hàng. */
class GetSupportedBanksUseCase
    @Inject
    constructor(
        private val recipientRepository: RecipientRepository,
    ) {
        suspend operator fun invoke(): FinDResult<List<BankInfo>> =
            when (val result = recipientRepository.getSupportedBanks()) {
                is FinDResult.Success ->
                    // Picker liên ngân hàng không gồm ngân hàng nội bộ (FIND)
                    FinDResult.Success(result.data.filter { it.code != INTERNAL_BANK_CODE })
                is FinDResult.Failure -> result
            }

        private companion object {
            const val INTERNAL_BANK_CODE = "FIND"
        }
    }
