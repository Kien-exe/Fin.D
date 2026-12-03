package com.haitech.find.features.officer.domain.usecase

import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.officer.domain.contract.CustomerSummary
import com.haitech.find.features.officer.domain.contract.CustomerCreationResult
import com.haitech.find.features.officer.domain.contract.OfficerRepository
import javax.inject.Inject

class CreateCustomerUseCase
    @Inject
    constructor(
        private val officerRepository: OfficerRepository,
    ) {
        suspend operator fun invoke(customer: CustomerSummary): FinDResult<CustomerCreationResult> {
            if (customer.fullName.isBlank() || customer.email.isBlank() || customer.phone.isBlank()) {
                return FinDResult.Failure(FinDError.Unknown("Họ tên, email và số điện thoại không được để trống"))
            }
            return officerRepository.createCustomer(customer)
        }
    }
