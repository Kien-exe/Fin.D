package com.haitech.find.features.utilities.domain.usecase

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.utilities.domain.contract.BillInquiryResult
import com.haitech.find.features.utilities.domain.contract.UtilityCategory
import com.haitech.find.features.utilities.domain.contract.UtilityRepository
import javax.inject.Inject

/** Tra cứu hóa đơn điện/nước hoặc mệnh giá nạp ĐT/booking trước khi thanh toán. */
class InquireUtilityBillUseCase
    @Inject
    constructor(
        private val repository: UtilityRepository,
    ) {
        suspend operator fun invoke(
            category: UtilityCategory,
            customerCode: String,
        ): FinDResult<BillInquiryResult> = repository.inquireBill(category, customerCode.trim())
    }
