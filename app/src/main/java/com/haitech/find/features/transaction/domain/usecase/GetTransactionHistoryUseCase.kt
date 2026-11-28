package com.haitech.find.features.transaction.domain.usecase

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.transaction.domain.contract.PagedTransactions
import com.haitech.find.features.transaction.domain.contract.TransactionFilter
import com.haitech.find.features.transaction.domain.contract.TransactionHistoryRepository
import javax.inject.Inject

class GetTransactionHistoryUseCase
    @Inject
    constructor(
        private val repository: TransactionHistoryRepository,
    ) {
        suspend operator fun invoke(
            filter: TransactionFilter,
            pageSize: Int = TransactionHistoryRepository.DEFAULT_PAGE_SIZE,
            cursorId: String? = null,
        ): FinDResult<PagedTransactions> = repository.getTransactions(filter, pageSize, cursorId)
    }
