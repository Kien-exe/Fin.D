package com.haitech.find.features.account.domain.usecase

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.account.domain.contract.AccountRepository
import com.haitech.find.features.account.domain.contract.BankAccount
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveAccountsUseCase
    @Inject
    constructor(
        private val accountRepository: AccountRepository,
    ) {
        operator fun invoke(userId: String): Flow<FinDResult<List<BankAccount>>> = accountRepository.observeAccounts(userId)
    }
