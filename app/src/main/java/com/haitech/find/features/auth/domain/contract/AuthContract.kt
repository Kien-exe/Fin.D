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
)

interface AuthRepository {
    fun observeCurrentUser(): Flow<UserProfile?>

    suspend fun login(
        email: String,
        password: String,
    ): FinDResult<UserProfile>

    /** Gửi liên kết khôi phục mật khẩu. Không tiết lộ email có tồn tại (chống User Enumeration). */
    suspend fun resetPassword(email: String): FinDResult<Unit>

    suspend fun logout(): FinDResult<Unit>
}
