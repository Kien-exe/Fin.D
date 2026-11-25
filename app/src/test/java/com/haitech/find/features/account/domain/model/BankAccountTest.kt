package com.haitech.find.features.account.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class BankAccountTest {

    @Test
    fun createCheckingAccount_holdsCorrectFieldsAndIntegrity() {
        val account = BankAccount(
            id = "acc_01",
            accountNumber = "1903 8842 1102",
            type = AccountType.CHECKING,
            balance = 50_000_000L
        )

        assertThat(account.id).isEqualTo("acc_01")
        assertThat(account.type).isEqualTo(AccountType.CHECKING)
        assertThat(account.balance).isEqualTo(50_000_000L)
        // Kiểm tra nguyên vẹn kiểu Long (không dùng Float/Double tránh lệch số dư)
        assertThat(account.balance is Long).isTrue()
        assertThat(account.interestRatePercent).isNull()
    }

    @Test
    fun createSavingAccount_containsInterestRate() {
        val savingAccount = BankAccount(
            id = "acc_02",
            accountNumber = "1903 8842 9901",
            type = AccountType.SAVING,
            balance = 120_000_000L,
            interestRatePercent = 6.2
        )

        assertThat(savingAccount.type).isEqualTo(AccountType.SAVING)
        assertThat(savingAccount.interestRatePercent).isEqualTo(6.2)
    }

    @Test
    fun createMortgageAccount_supports14Or30DayCycles() {
        val mortgageMonthly = BankAccount(
            id = "acc_03",
            accountNumber = "1903 8842 5500",
            type = AccountType.MORTGAGE,
            balance = 850_000_000L,
            mortgagePaymentAmount = 12_500_000L,
            mortgageCycleDays = 30
        )

        val mortgageBiWeekly = BankAccount(
            id = "acc_04",
            accountNumber = "1903 8842 5501",
            type = AccountType.MORTGAGE,
            balance = 500_000_000L,
            mortgagePaymentAmount = 6_250_000L,
            mortgageCycleDays = 14
        )

        assertThat(mortgageMonthly.mortgageCycleDays).isEqualTo(30)
        assertThat(mortgageBiWeekly.mortgageCycleDays).isEqualTo(14)
        assertThat(mortgageMonthly.mortgagePaymentAmount).isEqualTo(12_500_000L)
    }
}
