import { onCall, HttpsError } from "firebase-functions/v2/https";
import { buildMonthlySummary } from "./monthlySummaryHelper";
import {
    AssistantActionDto,
    AssistantResponseDto,
    buildRuleBasedReply,
} from "./ruleBasedFallback";

interface ChatRequestPayload {
    message: string;
    history?: Array<{ sender: "USER" | "ASSISTANT"; text: string }>;
}

const ALLOWED_ACTION_TYPES = new Set([
    "OPEN_UTILITY",
    "OPEN_HISTORY",
    "OPEN_TRANSFER",
    "OPEN_BRANCH_MAP",
    "OPEN_EKYC",
]);

const ALLOWED_UTILITY_CATEGORIES = new Set([
    "ELECTRICITY",
    "WATER",
    "MOBILE_TOPUP",
    "FLIGHT_TICKET",
    "MOVIE_TICKET",
    "HOTEL_BOOKING",
    "ECOMMERCE",
]);

/** Whitelist JSON actions từ LLM — bỏ mọi action type/category không hợp lệ. */
function sanitizeActions(raw: unknown): AssistantActionDto[] {
    if (!Array.isArray(raw)) return [];
    const valid: AssistantActionDto[] = [];
    for (const item of raw.slice(0, 3)) {
        if (!item || typeof item !== "object") continue;
        const obj = item as Record<string, unknown>;
        const type = String(obj.type ?? "");
        const label = String(obj.label ?? "").trim().slice(0, 48);
        if (!ALLOWED_ACTION_TYPES.has(type) || !label) continue;

        if (type === "OPEN_UTILITY") {
            const cat = String(obj.utilityCategory ?? "");
            if (!ALLOWED_UTILITY_CATEGORIES.has(cat)) continue;
            valid.push({
                type: "OPEN_UTILITY",
                label,
                utilityCategory: cat as AssistantActionDto["utilityCategory"],
            });
        } else {
            valid.push({
                type: type as AssistantActionDto["type"],
                label,
                filterCurrentMonth: type === "OPEN_HISTORY" ? Boolean(obj.filterCurrentMonth ?? true) : undefined,
            });
        }
    }
    return valid;
}

/**
 * AI Chatbot callable: chỉ ĐỌC dữ liệu tài chính tổng hợp tháng (không ghi DB,
 * không thực hiện giao dịch — mọi action chỉ là deep link điều hướng).
 * - enforceAppCheck chỉ bật ngoài Emulator (chống bot spam quota Gemini).
 * - Thiếu GEMINI_API_KEY / lỗi mạng / JSON LLM sai → fallback rule-based.
 */
export const chatWithAssistant = onCall<ChatRequestPayload>(
    {
        region: "asia-southeast1",
        enforceAppCheck: process.env.FUNCTIONS_EMULATOR !== "true",
        timeoutSeconds: 20,
    },
    async (request): Promise<AssistantResponseDto> => {
        if (!request.auth) {
            throw new HttpsError("unauthenticated", "Vui lòng đăng nhập lại.");
        }

        const message = (request.data?.message ?? "").trim();
        if (!message || message.length > 500) {
            throw new HttpsError("invalid-argument", "Tin nhắn phải từ 1 đến 500 ký tự.");
        }

        const summary = await buildMonthlySummary(request.auth.uid);
        const geminiApiKey = process.env.GEMINI_API_KEY;

        // Fallback ngay nếu chạy Emulator không có key
        if (!geminiApiKey) {
            return buildRuleBasedReply(message, summary);
        }

        const systemPrompt = [
            "Bạn là trợ lý tài chính thông minh của ngân hàng số Fin.D (Việt Nam). Trả lời ngắn gọn, lịch sự bằng tiếng Việt.",
            "QUY TẮC BẢO MẬT: Tuyệt đối KHÔNG hứa thực hiện chuyển tiền, sửa số dư hay bỏ qua OTP thay người dùng; chỉ hướng dẫn và gắn nút điều hướng (actions).",
            `DỮ LIỆU TÀI CHÍNH THÁNG ${summary.monthLabel} CỦA NGƯỜI DÙNG (chỉ đọc):`,
            JSON.stringify(summary),
            'BẮT BUỘC trả về JSON hợp lệ theo schema: {"text": string, "actions": [{"type": "OPEN_UTILITY"|"OPEN_HISTORY"|"OPEN_TRANSFER"|"OPEN_BRANCH_MAP"|"OPEN_EKYC", "label": string, "utilityCategory"?: "ELECTRICITY"|"WATER"|"MOBILE_TOPUP"|"FLIGHT_TICKET"|"MOVIE_TICKET"|"HOTEL_BOOKING"|"ECOMMERCE", "filterCurrentMonth"?: boolean}], "suggestedQuickReplies": string[]}',
        ].join("\n");

        try {
            const recentHistory = (request.data.history ?? []).slice(-6).map((h) => ({
                role: h.sender === "USER" ? "user" : "model",
                parts: [{ text: String(h.text ?? "").slice(0, 300) }],
            }));

            const resp = await fetch(
                `https://generativelanguage.googleapis.com/v1beta/models/${process.env.GEMINI_MODEL ?? "gemini-3.5-flash-lite"}:generateContent?key=${geminiApiKey}`,
                {
                    method: "POST",
                    headers: { "Content-Type": "application/json" },
                    body: JSON.stringify({
                        systemInstruction: { parts: [{ text: systemPrompt }] },
                        contents: [...recentHistory, { role: "user", parts: [{ text: message }] }],
                        generationConfig: {
                            temperature: 0.2,
                            maxOutputTokens: 400,
                            responseMimeType: "application/json",
                        },
                    }),
                }
            );

            if (!resp.ok) {
                return buildRuleBasedReply(message, summary);
            }

            const json = (await resp.json()) as Record<string, unknown>;
            const candidates = json?.candidates as Array<Record<string, unknown>> | undefined;
            const content = candidates?.[0]?.content as Record<string, unknown> | undefined;
            const parts = content?.parts as Array<Record<string, unknown>> | undefined;
            const rawText = parts?.[0]?.text;
            if (typeof rawText !== "string") return buildRuleBasedReply(message, summary);

            const parsed = JSON.parse(rawText) as Record<string, unknown>;
            const replyText = String(parsed.text ?? "").trim();
            if (!replyText) return buildRuleBasedReply(message, summary);

            return {
                text: replyText,
                actions: sanitizeActions(parsed.actions),
                suggestedQuickReplies: Array.isArray(parsed.suggestedQuickReplies)
                    ? (parsed.suggestedQuickReplies as unknown[])
                        .map((s) => String(s).slice(0, 40))
                        .slice(0, 3)
                    : [],
                source: "GEMINI",
            };
        } catch {
            // Mọi lỗi timeout / JSON parse từ LLM đều fallback mượt sang rule-based
            return buildRuleBasedReply(message, summary);
        }
    }
);
