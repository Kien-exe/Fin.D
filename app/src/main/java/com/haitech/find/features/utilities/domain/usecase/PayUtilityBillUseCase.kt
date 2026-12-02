package com.haitech.find.features.utilities.domain.usecase

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.utilities.domain.contract.UtilityPayRequest
import com.haitech.find.features.utilities.domain.contract.UtilityReceiptData
import com.haitech.find.features.utilities.domain.contract.UtilityRepository
import javax.inject.Inject

/** Thanh toán tiện ích kèm otpCode + idempotencyKey (2FA, chống double-spend). */
class PayUtilityBillUseCase
    @Inject
    constructor(
        private val repository: UtilityRepository,
    ) {
        /** Trả về biên lai đầy đủ — hiển thị trên UtilityReceiptScreen. */
        suspend operator fun invoke(request: UtilityPayRequest): FinDResult<UtilityReceiptData> = repository.payUtility(request)
    }
