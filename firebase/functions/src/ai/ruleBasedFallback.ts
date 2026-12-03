import { MonthlyFinancialSummary } from "./monthlySummaryHelper";

export interface AssistantActionDto {
    type: "OPEN_UTILITY" | "OPEN_HISTORY" | "OPEN_TRANSFER" | "OPEN_BRANCH_MAP" | "OPEN_EKYC";
    label: string;
    utilityCategory?:
        | "ELECTRICITY"
        | "WATER"
        | "MOBILE_TOPUP"
        | "FLIGHT_TICKET"
        | "MOVIE_TICKET"
        | "HOTEL_BOOKING"
        | "ECOMMERCE";
    filterCurrentMonth?: boolean;
}

export interface AssistantResponseDto {
    text: string;
    actions: AssistantActionDto[];
    suggestedQuickReplies: string[];
    source: "GEMINI" | "RULE_BASED_FALLBACK";
}

function formatVnd(amount: number): string {
    return `${new Intl.NumberFormat("vi-VN").format(Math.round(amount))} ₫`;
}

/**
 * Fallback rule-based tiếng Việt — đảm bảo chatbot luôn hoạt động trên Emulator,
 * khi thiếu GEMINI_API_KEY hoặc khi Gemini timeout/rate-limit. Trả đúng schema
 * JSON Actionable Deep Links cho ChatDeepLinkRouter (Sprint 7 Dev A).
 */
