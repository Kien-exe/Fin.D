package com.haitech.find.features.account.domain.repository

import com.haitech.find.features.account.domain.model.BankAccount
import kotlinx.coroutines.flow.Flow

interface AccountRepository {
    fun observeAccounts(userId: String): Flow<Result<List<BankAccount>>>
}
