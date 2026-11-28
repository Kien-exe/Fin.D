package com.haitech.find.features.transaction.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.haitech.find.core.data.toFinDError
import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.Money
import com.haitech.find.features.transaction.domain.contract.PagedTransactions
import com.haitech.find.features.transaction.domain.contract.TransactionDirection
import com.haitech.find.features.transaction.domain.contract.TransactionFilter
import com.haitech.find.features.transaction.domain.contract.TransactionHistoryRepository
import com.haitech.find.features.transaction.domain.contract.TransactionItem
import com.haitech.find.features.transaction.domain.contract.TransactionType
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Đọc lịch sử giao dịch từ Firestore `transactions` (schema Sprint 3 Dev B:
 * `id, ownerId, accountId, type, direction, amount, counterpartyName, note,
 * otpVerified, status, createdAt`). Client chỉ đọc — ghi qua Cloud Functions.
 * Filter đẩy xuống server (`whereEqualTo`/`whereGreaterThanOrEqualTo`) + phân trang
 * cursor `startAfter(documentSnapshot)` — cần composite indexes trong firestore.indexes.json.
 */
@Singleton
class FirebaseTransactionHistoryRepositoryImpl
    @Inject
    constructor(
        private val auth: FirebaseAuth,
        private val db: FirebaseFirestore,
    ) : TransactionHistoryRepository {
        override suspend fun getTransactions(
            filter: TransactionFilter,
            pageSize: Int,
            cursorId: String?,
        ): FinDResult<PagedTransactions> {
            val uid =
                auth.currentUser?.uid
                    ?: return FinDResult.Failure(FinDError.UnauthorizedRole)

            return try {
                var query: Query =
                    db.collection(COLLECTION_TRANSACTIONS)
                        .whereEqualTo(FIELD_OWNER_ID, uid)
                query = applyFilters(query, filter)
                query = query.orderBy(FIELD_CREATED_AT, Query.Direction.DESCENDING)

                // Con trỏ phân trang: cursorId là id document của item cuối trang trước.
                if (cursorId != null) {
                    val cursorDoc =
                        db.collection(COLLECTION_TRANSACTIONS).document(cursorId).get().await()
                    if (cursorDoc.exists()) {
                        query = query.startAfter(cursorDoc)
                    }
                }

                // Lấy dư 1 phần tử (pageSize + 1) để xác định chính xác hasMore
                val snapshot = query.limit((pageSize + 1).toLong()).get().await()
                val docs = snapshot.documents
                val hasMore = docs.size > pageSize
                val pageDocs = if (hasMore) docs.take(pageSize) else docs

                FinDResult.Success(
                    PagedTransactions(
                        items = pageDocs.mapNotNull { it.toTransactionItem() },
                        nextCursorId = if (hasMore) pageDocs.lastOrNull()?.id else null,
                        hasMore = hasMore,
                    ),
                )
            } catch (e: FirebaseFirestoreException) {
                FinDResult.Failure(
                    if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        FinDError.UnauthorizedRole
                    } else {
                        e.toFinDError()
                    },
                )
            } catch (e: java.io.IOException) {
                FinDResult.Failure(e.toFinDError())
            }
        }

        override fun observeRecentTransactions(
            accountId: String,
            limit: Int,
        ): Flow<FinDResult<List<TransactionItem>>> =
            callbackFlow {
                val uid =
                    auth.currentUser?.uid
                        ?: run {
                            trySend(FinDResult.Failure(FinDError.UnauthorizedRole))
                            close()
                            return@callbackFlow
                        }

                val registration =
                    db.collection(COLLECTION_TRANSACTIONS)
                        .whereEqualTo(FIELD_OWNER_ID, uid)
                        .whereEqualTo(FIELD_ACCOUNT_ID, accountId)
                        .orderBy(FIELD_CREATED_AT, Query.Direction.DESCENDING)
                        .limit(limit.toLong())
                        .addSnapshotListener { snapshot, error ->
                            when {
                                error != null -> {
                                    trySend(
                                        FinDResult.Failure(
                                            if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                                                FinDError.UnauthorizedRole
                                            } else {
                                                FinDError.NetworkUnavailable
                                            },
                                        ),
                                    )
                                }
                                snapshot != null -> {
                                    val items =
                                        snapshot.documents.mapNotNull { doc ->
                                            // Fallback currentTimeMillis khi serverTimestamp() đang pending local
                                            val createdAtMs =
                                                doc.getTimestamp(FIELD_CREATED_AT)?.toDate()?.time
                                                    ?: System.currentTimeMillis()
                                            doc.toTransactionItem(createdAtMs)
                                        }
                                    trySend(FinDResult.Success(items))
                                }
                            }
                        }
                awaitClose { registration.remove() }
            }

        private fun applyFilters(
            query: Query,
            filter: TransactionFilter,
        ): Query {
            var result = query
            filter.accountId?.let { result = result.whereEqualTo(FIELD_ACCOUNT_ID, it) }
            filter.type?.let { result = result.whereEqualTo(FIELD_TYPE, it.name) }
            filter.fromEpochMs?.let {
                result = result.whereGreaterThanOrEqualTo(FIELD_CREATED_AT, Timestamp(Date(it)))
            }
            filter.toEpochMs?.let {
                result = result.whereLessThanOrEqualTo(FIELD_CREATED_AT, Timestamp(Date(it)))
            }
            return result
        }

        private fun com.google.firebase.firestore.DocumentSnapshot.toTransactionItem(createdAtMsOverride: Long? = null): TransactionItem? {
            // Bỏ qua giao dịch chưa COMPLETED (pending/failed nếu có sau này)
            if (getString(FIELD_STATUS) != STATUS_COMPLETED) return null
            val type =
                runCatching {
                    TransactionType.valueOf(getString(FIELD_TYPE) ?: return null)
                }.getOrNull() ?: return null

            val direction =
                runCatching {
                    TransactionDirection.valueOf(getString(FIELD_DIRECTION) ?: "DEBIT")
                }.getOrDefault(TransactionDirection.DEBIT)

            val amountVnd = (getLong(FIELD_AMOUNT) ?: 0L).coerceAtLeast(0L)
            val createdAtMs = createdAtMsOverride ?: getTimestamp(FIELD_CREATED_AT)?.toDate()?.time ?: 0L

            return TransactionItem(
                id = id,
                accountId = getString(FIELD_ACCOUNT_ID).orEmpty(),
                type = type,
                direction = direction,
                amount = Money(amountVnd),
                counterpartyName = getString(FIELD_COUNTERPARTY_NAME) ?: getString(FIELD_NOTE).orEmpty(),
                note = getString(FIELD_NOTE).orEmpty(),
                createdAtEpochMs = createdAtMs,
            )
        }

        private companion object {
            const val COLLECTION_TRANSACTIONS = "transactions"
            const val FIELD_OWNER_ID = "ownerId"
            const val FIELD_ACCOUNT_ID = "accountId"
            const val FIELD_TYPE = "type"
            const val FIELD_DIRECTION = "direction"
            const val FIELD_STATUS = "status"
            const val FIELD_AMOUNT = "amount"
            const val FIELD_CREATED_AT = "createdAt"
            const val FIELD_COUNTERPARTY_NAME = "counterpartyName"
            const val FIELD_NOTE = "note"
            const val STATUS_COMPLETED = "COMPLETED"
        }
    }
