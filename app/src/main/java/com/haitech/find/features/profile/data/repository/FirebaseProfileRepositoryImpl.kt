package com.haitech.find.features.profile.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.functions.FirebaseFunctions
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
        private val functions: FirebaseFunctions,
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

        override suspend fun requestProfileChange(profile: CustomerProfile): FinDResult<Unit> {
            val currentUid = auth.currentUser?.uid
            if (currentUid == null || currentUid != profile.uid) {
                return FinDResult.Failure(FinDError.UnauthorizedRole)
            }

            val currentData =
                try {
                    db.collection(COLLECTION_USERS).document(currentUid).get().await().data
                        ?: return FinDResult.Failure(FinDError.Unknown("Không tìm thấy hồ sơ khách hàng"))
                } catch (exception: Exception) {
                    return FinDResult.Failure(exception.toFinDError())
                }

            // Gửi riêng các trường khách thực sự đổi. Hồ sơ cũ có thể chưa có CCCD/ngày sinh;
            // các giá trị đó không được làm chặn yêu cầu sửa số điện thoại hoặc địa chỉ.
            val requestedChanges = mutableMapOf<String, String>()
            fun addIfChanged(field: String, value: String) {
                val cleanValue = value.trim()
                val currentValue = currentData[field] as? String ?: ""
                if (cleanValue.isNotBlank() && cleanValue != currentValue) {
                    requestedChanges[field] = cleanValue
                }
            }

            addIfChanged(FIELD_FULL_NAME, profile.fullName)
            addIfChanged(FIELD_PHONE, profile.phone)
            addIfChanged(FIELD_ADDRESS, profile.address)
            addIfChanged(FIELD_DATE_OF_BIRTH, profile.dateOfBirth)
            addIfChanged(FIELD_NATIONAL_ID, profile.nationalId)

            if (requestedChanges.isEmpty()) {
                return FinDResult.Failure(FinDError.Unknown("Chưa có thông tin mới để gửi yêu cầu"))
            }
            requestedChanges[FIELD_FULL_NAME]?.let { name ->
                if (name.length < MIN_NAME_LENGTH) {
                    return FinDResult.Failure(FinDError.Unknown("Họ tên phải có ít nhất $MIN_NAME_LENGTH ký tự"))
                }
            }
            requestedChanges[FIELD_PHONE]?.let { phone ->
                if (!phone.matches(VN_PHONE_REGEX)) {
                    return FinDResult.Failure(FinDError.Unknown("Số điện thoại Việt Nam không hợp lệ"))
                }
            }
            requestedChanges[FIELD_NATIONAL_ID]?.let { nationalId ->
                if (!nationalId.matches(CCCD_REGEX)) {
                    return FinDResult.Failure(FinDError.Unknown("Số CCCD phải gồm đúng 12 chữ số"))
                }
            }
            requestedChanges[FIELD_DATE_OF_BIRTH]?.let { dateOfBirth ->
                if (!dateOfBirth.matches(DATE_OF_BIRTH_REGEX)) {
                    return FinDResult.Failure(FinDError.Unknown("Ngày sinh phải theo định dạng yyyy-MM-dd"))
                }
            }

            return runCatching {
                functions.getHttpsCallable(FUNCTION_REQUEST_PROFILE_CHANGE).call(
                    requestedChanges,
                ).await()
            }.fold(
                onSuccess = { FinDResult.Success(Unit) },
                onFailure = { FinDResult.Failure(it.toFinDError()) },
            )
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
                dateOfBirth = this[FIELD_DATE_OF_BIRTH] as? String ?: "",
                nationalId = this[FIELD_NATIONAL_ID] as? String ?: "",
            )
        }

        private companion object {
            const val COLLECTION_USERS = "users"
            const val FIELD_FULL_NAME = "fullName"
            const val FIELD_EMAIL = "email"
            const val FIELD_PHONE = "phone"
            const val FIELD_ADDRESS = "address"
            const val FIELD_DATE_OF_BIRTH = "dateOfBirth"
            const val FIELD_NATIONAL_ID = "nationalId"
            const val FIELD_EKYC_STATUS = "ekycStatus"
            const val FUNCTION_REQUEST_PROFILE_CHANGE = "requestCustomerProfileChange"
            const val MIN_NAME_LENGTH = 2
            val VN_PHONE_REGEX = Regex("^(0|\\+84)[0-9]{9}$")
            val CCCD_REGEX = Regex("^[0-9]{12}$")
            val DATE_OF_BIRTH_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")
        }
    }
