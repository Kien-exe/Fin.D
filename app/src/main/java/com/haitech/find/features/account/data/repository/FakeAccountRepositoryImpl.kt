package com.haitech.find.features.account.data.repository

import com.haitech.find.features.account.domain.model.AccountType
import com.haitech.find.features.account.domain.model.BankAccount
import com.haitech.find.features.account.domain.repository.AccountRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

class FakeAccountRepositoryImpl @Inject constructor() : AccountRepository {
    override fun observeAccounts(userId: String): Flow<Result<List<BankAccount>>> = flow {
        delay(800) // Giả lập độ trễ mạng để kiểm thử Shimmer Loading
        emit(
            Result.success(
                listOf(
                    BankAccount(
                        id = "1",
                        accountNumber = "1903 8842 1102",
                        type = AccountType.CHECKING,
                        balance = 45_250_000L
                    ),
                    BankAccount(
                        id = "2",
                        accountNumber = "1903 8842 9901",
                        type = AccountType.SAVING,
                        balance = 120_000_000L,
                        interestRatePercent = 5.8
                    ),
                    BankAccount(
                        id = "3",
                        accountNumber = "1903 8842 5500",
                        type = AccountType.MORTGAGE,
                        balance = 850_000_000L,
                        mortgagePaymentAmount = 12_500_000L,
                        mortgageCycleDays = 30
                    )
                )
            )
        )
    }
}
