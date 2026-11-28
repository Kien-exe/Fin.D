package com.haitech.find.features.transaction.data.repository

import com.google.firebase.functions.FirebaseFunctions
import com.haitech.find.core.data.toFinDError
import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.transaction.domain.contract.TransactionRepository
import com.haitech.find.features.transaction.domain.contract.TransferRequest
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Mọi giao dịch tiền đi qua Cloud Functions (atomic Firestore transaction + OTP).
 * Client KHÔNG ghi trực tiếp vào `transactions`/`accounts.balance` (xem firestore.rules).
 */
@Singleton
class FirebaseTransactionRepositoryImpl
    @Inject
    constructor(
        private val functions: FirebaseFunctions,
    ) : TransactionRepository {
        override suspend fun requestOtp(txSessionId: String): FinDResult<Long> =
            when (
                val result =
                    callFunction(FUNCTION_REQUEST_OTP, mapOf(FIELD_TX_SESSION_ID to txSessionId))
            ) {
                is FinDResult.Success -> {
                    val expiresAt = (result.data[FIELD_OTP_EXPIRES_AT] as? Number)?.toLong()
                    if (expiresAt == null) {
                        FinDResult.Failure(FinDError.Unknown("Phản hồi OTP không hợp lệ"))
                    } else {
                        FinDResult.Success(expiresAt)
                    }
                }
                is FinDResult.Failure -> FinDResult.Failure(result.error)
            }

        override suspend fun executeAtomicTransaction(request: TransferRequest): FinDResult<String> =
            when (
                val result =
                    callFunction(
                        FUNCTION_EXECUTE_TRANSFER,
                        mapOf(
                            FIELD_IDEMPOTENCY_KEY to request.idempotencyKey,
                            FIELD_FROM_ACCOUNT_ID to request.fromAccountId,
                            FIELD_TO_ACCOUNT_NUMBER to request.toAccountNumber,
                            FIELD_AMOUNT to request.amount.amountVnd,
                            FIELD_TYPE to request.type.name,
                            FIELD_NOTE to request.note,
                            FIELD_OTP_CODE to request.otpCode,
                        ),
                    )
            ) {
                is FinDResult.Success -> {
                    val txId = result.data[FIELD_TX_ID] as? String
                    if (txId == null) {
                        FinDResult.Failure(FinDError.Unknown("Phản hồi giao dịch không hợp lệ"))
                    } else {
                        FinDResult.Success(txId)
                    }
                }
                is FinDResult.Failure -> FinDResult.Failure(result.error)
            }

        private suspend fun callFunction(
            functionName: String,
            payload: Map<String, Any>,
        ): FinDResult<Map<String, Any?>> =
            runCatching {
                functions.getHttpsCallable(functionName).call(payload).await().data
            }.fold(
                onSuccess = { data ->
                    @Suppress("UNCHECKED_CAST")
                    FinDResult.Success(data as? Map<String, Any?> ?: emptyMap())
                },
                onFailure = { FinDResult.Failure(it.toFinDError()) },
            )

        private companion object {
            const val FUNCTION_REQUEST_OTP = "requestOtp"
            const val FUNCTION_EXECUTE_TRANSFER = "executeAtomicTransaction"
            const val FIELD_TX_SESSION_ID = "txSessionId"
            const val FIELD_OTP_EXPIRES_AT = "otpExpiresAt"
            const val FIELD_IDEMPOTENCY_KEY = "idempotencyKey"
            const val FIELD_FROM_ACCOUNT_ID = "fromAccountId"
            const val FIELD_TO_ACCOUNT_NUMBER = "toAccountNumber"
            const val FIELD_AMOUNT = "amount"
            const val FIELD_TYPE = "type"
            const val FIELD_NOTE = "note"
            const val FIELD_OTP_CODE = "otpCode"
            const val FIELD_TX_ID = "txId"
        }
    }
