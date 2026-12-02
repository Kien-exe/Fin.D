package com.haitech.find.features.payment.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.haitech.find.core.data.toFinDError
import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.Money
import com.haitech.find.features.payment.domain.contract.GatewayTopUpSession
import com.haitech.find.features.payment.domain.contract.PaymentGatewayRepository
import com.haitech.find.features.payment.domain.contract.PaymentProvider
import com.haitech.find.features.payment.domain.contract.PaymentResultData
import com.haitech.find.features.payment.domain.contract.PaymentSessionState
import com.haitech.find.features.payment.domain.contract.PaymentStatus
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Cổng thanh toán thật: `createPaymentTopUp` (Stripe PaymentIntent / VNPay URL)
 * + realtime listener `payment_sessions/{sessionId}` chờ webhook/IPN cập nhật.
 * Trên Emulator dùng `devSimulatePaymentCallback` để giả lập callback.
 */
@Singleton
class FirebasePaymentGatewayRepositoryImpl
    @Inject
    constructor(
        private val firestore: FirebaseFirestore,
        private val functions: FirebaseFunctions,
    ) : PaymentGatewayRepository {
        override suspend fun createTopUpSession(
            targetAccountId: String,
            provider: PaymentProvider,
            amount: Money,
            idempotencyKey: String,
            otpCode: String,
        ): FinDResult<GatewayTopUpSession> =
            when (
                val result =
                    callFunction(
                        FUNCTION_CREATE_TOP_UP,
                        mapOf(
                            FIELD_TARGET_ACCOUNT_ID to targetAccountId,
                            FIELD_PROVIDER to provider.name,
                            FIELD_AMOUNT_VND to amount.amountVnd,
                            FIELD_IDEMPOTENCY_KEY to idempotencyKey,
                            FIELD_OTP_CODE to otpCode,
                        ),
                    )
            ) {
                is FinDResult.Success -> {
                    val sessionId = result.data[FIELD_SESSION_ID] as? String
                    val checkoutRef = result.data[FIELD_CHECKOUT_REF] as? String
                    if (sessionId == null || checkoutRef == null) {
                        FinDResult.Failure(FinDError.Unknown("Phản hồi tạo phiên nạp không hợp lệ"))
                    } else {
                        FinDResult.Success(
                            GatewayTopUpSession(
                                sessionId = sessionId,
                                provider = provider,
                                checkoutUrlOrClientSecret = checkoutRef,
                                amount = amount,
                                fee = Money((result.data[FIELD_FEE_VND] as? Number)?.toLong() ?: provider.feeVnd),
                                totalCharge =
                                    Money(
                                        (result.data[FIELD_TOTAL_CHARGE] as? Number)?.toLong()
                                            ?: amount.amountVnd + provider.feeVnd,
                                    ),
                            ),
                        )
                    }
                }
                is FinDResult.Failure -> FinDResult.Failure(result.error)
            }

        override fun observePaymentSession(sessionId: String): Flow<FinDResult<PaymentSessionState>> =
            callbackFlow {
                val registration: ListenerRegistration =
                    firestore
                        .collection(COLLECTION_PAYMENT_SESSIONS)
                        .document(sessionId)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null) {
                                trySend(FinDResult.Failure(error.toFinDError()))
                                return@addSnapshotListener
                            }
                            val data = snapshot?.data
                            if (data == null) {
                                trySend(
                                    FinDResult.Failure(FinDError.Unknown("Phiên thanh toán không tồn tại")),
                                )
                                return@addSnapshotListener
                            }
                            val status =
                                when (data[FIELD_STATUS] as? String) {
                                    STATUS_SUCCESS -> PaymentStatus.SUCCESS
                                    STATUS_FAILED -> PaymentStatus.FAILED
                                    else -> PaymentStatus.PENDING
                                }
                            val result =
                                if (status == PaymentStatus.PENDING) {
                                    null
                                } else {
                                    PaymentResultData(
                                        txId = data[FIELD_TX_ID] as? String ?: sessionId,
                                        provider =
                                            runCatching {
                                                PaymentProvider.valueOf(data[FIELD_PROVIDER] as? String ?: "")
                                            }.getOrDefault(PaymentProvider.VNPAY),
                                        status = status,
                                        targetAccountNumber = data[FIELD_TARGET_ACCOUNT_ID] as? String ?: "",
                                        amount = Money((data[FIELD_AMOUNT_VND] as? Number)?.toLong() ?: 0L),
                                        fee = Money((data[FIELD_FEE_VND] as? Number)?.toLong() ?: 0L),
                                        timestampMs =
                                            (data[FIELD_UPDATED_AT] as? com.google.firebase.Timestamp)
                                                ?.toDate()?.time ?: System.currentTimeMillis(),
                                        failureReason = data[FIELD_FAILURE_REASON] as? String,
                                    )
                                }
                            trySend(FinDResult.Success(PaymentSessionState(status, result)))
                        }
                awaitClose { registration.remove() }
            }

        override suspend fun simulatePaymentCallback(
            sessionId: String,
            success: Boolean,
        ): FinDResult<Unit> =
            when (
                val result =
                    callFunction(
                        FUNCTION_DEV_SIMULATE,
                        mapOf(
                            FIELD_SESSION_ID to sessionId,
                            FIELD_OUTCOME to if (success) OUTCOME_SUCCESS else OUTCOME_FAILED,
                        ),
                    )
            ) {
                is FinDResult.Success -> FinDResult.Success(Unit)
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
                onFailure = { error ->
                    // Emulator-only function → permission-denied trên production
                    if (error is FirebaseFunctionsException && error.code == FirebaseFunctionsException.Code.PERMISSION_DENIED) {
                        FinDResult.Failure(FinDError.Unknown("Tính năng mô phỏng chỉ khả dụng trên Emulator"))
                    } else {
                        FinDResult.Failure(error.toPaymentFinDError())
                    }
                },
            )

        /** Map details.finDError từ Cloud Functions (OTP 2FA, số dư...) sang FinDError chuẩn. */
        private fun Throwable.toPaymentFinDError(): FinDError {
            if (this is FirebaseFunctionsException) {
                val code = (details as? Map<*, *>)?.get(FIELD_FIN_ERROR) as? String
                when (code) {
                    FIN_ERROR_INVALID_OTP -> return FinDError.InvalidOrExpiredOtp
                    FIN_ERROR_OTP_RATE_LIMITED -> return FinDError.OtpRateLimited
                    FIN_ERROR_INSUFFICIENT_BALANCE -> return FinDError.InsufficientBalance
                    else -> Unit
                }
            }
            return toFinDError()
        }

        private companion object {
            const val COLLECTION_PAYMENT_SESSIONS = "payment_sessions"
            const val FUNCTION_CREATE_TOP_UP = "createPaymentTopUp"
            const val FUNCTION_DEV_SIMULATE = "devSimulatePaymentCallback"
            const val FIELD_TARGET_ACCOUNT_ID = "targetAccountId"
            const val FIELD_PROVIDER = "provider"
            const val FIELD_AMOUNT_VND = "amountVnd"
            const val FIELD_IDEMPOTENCY_KEY = "idempotencyKey"
            const val FIELD_SESSION_ID = "sessionId"
            const val FIELD_CHECKOUT_REF = "checkoutUrlOrClientSecret"
            const val FIELD_FEE_VND = "feeVnd"
            const val FIELD_TOTAL_CHARGE = "totalCharge"
            const val FIELD_STATUS = "status"
            const val FIELD_TX_ID = "txId"
            const val FIELD_OUTCOME = "outcome"
            const val FIELD_OTP_CODE = "otpCode"
            const val FIELD_FIN_ERROR = "finDError"
            const val FIN_ERROR_INVALID_OTP = "INVALID_OR_EXPIRED_OTP"
            const val FIN_ERROR_OTP_RATE_LIMITED = "OTP_RATE_LIMITED"
            const val FIN_ERROR_INSUFFICIENT_BALANCE = "INSUFFICIENT_BALANCE"
            const val FIELD_FAILURE_REASON = "failureReason"
            const val FIELD_UPDATED_AT = "updatedAt"
            const val STATUS_SUCCESS = "SUCCESS"
            const val STATUS_FAILED = "FAILED"
            const val OUTCOME_SUCCESS = "SUCCESS"
            const val OUTCOME_FAILED = "FAILED"
        }
    }
