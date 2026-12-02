package com.haitech.find.features.ekyc.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.haitech.find.core.data.toFinDError
import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.auth.domain.contract.EkycStatus
import com.haitech.find.features.ekyc.domain.contract.EkycMode
import com.haitech.find.features.ekyc.domain.contract.EkycQueueItem
import com.haitech.find.features.ekyc.domain.contract.EkycRepository
import com.haitech.find.features.ekyc.domain.contract.EkycSubmission
import com.haitech.find.features.ekyc.domain.contract.FaceVerifyResult
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * eKYC thật: gọi Cloud Functions `enrollEkycProfile` / `verifyHighValueFace` /
 * `approveEkycProfiles`. Ảnh khuôn mặt gửi Base64 (resize phía client) —
 * KHÔNG dùng Cloud Storage (gói Spark). Queue đọc trực tiếp collection `users`.
 */
@Singleton
class FirebaseEkycRepositoryImpl
    @Inject
    constructor(
        private val firestore: FirebaseFirestore,
        private val functions: FirebaseFunctions,
    ) : EkycRepository {
        override fun observeOfficerEkycQueue(): Flow<FinDResult<List<EkycQueueItem>>> =
            callbackFlow {
                val listener =
                    firestore
                        .collection(COLLECTION_USERS)
                        .whereEqualTo(FIELD_ROLE, ROLE_CUSTOMER)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null) {
                                trySend(FinDResult.Failure(error.toFinDError()))
                                return@addSnapshotListener
                            }
                            val items =
                                snapshot?.documents?.mapNotNull { doc ->
                                    val data = doc.data ?: return@mapNotNull null
                                    EkycQueueItem(
                                        customerUid = doc.id,
                                        fullName = data[FIELD_FULL_NAME] as? String ?: "",
                                        email = data[FIELD_EMAIL] as? String ?: "",
                                        phone = data[FIELD_PHONE] as? String ?: "",
                                        status =
                                            runCatching {
                                                EkycStatus.valueOf(
                                                    data[FIELD_EKYC_STATUS] as? String ?: "UNVERIFIED",
                                                )
                                            }.getOrDefault(EkycStatus.UNVERIFIED),
                                        updatedAtEpochMs =
                                            (data[FIELD_UPDATED_AT] as? com.google.firebase.Timestamp)
                                                ?.toDate()?.time ?: 0L,
                                    )
                                } ?: emptyList()
                            trySend(FinDResult.Success(items.sortedByDescending { it.updatedAtEpochMs }))
                        }
                awaitClose { listener.remove() }
            }

        override suspend fun submitFaceVerification(submission: EkycSubmission): FinDResult<EkycStatus> {
            if (submission.mode == EkycMode.HIGH_VALUE_VERIFY) {
                // HIGH_VALUE_VERIFY không enroll — đi qua verifyHighValueFace riêng
                return FinDResult.Failure(
                    FinDError.Unknown("Chế độ xác thực giao dịch không enroll hồ sơ"),
                )
            }
            val payload =
                mapOf<String, Any>(
                    FIELD_TARGET_UID to submission.targetCustomerUid,
                    FIELD_MODE to submission.mode.name,
                    FIELD_IMAGE_BASE64 to submission.faceImageBase64,
                    FIELD_EMBEDDING to submission.embedding,
                    FIELD_LIVENESS_STEPS to submission.passedLivenessSteps.map { it.name },
                )
            return when (val result = callFunction(FUNCTION_ENROLL_EKYC, payload)) {
                is FinDResult.Success -> {
                    val status =
                        runCatching {
                            EkycStatus.valueOf(result.data[FIELD_STATUS] as? String ?: "PENDING")
                        }.getOrDefault(EkycStatus.PENDING)
                    FinDResult.Success(status)
                }
                is FinDResult.Failure -> FinDResult.Failure(result.error)
            }
        }

        override suspend fun approveCustomersEkyc(customerUids: List<String>): FinDResult<Unit> {
            return when (
                val result =
                    callFunction(
                        FUNCTION_APPROVE_EKYC,
                        mapOf(FIELD_CUSTOMER_UIDS to customerUids),
                    )
            ) {
                is FinDResult.Success -> FinDResult.Success(Unit)
                is FinDResult.Failure -> FinDResult.Failure(result.error)
            }
        }

        override suspend fun verifyHighValueFace(probeEmbedding: List<Float>): FinDResult<FaceVerifyResult> {
            return when (
                val result =
                    callFunction(
                        FUNCTION_VERIFY_FACE,
                        mapOf(FIELD_PROBE_EMBEDDING to probeEmbedding),
                    )
            ) {
                is FinDResult.Success -> {
                    val token = result.data[FIELD_FACE_VERIFY_TOKEN] as? String
                    if (token == null) {
                        FinDResult.Failure(FinDError.Unknown("Phản hồi xác thực khuôn mặt không hợp lệ"))
                    } else {
                        FinDResult.Success(
                            FaceVerifyResult(
                                faceVerifyToken = token,
                                expiresAtEpochMs =
                                    (result.data[FIELD_EXPIRES_AT_MS] as? Number)?.toLong()
                                        ?: System.currentTimeMillis() + TOKEN_TTL_MS,
                                similarityScore =
                                    (result.data[FIELD_SIMILARITY_SCORE] as? Number)?.toFloat() ?: 0f,
                            ),
                        )
                    }
                }
                is FinDResult.Failure -> FinDResult.Failure(result.error)
            }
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
                onFailure = { FinDResult.Failure(it.toEkycFinDError()) },
            )

        /** Map details.finDError giống TransactionRepository (EKYC_REQUIRED...). */
        private fun Throwable.toEkycFinDError(): FinDError {
            if (this is FirebaseFunctionsException) {
                val code = (details as? Map<*, *>)?.get(FIELD_FIN_ERROR_CODE) as? String
                if (code == FIN_ERROR_EKYC_REQUIRED) return FinDError.EkycRequired
            }
            return toFinDError()
        }

        private companion object {
            const val COLLECTION_USERS = "users"
            const val FIELD_ROLE = "role"
            const val FIELD_FULL_NAME = "fullName"
            const val FIELD_EMAIL = "email"
            const val FIELD_PHONE = "phone"
            const val FIELD_EKYC_STATUS = "ekycStatus"
            const val FIELD_UPDATED_AT = "updatedAt"
            const val ROLE_CUSTOMER = "CUSTOMER"
            const val FUNCTION_ENROLL_EKYC = "enrollEkycProfile"
            const val FUNCTION_APPROVE_EKYC = "approveEkycProfiles"
            const val FUNCTION_VERIFY_FACE = "verifyHighValueFace"
            const val FIELD_TARGET_UID = "targetCustomerUid"
            const val FIELD_MODE = "mode"
            const val FIELD_IMAGE_BASE64 = "imageBase64"
            const val FIELD_EMBEDDING = "embedding"
            const val FIELD_LIVENESS_STEPS = "livenessSteps"
            const val FIELD_STATUS = "status"
            const val FIELD_CUSTOMER_UIDS = "customerUids"
            const val FIELD_PROBE_EMBEDDING = "probeEmbedding"
            const val FIELD_FACE_VERIFY_TOKEN = "faceVerifyToken"
            const val FIELD_EXPIRES_AT_MS = "expiresAtMs"
            const val FIELD_SIMILARITY_SCORE = "similarityScore"
            const val FIELD_FIN_ERROR_CODE = "code"
            const val FIN_ERROR_EKYC_REQUIRED = "EKYC_REQUIRED"
            const val TOKEN_TTL_MS = 180_000L
        }
    }
