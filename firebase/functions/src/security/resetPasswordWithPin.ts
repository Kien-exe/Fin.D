import { HttpsError, onCall } from "firebase-functions/v2/https";
import * as admin from "firebase-admin";
import { assertTransactionPinForPasswordReset } from "./transactionPin";

interface ResetPasswordPayload {
    readonly email?: string;
    readonly pin?: string;
    readonly newPassword?: string;
}

/** Reset while logged out by email+transaction PIN; change while logged in uses the signed-in UID. */
export const resetPasswordWithPin = onCall({ region: "asia-southeast1" }, async (request) => {
    const payload = request.data as ResetPasswordPayload;
    const pin = payload?.pin?.trim() ?? "";
    const newPassword = payload?.newPassword ?? "";
    if (!/^\d{6}$/.test(pin) || newPassword.length < 8) {
        throw new HttpsError("invalid-argument", "PIN phải có 6 số và mật khẩu mới ít nhất 8 ký tự.");
    }

    const auth = admin.auth();
    const db = admin.firestore();
    let uid = request.auth?.uid;
    if (uid) {
        if (request.auth?.token.role !== "CUSTOMER") {
            throw new HttpsError("permission-denied", "Chức năng này chỉ dành cho khách hàng.");
        }
    } else {
        const email = payload?.email?.trim().toLowerCase();
        if (!email || !email.includes("@")) {
            throw new HttpsError("invalid-argument", "Email hoặc mã PIN không chính xác.");
        }
        try {
            uid = (await auth.getUserByEmail(email)).uid;
        } catch {
            throw new HttpsError("permission-denied", "Email hoặc mã PIN không chính xác.");
        }
    }

    if (!uid) {
        throw new HttpsError("permission-denied", "Email hoặc mã PIN không chính xác.");
    }

    const userSnap = await db.collection("users").doc(uid).get();
    if (!userSnap.exists || userSnap.data()?.role !== "CUSTOMER") {
        throw new HttpsError("permission-denied", "Email hoặc mã PIN không chính xác.");
    }
    await assertTransactionPinForPasswordReset(db, uid, pin);
    await auth.updateUser(uid, { password: newPassword });
    return { success: true };
});
