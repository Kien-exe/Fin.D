package com.haitech.find.features.officer.domain.usecase

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.officer.domain.contract.CustomerSummary
import com.haitech.find.features.officer.domain.contract.OfficerRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetCustomersUseCase
    @Inject
    constructor(
        private val officerRepository: OfficerRepository,
    ) {
        operator fun invoke(): Flow<FinDResult<List<CustomerSummary>>> = officerRepository.observeCustomers()
    }
