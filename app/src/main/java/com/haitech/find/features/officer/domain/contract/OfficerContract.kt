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
)

interface OfficerRepository {
    fun observeCustomers(): Flow<FinDResult<List<CustomerSummary>>>

    suspend fun createCustomer(customer: CustomerSummary): FinDResult<CustomerSummary>

    suspend fun updateCustomer(customer: CustomerSummary): FinDResult<CustomerSummary>
}
