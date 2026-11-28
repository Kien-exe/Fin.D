package com.haitech.find.features.account.domain.usecase

import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.account.domain.contract.AccountRepository
import javax.inject.Inject

class UpdateSavingInterestRateUseCase
    @Inject
    constructor(
        private val accountRepository: AccountRepository,
    ) {
        suspend operator fun invoke(
            accountId: String,
            newRatePercent: Double,
        ): FinDResult<Unit> {
            if (accountId.isBlank()) {
                return FinDResult.Failure(FinDError.Unknown("accountId không được để trống"))
            }
            if (newRatePercent <= 0.0 || newRatePercent > MAX_SAVING_RATE_PERCENT) {
                return FinDResult.Failure(FinDError.Unknown("Lãi suất phải trong khoảng (0, $MAX_SAVING_RATE_PERCENT]%"))
            }
            return accountRepository.updateSavingInterestRate(accountId, newRatePercent)
        }

        private companion object {
            const val MAX_SAVING_RATE_PERCENT = 30.0
        }
    }
