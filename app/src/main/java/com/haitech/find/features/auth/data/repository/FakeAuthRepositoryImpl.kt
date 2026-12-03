package com.haitech.find.features.auth.data.repository

import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.auth.domain.contract.AuthRepository
import com.haitech.find.features.auth.domain.contract.EkycStatus
import com.haitech.find.features.auth.domain.contract.UserProfile
import com.haitech.find.features.auth.domain.contract.UserRole
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/**
 * Mock xác thực cho Sprint 2 (Dev A).
 *
 * - Email bắt đầu bằng `officer` → BANK_OFFICER, còn lại → CUSTOMER.
 * - Mật khẩu tối thiểu 6 ký tự.
 * - Thông báo lỗi chung để chống dò email tồn tại.
 */
class FakeAuthRepositoryImpl
    @Inject
    constructor() : AuthRepository {
        private val currentUser = MutableStateFlow<UserProfile?>(null)

        override fun observeCurrentUser(): Flow<UserProfile?> = currentUser.asStateFlow()

        override suspend fun login(
            email: String,
            password: String,
        ): FinDResult<UserProfile> {
            delay(600) // Giả lập độ trễ mạng
            val normalizedEmail = email.trim().lowercase()
            if (normalizedEmail.isBlank() || password.length < MIN_PASSWORD_LENGTH) {
                return FinDResult.Failure(FinDError.Unknown(INVALID_CREDENTIALS))
            }
            val role = if (normalizedEmail.startsWith(OFFICER_PREFIX)) UserRole.BANK_OFFICER else UserRole.CUSTOMER
            val profile =
                UserProfile(
                    uid = normalizedEmail.substringBefore('@').ifBlank { "find_user" },
                    fullName = if (role == UserRole.BANK_OFFICER) "Giao dịch viên Fin.D" else "Nguyễn Văn Hải",
                    email = normalizedEmail,
                    phone = "0901 234 567",
                    role = role,
                    ekycStatus = if (role == UserRole.BANK_OFFICER) EkycStatus.VERIFIED else EkycStatus.PENDING,
                )
            currentUser.value = profile
            return FinDResult.Success(profile)
        }

        override suspend fun activateAccount(email: String, temporaryPassword: String, newPassword: String): FinDResult<Unit> {
            delay(500)
            return if (email.isNotBlank() && temporaryPassword.length >= 8 && newPassword.length >= 8) {
                FinDResult.Success(Unit)
            } else {
                FinDResult.Failure(FinDError.Unknown("Thông tin kích hoạt không hợp lệ"))
            }
        }

        override suspend fun changePasswordWithPin(pin: String, newPassword: String): FinDResult<Unit> {
            delay(300)
            return if (currentUser.value != null && pin.matches(Regex("^\\d{6}$")) && newPassword.length >= 8) {
                FinDResult.Success(Unit)
            } else {
                FinDResult.Failure(FinDError.Unknown("PIN hoặc mật khẩu mới không hợp lệ"))
            }
        }

        override suspend fun resetPasswordWithPin(email: String, pin: String, newPassword: String): FinDResult<Unit> {
            delay(500)
            return if (email.contains("@") && pin.matches(Regex("^\\d{6}$")) && newPassword.length >= 8) {
                FinDResult.Success(Unit)
            } else {
                FinDResult.Failure(FinDError.Unknown("Email, PIN hoặc mật khẩu mới không hợp lệ"))
            }
        }

        override suspend fun logout(): FinDResult<Unit> {
            currentUser.value = null
            return FinDResult.Success(Unit)
        }

        private companion object {
            const val MIN_PASSWORD_LENGTH = 6
            const val OFFICER_PREFIX = "officer"
            const val INVALID_CREDENTIALS = "Email hoặc mật khẩu không đúng"
        }
    }
