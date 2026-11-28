package com.haitech.find.features.auth.domain.usecase

import com.haitech.find.features.auth.domain.contract.AuthRepository
import com.haitech.find.features.auth.domain.contract.UserProfile
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetCurrentUserUseCase
    @Inject
    constructor(
        private val authRepository: AuthRepository,
    ) {
        operator fun invoke(): Flow<UserProfile?> = authRepository.observeCurrentUser()
    }
