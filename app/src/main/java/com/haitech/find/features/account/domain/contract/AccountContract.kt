package com.haitech.find.features.account.domain.contract

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.Money
import kotlinx.coroutines.flow.Flow

enum class AccountType {
    CHECKING,
    SAVING,
    MORTGAGE,
}

enum class MortgageCycle(val days: Int) {
    BI_WEEKLY(14),
    MONTHLY(30),
}

data class BankAccount(
    val id: String,
    val ownerId: String,
    val accountNumber: String,
    val type: AccountType,
    val balance: Money,
    // Dành riêng cho SAVING
    val interestRatePercent: Double? = null,
    // Dành riêng cho MORTGAGE
    val mortgagePaymentAmount: Money? = null,
    // Dành riêng cho MORTGAGE
    val mortgageCycle: MortgageCycle? = null,
)

interface AccountRepository {
    fun observeAccounts(userId: String): Flow<FinDResult<List<BankAccount>>>

    /** Toàn bộ tài khoản SAVING trong hệ thống — chỉ dùng cho Bank Officer. */
    fun observeSavingAccounts(): Flow<FinDResult<List<BankAccount>>>

    suspend fun updateSavingInterestRate(
        accountId: String,
        newRatePercent: Double,
    ): FinDResult<Unit>
}
