import { describe, expect, it } from "vitest";
import { MonthlyFinancialSummary } from "../src/ai/monthlySummaryHelper";
import { buildRuleBasedReply } from "../src/ai/ruleBasedFallback";
import {
    INTERNAL_BANK_CODE,
    isSupportedExternalBank,
    mockInterbankHolderName,
    resolveInterbankFee,
    simulateInterbankSettlement,
} from "../src/transfer/interbankSimulator";

const sampleSummary: MonthlyFinancialSummary = {
    monthLabel: "11/2026",
    totalBalanceVnd: 15_000_000,
    checkingBalanceVnd: 5_000_000,
    savingBalanceVnd: 10_000_000,
    mortgageBalanceVnd: 0,
    monthlyIncomeVnd: 12_000_000,
    monthlyExpenseVnd: 3_500_000,
    transactionCount: 8,
    topExpenseCategory: "ELECTRICITY",
};

describe("RC1 Backend Smoke Tests", () => {
    describe("AI rule-based fallback", () => {
        it("returns whitelisted deep-link actions for known intents", () => {
            const res = buildRuleBasedReply("nạp điện thoại viettel 100k", sampleSummary);
            expect(res.actions.length).toBeGreaterThan(0);
            expect(res.actions[0].type).toBe("OPEN_UTILITY");
            expect(res.actions[0].utilityCategory).toBe("MOBILE_TOPUP");
            expect(res.source).toBe("RULE_BASED_FALLBACK");
        });

        it("summary intent embeds real monthly figures", () => {
            const res = buildRuleBasedReply("xem chi tiêu tháng này", sampleSummary);
            expect(res.text).toContain("11/2026");
            expect(res.text).toContain("5.000.000");
        });
    });

    describe("Interbank fee & settlement simulator", () => {
        it("waives fee below 500k and charges flat fee above", () => {
            expect(resolveInterbankFee("VCB", 400_000)?.feeVnd).toBe(0);
            expect(resolveInterbankFee("VCB", 600_000)?.feeVnd).toBe(5500);
            expect(resolveInterbankFee("TCB", 600_000)?.feeVnd).toBe(0);
            expect(resolveInterbankFee("MBB", 600_000)?.feeVnd).toBe(3300);
        });

        it("rejects unknown bank codes and FIND is not an external bank", () => {
            expect(resolveInterbankFee("UNKNOWN", 600_000)).toBeNull();
            expect(isSupportedExternalBank(INTERNAL_BANK_CODE)).toBe(false);
        });

        it("simulates settlement failure only for account ending 0000", () => {
            expect(simulateInterbankSettlement("123-456-0000")).toBe("FAILED");
            expect(simulateInterbankSettlement("123-456-7890")).toBe("SETTLED");
        });

        it("generates deterministic mock holder name from last 4 digits", () => {
            expect(mockInterbankHolderName("123-456-7890")).toBe("NGUYEN VAN 7890");
            expect(mockInterbankHolderName("123-456-7890")).toBe(mockInterbankHolderName("9876547890"));
        });
    });
});
