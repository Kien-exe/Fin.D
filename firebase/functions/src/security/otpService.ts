import * as crypto from "crypto";

/**
 * OTP service: sinh mã 6 số, lưu SHA-256(salt + ":" + otp) — không bao giờ
 * lưu plaintext. Phiên OTP gắn với txSessionId (= idempotencyKey của giao dịch).
 */

export const OTP_TTL_MS = 60_000; // 60 giây
export const OTP_MAX_ATTEMPTS = 5;

export interface OtpSessionData {
    readonly otpHash: string;
    readonly salt: string;
    readonly expiresAtMs: number;
    readonly attempts: number;
    readonly used: boolean;
    readonly txSessionId: string;
}

export function generateOtpCode(): string {
    // randomInt trong [0, 1_000_000) → pad 6 chữ số
    return crypto.randomInt(0, 1_000_000).toString().padStart(6, "0");
}

export function generateSalt(): string {
    return crypto.randomBytes(16).toString("hex");
}

export function hashOtp(otpCode: string, salt: string): string {
    return crypto.createHash("sha256").update(`${otpCode}:${salt}`).digest("hex");
}

/** Tạo payload session mới cho collection `otp_sessions/{uid}` (caller tự thêm createdAt). */
export function buildOtpSession(txSessionId: string): { code: string; data: OtpSessionData } {
    const code = generateOtpCode();
    const salt = generateSalt();
    return {
        code,
        data: {
            otpHash: hashOtp(code, salt),
            salt,
            expiresAtMs: Date.now() + OTP_TTL_MS,
            attempts: 0,
            used: false,
            txSessionId,
        },
    };
}
