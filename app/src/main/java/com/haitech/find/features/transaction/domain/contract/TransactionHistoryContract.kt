package com.haitech.find.features.transaction.domain.contract

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.Money
import kotlinx.coroutines.flow.Flow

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

    /**
     * Lắng nghe realtime [limit] giao dịch gần nhất của 1 tài khoản.
     * Firestore `addSnapshotListener` — giao dịch mới xuất hiện tức thì sau khi
     * `executeAtomicTransaction` commit (số dư & lịch sử không bị stale).
     */
    fun observeRecentTransactions(
        accountId: String,
        limit: Int = DEFAULT_RECENT_LIMIT,
    ): Flow<FinDResult<List<TransactionItem>>>

    companion object {
        const val DEFAULT_PAGE_SIZE = 15
        const val DEFAULT_RECENT_LIMIT = 10
    }
}
