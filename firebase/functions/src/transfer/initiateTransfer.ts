import { HttpsError, onCall } from "firebase-functions/v2/https";
import * as admin from "firebase-admin";
import { Timestamp, FieldValue } from "firebase-admin/firestore";
import { findAccountByNumber } from "./accountLookup";
import { INTERNAL_BANK_CODE, resolveInterbankFee } from "./interbankSimulator";

const DAILY_LIMIT_VND = 100_000_000;
const HIGH_VALUE_EKYC_THRESHOLD_VND = 20_000_000;
const INTENT_TTL_MS = 5 * 60 * 1000; // phiên chờ OTP hết hạn sau 5 phút

interface InitiateTransferPayload {
    readonly fromAccountId?: string;
    readonly toAccountNumber?: string;
    readonly bankCode?: string; // "FIND" nội bộ, hoặc "VCB", "BIDV"... liên NH
    readonly amount?: number;
    readonly note?: string;
    // Bắt buộc khi amount >= 20tr: token từ verifyHighValueFace (TTL 3 phút, dùng 1 lần)
    readonly faceVerifyToken?: string;
}

interface InitiateTransferResult {
    readonly txnId: string;
    readonly recipientName: string;
    readonly bankShortName: string;
    readonly feeVnd: number;
    readonly totalDebit: number;
}

/**
 * Bước 1 của pipeline chuyển tiền: validate toàn diện (số dư gồm phí, hạn mức
 * ngày 100tr, eKYC cho GD ≥ 20tr, TK đích tồn tại, cấm tự chuyển) rồi tạo
 * `transfer_intents/{txnId}` trạng thái PENDING_OTP (TTL 5 phút).
 */
