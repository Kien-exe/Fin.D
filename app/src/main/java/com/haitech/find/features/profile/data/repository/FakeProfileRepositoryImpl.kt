package com.haitech.find.features.profile.data.repository

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.auth.domain.contract.EkycStatus
import com.haitech.find.features.profile.domain.contract.CustomerProfile
import com.haitech.find.features.profile.domain.contract.ProfileRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

class FakeProfileRepositoryImpl
    @Inject
    constructor() : ProfileRepository {
        private val profile =
            MutableStateFlow(
                CustomerProfile(
                    uid = "current_user",
                    fullName = "Nguyễn Văn Hải",
                    email = "customer@find.vn",
                    phone = "0901 234 567",
                    address = "12 Nguyễn Huệ, Quận 1, TP.HCM",
                    ekycStatus = EkycStatus.PENDING,
                ),
            )

        override fun observeProfile(userId: String): Flow<FinDResult<CustomerProfile>> =
            flow {
                delay(500)
                emit(FinDResult.Success(profile.value))
            }

        override suspend fun updateProfile(profile: CustomerProfile): FinDResult<CustomerProfile> {
            delay(500)
            this.profile.value = profile
            return FinDResult.Success(profile)
        }
    }
