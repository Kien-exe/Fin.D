import { HttpsError, onCall } from "firebase-functions/v2/https";
import * as admin from "firebase-admin";
import { settlePaymentSession } from "./settlePaymentSession";

interface DevSimulatePayload {
    readonly sessionId?: string;
    readonly outcome?: "SUCCESS" | "FAILED";
}

/**
 * CHỈ dùng trên Emulator: giả lập callback của cổng thanh toán (vì Stripe/VNPay
 * thật không gọi được từ máy local). Production luôn reject.
 * Client demo gọi sau khi tạo session với checkoutRef `emulator://...`.
 */
export const devSimulatePaymentCallback = onCall<DevSimulatePayload>(
    { region: "asia-southeast1" },
    async (request) => {
        if (process.env.FUNCTIONS_EMULATOR !== "true") {
            throw new HttpsError("permission-denied", "Chỉ khả dụng trên Firebase Emulator.");
        }
        if (!request.auth) {
            throw new HttpsError("unauthenticated", "Vui lòng đăng nhập lại.");
        }

        const { sessionId, outcome } = request.data ?? {};
        if (!sessionId || (outcome !== "SUCCESS" && outcome !== "FAILED")) {
            throw new HttpsError("invalid-argument", "Payload không hợp lệ.");
        }

        const sessionRef = admin.firestore().collection("payment_sessions").doc(sessionId);
        const snap = await sessionRef.get();
        if (!snap.exists || snap.data()!.ownerId !== request.auth.uid) {
            throw new HttpsError("permission-denied", "Phiên thanh toán không hợp lệ.");
        }

        const settled = await settlePaymentSession(sessionId, outcome, { simulated: "emulator" });
        return { settled };
    },
);
