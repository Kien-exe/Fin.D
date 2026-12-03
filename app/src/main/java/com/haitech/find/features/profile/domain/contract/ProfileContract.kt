package com.haitech.find.features.profile.domain.contract

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.auth.domain.contract.EkycStatus
import kotlinx.coroutines.flow.Flow

data class CustomerProfile(
    val uid: String,
    val fullName: String,
    val email: String,
    val phone: String,
    val address: String,
    val ekycStatus: EkycStatus,
    val dateOfBirth: String = "",
    val nationalId: String = "",
)

interface ProfileRepository {
    fun observeProfile(userId: String): Flow<FinDResult<CustomerProfile>>

    suspend fun requestProfileChange(profile: CustomerProfile): FinDResult<Unit>
}
