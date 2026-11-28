package com.haitech.find.features.officer.domain.usecase

import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.officer.domain.contract.CustomerSummary
import com.haitech.find.features.officer.domain.contract.OfficerRepository
import javax.inject.Inject

class UpdateCustomerUseCase
    @Inject
    constructor(
        private val officerRepository: OfficerRepository,
    ) {
        suspend operator fun invoke(customer: CustomerSummary): FinDResult<CustomerSummary> {
            if (customer.uid.isBlank() || customer.fullName.isBlank()) {
                return FinDResult.Failure(FinDError.Unknown("uid và họ tên không được để trống"))
            }
            return officerRepository.updateCustomer(customer)
        }
    }
