package com.haitech.find.features.auth.domain.usecase

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.auth.domain.contract.AuthRepository
import javax.inject.Inject

class LogoutUseCase
    @Inject
    constructor(
        private val authRepository: AuthRepository,
    ) {
        suspend operator fun invoke(): FinDResult<Unit> = authRepository.logout()
    }
