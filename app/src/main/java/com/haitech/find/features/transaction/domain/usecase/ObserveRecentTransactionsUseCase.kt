package com.haitech.find.features.transaction.domain.usecase

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.transaction.domain.contract.TransactionHistoryRepository
import com.haitech.find.features.transaction.domain.contract.TransactionItem
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Lắng nghe realtime lịch sử giao dịch gần nhất của 1 tài khoản. */
class ObserveRecentTransactionsUseCase
    @Inject
    constructor(
        private val transactionHistoryRepository: TransactionHistoryRepository,
    ) {
        operator fun invoke(
            accountId: String,
            limit: Int = TransactionHistoryRepository.DEFAULT_RECENT_LIMIT,
        ): Flow<FinDResult<List<TransactionItem>>> = transactionHistoryRepository.observeRecentTransactions(accountId, limit)
    }
