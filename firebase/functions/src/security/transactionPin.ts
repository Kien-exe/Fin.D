import { HttpsError } from "firebase-functions/v2/https";
import { FieldValue, Timestamp, type DocumentData, type Firestore } from "firebase-admin/firestore";
import { generateSalt, hashOtp } from "./otpService";

/**
 * Mã PIN giao dịch 6 số do khách hàng tự cài trong app (Profile → Mã PIN giao dịch).
 * Lưu SHA-256(pin:salt) trong `users/{uid}` — không bao giờ lưu plaintext.
 * Verify server-side trong `requestOtp` (chỉ flow chuyển tiền bật requireTransactionPin),
 * kết quả verify cache trong `pin_verifications/{uid}_{txSessionId}` (TTL 10 phút)
 * để resend OTP không phải nhập lại PIN.
 */
export const PIN_MAX_ATTEMPTS = 5;
export const PIN_LOCK_MS = 15 * 60_000;
export const PIN_VERIFY_TTL_MS = 10 * 60_000;

const PIN_FORMAT = /^\d{6}$/;
const PIN_ALL_SAME = /^(\d)\1{5}$/;

export function isValidTransactionPinFormat(pin: string): boolean {
    return PIN_FORMAT.test(pin) && !PIN_ALL_SAME.test(pin);
}

/** Cài/đổi PIN giao dịch — ghi hash + salt vào users/{uid} (merge). */
export async function setUserTransactionPin(
    db: Firestore,
    uid: string,
    pin: string,
): Promise<void> {
    const salt = generateSalt();
    await db.collection("users").doc(uid).set(
        {
            transactionPinHash: hashOtp(pin, salt),
            transactionPinSalt: salt,
            transactionPinSet: true,
            transactionPinAttempts: 0,
            transactionPinLockedUntil: null,
            updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true },
    );
}

/** PIN verification for password reset/change, with the same 5-attempt/15-minute lock. */
export async function assertTransactionPinForPasswordReset(
    db: Firestore,
    uid: string,
    pin: string,
): Promise<void> {
    const outcome = await db.runTransaction(async (tx) => {
        const userRef = db.collection("users").doc(uid);
        const snap = await tx.get(userRef);
        const userData = snap.data();
        if (!snap.exists || userData?.transactionPinSet !== true) return "PIN_NOT_SET";

        const currentLockUntil = lockedUntilMs(userData);
        if (Date.now() < currentLockUntil) return "LOCKED";

        const expectedHash = userData.transactionPinHash as string | undefined;
        const salt = userData.transactionPinSalt as string | undefined;
        const matched = expectedHash != null && salt != null && hashOtp(pin, salt) === expectedHash;
        if (!matched) {
            const attempts = ((userData.transactionPinAttempts as number | undefined) ?? 0) + 1;
            if (attempts >= PIN_MAX_ATTEMPTS) {
                tx.set(userRef, {
                    transactionPinAttempts: 0,
                    transactionPinLockedUntil: Timestamp.fromMillis(Date.now() + PIN_LOCK_MS),
                }, { merge: true });
                return "LOCKED";
            }
            tx.set(userRef, { transactionPinAttempts: attempts }, { merge: true });
            return "INVALID";
        }

        tx.set(userRef, {
            transactionPinAttempts: 0,
            transactionPinLockedUntil: null,
        }, { merge: true });
        return "VERIFIED";
    });

    if (outcome === "PIN_NOT_SET") {
        throw new HttpsError("failed-precondition", "Tài khoản chưa cài mã PIN giao dịch.");
    }
    if (outcome === "LOCKED") {
        throw new HttpsError("resource-exhausted", "PIN bị khóa tạm thời do nhập sai quá nhiều lần.");
    }
    if (outcome === "INVALID") {
        throw new HttpsError("permission-denied", "Mã PIN giao dịch không đúng.");
    }
}

function lockedUntilMs(userData: DocumentData | undefined): number {
    const value = userData?.transactionPinLockedUntil as Timestamp | null | undefined;
    return value?.toMillis?.() ?? 0;
}

/**
 * Bắt buộc xác thực PIN trước khi phát hành OTP cho phiên [txSessionId].
 * - Chưa cài PIN → failed-precondition (client mở màn cài đặt).
 * - Đã verify cho đúng txSessionId (collection pin_verifications) → bỏ qua
 *   (cho phép resend OTP trong cùng phiên mà không nhập lại PIN).
 * - Sai PIN → tăng transactionPinAttempts; đủ 5 lần → khóa 15 phút.
 */
export async function assertTransactionPin(
    db: Firestore,
    uid: string,
    txSessionId: string,
    pin: string | undefined,
    userData: DocumentData | undefined,
): Promise<void> {
    if (userData?.transactionPinSet !== true) {
        throw new HttpsError(
            "failed-precondition",
            "Bạn chưa cài đặt mã PIN giao dịch. Vào Hồ sơ → Mã PIN giao dịch để cài đặt.",
            { finDError: "TRANSACTION_PIN_NOT_SET" },
        );
    }
    if (Date.now() < lockedUntilMs(userData)) {
        throw new HttpsError(
            "resource-exhausted",
            "Mã PIN giao dịch tạm khóa do nhập sai quá nhiều lần. Vui lòng thử lại sau.",
            { finDError: "TRANSACTION_PIN_LOCKED" },
        );
    }

    const verifyRef = db.collection("pin_verifications").doc(`${uid}_${txSessionId}`);
    const verified = await verifyRef.get();
    if (verified.exists) return;

    if (!pin || !PIN_FORMAT.test(pin)) {
        throw new HttpsError("invalid-argument", "Nhập mã PIN giao dịch 6 số", {
            finDError: "INVALID_TRANSACTION_PIN",
        });
    }

    const expectedHash = userData.transactionPinHash as string | undefined;
    const salt = userData.transactionPinSalt as string | undefined;
    const matched = expectedHash != null && salt != null && hashOtp(pin, salt) === expectedHash;
    const userRef = db.collection("users").doc(uid);

    if (!matched) {
        const attempts = ((userData.transactionPinAttempts as number | undefined) ?? 0) + 1;
        if (attempts >= PIN_MAX_ATTEMPTS) {
            await userRef.set(
                {
                    transactionPinAttempts: 0,
                    transactionPinLockedUntil: Timestamp.fromMillis(Date.now() + PIN_LOCK_MS),
                },
                { merge: true },
            );
            throw new HttpsError(
                "resource-exhausted",
                "Sai mã PIN quá 5 lần. Mã PIN giao dịch tạm khóa 15 phút.",
                { finDError: "TRANSACTION_PIN_LOCKED" },
            );
        }
        await userRef.set({ transactionPinAttempts: FieldValue.increment(1) }, { merge: true });
        throw new HttpsError("permission-denied", "Mã PIN giao dịch không đúng", {
            finDError: "INVALID_TRANSACTION_PIN",
        });
    }

    await verifyRef.set({
        uid,
        txSessionId,
        verifiedAt: FieldValue.serverTimestamp(),
        expiresAt: Timestamp.fromMillis(Date.now() + PIN_VERIFY_TTL_MS),
    });
    if (((userData.transactionPinAttempts as number | undefined) ?? 0) > 0) {
        await userRef.set({ transactionPinAttempts: 0 }, { merge: true });
    }
}
