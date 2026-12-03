import { HttpsError, onCall } from "firebase-functions/v2/https";
import * as admin from "firebase-admin";
import { FieldValue } from "firebase-admin/firestore";
import { hashOtp, OTP_MAX_ATTEMPTS } from "../security/otpService";
import { simulateInterbankSettlement } from "./interbankSimulator";

interface ConfirmTransferPayload {
    readonly txnId?: string;
    readonly otpCode?: string;
    readonly idempotencyKey?: string;
}

/**
 * Bước 3 của pipeline chuyển tiền: verify OTP (hash SHA-256 + salt, TTL 60s,
 * tối đa 5 lần sai, gắn chặt txnId) + idempotencyKey + Firestore Transaction
 * nguyên tử (trừ nguồn, cộng đích nếu nội bộ / mô phỏng interbank), lưu
 * `recent_recipients` cho user.
 */
export const confirmTransfer = onCall<ConfirmTransferPayload>(
    { region: "asia-southeast1" },
    async (request) => {
        if (!request.auth) {
            throw new HttpsError("unauthenticated", "Vui lòng đăng nhập lại.");
        }

        const uid = request.auth.uid;
        const { txnId, otpCode, idempotencyKey } = request.data ?? {};

        if (!txnId || !/^\d{6}$/.test(otpCode ?? "") || !idempotencyKey || idempotencyKey.length < 8) {
            throw new HttpsError("invalid-argument", "Thiếu hoặc sai thông tin xác thực giao dịch.");
        }

        const db = admin.firestore();
        const idemRef = db.collection("idempotency_keys").doc(`${uid}_${idempotencyKey}`);
        const intentRef = db.collection("transfer_intents").doc(txnId);
        const otpRef = db.collection("otp_sessions").doc(uid);

        // Đọc intent trước (ngoài transaction) để pre-check settlement liên ngân hàng.
        // simulateInterbankSettlement là deterministic theo số TK — kiểm tra sớm để
        // có thể đánh dấu intent FAILED rồi mới báo lỗi (throw trong tx sẽ rollback
        // cả update status).
        const intentPreSnap = await intentRef.get();
        if (!intentPreSnap.exists) {
            throw new HttpsError("not-found", "Phiên chuyển tiền không tồn tại.");
        }
        const intentPre = intentPreSnap.data()!;
        if (intentPre.ownerId !== uid) {
            throw new HttpsError("permission-denied", "Không có quyền xác nhận giao dịch này.");
        }
        if (intentPre.type === "EXTERNAL_TRANSFER" &&
            simulateInterbankSettlement(String(intentPre.toAccountNumber)) === "FAILED") {
            await intentRef.update({
                status: "FAILED",
                updatedAt: FieldValue.serverTimestamp(),
            });
            throw new HttpsError("aborted", "Ngân hàng đối tác từ chối giao dịch. Số dư chưa bị trừ.", {
                finDError: "TRANSFER_FAILED",
            });
        }

        // Pre-check OTP ngoài transaction — sai OTP vẫn ghi attempts + 1
        // (tránh Firestore rollback lượt đếm → brute-force vô hạn)
        const preOtpSnap = await otpRef.get();
        if (!preOtpSnap.exists) {
            throw new HttpsError("failed-precondition", "Chưa yêu cầu mã OTP.", {
                finDError: "INVALID_OR_EXPIRED_OTP",
            });
        }
        const preOtp = preOtpSnap.data()!;
        if (preOtp.used || Date.now() > (preOtp.expiresAtMs as number) || preOtp.txSessionId !== txnId) {
            throw new HttpsError("failed-precondition", "Mã OTP đã hết hạn hoặc không khớp giao dịch.", {
                finDError: "INVALID_OR_EXPIRED_OTP",
            });
        }
        if ((preOtp.attempts ?? 0) >= OTP_MAX_ATTEMPTS) {
            throw new HttpsError("resource-exhausted", "Nhập sai OTP quá 5 lần. Phiên OTP đã bị khóa.", {
                finDError: "OTP_RATE_LIMITED",
            });
        }
        if (hashOtp(otpCode as string, preOtp.salt as string) !== preOtp.otpHash) {
            await otpRef.update({ attempts: FieldValue.increment(1) });
            throw new HttpsError("permission-denied", "Mã OTP không chính xác.", {
                finDError: "INVALID_OR_EXPIRED_OTP",
            });
        }

        const completedTxId = await db.runTransaction(async (tx) => {
            // 1. Chống double-submit bằng idempotencyKey
            const idemSnap = await tx.get(idemRef);
            if (idemSnap.exists) {
                return idemSnap.data()!.txId as string;
            }

            // 2. Phiên chuyển tiền còn hiệu lực
            const intentSnap = await tx.get(intentRef);
            if (!intentSnap.exists) {
                throw new HttpsError("not-found", "Phiên chuyển tiền không tồn tại.");
            }
            const intent = intentSnap.data()!;
            if (intent.ownerId !== uid) {
                throw new HttpsError("permission-denied", "Không có quyền xác nhận giao dịch này.");
            }
            if (intent.status !== "PENDING_OTP" || Date.now() > (intent.expiresAtMs as number)) {
                throw new HttpsError("failed-precondition", "Phiên chuyển tiền đã hết hạn hoặc đã xử lý.", {
                    finDError: "INVALID_OR_EXPIRED_OTP",
                });
            }

            // 3. Xác thực OTP (hash SHA-256 + TTL + giới hạn 5 lần + gắn chặt txnId)
            const otpSnap = await tx.get(otpRef);
            if (!otpSnap.exists) {
                throw new HttpsError("failed-precondition", "Chưa yêu cầu mã OTP.", {
                    finDError: "INVALID_OR_EXPIRED_OTP",
                });
            }
            const otpData = otpSnap.data()!;
            if (otpData.used || Date.now() > (otpData.expiresAtMs as number) || otpData.txSessionId !== txnId) {
                throw new HttpsError("failed-precondition", "Mã OTP đã hết hạn hoặc không khớp giao dịch.", {
                    finDError: "INVALID_OR_EXPIRED_OTP",
                });
            }
            if ((otpData.attempts ?? 0) >= OTP_MAX_ATTEMPTS) {
                throw new HttpsError("resource-exhausted", "Nhập sai OTP quá 5 lần. Phiên OTP đã bị khóa.", {
                    finDError: "OTP_RATE_LIMITED",
                });
            }
            if (hashOtp(otpCode as string, otpData.salt as string) !== otpData.otpHash) {
                tx.update(otpRef, { attempts: FieldValue.increment(1) });
                throw new HttpsError("permission-denied", "Mã OTP không chính xác.", {
                    finDError: "INVALID_OR_EXPIRED_OTP",
                });
            }

            // 4. Đọc lại số dư trong cùng Transaction (chống race condition)
            const fromAccRef = db.collection("accounts").doc(intent.fromAccountId as string);
            const fromAccSnap = await tx.get(fromAccRef);
            if (!fromAccSnap.exists) {
                throw new HttpsError("not-found", "Tài khoản nguồn không tồn tại.");
            }
            const fromAccData = fromAccSnap.data()!;
            if (fromAccData.status !== "ACTIVE") {
                throw new HttpsError("failed-precondition", "Tài khoản nguồn không ở trạng thái hoạt động.");
            }
            const currentFromBalance = Number(fromAccData.balance ?? 0);
            if (currentFromBalance < Number(intent.totalDebit)) {
                throw new HttpsError("failed-precondition", "Số dư không đủ tại thời điểm xác nhận.", {
                    finDError: "INSUFFICIENT_BALANCE",
                });
            }

            const now = FieldValue.serverTimestamp();
            const debitTxRef = db.collection("transactions").doc();

            if (intent.type === "INTERNAL_TRANSFER") {
                const toAccRef = db.collection("accounts").doc(intent.toAccountId as string);
                const toAccSnap = await tx.get(toAccRef);
                if (!toAccSnap.exists) {
                    throw new HttpsError("not-found", "Tài khoản đích không còn tồn tại.");
                }
                const currentToBalance = Number(toAccSnap.data()!.balance ?? 0);

                // Trừ nguồn (amount + phí) + cộng đích (amount) nguyên tử
                tx.update(fromAccRef, {
                    balance: currentFromBalance - Number(intent.totalDebit),
                    updatedAt: now,
                });
                tx.update(toAccRef, {
                    balance: currentToBalance + Number(intent.amount),
                    updatedAt: now,
                });

                // Dòng CREDIT cho người nhận
                const creditTxRef = db.collection("transactions").doc();
                tx.set(creditTxRef, {
                    id: creditTxRef.id,
                    ownerId: toAccSnap.data()!.ownerId,
                    accountId: intent.toAccountId,
                    type: "INTERNAL_TRANSFER",
                    direction: "CREDIT",
                    amount: intent.amount,
                    counterpartyName: fromAccData.accountNumber,
                    note: intent.note,
                    otpVerified: true,
                    status: "COMPLETED",
                    createdAt: now,
                });
            } else {
                // EXTERNAL_TRANSFER: settlement đã pre-check SETTLED → chỉ trừ nguồn
                tx.update(fromAccRef, {
                    balance: currentFromBalance - Number(intent.totalDebit),
                    updatedAt: now,
                });
            }

            // 5. Dòng DEBIT cho người gửi + OTP used + intent COMPLETED + recent_recipients + idempotency
            tx.set(debitTxRef, {
                id: debitTxRef.id,
                ownerId: uid,
                accountId: intent.fromAccountId,
                type: intent.type,
                direction: "DEBIT",
                amount: intent.amount,
                feeVnd: intent.feeVnd,
                counterpartyName: intent.recipientName,
                note: intent.note,
                otpVerified: true,
                status: "COMPLETED",
                createdAt: now,
            });

            const recentRef = db
                .collection("users")
                .doc(uid)
                .collection("recent_recipients")
                .doc(`${intent.bankCode}_${String(intent.toAccountNumber).replace(/\D/g, "")}`);
            tx.set(
                recentRef,
                {
                    accountNumber: intent.toAccountNumber,
                    accountName: intent.recipientName,
                    bankCode: intent.bankCode,
                    bankShortName: intent.bankShortName,
                    isInternal: intent.type === "INTERNAL_TRANSFER",
                    lastUsedAt: now,
                },
                { merge: true },
            );

            tx.update(otpRef, { used: true, usedAt: now });
            tx.update(intentRef, {
                status: "COMPLETED",
                txId: debitTxRef.id,
                updatedAt: now,
            });
            tx.set(idemRef, { txId: debitTxRef.id, createdAt: now });

            return debitTxRef.id;
        });

        return { txId: completedTxId };
    },
);
