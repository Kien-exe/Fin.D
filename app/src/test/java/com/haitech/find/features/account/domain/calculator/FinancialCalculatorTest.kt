package com.haitech.find.features.account.domain.calculator

import com.haitech.find.core.domain.Money
import com.haitech.find.features.account.domain.contract.MortgageCycle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FinancialCalculatorTest {
    @Test
    fun `calculateSavingProfit returns exact monthly and yearly profit`() {
        val result =
            FinancialCalculator.calculateSavingProfit(
                balance = Money(120_000_000L),
                annualRatePercent = 6.0,
            )
        assertEquals(600_000L, result.monthlyProfit.amountVnd)
        assertEquals(7_200_000L, result.yearlyProfit.amountVnd)
    }

    @Test
    fun `calculateSavingProfit handles zero balance and zero interest safely`() {
        val zeroBalance = FinancialCalculator.calculateSavingProfit(Money(0L), 5.8)
        assertEquals(0L, zeroBalance.monthlyProfit.amountVnd)

        val zeroRate = FinancialCalculator.calculateSavingProfit(Money(50_000_000L), 0.0)
        assertEquals(0L, zeroRate.yearlyProfit.amountVnd)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `calculateSavingProfit rejects negative interest rate`() {
        FinancialCalculator.calculateSavingProfit(Money(10_000_000L), -1.5)
    }

    @Test
    fun `generateMortgageSchedule monthly closes balance to exact zero and preserves principal`() {
        val principal = 600_000_000L
        val schedule =
            FinancialCalculator.generateMortgageSchedule(
                principal = Money(principal),
                annualRatePercent = 9.0,
                totalPeriods = 24,
                cycle = MortgageCycle.MONTHLY,
                startEpochMs = 1_700_000_000_000L,
            )

        assertEquals(24, schedule.size)
        assertEquals(0L, schedule.last().remainingBalance.amountVnd)
        assertEquals(principal, schedule.sumOf { it.principalAmount.amountVnd })
        assertTrue(schedule.first().interestAmount.amountVnd > schedule.last().interestAmount.amountVnd)
    }

    @Test
    fun `generateMortgageSchedule bi-weekly computes 26 periods per year and exact zero remainder`() {
        val principal = 100_000_000L
        val schedule =
            FinancialCalculator.generateMortgageSchedule(
                principal = Money(principal),
                annualRatePercent = 7.8,
                totalPeriods = 26,
                cycle = MortgageCycle.BI_WEEKLY,
                startEpochMs = 1_700_000_000_000L,
            )

        assertEquals(26, schedule.size)
        assertEquals(0L, schedule.last().remainingBalance.amountVnd)
        assertEquals(principal, schedule.sumOf { it.principalAmount.amountVnd })
    }

    @Test
    fun `generateMortgageSchedule zero percent divides principal evenly with rounding adjustment`() {
        val principal = 10_000_000L
        val schedule =
            FinancialCalculator.generateMortgageSchedule(
                principal = Money(principal),
                annualRatePercent = 0.0,
                totalPeriods = 3,
                cycle = MortgageCycle.MONTHLY,
                startEpochMs = 1_700_000_000_000L,
            )

        assertEquals(3, schedule.size)
        assertTrue(schedule.all { it.interestAmount.amountVnd == 0L })
        assertEquals(0L, schedule.last().remainingBalance.amountVnd)
        assertEquals(principal, schedule.sumOf { it.principalAmount.amountVnd })
    }
}
