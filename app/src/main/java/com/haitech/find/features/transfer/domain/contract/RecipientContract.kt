package com.haitech.find.features.transfer.domain.contract

import com.haitech.find.core.domain.FinDResult
import kotlinx.coroutines.flow.Flow

data class BankInfo(
    // VD: "FIND", "VCB", "BIDV", "TCB", "OCB"
    val code: String,
    // VD: "Fin.D", "Vietcombank"
    val shortName: String,
    val fullName: String,
)

data class RecentRecipient(
    val id: String,
    val accountNumber: String,
    val accountName: String,
    val bankCode: String,
    val bankShortName: String,
    val isInternal: Boolean,
)

data class RecipientLookupResult(
    val accountNumber: String,
    val accountName: String,
    val bankCode: String,
)

interface RecipientRepository {
    fun observeRecentRecipients(userId: String): Flow<FinDResult<List<RecentRecipient>>>

    suspend fun getSupportedBanks(): FinDResult<List<BankInfo>>

    suspend fun lookupAccountHolder(
        bankCode: String,
        accountNumber: String,
    ): FinDResult<RecipientLookupResult>
}
