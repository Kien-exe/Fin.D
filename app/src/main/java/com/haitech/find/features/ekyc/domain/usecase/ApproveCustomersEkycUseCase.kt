package com.haitech.find.features.ekyc.domain.usecase

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.ekyc.domain.contract.EkycRepository
import javax.inject.Inject

/** Bank Officer duyệt hàng loạt hồ sơ eKYC (PENDING → VERIFIED). */
class ApproveCustomersEkycUseCase
    @Inject
    constructor(
        private val ekycRepository: EkycRepository,
    ) {
        suspend operator fun invoke(customerUids: List<String>): FinDResult<Unit> {
            if (customerUids.isEmpty()) {
                return FinDResult.Success(Unit)
            }
            return ekycRepository.approveCustomersEkyc(customerUids)
        }
    }
