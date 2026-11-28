package com.haitech.find.features.transaction.data.repository

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.Money
import com.haitech.find.features.transaction.domain.contract.PagedTransactions
import com.haitech.find.features.transaction.domain.contract.TransactionDirection
import com.haitech.find.features.transaction.domain.contract.TransactionFilter
import com.haitech.find.features.transaction.domain.contract.TransactionHistoryRepository
import com.haitech.find.features.transaction.domain.contract.TransactionItem
import com.haitech.find.features.transaction.domain.contract.TransactionType
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

/**
 * Mock 45 giao dịch đa dạng (đủ loại, đủ ngày) phục vụ test filter + phân trang.
 * Cursor = id của item cuối trang; sắp xếp createdAt giảm dần như Firestore.
 */
@Singleton
class FakeTransactionHistoryRepositoryImpl
    @Inject
    constructor() : TransactionHistoryRepository {
        private val allTransactions: List<TransactionItem> by lazy { generateTransactions() }

        override suspend fun getTransactions(
            filter: TransactionFilter,
            pageSize: Int,
            cursorId: String?,
        ): FinDResult<PagedTransactions> {
            delay(400) // Giả lập độ trễ mạng

            val filtered =
                allTransactions.filter { tx ->
                    (filter.accountId == null || tx.accountId == filter.accountId) &&
                        (filter.type == null || tx.type == filter.type) &&
                        (filter.fromEpochMs == null || tx.createdAtEpochMs >= filter.fromEpochMs) &&
                        (filter.toEpochMs == null || tx.createdAtEpochMs <= filter.toEpochMs)
                }

            val startIndex =
                cursorId?.let { id ->
                    filtered.indexOfFirst { it.id == id }.let { if (it >= 0) it + 1 else 0 }
                } ?: 0

            val page = filtered.drop(startIndex).take(pageSize)
            val hasMore = startIndex + page.size < filtered.size
            return FinDResult.Success(
                PagedTransactions(
                    items = page,
                    nextCursorId = if (hasMore) page.lastOrNull()?.id else null,
                    hasMore = hasMore,
                ),
            )
        }

        override fun observeRecentTransactions(
            accountId: String,
            limit: Int,
        ): Flow<FinDResult<List<TransactionItem>>> =
            flow {
                delay(300) // Giả lập độ trễ mạng
                emit(
                    FinDResult.Success(
                        allTransactions
                            .filter { it.accountId == accountId }
                            .take(limit),
                    ),
                )
            }

        private fun generateTransactions(): List<TransactionItem> {
            val now = System.currentTimeMillis()
            val dayMs = 24L * 60 * 60 * 1000
            val counterpartyPool =
                listOf(
                    "Nguyễn Thị Lan" to "Chuyển tiền mua sắm",
                    "Trần Văn Minh" to "Thanh toán ăn uống",
                    "Lê Hoàng Nam" to "Chia sẻ chi phí",
                    "Phạm Thu Hà" to "Quà tặng sinh nhật",
                    "Võ Đức Thắng" to "Thuê nhà tháng này",
                    "EVN HCMC" to "Tiền điện tháng",
                    "VNPT" to "Cước điện thoại",
                    "Shopee VN" to "Đơn hàng #84213",
                    "Grab Vietnam" to "Chuyến xe công nghệ",
                )
            val types = TransactionType.entries.toTypedArray()
            return (0 until TOTAL_COUNT).map { index ->
                val (name, note) = counterpartyPool[index % counterpartyPool.size]
                val type = types[index % types.size]
                val isCredit = type == TransactionType.DEPOSIT
                TransactionItem(
                    id = "tx_fake_$index",
                    accountId = "acc_${index % 3 + 1}",
                    type = type,
                    direction = if (isCredit) TransactionDirection.CREDIT else TransactionDirection.DEBIT,
                    amount = Money(Random.nextLong(MIN_AMOUNT, MAX_AMOUNT)),
                    counterpartyName = name,
                    note = note,
                    // Rải đều 45 giao dịch trong ~60 ngày gần nhất
                    createdAtEpochMs = now - (index * 1.3 * dayMs).toLong(),
                )
            }
        }

        private companion object {
            const val TOTAL_COUNT = 45
            const val MIN_AMOUNT = 50_000L
            const val MAX_AMOUNT = 5_000_000L
        }
    }
