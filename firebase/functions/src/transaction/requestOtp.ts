import { HttpsError, onCall } from "firebase-functions/v2/https";
import * as admin from "firebase-admin";
import { FieldValue } from "firebase-admin/firestore";
import { buildOtpSession, OTP_TTL_MS } from "../security/otpService";
import { sendOtpEmail } from "../security/emailOtpSender";
import { assertTransactionPin } from "../security/transactionPin";
import type { DocumentData } from "firebase-admin/firestore";

interface RequestOtpPayload {
    readonly txSessionId?: string;
    // Flow chuyển tiền bắt buộc PIN giao dịch trước khi phát hành OTP
    readonly transactionPin?: string;
    readonly requireTransactionPin?: boolean;
}

/**
 * Phát hành OTP 6 số cho phiên giao dịch (txSessionId = idempotencyKey).
 * Lưu hash SHA-256 + salt vào `otp_sessions/{uid}` (TTL 60s, tối đa 5 lần sai).
 * Trên Emulator trả kèm `devOtpCode` để test không cần SMS thật.
 * TODO(Sprint sau): gửi OTP thật qua SMS/Zalo ZNS khi có nhà cung cấp.
 */
export const requestOtp = onCall({ region: "asia-southeast1" }, async (request) => {
    if (!request.auth) {
        throw new HttpsError("unauthenticated", "Yêu cầu đăng nhập");
    }
    const txSessionId = (request.data as RequestOtpPayload)?.txSessionId?.trim();
    if (!txSessionId || txSessionId.length < 8) {
        throw new HttpsError("invalid-argument", "Thiếu hoặc sai định dạng txSessionId");
    }

    const uid = request.auth.uid;
    const db = admin.firestore();
    const payload = request.data as RequestOtpPayload;

    // Step-up: flow chuyển tiền yêu cầu PIN giao dịch (đã cài trong Hồ sơ)
    // trước khi phát hành OTP. Kết quả verify cache theo txSessionId
    // (pin_verifications) nên resend OTP không cần nhập lại PIN.
    let userData: DocumentData | undefined;
    if (payload?.requireTransactionPin === true) {
        const userSnap = await db.collection("users").doc(uid).get();
        userData = userSnap.data();
        await assertTransactionPin(db, uid, txSessionId, payload.transactionPin, userData);
    }

    const otpRef = db.collection("otp_sessions").doc(uid);

    // Rate-limit đơn giản: không cho xin OTP mới nếu phiên trước còn hạn < 30s
    const existing = await otpRef.get();
    const existingData = existing.data();
    if (
        existing.exists &&
        existingData &&
        !existingData.used &&
        Date.now() < (existingData.expiresAtMs as number) - 30_000
    ) {
        throw new HttpsError(
            "resource-exhausted",
            "Vui lòng đợi hết phiên OTP hiện tại trước khi yêu cầu mã mới.",
            { finDError: "OTP_RATE_LIMITED" },
        );
    }

    const { code, data } = buildOtpSession(txSessionId);
    await otpRef.set({
        ...data,
        createdAt: FieldValue.serverTimestamp(),
    });

    // Gửi OTP qua Email — trên Emulator/thiếu SMTP chỉ log console (xem emailOtpSender).
    // Email lấy từ Auth token, fallback doc users/{uid}.
    try {
        let toEmail = (request.auth.token.email as string | undefined) ?? "";
        if (!toEmail) {
            if (userData == null) {
                const userSnap = await db.collection("users").doc(uid).get();
                userData = userSnap.data();
            }
            toEmail = (userData?.email as string | undefined) ?? "";
        }
        if (toEmail) {
            await sendOtpEmail({ toEmail, otpCode: code, txnId: txSessionId });
        }
    } catch (emailError) {
        // Lỗi gửi email không chặn phiên OTP — log để ops theo dõi, client vẫn nhận devOtpCode trên Emulator.
        console.error("[requestOtp] sendOtpEmail failed:", emailError);
    }

    const isEmulator = process.env.FUNCTIONS_EMULATOR === "true";
    return {
        otpExpiresAt: data.expiresAtMs,
        ttlMs: OTP_TTL_MS,
        // CHỈ trả mã thật khi chạy Emulator — production không bao giờ lộ OTP.
        ...(isEmulator ? { devOtpCode: code } : {}),
    };
});
