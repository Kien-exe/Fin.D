package com.haitech.find.features.account.data.repository

import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.Money
import com.haitech.find.features.account.domain.contract.AccountRepository
import com.haitech.find.features.account.domain.contract.AccountType
import com.haitech.find.features.account.domain.contract.BankAccount
import com.haitech.find.features.account.domain.contract.MortgageCycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

class FakeAccountRepositoryImpl
    @Inject
    constructor() : AccountRepository {
        private val accounts = MutableStateFlow(defaultAccounts())

        override fun observeAccounts(userId: String): Flow<FinDResult<List<BankAccount>>> =
            flow {
                delay(800) // Giả lập độ trễ mạng để kiểm thử Shimmer Loading
                emit(FinDResult.Success(accounts.value))
            }

        override fun observeSavingAccounts(): Flow<FinDResult<List<BankAccount>>> =
            flow {
                delay(500)
                emit(
                    FinDResult.Success(
                        accounts.value.filter { it.type == AccountType.SAVING },
                    ),
                )
            }

        override suspend fun updateSavingInterestRate(
            accountId: String,
            newRatePercent: Double,
        ): FinDResult<Unit> {
            val current = accounts.value
            val index = current.indexOfFirst { it.id == accountId && it.type == AccountType.SAVING }
            if (index == -1) {
                return FinDResult.Failure(
                    FinDError.Unknown("Không tìm thấy tài khoản tiết kiệm: $accountId"),
                )
            }
            val updated = current.toMutableList()
            updated[index] = updated[index].copy(interestRatePercent = newRatePercent)
            accounts.value = updated
            return FinDResult.Success(Unit)
        }

        private fun defaultAccounts(): List<BankAccount> =
            listOf(
                BankAccount(
                    id = "1",
                    ownerId = "current_user",
                    accountNumber = "1903 8842 1102",
                    type = AccountType.CHECKING,
                    balance = Money(45_250_000L),
                ),
                BankAccount(
                    id = "2",
                    ownerId = "current_user",
                    accountNumber = "1903 8842 9901",
                    type = AccountType.SAVING,
                    balance = Money(120_000_000L),
                    interestRatePercent = 5.8,
                ),
                BankAccount(
                    id = "3",
                    ownerId = "current_user",
                    accountNumber = "1903 8842 5500",
                    type = AccountType.MORTGAGE,
                    balance = Money(850_000_000L),
                    mortgagePaymentAmount = Money(12_500_000L),
                    mortgageCycle = MortgageCycle.MONTHLY,
                ),
            )
    }
