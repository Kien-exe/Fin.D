package com.haitech.find.features.transaction.data.repository

import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.haitech.find.core.data.toFinDError
import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.transaction.domain.contract.OtpSession
import com.haitech.find.features.transaction.domain.contract.TransactionRepository
import com.haitech.find.features.transaction.domain.contract.TransferInitiation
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
        override suspend fun requestOtp(
            txSessionId: String,
            transactionPin: String?,
            requireTransactionPin: Boolean,
        ): FinDResult<OtpSession> =
            when (
                val result =
                    callFunction(
                        FUNCTION_REQUEST_OTP,
                        buildMap {
                            put(FIELD_TX_SESSION_ID, txSessionId)
                            put(FIELD_REQUIRE_TRANSACTION_PIN, requireTransactionPin)
                            if (transactionPin != null) put(FIELD_TRANSACTION_PIN, transactionPin)
                        },
                    )
            ) {
                is FinDResult.Success -> {
                    val expiresAt = (result.data[FIELD_OTP_EXPIRES_AT] as? Number)?.toLong()
                    if (expiresAt == null) {
                        FinDResult.Failure(FinDError.Unknown("Phản hồi OTP không hợp lệ"))
                    } else {
                        // devOtpCode chỉ tồn tại khi function chạy trên Emulator (debug)
                        FinDResult.Success(
                            OtpSession(
                                expiresAtEpochMs = expiresAt,
                                devOtpCode = result.data[FIELD_DEV_OTP_CODE] as? String,
                            ),
                        )
                    }
                }
                is FinDResult.Failure -> FinDResult.Failure(result.error)
            }

        override suspend fun setTransactionPin(pin: String): FinDResult<Unit> =
            when (val result = callFunction(FUNCTION_SET_TRANSACTION_PIN, mapOf(FIELD_PIN to pin))) {
                is FinDResult.Success -> FinDResult.Success(Unit)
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

        override suspend fun initiateTransfer(request: TransferRequest): FinDResult<TransferInitiation> =
            when (
                val result =
                    callFunction(
                        FUNCTION_INITIATE_TRANSFER,
                        mapOf(
                            FIELD_FROM_ACCOUNT_ID to request.fromAccountId,
                            FIELD_TO_ACCOUNT_NUMBER to request.toAccountNumber,
                            FIELD_BANK_CODE to request.bankCode,
                            FIELD_AMOUNT to request.amount.amountVnd,
                            FIELD_NOTE to request.note,
                            FIELD_FACE_VERIFY_TOKEN to request.faceVerifyToken,
                        ),
                    )
            ) {
                is FinDResult.Success -> {
                    val txnId = result.data[FIELD_TXN_ID] as? String
                    if (txnId == null) {
                        FinDResult.Failure(FinDError.Unknown("Phản hồi khởi tạo chuyển tiền không hợp lệ"))
                    } else {
                        FinDResult.Success(
                            TransferInitiation(
                                txnId = txnId,
                                recipientName = result.data[FIELD_RECIPIENT_NAME] as? String ?: "",
                                bankShortName = result.data[FIELD_BANK_SHORT_NAME] as? String ?: "",
                                feeVnd = (result.data[FIELD_FEE_VND] as? Number)?.toLong() ?: 0L,
                                totalDebitVnd =
                                    (
                                        result.data[FIELD_TOTAL_DEBIT] as? Number
                                    )?.toLong() ?: request.amount.amountVnd,
                            ),
                        )
                    }
                }
                is FinDResult.Failure -> FinDResult.Failure(result.error)
            }

        override suspend fun confirmTransfer(
            txnId: String,
            otpCode: String,
            idempotencyKey: String,
        ): FinDResult<String> =
            when (
                val result =
                    callFunction(
                        FUNCTION_CONFIRM_TRANSFER,
                        mapOf(
                            FIELD_TXN_ID to txnId,
                            FIELD_OTP_CODE to otpCode,
                            FIELD_IDEMPOTENCY_KEY to idempotencyKey,
                        ),
                    )
            ) {
                is FinDResult.Success -> {
                    val txId = result.data[FIELD_TX_ID] as? String
                    if (txId == null) {
                        FinDResult.Failure(FinDError.Unknown("Phản hồi xác nhận chuyển tiền không hợp lệ"))
                    } else {
                        FinDResult.Success(txId)
                    }
                }
                is FinDResult.Failure -> FinDResult.Failure(result.error)
            }

        private suspend fun callFunction(
            functionName: String,
            payload: Map<String, Any?>,
        ): FinDResult<Map<String, Any?>> =
            runCatching {
                functions.getHttpsCallable(functionName).call(payload).await().data
            }.fold(
                onSuccess = { data ->
                    @Suppress("UNCHECKED_CAST")
                    FinDResult.Success(data as? Map<String, Any?> ?: emptyMap())
                },
                onFailure = { FinDResult.Failure(it.toTransactionFinDError()) },
            )

        /**
         * Map lỗi Cloud Function sang [FinDError] chuẩn.
         * Functions gửi `details.finDError` (INSUFFICIENT_BALANCE / INVALID_OR_EXPIRED_OTP /
         * OTP_RATE_LIMITED) — ưu tiên details hơn đoán theo message.
         */
        private fun Throwable.toTransactionFinDError(): FinDError {
            val code =
                (this as? FirebaseFunctionsException)
                    ?.let { it.details as? Map<*, *> }
                    ?.get(FIELD_FIN_ERROR) as? String
            return when (code) {
                FIN_ERROR_INSUFFICIENT_BALANCE -> FinDError.InsufficientBalance
                FIN_ERROR_INVALID_OTP -> FinDError.InvalidOrExpiredOtp
                FIN_ERROR_OTP_RATE_LIMITED -> FinDError.OtpRateLimited
                FIN_ERROR_EKYC_REQUIRED -> FinDError.EkycRequired
                FIN_ERROR_INVALID_TRANSACTION_PIN -> FinDError.InvalidTransactionPin
                else -> toFinDError()
            }
        }

        private companion object {
            const val FUNCTION_REQUEST_OTP = "requestOtp"
            const val FUNCTION_SET_TRANSACTION_PIN = "setTransactionPin"
            const val FUNCTION_EXECUTE_TRANSFER = "executeAtomicTransaction"
            const val FUNCTION_INITIATE_TRANSFER = "initiateTransfer"
            const val FUNCTION_CONFIRM_TRANSFER = "confirmTransfer"
            const val FIELD_TX_SESSION_ID = "txSessionId"
            const val FIELD_TRANSACTION_PIN = "transactionPin"
            const val FIELD_REQUIRE_TRANSACTION_PIN = "requireTransactionPin"
            const val FIELD_PIN = "pin"
            const val FIELD_OTP_EXPIRES_AT = "otpExpiresAt"
            const val FIELD_IDEMPOTENCY_KEY = "idempotencyKey"
            const val FIELD_FROM_ACCOUNT_ID = "fromAccountId"
            const val FIELD_TO_ACCOUNT_NUMBER = "toAccountNumber"
            const val FIELD_BANK_CODE = "bankCode"
            const val FIELD_AMOUNT = "amount"
            const val FIELD_TYPE = "type"
            const val FIELD_NOTE = "note"
            const val FIELD_OTP_CODE = "otpCode"
            const val FIELD_TX_ID = "txId"
            const val FIELD_TXN_ID = "txnId"
            const val FIELD_FACE_VERIFY_TOKEN = "faceVerifyToken"
            const val FIELD_RECIPIENT_NAME = "recipientName"
            const val FIELD_BANK_SHORT_NAME = "bankShortName"
            const val FIELD_FEE_VND = "feeVnd"
            const val FIELD_TOTAL_DEBIT = "totalDebit"
            const val FIELD_DEV_OTP_CODE = "devOtpCode"
            const val FIELD_FIN_ERROR = "finDError"
            const val FIN_ERROR_INSUFFICIENT_BALANCE = "INSUFFICIENT_BALANCE"
            const val FIN_ERROR_INVALID_OTP = "INVALID_OR_EXPIRED_OTP"
            const val FIN_ERROR_OTP_RATE_LIMITED = "OTP_RATE_LIMITED"
            const val FIN_ERROR_EKYC_REQUIRED = "EKYC_REQUIRED"
            const val FIN_ERROR_INVALID_TRANSACTION_PIN = "INVALID_TRANSACTION_PIN"
        }
    }
