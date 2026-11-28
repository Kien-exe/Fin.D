package com.haitech.find.features.transfer.domain.usecase

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.transfer.domain.contract.RecentRecipient
import com.haitech.find.features.transfer.domain.contract.RecipientRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Danh bạ người nhận gần đây của user hiện tại. */
class GetRecentRecipientsUseCase
    @Inject
    constructor(
        private val recipientRepository: RecipientRepository,
    ) {
        operator fun invoke(userId: String): Flow<FinDResult<List<RecentRecipient>>> = recipientRepository.observeRecentRecipients(userId)
    }
