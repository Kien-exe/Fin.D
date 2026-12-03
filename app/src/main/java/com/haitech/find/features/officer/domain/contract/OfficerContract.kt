package com.haitech.find.features.officer.domain.contract

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.auth.domain.contract.EkycStatus
import kotlinx.coroutines.flow.Flow

data class CustomerSummary(
    val uid: String,
    val fullName: String,
    val email: String,
    val phone: String,
    val ekycStatus: EkycStatus,
    val dateOfBirth: String = "",
    val nationalId: String = "",
    val address: String = "",
)

data class CustomerProfileChangeRequest(
    val requestId: String,
    val customerUid: String,
    val customerName: String,
    val customerEmail: String,
    val fullName: String? = null,
    val phone: String? = null,
    val address: String? = null,
    val dateOfBirth: String? = null,
    val nationalId: String? = null,
    val requestedAtEpochMs: Long = 0L,
)

data class CustomerCreationResult(
    val customer: CustomerSummary,
    val oneTimePassword: String,
    val accountNumber: String? = null,
)

interface OfficerRepository {
    fun observeCustomers(): Flow<FinDResult<List<CustomerSummary>>>

    fun observeProfileChangeRequests(): Flow<FinDResult<List<CustomerProfileChangeRequest>>>

    suspend fun processProfileChangeRequest(requestId: String, approve: Boolean): FinDResult<Unit>

    suspend fun createCustomer(customer: CustomerSummary): FinDResult<CustomerCreationResult>

    suspend fun updateCustomer(customer: CustomerSummary): FinDResult<CustomerSummary>
}
