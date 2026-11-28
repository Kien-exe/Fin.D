package com.haitech.find.features.transfer.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.functions.FirebaseFunctions
import com.haitech.find.core.data.toFinDError
import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.transfer.domain.contract.BankInfo
import com.haitech.find.features.transfer.domain.contract.RecentRecipient
import com.haitech.find.features.transfer.domain.contract.RecipientLookupResult
import com.haitech.find.features.transfer.domain.contract.RecipientRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Nguồn dữ liệu thật cho danh bạ chuyển tiền:
 *  - `banks`: bảng ngân hàng hỗ trợ (read-only, seed sẵn).
 *  - `users/{uid}/recent_recipients`: danh bạ gần đây — ghi bởi confirmTransfer.
 *  - Cloud Function `lookupRecipient`: tra cứu tên chủ TK (nội bộ từ Firestore,
 *    liên ngân hàng mô phỏng NAPAS).
 */
@Singleton
class FirebaseRecipientRepositoryImpl
    @Inject
    constructor(
        private val db: FirebaseFirestore,
        private val functions: FirebaseFunctions,
    ) : RecipientRepository {
        override fun observeRecentRecipients(userId: String): Flow<FinDResult<List<RecentRecipient>>> =
            callbackFlow {
                val registration =
                    db.collection(COLLECTION_USERS).document(userId)
                        .collection(COLLECTION_RECENT_RECIPIENTS)
                        .orderBy(FIELD_LAST_USED_AT, Query.Direction.DESCENDING)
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
                                            RecentRecipient(
                                                id = doc.id,
                                                accountNumber = doc.getString(FIELD_ACCOUNT_NUMBER).orEmpty(),
                                                accountName = doc.getString(FIELD_ACCOUNT_NAME).orEmpty(),
                                                bankCode = doc.getString(FIELD_BANK_CODE).orEmpty(),
                                                bankShortName = doc.getString(FIELD_BANK_SHORT_NAME).orEmpty(),
                                                isInternal = doc.getBoolean(FIELD_IS_INTERNAL) ?: false,
                                            )
                                        }
                                    trySend(FinDResult.Success(items))
                                }
                            }
                        }
                awaitClose { registration.remove() }
            }

        override suspend fun getSupportedBanks(): FinDResult<List<BankInfo>> =
            runCatching {
                db.collection(COLLECTION_BANKS).get().await()
            }.fold(
                onSuccess = { snapshot ->
                    val banks =
                        snapshot.documents.mapNotNull { doc ->
                            BankInfo(
                                code = doc.getString(FIELD_CODE).orEmpty(),
                                shortName = doc.getString(FIELD_SHORT_NAME).orEmpty(),
                                fullName = doc.getString(FIELD_FULL_NAME).orEmpty(),
                            )
                        }.filter { it.code.isNotBlank() }
                            // Nội bộ (FIND) lên đầu, sau đó theo mã ngân hàng
                            .sortedWith(compareByDescending<BankInfo> { it.code == INTERNAL_BANK }.thenBy { it.code })
                    FinDResult.Success(banks)
                },
                onFailure = { FinDResult.Failure(it.toFinDError()) },
            )

        override suspend fun lookupAccountHolder(
            bankCode: String,
            accountNumber: String,
        ): FinDResult<RecipientLookupResult> =
            runCatching {
                functions.getHttpsCallable(FUNCTION_LOOKUP_RECIPIENT)
                    .call(
                        mapOf(
                            FIELD_BANK_CODE to bankCode,
                            FIELD_ACCOUNT_NUMBER to accountNumber,
                        ),
                    ).await().data
            }.fold(
                onSuccess = { data ->
                    @Suppress("UNCHECKED_CAST")
                    val map = data as? Map<String, Any?>
                    val name = map?.get(FIELD_ACCOUNT_NAME) as? String
                    val number = map?.get(FIELD_ACCOUNT_NUMBER) as? String
                    val code = map?.get(FIELD_BANK_CODE) as? String
                    if (name == null || number == null || code == null) {
                        FinDResult.Failure(FinDError.Unknown("Phản hồi tra cứu không hợp lệ"))
                    } else {
                        FinDResult.Success(
                            RecipientLookupResult(
                                accountNumber = number,
                                accountName = name,
                                bankCode = code,
                            ),
                        )
                    }
                },
                onFailure = { FinDResult.Failure(it.toFinDError()) },
            )

        private companion object {
            const val COLLECTION_BANKS = "banks"
            const val COLLECTION_USERS = "users"
            const val COLLECTION_RECENT_RECIPIENTS = "recent_recipients"
            const val FUNCTION_LOOKUP_RECIPIENT = "lookupRecipient"
            const val INTERNAL_BANK = "FIND"
            const val FIELD_ACCOUNT_NUMBER = "accountNumber"
            const val FIELD_ACCOUNT_NAME = "accountName"
            const val FIELD_BANK_CODE = "bankCode"
            const val FIELD_BANK_SHORT_NAME = "bankShortName"
            const val FIELD_IS_INTERNAL = "isInternal"
            const val FIELD_LAST_USED_AT = "lastUsedAt"
            const val FIELD_CODE = "code"
            const val FIELD_SHORT_NAME = "shortName"
            const val FIELD_FULL_NAME = "fullName"
        }
    }
