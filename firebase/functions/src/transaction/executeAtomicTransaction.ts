import { HttpsError, onCall } from "firebase-functions/v2/https";
import * as admin from "firebase-admin";
import { FieldValue } from "firebase-admin/firestore";
import { hashOtp, OTP_MAX_ATTEMPTS } from "../security/otpService";

interface AtomicTxPayload {
    readonly fromAccountId?: string;
    readonly toAccountNumber?: string;
    readonly amount?: number; // VND nguyên
    readonly type?: "DEPOSIT" | "WITHDRAW" | "INTERNAL_TRANSFER" | "EXTERNAL_TRANSFER";
    readonly note?: string;
    readonly otpCode?: string;
    readonly idempotencyKey?: string;
}

const MAX_TX_AMOUNT_VND = 500_000_000; // 500 triệu/giao dịch — giới hạn an toàn

/**
 * Giao dịch nguyên tử Deposit/Withdraw:
 *  1. Chống Double Spending bằng `idempotency_keys/{uid}_{key}`.
 *  2. Xác thực 2FA OTP (hash SHA-256+salt, TTL 60s, tối đa 5 lần sai, gắn txSessionId).
 *  3. Trong cùng Firestore Transaction: kiểm tra sở hữu + số dư, cập nhật balance,
 *     đánh dấu OTP used, ghi `transactions` schema mới + khóa idempotency.
 * INTERNAL_TRANSFER/EXTERNAL_TRANSFER → Sprint 4.
 */
