export interface InterbankFeeResult {
    readonly bankCode: string;
    readonly bankShortName: string;
    readonly feeVnd: number;
}

const SUPPORTED_EXTERNAL_BANKS: Record<string, { shortName: string; flatFeeVnd: number }> = {
    VCB: { shortName: "Vietcombank", flatFeeVnd: 5500 },
    BIDV: { shortName: "BIDV", flatFeeVnd: 5500 },
    TCB: { shortName: "Techcombank", flatFeeVnd: 0 },
    OCB: { shortName: "OCB", flatFeeVnd: 3300 },
    MBB: { shortName: "MB Bank", flatFeeVnd: 3300 },
};

/** Mã ngân hàng nội bộ Fin.D. */
export const INTERNAL_BANK_CODE = "FIND";

export function isSupportedExternalBank(bankCode: string): boolean {
    return SUPPORTED_EXTERNAL_BANKS[bankCode.toUpperCase()] != null;
}

export function resolveInterbankFee(bankCode: string, amountVnd: number): InterbankFeeResult | null {
    const bank = SUPPORTED_EXTERNAL_BANKS[bankCode.toUpperCase()];
    if (!bank) return null;
    // Miễn phí cho giao dịch dưới 500.000 ₫, từ 500.000 ₫ trở lên áp dụng biểu phí ngân hàng
    const feeVnd = amountVnd < 500_000 ? 0 : bank.flatFeeVnd;
    return {
        bankCode: bankCode.toUpperCase(),
        bankShortName: bank.shortName,
        feeVnd,
    };
}

/**
 * Mô phỏng settlement liên ngân hàng (NAPAS).
 * Quy ước test: STK kết thúc bằng "0000" mô phỏng lỗi từ ngân hàng đối tác.
 */
export function simulateInterbankSettlement(toAccountNumber: string): "SETTLED" | "FAILED" {
    const digits = toAccountNumber.replace(/\D/g, "");
    if (digits.endsWith("0000")) return "FAILED";
    return "SETTLED";
}

/**
 * Tên chủ TK mô phỏng cho giao dịch liên ngân hàng — deterministic theo 4 số
 * cuối để lookupRecipient và confirmTransfer hiển thị cùng một tên.
 */
export function mockInterbankHolderName(toAccountNumber: string): string {
    const digits = toAccountNumber.replace(/\D/g, "");
    const last4 = digits.slice(-4).padStart(4, "0");
    return `NGUYEN VAN ${last4}`;
}