export const initiateTransfer = onCall<InitiateTransferPayload>(
    { region: "asia-southeast1" },
    async (request): Promise<InitiateTransferResult> => {
        if (!request.auth) {
            throw new HttpsError("unauthenticated", "Vui lòng đăng nhập lại.");
        }

        const uid = request.auth.uid;
        const { fromAccountId, toAccountNumber, bankCode, amount, note, faceVerifyToken } = request.data ?? {};
        const cleanToAcc = (toAccountNumber ?? "").replace(/\s+/g, "");
        const normalizedBankCode = (bankCode ?? "").trim().toUpperCase();
        const isInternal = normalizedBankCode === INTERNAL_BANK_CODE;

        if (!fromAccountId || !cleanToAcc) {
            throw new HttpsError("invalid-argument", "Thiếu tài khoản nguồn hoặc tài khoản đích.");
        }
        if (!Number.isInteger(amount) || (amount as number) < 10_000) {
            throw new HttpsError("invalid-argument", "Số tiền chuyển tối thiểu là 10.000 ₫.");
        }

        const db = admin.firestore();

        // 1. eKYC bắt buộc cho giao dịch giá trị cao (>= 20 triệu)
        const userSnap = await db.collection("users").doc(uid).get();
        if (!userSnap.exists) {
            throw new HttpsError("not-found", "Không tìm thấy hồ sơ người dùng.");
        }
        if ((amount as number) >= HIGH_VALUE_EKYC_THRESHOLD_VND && userSnap.data()!.ekycStatus !== "VERIFIED") {
            throw new HttpsError("failed-precondition", "Giao dịch từ 20.000.000 ₫ yêu cầu xác thực eKYC.", {
                finDError: "EKYC_REQUIRED",
            });
        }

        // 1b. GD giá trị cao: bắt buộc faceVerifyToken hợp lệ (verifyHighValueFace,
        // TTL 3 phút, dùng đúng 1 lần — đánh dấu used ngay để chống replay).
        if ((amount as number) >= HIGH_VALUE_EKYC_THRESHOLD_VND) {
            if (!faceVerifyToken) {
                throw new HttpsError(
                    "failed-precondition",
                    "Giao dịch từ 20.000.000 ₫ yêu cầu xác thực khuôn mặt.",
                    { finDError: "FACE_VERIFY_REQUIRED" },
                );
            }
            const faceSessionRef = db.collection("face_verify_sessions").doc(faceVerifyToken);
            await db.runTransaction(async (tx) => {
                const snap = await tx.get(faceSessionRef);
                const data = snap.exists ? snap.data()! : null;
                if (
                    !data ||
                    data.uid !== uid ||
                    data.used === true ||
                    Date.now() > Number(data.expiresAtMs ?? 0)
                ) {
                    throw new HttpsError(
                        "failed-precondition",
                        "Phiên xác thực khuôn mặt đã hết hạn hoặc không hợp lệ. Vui lòng quét lại.",
                        { finDError: "FACE_VERIFY_REQUIRED" },
                    );
                }
                tx.update(faceSessionRef, {
                    used: true,
                    usedAt: FieldValue.serverTimestamp(),
                });
            });
        }

        // 2. Tài khoản nguồn & cấm chuyển cho chính mình
        const fromAccSnap = await db.collection("accounts").doc(fromAccountId).get();
        if (!fromAccSnap.exists || fromAccSnap.data()!.ownerId !== uid) {
            throw new HttpsError("permission-denied", "Tài khoản nguồn không hợp lệ.");
        }
        const fromAccData = fromAccSnap.data()!;
        if (fromAccData.status !== "ACTIVE") {
            throw new HttpsError("failed-precondition", "Tài khoản nguồn không ở trạng thái hoạt động.");
        }

        // 3. Tài khoản đích & phí liên ngân hàng
        let toAccountId: string | null = null;
        let recipientName = "";
        let bankShortName = "Fin.D";
        let feeVnd = 0;

        if (isInternal) {
            const targetSnap = await findAccountByNumber(db, cleanToAcc);
            if (!targetSnap) {
                throw new HttpsError("not-found", "Tài khoản đích Fin.D không tồn tại.", {
                    finDError: "RECIPIENT_NOT_FOUND",
                });
            }
            toAccountId = targetSnap.id;
            // Cấm tự chuyển: so cả doc id lẫn số TK đã chuẩn hóa (digits)
            const srcDigits = String(fromAccData.accountNumber ?? "").replace(/\D/g, "");
            const dstDigits = String(targetSnap.data().accountNumber ?? "").replace(/\D/g, "");
            if (targetSnap.id === fromAccountId || (srcDigits !== "" && srcDigits === dstDigits)) {
                throw new HttpsError("invalid-argument", "Không thể chuyển tiền tới chính tài khoản nguồn.");
            }
            const targetUser = await db.collection("users").doc(targetSnap.data().ownerId as string).get();
            recipientName = (targetUser.data()?.fullName as string | undefined) ?? "Khách hàng Fin.D";
        } else {
            const feeInfo = resolveInterbankFee(normalizedBankCode, amount as number);
            if (!feeInfo) {
                throw new HttpsError("invalid-argument", "Ngân hàng đích không được hỗ trợ.");
            }
            if (cleanToAcc.replace(/\D/g, "").length < 8 || cleanToAcc.replace(/\D/g, "").length > 19) {
                throw new HttpsError("invalid-argument", "Số tài khoản liên ngân hàng không hợp lệ.");
            }
            feeVnd = feeInfo.feeVnd;
            bankShortName = feeInfo.bankShortName;
            recipientName = `NGUYEN VAN ${cleanToAcc.replace(/\D/g, "").slice(-4)}`;
        }

        // 4. Số dư phải đủ cho cả phí
        const totalDebit = (amount as number) + feeVnd;
        if (Number(fromAccData.balance ?? 0) < totalDebit) {
            throw new HttpsError("failed-precondition", "Số dư không đủ (đã bao gồm phí giao dịch).", {
                finDError: "INSUFFICIENT_BALANCE",
            });
        }

        // 5. Hạn mức chuyển tiền trong ngày (100.000.000 ₫/ngày)
        const startOfDay = new Date();
        startOfDay.setHours(0, 0, 0, 0);
        const todayTxSnap = await db
            .collection("transactions")
            .where("ownerId", "==", uid)
            .where("direction", "==", "DEBIT")
            .where("createdAt", ">=", Timestamp.fromDate(startOfDay))
            .get();
        const spentToday = todayTxSnap.docs.reduce((sum, doc) => sum + Number(doc.data().amount ?? 0), 0);
        if (spentToday + (amount as number) > DAILY_LIMIT_VND) {
            throw new HttpsError("failed-precondition", "Vượt hạn mức chuyển tiền 100.000.000 ₫/ngày.", {
                finDError: "DAILY_LIMIT_EXCEEDED",
            });
        }

        // 6. Lưu transfer_intent chờ xác thực OTP
        const intentRef = db.collection("transfer_intents").doc();
        await intentRef.set({
            txnId: intentRef.id,
            ownerId: uid,
            fromAccountId,
            toAccountId,
            toAccountNumber: cleanToAcc,
            bankCode: normalizedBankCode,
            bankShortName,
            recipientName,
            type: isInternal ? "INTERNAL_TRANSFER" : "EXTERNAL_TRANSFER",
            amount,
            feeVnd,
            totalDebit,
            note: (note ?? "").trim(),
            status: "PENDING_OTP",
            expiresAtMs: Date.now() + INTENT_TTL_MS,
            createdAt: FieldValue.serverTimestamp(),
        });

        return { txnId: intentRef.id, recipientName, bankShortName, feeVnd, totalDebit };
    },
);