export const executeAtomicTransaction = onCall({ region: "asia-southeast1" }, async (request) => {
    if (!request.auth) {
        throw new HttpsError("unauthenticated", "Vui lòng đăng nhập lại.");
    }

    const uid = request.auth.uid;
    const payload = request.data as AtomicTxPayload;
    const { fromAccountId, amount, type, note, otpCode, idempotencyKey } = payload;

    if (!fromAccountId || typeof amount !== "number" || !Number.isInteger(amount) || amount <= 0) {
        throw new HttpsError("invalid-argument", "Số tiền giao dịch phải là số nguyên dương.");
    }
    if (amount > MAX_TX_AMOUNT_VND) {
        throw new HttpsError("invalid-argument", "Vượt hạn mức giao dịch tối đa 500.000.000 ₫.");
    }
    if (!otpCode || !/^\d{6}$/.test(otpCode)) {
        throw new HttpsError("invalid-argument", "Mã OTP phải gồm 6 chữ số.");
    }
    if (!idempotencyKey || idempotencyKey.length < 8) {
        throw new HttpsError("invalid-argument", "Thiếu idempotencyKey chống trùng lặp.");
    }
    if (type !== "DEPOSIT" && type !== "WITHDRAW") {
        throw new HttpsError("unimplemented", "Loại giao dịch này được xử lý ở Sprint 4.");
    }

    const db = admin.firestore();
    const idemRef = db.collection("idempotency_keys").doc(`${uid}_${idempotencyKey}`);
    const otpRef = db.collection("otp_sessions").doc(uid);
    const accountRef = db.collection("accounts").doc(fromAccountId);

    // Pre-check OTP ngoài transaction — sai OTP vẫn ghi attempts + 1
    // (tránh Firestore rollback lượt đếm → brute-force vô hạn)
    const preOtpSnap = await otpRef.get();
    if (!preOtpSnap.exists) {
        throw new HttpsError(
            "failed-precondition",
            "Phiên OTP không tồn tại hoặc đã hết hạn.",
            { finDError: "INVALID_OR_EXPIRED_OTP" },
        );
    }
    const preOtp = preOtpSnap.data()!;
    if (preOtp.used || Date.now() > (preOtp.expiresAtMs as number) || preOtp.txSessionId !== idempotencyKey) {
        throw new HttpsError(
            "failed-precondition",
            "Mã OTP đã hết hạn hoặc không thuộc phiên giao dịch này.",
            { finDError: "INVALID_OR_EXPIRED_OTP" },
        );
    }
    if ((preOtp.attempts ?? 0) >= OTP_MAX_ATTEMPTS) {
        throw new HttpsError(
            "resource-exhausted",
            "Nhập sai OTP quá 5 lần. Phiên OTP đã bị khóa.",
            { finDError: "OTP_RATE_LIMITED" },
        );
    }
    if (hashOtp(otpCode, preOtp.salt as string) !== preOtp.otpHash) {
        await otpRef.update({ attempts: FieldValue.increment(1) });
        throw new HttpsError("permission-denied", "Mã OTP không chính xác.", {
            finDError: "INVALID_OR_EXPIRED_OTP",
        });
    }

    const txId = await db.runTransaction(async (tx) => {
        // 1. Chống Double Spending bằng Idempotency Key
        const idemSnap = await tx.get(idemRef);
        if (idemSnap.exists) {
            return idemSnap.data()!.txId as string;
        }

        // 2. Xác thực 2FA OTP (TTL, số lần sai, hash SHA-256, gắn đúng phiên giao dịch)
        const otpSnap = await tx.get(otpRef);
        if (!otpSnap.exists) {
            throw new HttpsError(
                "failed-precondition",
                "Phiên OTP không tồn tại hoặc đã hết hạn.",
                { finDError: "INVALID_OR_EXPIRED_OTP" },
            );
        }
        const otpData = otpSnap.data()!;
        if (otpData.used || Date.now() > (otpData.expiresAtMs as number)) {
            throw new HttpsError(
                "failed-precondition",
                "Mã OTP đã hết hạn. Vui lòng yêu cầu mã mới.",
                { finDError: "INVALID_OR_EXPIRED_OTP" },
            );
        }
        if ((otpData.attempts as number) >= OTP_MAX_ATTEMPTS) {
            throw new HttpsError(
                "resource-exhausted",
                "Nhập sai OTP quá 5 lần. Phiên OTP đã bị khóa.",
                { finDError: "OTP_RATE_LIMITED" },
            );
        }
        if (otpData.txSessionId !== idempotencyKey) {
            throw new HttpsError(
                "failed-precondition",
                "Mã OTP không thuộc phiên giao dịch này.",
                { finDError: "INVALID_OR_EXPIRED_OTP" },
            );
        }
        if (hashOtp(otpCode, otpData.salt as string) !== otpData.otpHash) {
            tx.update(otpRef, { attempts: FieldValue.increment(1) });
            throw new HttpsError("permission-denied", "Mã OTP không chính xác.", {
                finDError: "INVALID_OR_EXPIRED_OTP",
            });
        }

        // 3. Kiểm tra quyền sở hữu tài khoản, trạng thái & số dư nguyên tử
        const accSnap = await tx.get(accountRef);
        if (!accSnap.exists) {
            throw new HttpsError("not-found", "Không tìm thấy tài khoản.");
        }
        const accData = accSnap.data()!;
        if (accData.ownerId !== uid) {
            throw new HttpsError("permission-denied", "Bạn không sở hữu tài khoản này.");
        }
        if (accData.status !== "ACTIVE") {
            throw new HttpsError("failed-precondition", "Tài khoản không ở trạng thái hoạt động.");
        }

        const currentBalance = Number(accData.balance ?? 0);
        let newBalance = currentBalance;
        let direction: "CREDIT" | "DEBIT";
        let counterpartyName: string;

        if (type === "DEPOSIT") {
            newBalance = currentBalance + amount;
            direction = "CREDIT";
            counterpartyName = "Nạp tiền vào tài khoản";
        } else {
            if (currentBalance < amount) {
                throw new HttpsError("failed-precondition", "Số dư không đủ để thực hiện giao dịch.", {
                    finDError: "INSUFFICIENT_BALANCE",
                });
            }
            newBalance = currentBalance - amount;
            direction = "DEBIT";
            counterpartyName = "Rút tiền từ tài khoản";
        }

        // 4. Ghi nguyên tử: balance + OTP used + transaction + idempotency lock
        const now = FieldValue.serverTimestamp();
        const newTxRef = db.collection("transactions").doc();

        tx.update(accountRef, { balance: newBalance, updatedAt: now });
        tx.update(otpRef, { used: true, usedAt: now });
        tx.set(newTxRef, {
            id: newTxRef.id,
            ownerId: uid,
            accountId: fromAccountId,
            type,
            direction,
            amount,
            counterpartyName,
            note: (note ?? "").trim(),
            otpVerified: true,
            status: "COMPLETED",
            createdAt: now,
        });
        tx.set(idemRef, { txId: newTxRef.id, createdAt: now });

        return newTxRef.id;
    });

    return { txId };
});
