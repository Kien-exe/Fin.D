package com.haitech.find.features.account.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.functions.FirebaseFunctions
import com.haitech.find.core.data.toFinDError
import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.Money
import com.haitech.find.features.account.domain.contract.AccountRepository
import com.haitech.find.features.account.domain.contract.AccountType
import com.haitech.find.features.account.domain.contract.BankAccount
import com.haitech.find.features.account.domain.contract.MortgageCycle
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseAccountRepositoryImpl
    @Inject
    constructor(
        private val auth: FirebaseAuth,
        private val db: FirebaseFirestore,
        private val functions: FirebaseFunctions,
    ) : AccountRepository {
        override fun observeAccounts(userId: String): Flow<FinDResult<List<BankAccount>>> =
            callbackFlow {
                // Chỉ fallback sang uid đăng nhập khi caller truyền id giả/rỗng.
                // userId thật (vd Bank Officer xem tài khoản của customerId) được giữ nguyên
                // để tránh RBAC lệch sang UID của officer.
                val targetUid =
                    if (userId.isBlank() || userId == LEGACY_USER_ID) {
                        auth.currentUser?.uid ?: userId
                    } else {
                        userId
                    }
                val registration =
                    db.collection(COLLECTION_ACCOUNTS)
                        .whereEqualTo(FIELD_OWNER_ID, targetUid)
                        .addSnapshotListener { snapshot, error ->
                            when {
                                error != null ->
                                    trySend(
                                        FinDResult.Failure(
                                            if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                                                FinDError.UnauthorizedRole
                                            } else {
                                                FinDError.NetworkUnavailable
                                            },
                                        ),
                                    )
                                snapshot != null ->
                                    trySend(
                                        FinDResult.Success(
                                            snapshot.documents.mapNotNull { it.toBankAccount() },
                                        ),
                                    )
                            }
                        }
                awaitClose { registration.remove() }
            }

        override fun observeSavingAccounts(): Flow<FinDResult<List<BankAccount>>> =
            callbackFlow {
                val registration =
                    db.collection(COLLECTION_ACCOUNTS)
                        .whereEqualTo(FIELD_TYPE, AccountType.SAVING.name)
                        .addSnapshotListener { snapshot, error ->
                            when {
                                error != null ->
                                    trySend(
                                        FinDResult.Failure(
                                            if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                                                FinDError.UnauthorizedRole
                                            } else {
                                                FinDError.NetworkUnavailable
                                            },
                                        ),
                                    )
                                snapshot != null ->
                                    trySend(
                                        FinDResult.Success(
                                            snapshot.documents.mapNotNull { it.toBankAccount() },
                                        ),
                                    )
                            }
                        }
                awaitClose { registration.remove() }
            }

        override suspend fun updateSavingInterestRate(
            accountId: String,
            newRatePercent: Double,
        ): FinDResult<Unit> {
            if (newRatePercent < MIN_RATE_PERCENT || newRatePercent > MAX_RATE_PERCENT) {
                return FinDResult.Failure(
                    FinDError.Unknown("Lãi suất phải nằm trong khoảng $MIN_RATE_PERCENT% - $MAX_RATE_PERCENT%/năm."),
                )
            }
            // Đi qua Cloud Function: kiểm tra role BANK_OFFICER + ghi audit_logs.
            // Client không được ghi trực tiếp interestRatePercent cho tài khoản của người khác.
            return runCatching {
                functions.getHttpsCallable(FUNCTION_UPDATE_INTEREST_RATE)
                    .call(
                        mapOf(
                            FIELD_ACCOUNT_ID to accountId,
                            FIELD_NEW_RATE_PERCENT to newRatePercent,
                        ),
                    ).await()
                FinDResult.Success(Unit)
            }.fold(
                onSuccess = { it },
                onFailure = { FinDResult.Failure(it.toFinDError()) },
            )
        }

        private fun com.google.firebase.firestore.DocumentSnapshot.toBankAccount(): BankAccount? {
            val type = (getString(FIELD_TYPE) ?: return null).toAccountType() ?: return null
            // coerceAtLeast(0): bảo vệ Money() require(amount >= 0) khỏi dữ liệu bẩn trên Console
            val balance = (getLong(FIELD_BALANCE) ?: 0L).coerceAtLeast(0L)
            val mortgageAmount = getLong(FIELD_MORTGAGE_AMOUNT)?.coerceAtLeast(0L)
            val cycle = resolveMortgageCycle()
            return BankAccount(
                id = id,
                ownerId = getString(FIELD_OWNER_ID).orEmpty(),
                accountNumber = getString(FIELD_ACCOUNT_NUMBER).orEmpty(),
                type = type,
                balance = Money(balance),
                interestRatePercent = getDouble(FIELD_INTEREST_RATE),
                mortgagePaymentAmount = mortgageAmount?.let { Money(it) },
                mortgageCycle = cycle,
            )
        }

        private fun com.google.firebase.firestore.DocumentSnapshot.resolveMortgageCycle(): MortgageCycle? {
            // Ưu tiên mortgageCycleDays (int) theo ERD v2; fallback string mortgageCycle cũ
            return when (getLong(FIELD_MORTGAGE_CYCLE_DAYS)?.toInt()) {
                MortgageCycle.BI_WEEKLY.days -> MortgageCycle.BI_WEEKLY
                MortgageCycle.MONTHLY.days -> MortgageCycle.MONTHLY
                else -> (getString(FIELD_MORTGAGE_CYCLE) ?: return null).toMortgageCycle()
            }
        }

        private fun String.toAccountType(): AccountType? =
            when (uppercase()) {
                "CHECKING" -> AccountType.CHECKING
                "SAVING" -> AccountType.SAVING
                "MORTGAGE" -> AccountType.MORTGAGE
                else -> null
            }

        private fun String.toMortgageCycle(): MortgageCycle? =
            when (uppercase()) {
                "BI_WEEKLY" -> MortgageCycle.BI_WEEKLY
                "MONTHLY" -> MortgageCycle.MONTHLY
                else -> null
            }

        private companion object {
            const val COLLECTION_ACCOUNTS = "accounts"
            const val FIELD_OWNER_ID = "ownerId"
            const val FIELD_TYPE = "type"
            const val FIELD_BALANCE = "balance"
            const val FIELD_INTEREST_RATE = "interestRatePercent"
            const val FIELD_MORTGAGE_AMOUNT = "mortgagePaymentAmount"
            const val FIELD_MORTGAGE_CYCLE = "mortgageCycle"
            const val FIELD_MORTGAGE_CYCLE_DAYS = "mortgageCycleDays"
            const val FIELD_ACCOUNT_NUMBER = "accountNumber"
            const val FUNCTION_UPDATE_INTEREST_RATE = "updateInterestRate"
            const val FIELD_ACCOUNT_ID = "accountId"
            const val FIELD_NEW_RATE_PERCENT = "newRatePercent"
            const val MIN_RATE_PERCENT = 0.0
            const val MAX_RATE_PERCENT = 25.0
            const val LEGACY_USER_ID = "current_user"
        }
    }
