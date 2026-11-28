package com.haitech.find.features.account.domain.contract

import com.google.common.truth.Truth.assertThat
import com.haitech.find.core.domain.Money
import org.junit.Test

class BankAccountTest {
    @Test
    fun createCheckingAccount_holdsCorrectFieldsAndIntegrity() {
        val account =
            BankAccount(
                id = "acc_01",
                ownerId = "current_user",
                accountNumber = "1903 8842 1102",
                type = AccountType.CHECKING,
                balance = Money(50_000_000L),
            )

        assertThat(account.id).isEqualTo("acc_01")
        assertThat(account.ownerId).isEqualTo("current_user")
        assertThat(account.type).isEqualTo(AccountType.CHECKING)
        assertThat(account.balance).isEqualTo(Money(50_000_000L))
        // Kiểm tra nguyên vẹn kiểu Long (không dùng Float/Double tránh lệch số dư)
        assertThat(account.balance.amountVnd).isAtLeast(0L)
        assertThat(account.interestRatePercent).isNull()
    }

    @Test
    fun createSavingAccount_containsInterestRate() {
        val savingAccount =
            BankAccount(
                id = "acc_02",
                ownerId = "current_user",
                accountNumber = "1903 8842 9901",
                type = AccountType.SAVING,
                balance = Money(120_000_000L),
                interestRatePercent = 6.2,
            )

        assertThat(savingAccount.type).isEqualTo(AccountType.SAVING)
        assertThat(savingAccount.interestRatePercent).isEqualTo(6.2)
    }

    @Test
    fun createMortgageAccount_supports14Or30DayCycles() {
        val mortgageMonthly =
            BankAccount(
                id = "acc_03",
                ownerId = "current_user",
                accountNumber = "1903 8842 5500",
                type = AccountType.MORTGAGE,
                balance = Money(850_000_000L),
                mortgagePaymentAmount = Money(12_500_000L),
                mortgageCycle = MortgageCycle.MONTHLY,
            )

        val mortgageBiWeekly =
            BankAccount(
                id = "acc_04",
                ownerId = "current_user",
                accountNumber = "1903 8842 5501",
                type = AccountType.MORTGAGE,
                balance = Money(500_000_000L),
                mortgagePaymentAmount = Money(6_250_000L),
                mortgageCycle = MortgageCycle.BI_WEEKLY,
            )

        assertThat(mortgageMonthly.mortgageCycle).isEqualTo(MortgageCycle.MONTHLY)
        assertThat(mortgageMonthly.mortgageCycle?.days).isEqualTo(30)
        assertThat(mortgageBiWeekly.mortgageCycle).isEqualTo(MortgageCycle.BI_WEEKLY)
        assertThat(mortgageBiWeekly.mortgageCycle?.days).isEqualTo(14)
        assertThat(mortgageMonthly.mortgagePaymentAmount).isEqualTo(Money(12_500_000L))
    }
}
