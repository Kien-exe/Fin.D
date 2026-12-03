package com.haitech.find.features.officer.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.Timestamp
import com.google.firebase.functions.FirebaseFunctions
import com.haitech.find.core.data.toFinDError
import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.auth.domain.contract.EkycStatus
import com.haitech.find.features.officer.domain.contract.CustomerSummary
import com.haitech.find.features.officer.domain.contract.CustomerCreationResult
import com.haitech.find.features.officer.domain.contract.CustomerProfileChangeRequest
import com.haitech.find.features.officer.domain.contract.OfficerRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton
import java.security.SecureRandom
import java.util.Base64

/**
 * Officer repository: đọc danh sách CUSTOMER từ Firestore,
 * tạo/sửa khách hàng qua Cloud Functions (Custom Claims + audit_logs).
 * Contract [CustomerSummary] không chứa password/reason nên:
 *  - createCustomer: tạo mật khẩu khởi tạo ngẫu nhiên và chỉ trả cho officer qua kết quả một lần.
 *  - updateCustomerByOfficer: reason dùng giá trị mặc định phía client.
 */
@Singleton
class FirebaseOfficerRepositoryImpl
    @Inject
    constructor(
        private val db: FirebaseFirestore,
        private val functions: FirebaseFunctions,
    ) : OfficerRepository {
        override fun observeCustomers(): Flow<FinDResult<List<CustomerSummary>>> =
            callbackFlow {
                val registration =
                    db.collection(COLLECTION_USERS)
                        .whereEqualTo(FIELD_ROLE, ROLE_CUSTOMER)
                        .addSnapshotListener { snapshot, error ->
                            when {
                                error != null -> trySend(FinDResult.Failure(error.toFinDError()))
                                snapshot != null ->
                                    trySend(
                                        FinDResult.Success(
                                            snapshot.documents.mapNotNull { doc ->
                                                doc.data?.toCustomerSummary(doc.id)
                                            },
                                        ),
                                    )
                            }
                        }
                awaitClose { registration.remove() }
            }

        override fun observeProfileChangeRequests(): Flow<FinDResult<List<CustomerProfileChangeRequest>>> =
            callbackFlow {
                val registration =
                    db.collection(COLLECTION_PROFILE_CHANGE_REQUESTS)
                        .whereEqualTo(FIELD_STATUS, STATUS_PENDING)
                        .addSnapshotListener { snapshot, error ->
                            when {
                                error != null -> trySend(FinDResult.Failure(error.toFinDError()))
                                snapshot != null ->
                                    trySend(
                                        FinDResult.Success(
                                            snapshot.documents.mapNotNull { document ->
                                                document.data?.toProfileChangeRequest(document.id)
                                            }.sortedByDescending { it.requestedAtEpochMs },
                                        ),
                                    )
                            }
                        }
                awaitClose { registration.remove() }
            }

        override suspend fun processProfileChangeRequest(requestId: String, approve: Boolean): FinDResult<Unit> =
            runCatching {
                functions.getHttpsCallable(FUNCTION_PROCESS_PROFILE_CHANGE_REQUEST).call(
                    mapOf(FIELD_REQUEST_ID to requestId, FIELD_APPROVE to approve),
                ).await()
            }.fold(
                onSuccess = { FinDResult.Success(Unit) },
                onFailure = { FinDResult.Failure(it.toFinDError()) },
            )

        override suspend fun createCustomer(customer: CustomerSummary): FinDResult<CustomerCreationResult> {
            val oneTimePassword = generateOneTimePassword()
            return runCatching {
                functions.getHttpsCallable(FUNCTION_CREATE_CUSTOMER).call(
                    mapOf(
                        FIELD_EMAIL to customer.email.trim(),
                        FIELD_FULL_NAME to customer.fullName.trim(),
                        FIELD_PHONE to customer.phone.trim(),
                        FIELD_ADDRESS to customer.address.trim(),
                        FIELD_DATE_OF_BIRTH to customer.dateOfBirth,
                        FIELD_NATIONAL_ID to customer.nationalId,
                        FIELD_TEMP_PASSWORD to oneTimePassword,
                    ),
                ).await()
            }.fold(
                onSuccess = { result ->
                    @Suppress("UNCHECKED_CAST")
                    val data = result.data as? Map<String, Any?>
                    val uid = data?.get(FIELD_UID) as? String
                    if (uid == null) {
                        FinDResult.Failure(FinDError.Unknown("Phản hồi không hợp lệ"))
                    } else {
                        FinDResult.Success(
                            CustomerCreationResult(
                                customer = customer.copy(uid = uid, ekycStatus = EkycStatus.UNVERIFIED),
                                oneTimePassword = oneTimePassword,
                                accountNumber = data?.get(FIELD_ACCOUNT_NUMBER) as? String,
                            ),
                        )
                    }
                },
                onFailure = { FinDResult.Failure(it.toFinDError()) },
            )
        }

        private fun generateOneTimePassword(): String {
            val bytes = ByteArray(TEMP_PASSWORD_BYTES)
            SECURE_RANDOM.nextBytes(bytes)
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        }

        override suspend fun updateCustomer(customer: CustomerSummary): FinDResult<CustomerSummary> =
            runCatching {
                functions.getHttpsCallable(FUNCTION_UPDATE_CUSTOMER).call(
                    mapOf(
                        FIELD_CUSTOMER_UID to customer.uid,
                        FIELD_FULL_NAME to customer.fullName.trim(),
                        FIELD_PHONE to customer.phone.trim(),
                        FIELD_ADDRESS to customer.address.trim(),
                        FIELD_DATE_OF_BIRTH to customer.dateOfBirth,
                        FIELD_NATIONAL_ID to customer.nationalId,
                        FIELD_EKYC_STATUS to customer.ekycStatus.name,
                        FIELD_REASON to DEFAULT_UPDATE_REASON,
                    ),
                ).await()
            }.fold(
                onSuccess = { FinDResult.Success(customer) },
                onFailure = { FinDResult.Failure(it.toFinDError()) },
            )

        private fun Map<String, Any?>.toCustomerSummary(uid: String): CustomerSummary? {
            val fullName = this[FIELD_FULL_NAME] as? String ?: return null
            val ekycStatus =
                (this[FIELD_EKYC_STATUS] as? String)?.let { status ->
                    when (status.uppercase()) {
                        "PENDING" -> EkycStatus.PENDING
                        "VERIFIED" -> EkycStatus.VERIFIED
                        else -> EkycStatus.UNVERIFIED
                    }
                } ?: EkycStatus.UNVERIFIED
            return CustomerSummary(
                uid = uid,
                fullName = fullName,
                email = this[FIELD_EMAIL] as? String ?: "",
                phone = this[FIELD_PHONE] as? String ?: "",
                ekycStatus = ekycStatus,
                address = this[FIELD_ADDRESS] as? String ?: "",
                dateOfBirth = this[FIELD_DATE_OF_BIRTH] as? String ?: "",
                nationalId = this[FIELD_NATIONAL_ID] as? String ?: "",
            )
        }

        private fun Map<String, Any?>.toProfileChangeRequest(requestId: String): CustomerProfileChangeRequest? {
            val customerUid = this[FIELD_CUSTOMER_UID] as? String ?: return null
            val changes = this[FIELD_REQUESTED_CHANGES] as? Map<*, *> ?: return null
            val requestedAt = (this[FIELD_REQUESTED_AT] as? Timestamp)?.toDate()?.time ?: 0L
            return CustomerProfileChangeRequest(
                requestId = requestId,
                customerUid = customerUid,
                customerName = this[FIELD_CUSTOMER_NAME] as? String ?: "Khách hàng",
                customerEmail = this[FIELD_CUSTOMER_EMAIL] as? String ?: "",
                fullName = changes[FIELD_FULL_NAME] as? String,
                phone = changes[FIELD_PHONE] as? String,
                address = changes[FIELD_ADDRESS] as? String,
                dateOfBirth = changes[FIELD_DATE_OF_BIRTH] as? String,
                nationalId = changes[FIELD_NATIONAL_ID] as? String,
                requestedAtEpochMs = requestedAt,
            )
        }

        private companion object {
            const val COLLECTION_USERS = "users"
            const val FIELD_ROLE = "role"
            const val COLLECTION_PROFILE_CHANGE_REQUESTS = "profile_change_requests"
            const val FIELD_UID = "uid"
            const val FIELD_ACCOUNT_NUMBER = "accountNumber"
            const val FIELD_TEMP_PASSWORD = "tempPassword"
            const val FIELD_CUSTOMER_UID = "customerUid"
            const val FIELD_FULL_NAME = "fullName"
            const val FIELD_EMAIL = "email"
            const val FIELD_PHONE = "phone"
            const val FIELD_ADDRESS = "address"
            const val FIELD_DATE_OF_BIRTH = "dateOfBirth"
            const val FIELD_NATIONAL_ID = "nationalId"
            const val FIELD_CUSTOMER_NAME = "customerName"
            const val FIELD_CUSTOMER_EMAIL = "customerEmail"
            const val FIELD_REQUESTED_CHANGES = "requestedChanges"
            const val FIELD_REQUESTED_AT = "requestedAt"
            const val FIELD_STATUS = "status"
            const val FIELD_REQUEST_ID = "requestId"
            const val FIELD_APPROVE = "approve"
            const val STATUS_PENDING = "PENDING"
            const val FIELD_EKYC_STATUS = "ekycStatus"
            const val FIELD_REASON = "reason"
            const val ROLE_CUSTOMER = "CUSTOMER"
            const val FUNCTION_CREATE_CUSTOMER = "createCustomer"
            const val FUNCTION_UPDATE_CUSTOMER = "updateCustomerByOfficer"
            const val FUNCTION_PROCESS_PROFILE_CHANGE_REQUEST = "processCustomerProfileChangeRequest"
            const val DEFAULT_UPDATE_REASON = "Cập nhật hồ sơ khách hàng theo yêu cầu"
            const val TEMP_PASSWORD_BYTES = 12
            val SECURE_RANDOM = SecureRandom()
        }
    }
