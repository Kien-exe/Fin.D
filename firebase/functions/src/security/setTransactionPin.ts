import { HttpsError, onCall } from "firebase-functions/v2/https";
import * as admin from "firebase-admin";
import { isValidTransactionPinFormat, setUserTransactionPin } from "./transactionPin";

interface SetTransactionPinPayload {
    readonly pin?: string;
}

/**
 * Cài/đổi mã PIN giao dịch 6 số cho tài khoản đang đăng nhập.
 * PIN chỉ lưu dạng hash SHA-256 + salt trong `users/{uid}` — client không
 * bao giờ đọc lại được, verify hoàn toàn ở server (requestOtp).
 */
export const setTransactionPin = onCall({ region: "asia-southeast1" }, async (request) => {
    if (!request.auth) {
        throw new HttpsError("unauthenticated", "Yêu cầu đăng nhập");
    }
    const pin = (request.data as SetTransactionPinPayload)?.pin?.trim() ?? "";
    if (!isValidTransactionPinFormat(pin)) {
        throw new HttpsError(
            "invalid-argument",
            "Mã PIN phải gồm 6 chữ số và không được trùng nhau (vd 111111)",
        );
    }
    await setUserTransactionPin(admin.firestore(), request.auth.uid, pin);
    return { success: true };
});
