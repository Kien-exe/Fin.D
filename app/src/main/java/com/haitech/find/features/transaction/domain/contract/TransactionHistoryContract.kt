package com.haitech.find.features.transaction.domain.contract

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.Money

enum class TransactionDirection { CREDIT, DEBIT }

data class TransactionItem(
    val id: String,
    val accountId: String,
    val type: TransactionType,
    val direction: TransactionDirection,
    val amount: Money,
    val counterpartyName: String,
    val note: String,
    val createdAtEpochMs: Long,
)

data class TransactionFilter(
    val accountId: String? = null,
    val type: TransactionType? = null,
    val fromEpochMs: Long? = null,
    val toEpochMs: Long? = null,
)

data class PagedTransactions(
    val items: List<TransactionItem>,
    val nextCursorId: String?,
    val hasMore: Boolean,
)

interface TransactionHistoryRepository {
    suspend fun getTransactions(
        filter: TransactionFilter,
        pageSize: Int = DEFAULT_PAGE_SIZE,
        cursorId: String? = null,
    ): FinDResult<PagedTransactions>

    companion object {
        const val DEFAULT_PAGE_SIZE = 15
    }
}
