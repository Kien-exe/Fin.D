package com.haitech.find.features.transaction.domain.usecase

import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.transaction.domain.contract.OtpSession
import com.haitech.find.features.transaction.domain.contract.TransactionRepository
import javax.inject.Inject

class RequestOtpUseCase
    @Inject
    constructor(
        private val transactionRepository: TransactionRepository,
    ) {
        suspend operator fun invoke(
            txSessionId: String,
            transactionPin: String? = null,
            requireTransactionPin: Boolean = false,
        ): FinDResult<OtpSession> {
            if (txSessionId.isBlank()) {
                return FinDResult.Failure(FinDError.Unknown("txSessionId không được để trống"))
            }
            return transactionRepository.requestOtp(
                txSessionId = txSessionId,
                transactionPin = transactionPin,
                requireTransactionPin = requireTransactionPin,
            )
        }
    }