export function buildRuleBasedReply(
    rawMessage: string,
    summary: MonthlyFinancialSummary
): AssistantResponseDto {
    const msg = rawMessage.toLowerCase();

    if (msg.includes("nạp điện thoại") || msg.includes("thẻ cào") || msg.includes("topup")) {
        return {
            text: "Bạn có thể nạp tiền điện thoại nhanh (Viettel, Mobifone, Vinaphone) qua màn hình Tiện ích kèm xác thực 2FA OTP.",
            actions: [{ type: "OPEN_UTILITY", label: "Nạp tiền điện thoại ngay", utilityCategory: "MOBILE_TOPUP" }],
            suggestedQuickReplies: ["Thanh toán hóa đơn điện", "Xem chi tiêu tháng này"],
            source: "RULE_BASED_FALLBACK",
        };
    }

    if (msg.includes("điện") || msg.includes("evn")) {
        return {
            text: "Tôi có thể đưa bạn tới mục Thanh toán hóa đơn điện EVN để tra cứu mã khách hàng và thanh toán ngay.",
            actions: [{ type: "OPEN_UTILITY", label: "Thanh toán hóa đơn điện", utilityCategory: "ELECTRICITY" }],
            suggestedQuickReplies: ["Thanh toán hóa đơn nước", "Xem lịch sử giao dịch tháng này"],
            source: "RULE_BASED_FALLBACK",
        };
    }

    if (msg.includes("nước")) {
        return {
            text: "Bấm nút bên dưới để mở nhanh màn hình tra cứu và thanh toán hóa đơn nước của bạn.",
            actions: [{ type: "OPEN_UTILITY", label: "Thanh toán hóa đơn nước", utilityCategory: "WATER" }],
            suggestedQuickReplies: ["Thanh toán hóa đơn điện", "Chuyển tiền"],
            source: "RULE_BASED_FALLBACK",
        };
    }

    if (msg.includes("phim") || msg.includes("vé")) {
        return {
            text: "Bạn muốn đặt vé xem phim hay vé máy bay? Chọn nhanh dịch vụ bên dưới nhé.",
            actions: [
                { type: "OPEN_UTILITY", label: "Đặt vé xem phim", utilityCategory: "MOVIE_TICKET" },
                { type: "OPEN_UTILITY", label: "Đặt vé máy bay", utilityCategory: "FLIGHT_TICKET" },
            ],
            suggestedQuickReplies: ["Xem số dư tài khoản", "Tìm chi nhánh gần nhất"],
            source: "RULE_BASED_FALLBACK",
        };
    }

    if (msg.includes("chi nhánh") || msg.includes("bản đồ") || msg.includes("atm") || msg.includes("gần nhất")) {
        return {
            text: "Fin.D có thể định vị GPS và gợi ý đường đi bộ ngắn nhất tới chi nhánh gần vị trí của bạn nhất.",
            actions: [{ type: "OPEN_BRANCH_MAP", label: "Mở bản đồ chi nhánh gần nhất" }],
            suggestedQuickReplies: ["Xem lịch sử giao dịch tháng này", "Chuyển tiền"],
            source: "RULE_BASED_FALLBACK",
        };
    }

    if (msg.includes("chuyển tiền") || msg.includes("chuyển khoản")) {
        return {
            text: `Số dư tài khoản thanh toán (Checking) hiện tại của bạn là ${formatVnd(summary.checkingBalanceVnd)}. Bấm bên dưới để chuyển tiền nội bộ hoặc liên ngân hàng.`,
            actions: [{ type: "OPEN_TRANSFER", label: "Mở màn hình Chuyển tiền" }],
            suggestedQuickReplies: ["Xác thực eKYC", "Xem lịch sử giao dịch tháng này"],
            source: "RULE_BASED_FALLBACK",
        };
    }

    if (msg.includes("ekyc") || msg.includes("khuôn mặt") || msg.includes("định danh")) {
        return {
            text: "Giao dịch từ 20.000.000 ₫ yêu cầu xác thực khuôn mặt eKYC. Bạn có thể hoàn tất eKYC ngay tại đây.",
            actions: [{ type: "OPEN_EKYC", label: "Xác thực khuôn mặt eKYC" }],
            suggestedQuickReplies: ["Chuyển tiền", "Xem số dư tài khoản"],
            source: "RULE_BASED_FALLBACK",
        };
    }

    if (
        msg.includes("lịch sử") ||
        msg.includes("tháng này") ||
        msg.includes("chi tiêu") ||
        msg.includes("số dư") ||
        msg.includes("bao nhiêu tiền") ||
        msg.includes("số tiền") ||
        msg.includes("còn bao nhiêu")
    ) {
        return {
            text:
                `Tóm tắt tài chính tháng ${summary.monthLabel}:\n` +
                `• Tài khoản thanh toán: ${formatVnd(summary.checkingBalanceVnd)}\n` +
                `• Tài khoản tiết kiệm: ${formatVnd(summary.savingBalanceVnd)}\n` +
                `• Tổng thu tháng này: +${formatVnd(summary.monthlyIncomeVnd)}\n` +
                `• Tổng chi tháng này: -${formatVnd(summary.monthlyExpenseVnd)} (${summary.transactionCount} giao dịch).`,
            actions: [
                { type: "OPEN_HISTORY", label: "Xem lịch sử giao dịch tháng này", filterCurrentMonth: true },
            ],
            suggestedQuickReplies: ["Nạp tiền điện thoại", "Thanh toán hóa đơn điện", "Tìm chi nhánh gần nhất"],
            source: "RULE_BASED_FALLBACK",
        };
    }

    return {
        text: `Tôi là trợ lý tài chính Fin.D AI. Tháng ${summary.monthLabel} bạn có ${summary.transactionCount} giao dịch (tổng chi ${formatVnd(summary.monthlyExpenseVnd)}). Bạn cần hỗ trợ nạp điện thoại, thanh toán hóa đơn hay xem lịch sử giao dịch?`,
        actions: [
            { type: "OPEN_HISTORY", label: "Xem lịch sử giao dịch tháng này", filterCurrentMonth: true },
            { type: "OPEN_UTILITY", label: "Nạp tiền điện thoại", utilityCategory: "MOBILE_TOPUP" },
        ],
        suggestedQuickReplies: ["Thanh toán hóa đơn điện", "Chuyển tiền", "Tìm chi nhánh gần nhất"],
        source: "RULE_BASED_FALLBACK",
    };
}
