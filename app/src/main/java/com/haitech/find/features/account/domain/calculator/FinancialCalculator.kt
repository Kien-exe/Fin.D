package com.haitech.find.features.account.domain.calculator

import com.haitech.find.core.domain.Money
import com.haitech.find.features.account.domain.contract.MortgageCycle
import com.haitech.find.features.account.domain.model.MortgageInstallment
import com.haitech.find.features.account.domain.model.SavingProfitSummary
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.pow

/**
 * Engine tính toán tài chính FinTech.
 * Toàn bộ phép tính trung gian dùng BigDecimal (HALF_UP), kết quả cuối chuyển về Money (Long VND).
 */
object FinancialCalculator {
    private val MC = MathContext(16, RoundingMode.HALF_UP)
    private val HUNDRED = BigDecimal(100)
    private val MONTHS_PER_YEAR = BigDecimal(12)

    /**
     * Lãi tiết kiệm hàng tháng (lãi đơn theo tháng) và tổng dự phóng 12 tháng.
     */
    fun calculateSavingProfit(
        balance: Money,
        annualRatePercent: Double,
    ): SavingProfitSummary {
        require(annualRatePercent >= 0.0 && annualRatePercent <= 100.0) {
            "Lãi suất năm không hợp lệ: $annualRatePercent"
        }
        if (balance.amountVnd == 0L || annualRatePercent == 0.0) {
            return SavingProfitSummary(
                monthlyProfit = Money(0L),
                yearlyProfit = Money(0L),
            )
        }

        val principal = BigDecimal.valueOf(balance.amountVnd)
        val rateDecimal = BigDecimal.valueOf(annualRatePercent).divide(HUNDRED, MC)

        val yearly =
            principal.multiply(rateDecimal, MC)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()

        val monthly =
            principal.multiply(rateDecimal, MC)
                .divide(MONTHS_PER_YEAR, 0, RoundingMode.HALF_UP)
                .longValueExact()

        return SavingProfitSummary(
            monthlyProfit = Money(monthly),
            yearlyProfit = Money(yearly),
        )
    }

    /**
     * Sinh lịch trả góp Mortgage (EMI — dư nợ giảm dần).
     * MONTHLY = 12 kỳ/năm, BI_WEEKLY = 26 kỳ/năm.
     * Kỳ cuối tự động bù sai số làm tròn để dư nợ còn lại = 0 VND.
     */
    fun generateMortgageSchedule(
        principal: Money,
        annualRatePercent: Double,
        totalPeriods: Int,
        cycle: MortgageCycle,
        startEpochMs: Long,
    ): List<MortgageInstallment> {
        require(totalPeriods > 0) { "Số kỳ trả góp phải lớn hơn 0" }
        require(annualRatePercent >= 0.0 && annualRatePercent <= 100.0) {
            "Lãi suất năm không hợp lệ: $annualRatePercent"
        }
        if (principal.amountVnd == 0L) return emptyList()

        val periodsPerYear =
            when (cycle) {
                MortgageCycle.MONTHLY -> 12
                MortgageCycle.BI_WEEKLY -> 26
            }
        val periodDurationMs = cycle.days * 24L * 60L * 60L * 1000L

        val periodRate = annualRatePercent / 100.0 / periodsPerYear.toDouble()
        val fixedPaymentVnd: Long =
            if (periodRate == 0.0) {
                BigDecimal.valueOf(principal.amountVnd)
                    .divide(BigDecimal.valueOf(totalPeriods.toLong()), 0, RoundingMode.HALF_UP)
                    .longValueExact()
            } else {
                val factor = (1.0 + periodRate).pow(totalPeriods)
                val emiDouble = principal.amountVnd * (periodRate * factor) / (factor - 1.0)
                BigDecimal.valueOf(emiDouble).setScale(0, RoundingMode.HALF_UP).longValueExact()
            }

        val schedule = ArrayList<MortgageInstallment>(totalPeriods)
        var remaining = principal.amountVnd

        for (period in 1..totalPeriods) {
            val interestVnd =
                if (periodRate == 0.0) {
                    0L
                } else {
                    BigDecimal.valueOf(remaining)
                        .multiply(BigDecimal.valueOf(periodRate), MC)
                        .setScale(0, RoundingMode.HALF_UP)
                        .longValueExact()
                }

            val isLastPeriod = period == totalPeriods
            val principalPartVnd =
                if (isLastPeriod) {
                    remaining
                } else {
                    (fixedPaymentVnd - interestVnd).coerceIn(0L, remaining)
                }

            val totalPaymentVnd = principalPartVnd + interestVnd
            remaining = (remaining - principalPartVnd).coerceAtLeast(0L)

            schedule.add(
                MortgageInstallment(
                    periodNumber = period,
                    dueDateEpochMs = startEpochMs + period * periodDurationMs,
                    principalAmount = Money(principalPartVnd),
                    interestAmount = Money(interestVnd),
                    totalPayment = Money(totalPaymentVnd),
                    remainingBalance = Money(remaining),
                ),
            )
        }
        return schedule
    }
}
