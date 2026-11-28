import { HttpsError } from "firebase-functions/v2/https";
import type { CallableRequest } from "firebase-functions/v2/https";

/**
 * RBAC guard: chỉ chấp nhận caller có Custom Claim `role == "BANK_OFFICER"` trong JWT.
 * Đọc claim trực tiếp từ token (0 lượt Firestore read) — chống giả mạo phía client.
 */
export function requireBankOfficer(request: CallableRequest<unknown>): string {
    if (!request.auth) {
        throw new HttpsError("unauthenticated", "Yêu cầu đăng nhập");
    }
    if (request.auth.token.role !== "BANK_OFFICER") {
        throw new HttpsError("permission-denied", "Chỉ Bank Officer mới có quyền thực hiện thao tác này");
    }
    return request.auth.uid;
}
