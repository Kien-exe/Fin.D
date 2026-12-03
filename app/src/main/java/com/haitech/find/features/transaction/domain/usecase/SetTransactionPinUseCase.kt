package com.haitech.find.features.transaction.domain.usecase

import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.transaction.domain.contract.TransactionRepository
import javax.inject.Inject

/** Cài/đổi mã PIN giao dịch 6 số — server lưu hash, verify khi requestOtp. */
class SetTransactionPinUseCase
    @Inject
    constructor(
        private val transactionRepository: TransactionRepository,
    ) {
        suspend operator fun invoke(pin: String): FinDResult<Unit> {
            if (!pin.matches(Regex("^\\d{6}$")) || pin.all { it == pin.first() }) {
                return FinDResult.Failure(
                    FinDError.Unknown("Mã PIN phải gồm 6 chữ số và không được trùng nhau"),
                )
            }
            return transactionRepository.setTransactionPin(pin)
        }
    }
