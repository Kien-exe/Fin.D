package com.haitech.find.features.auth.domain.usecase

import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.auth.domain.contract.AuthRepository
import com.haitech.find.features.auth.domain.contract.UserProfile
import javax.inject.Inject

class LoginUseCase
    @Inject
    constructor(
        private val authRepository: AuthRepository,
    ) {
        suspend operator fun invoke(
            email: String,
            password: String,
        ): FinDResult<UserProfile> {
            if (email.isBlank() || password.isBlank()) {
                return FinDResult.Failure(FinDError.Unknown("Email và mật khẩu không được để trống"))
            }
            return authRepository.login(email.trim(), password)
        }
    }
