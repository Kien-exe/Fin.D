package com.haitech.find.features.officer.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.haitech.find.core.data.toFinDError
import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.auth.domain.contract.EkycStatus
import com.haitech.find.features.officer.domain.contract.CustomerSummary
import com.haitech.find.features.officer.domain.contract.OfficerRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Officer repository: đọc danh sách CUSTOMER từ Firestore,
 * tạo/sửa khách hàng qua Cloud Functions (Custom Claims + audit_logs).
 * Contract [CustomerSummary] không chứa password/reason nên:
 *  - createCustomer: server tự sinh tempPassword (customer đổi pass sau).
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

        override suspend fun createCustomer(customer: CustomerSummary): FinDResult<CustomerSummary> =
            runCatching {
                functions.getHttpsCallable(FUNCTION_CREATE_CUSTOMER).call(
                    mapOf(
                        FIELD_EMAIL to customer.email.trim(),
                        FIELD_FULL_NAME to customer.fullName.trim(),
                        FIELD_PHONE to customer.phone.trim(),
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
                            customer.copy(uid = uid, ekycStatus = EkycStatus.UNVERIFIED),
                        )
                    }
                },
                onFailure = { FinDResult.Failure(it.toFinDError()) },
            )

        override suspend fun updateCustomer(customer: CustomerSummary): FinDResult<CustomerSummary> =
            runCatching {
                functions.getHttpsCallable(FUNCTION_UPDATE_CUSTOMER).call(
                    mapOf(
                        FIELD_CUSTOMER_UID to customer.uid,
                        FIELD_FULL_NAME to customer.fullName.trim(),
                        FIELD_PHONE to customer.phone.trim(),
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
            )
        }

        private companion object {
            const val COLLECTION_USERS = "users"
            const val FIELD_ROLE = "role"
            const val FIELD_UID = "uid"
            const val FIELD_CUSTOMER_UID = "customerUid"
            const val FIELD_FULL_NAME = "fullName"
            const val FIELD_EMAIL = "email"
            const val FIELD_PHONE = "phone"
            const val FIELD_EKYC_STATUS = "ekycStatus"
            const val FIELD_REASON = "reason"
            const val ROLE_CUSTOMER = "CUSTOMER"
            const val FUNCTION_CREATE_CUSTOMER = "createCustomer"
            const val FUNCTION_UPDATE_CUSTOMER = "updateCustomerByOfficer"
            const val DEFAULT_UPDATE_REASON = "Cập nhật hồ sơ khách hàng theo yêu cầu"
        }
    }
