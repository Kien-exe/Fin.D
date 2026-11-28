package com.haitech.find.features.profile.domain.usecase

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.profile.domain.contract.CustomerProfile
import com.haitech.find.features.profile.domain.contract.ProfileRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetProfileUseCase
    @Inject
    constructor(
        private val profileRepository: ProfileRepository,
    ) {
        operator fun invoke(userId: String): Flow<FinDResult<CustomerProfile>> = profileRepository.observeProfile(userId)
    }
