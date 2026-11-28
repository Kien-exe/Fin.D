package com.haitech.find.features.profile.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.haitech.find.core.data.toFinDError
import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.auth.domain.contract.EkycStatus
import com.haitech.find.features.profile.domain.contract.CustomerProfile
import com.haitech.find.features.profile.domain.contract.ProfileRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Profile repository trên Firestore `users/{uid}` (realtime snapshot).
 * `userId` truyền vào chỉ là fallback — uid thật luôn resolve từ FirebaseAuth
 * để tránh lệch khi UI còn hardcode id giả (vd "current_user").
 */
@Singleton
class FirebaseProfileRepositoryImpl
    @Inject
    constructor(
        private val auth: FirebaseAuth,
        private val db: FirebaseFirestore,
    ) : ProfileRepository {
        override fun observeProfile(userId: String): Flow<FinDResult<CustomerProfile>> =
            callbackFlow {
                val targetUid = auth.currentUser?.uid ?: userId
                val registration =
                    db.collection(COLLECTION_USERS).document(targetUid).addSnapshotListener { snapshot, error ->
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
                            snapshot == null || !snapshot.exists() ->
                                trySend(FinDResult.Failure(FinDError.Unknown("Không tìm thấy hồ sơ người dùng")))
                            else ->
                                trySend(
                                    snapshot.data
                                        ?.toCustomerProfile(targetUid)
                                        ?.let { FinDResult.Success(it) }
                                        ?: FinDResult.Failure(FinDError.Unknown("Dữ liệu hồ sơ không hợp lệ")),
                                )
                        }
                    }
                awaitClose { registration.remove() }
            }

        override suspend fun updateProfile(profile: CustomerProfile): FinDResult<CustomerProfile> {
            val currentUid = auth.currentUser?.uid
            if (currentUid == null || currentUid != profile.uid) {
                return FinDResult.Failure(FinDError.UnauthorizedRole)
            }

            val cleanName = profile.fullName.trim()
            val cleanPhone = profile.phone.trim()
            if (cleanName.length < MIN_NAME_LENGTH) {
                return FinDResult.Failure(FinDError.Unknown("Họ tên phải có ít nhất $MIN_NAME_LENGTH ký tự"))
            }
            if (!cleanPhone.matches(VN_PHONE_REGEX)) {
                return FinDResult.Failure(FinDError.Unknown("Số điện thoại Việt Nam không hợp lệ"))
            }

            return try {
                // Chỉ ghi whitelist field — tuyệt đối không đụng role/ekycStatus (firestore.rules chặn)
                db.collection(COLLECTION_USERS).document(profile.uid).update(
                    mapOf(
                        FIELD_FULL_NAME to cleanName,
                        FIELD_PHONE to cleanPhone,
                        FIELD_ADDRESS to profile.address.trim(),
                        FIELD_UPDATED_AT to FieldValue.serverTimestamp(),
                    ),
                ).await()
                FinDResult.Success(profile.copy(fullName = cleanName, phone = cleanPhone))
            } catch (e: FirebaseFirestoreException) {
                FinDResult.Failure(
                    if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        FinDError.UnauthorizedRole
                    } else {
                        FinDError.NetworkUnavailable
                    },
                )
            } catch (e: java.io.IOException) {
                FinDResult.Failure(e.toFinDError())
            }
        }

        private fun Map<String, Any?>.toCustomerProfile(uid: String): CustomerProfile? {
            val ekycStatus =
                (this[FIELD_EKYC_STATUS] as? String)?.let { status ->
                    when (status.uppercase()) {
                        "PENDING" -> EkycStatus.PENDING
                        "VERIFIED" -> EkycStatus.VERIFIED
                        else -> EkycStatus.UNVERIFIED
                    }
                } ?: EkycStatus.UNVERIFIED
            return CustomerProfile(
                uid = uid,
                fullName = this[FIELD_FULL_NAME] as? String ?: "",
                email = this[FIELD_EMAIL] as? String ?: "",
                phone = this[FIELD_PHONE] as? String ?: "",
                address = this[FIELD_ADDRESS] as? String ?: "",
                ekycStatus = ekycStatus,
            )
        }

        private companion object {
            const val COLLECTION_USERS = "users"
            const val FIELD_FULL_NAME = "fullName"
            const val FIELD_EMAIL = "email"
            const val FIELD_PHONE = "phone"
            const val FIELD_ADDRESS = "address"
            const val FIELD_EKYC_STATUS = "ekycStatus"
            const val FIELD_UPDATED_AT = "updatedAt"
            const val MIN_NAME_LENGTH = 2
            val VN_PHONE_REGEX = Regex("^(0|\\+84)[0-9]{9}$")
        }
    }
