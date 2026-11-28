package com.haitech.find.features.profile.domain.usecase

import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.profile.domain.contract.CustomerProfile
import com.haitech.find.features.profile.domain.contract.ProfileRepository
import javax.inject.Inject

class UpdateProfileUseCase
    @Inject
    constructor(
        private val profileRepository: ProfileRepository,
    ) {
        suspend operator fun invoke(profile: CustomerProfile): FinDResult<CustomerProfile> {
            if (profile.uid.isBlank() || profile.fullName.isBlank()) {
                return FinDResult.Failure(FinDError.Unknown("uid và họ tên không được để trống"))
            }
            return profileRepository.updateProfile(profile)
        }
    }
