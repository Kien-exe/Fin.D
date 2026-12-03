package com.haitech.find.features.auth.domain.contract

import com.haitech.find.core.domain.FinDResult
import kotlinx.coroutines.flow.Flow

enum class UserRole {
    CUSTOMER,
    BANK_OFFICER,
}

enum class EkycStatus {
    UNVERIFIED,
    PENDING,
    VERIFIED,
}

data class UserProfile(
    val uid: String,
    val fullName: String,
    val email: String,
    val phone: String,
    val role: UserRole,
    val ekycStatus: EkycStatus,
    val ekycFaceImageUrl: String? = null,
    // Đã cài mã PIN giao dịch 6 số chưa (set bởi Cloud Function setTransactionPin)
    val transactionPinSet: Boolean = false,
)

interface AuthRepository {
    fun observeCurrentUser(): Flow<UserProfile?>

    suspend fun login(
        email: String,
        password: String,
    ): FinDResult<UserProfile>

    /** Gửi liên kết khôi phục mật khẩu. Không tiết lộ email có tồn tại (chống User Enumeration). */
    suspend fun activateAccount(email: String, temporaryPassword: String, newPassword: String): FinDResult<Unit>

    suspend fun changePasswordWithPin(pin: String, newPassword: String): FinDResult<Unit>

    suspend fun resetPasswordWithPin(email: String, pin: String, newPassword: String): FinDResult<Unit>

    suspend fun logout(): FinDResult<Unit>
}
