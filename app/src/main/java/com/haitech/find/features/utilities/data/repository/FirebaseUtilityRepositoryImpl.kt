package com.haitech.find.features.utilities.data.repository

import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.haitech.find.core.data.toFinDError
import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.Money
import com.haitech.find.features.utilities.domain.contract.BillInquiryResult
import com.haitech.find.features.utilities.domain.contract.UtilityCategory
import com.haitech.find.features.utilities.domain.contract.UtilityPayRequest
import com.haitech.find.features.utilities.domain.contract.UtilityReceiptData
import com.haitech.find.features.utilities.domain.contract.UtilityRepository
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repo tiện ích thật: `inquireUtilityBill` (hóa đơn/suất chiếu) +
 * `payUtilityWithOtp` (pipeline OTP + idempotency + transaction nguyên tử).
 */
@Singleton
class FirebaseUtilityRepositoryImpl
    @Inject
    constructor(
        private val functions: FirebaseFunctions,
    ) : UtilityRepository {
        override suspend fun inquireBill(
            category: UtilityCategory,
            customerCode: String,
        ): FinDResult<BillInquiryResult> =
            when (
                val result =
                    callFunction(
                        FUNCTION_INQUIRE,
                        mapOf(
                            FIELD_CATEGORY to category.name,
                            FIELD_CUSTOMER_CODE to customerCode.trim(),
                        ),
                    )
            ) {
                is FinDResult.Success -> {
                    val data = result.data
                    val parsedCategory =
                        runCatching { UtilityCategory.valueOf(data[FIELD_CATEGORY] as? String ?: "") }
                            .getOrDefault(category)
                    FinDResult.Success(
                        BillInquiryResult(
                            category = parsedCategory,
                            customerCode = data[FIELD_CUSTOMER_CODE] as? String ?: customerCode,
                            providerName = data[FIELD_PROVIDER_NAME] as? String ?: "",
                            customerName = data[FIELD_CUSTOMER_NAME] as? String ?: "",
                            billingPeriod = data[FIELD_BILLING_PERIOD] as? String ?: "",
                            amount = Money((data[FIELD_AMOUNT_VND] as? Number)?.toLong() ?: 0L),
                            ticketPriceVnd = (data[FIELD_AMOUNT_VND] as? Number)?.toLong(),
                            availableSeats =
                                (data[FIELD_AVAILABLE_SEATS] as? List<*>)?.filterIsInstance<String>()
                                    ?: emptyList(),
                            bookedSeats =
                                (data[FIELD_BOOKED_SEATS] as? List<*>)?.filterIsInstance<String>()
                                    ?: emptyList(),
                        ),
                    )
                }
                is FinDResult.Failure -> FinDResult.Failure(result.error)
            }

        override suspend fun payUtility(request: UtilityPayRequest): FinDResult<UtilityReceiptData> =
            when (
                val result =
                    callFunction(
                        FUNCTION_PAY,
                        buildMap {
                            put(FIELD_FROM_ACCOUNT_ID, request.fromAccountId)
                            put(FIELD_CATEGORY, request.category.name)
                            put(FIELD_CUSTOMER_CODE, request.customerCode.trim())
                            put(FIELD_PROVIDER_NAME, request.providerName)
                            put(FIELD_AMOUNT_VND, request.amount.amountVnd)
                            put(FIELD_OTP_CODE, request.otpCode)
                            put(FIELD_IDEMPOTENCY_KEY, request.idempotencyKey)
                            if (request.selectedSeats.isNotEmpty()) {
                                put(FIELD_SELECTED_SEATS, request.selectedSeats)
                            }
                        },
                    )
            ) {
                is FinDResult.Success -> {
                    val data = result.data
                    val category =
                        runCatching { UtilityCategory.valueOf(data[FIELD_CATEGORY] as? String ?: "") }
                            .getOrDefault(request.category)
                    FinDResult.Success(
                        UtilityReceiptData(
                            txId = data[FIELD_TX_ID] as? String ?: "",
                            category = category,
                            providerName = data[FIELD_PROVIDER_NAME] as? String ?: request.providerName,
                            customerCode = data[FIELD_CUSTOMER_CODE] as? String ?: request.customerCode,
                            referenceCode = data[FIELD_REFERENCE_CODE] as? String ?: "",
                            amount = Money((data[FIELD_AMOUNT_VND] as? Number)?.toLong() ?: request.amount.amountVnd),
                            fromAccountNumber = data[FIELD_FROM_ACCOUNT_NUMBER] as? String ?: "",
                            seats = (data[FIELD_SEATS] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                            timestampMs = (data[FIELD_TIMESTAMP_MS] as? Number)?.toLong() ?: System.currentTimeMillis(),
                        ),
                    )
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
                onFailure = { error ->
                    FinDResult.Failure(error.toUtilityFinDError())
                },
            )

        /** Map details.finDError + details.code từ Cloud Functions sang FinDError chuẩn. */
        private fun Throwable.toUtilityFinDError(): FinDError {
            if (this is FirebaseFunctionsException) {
                val details = details as? Map<*, *>
                when (details?.get(FIELD_FIN_ERROR) as? String) {
                    FIN_ERROR_INVALID_OTP -> return FinDError.InvalidOrExpiredOtp
                    FIN_ERROR_OTP_RATE_LIMITED -> return FinDError.OtpRateLimited
                    FIN_ERROR_INSUFFICIENT_BALANCE -> return FinDError.InsufficientBalance
                    else -> Unit
                }
                // BILL_ALREADY_PAID / SEAT_ALREADY_BOOKED → Unknown(message) giữ nguyên text server
            }
            return toFinDError()
        }

        private companion object {
            const val FUNCTION_INQUIRE = "inquireUtilityBill"
            const val FUNCTION_PAY = "payUtilityWithOtp"
            const val FIELD_CATEGORY = "category"
            const val FIELD_CUSTOMER_CODE = "customerCode"
            const val FIELD_PROVIDER_NAME = "providerName"
            const val FIELD_CUSTOMER_NAME = "customerName"
            const val FIELD_BILLING_PERIOD = "billingPeriod"
            const val FIELD_AMOUNT_VND = "amountVnd"
            const val FIELD_AVAILABLE_SEATS = "availableSeats"
            const val FIELD_BOOKED_SEATS = "bookedSeats"
            const val FIELD_FROM_ACCOUNT_ID = "fromAccountId"
            const val FIELD_OTP_CODE = "otpCode"
            const val FIELD_IDEMPOTENCY_KEY = "idempotencyKey"
            const val FIELD_SELECTED_SEATS = "selectedSeats"
            const val FIELD_TX_ID = "txId"
            const val FIELD_REFERENCE_CODE = "referenceCode"
            const val FIELD_FROM_ACCOUNT_NUMBER = "fromAccountNumber"
            const val FIELD_SEATS = "seats"
            const val FIELD_TIMESTAMP_MS = "timestampMs"
            const val FIELD_FIN_ERROR = "finDError"
            const val FIN_ERROR_INVALID_OTP = "INVALID_OR_EXPIRED_OTP"
            const val FIN_ERROR_OTP_RATE_LIMITED = "OTP_RATE_LIMITED"
            const val FIN_ERROR_INSUFFICIENT_BALANCE = "INSUFFICIENT_BALANCE"
        }
    }
