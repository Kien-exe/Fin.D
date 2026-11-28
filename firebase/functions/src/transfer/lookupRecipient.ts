import { HttpsError, onCall } from "firebase-functions/v2/https";
import * as admin from "firebase-admin";
import { findAccountByNumber } from "./accountLookup";
import {
    INTERNAL_BANK_CODE,
    isSupportedExternalBank,
    mockInterbankHolderName,
} from "./interbankSimulator";

interface LookupRecipientPayload {
    readonly bankCode?: string;
    readonly accountNumber?: string;
}

interface LookupRecipientResult {
    readonly accountNumber: string;
    readonly accountName: string;
    readonly bankCode: string;
}

/**
 * Tra cứu tên chủ tài khoản.
 *  - FIND (nội bộ): đọc `accounts` → `users/{ownerId}.fullName`.
 *  - Liên ngân hàng: mô phỏng NAPAS — tên deterministic theo số TK.
 */
export const lookupRecipient = onCall<LookupRecipientPayload>(
    { region: "asia-southeast1" },
    async (request): Promise<LookupRecipientResult> => {
        if (!request.auth) {
            throw new HttpsError("unauthenticated", "Vui lòng đăng nhập lại.");
        }
        const bankCode = (request.data?.bankCode ?? "").trim().toUpperCase();
        const accountNumber = (request.data?.accountNumber ?? "").replace(/\s+/g, "");

        if (!bankCode || accountNumber.length < 6) {
            throw new HttpsError("invalid-argument", "Thiếu mã ngân hàng hoặc số tài khoản.");
        }

        if (bankCode === INTERNAL_BANK_CODE) {
            const db = admin.firestore();
            const accountSnap = await findAccountByNumber(db, accountNumber);
            if (!accountSnap) {
                throw new HttpsError("not-found", "Tài khoản Fin.D không tồn tại.");
            }
            const ownerSnap = await db
                .collection("users")
                .doc(accountSnap.data()!.ownerId as string)
                .get();
            const accountName = (ownerSnap.data()?.fullName as string | undefined) ?? "Khách hàng Fin.D";
            return { accountNumber: accountNumber.trim(), accountName, bankCode };
        }

        if (!isSupportedExternalBank(bankCode)) {
            throw new HttpsError("invalid-argument", "Ngân hàng đích không được hỗ trợ.");
        }
        if (accountNumber.replace(/\D/g, "").length < 8) {
            throw new HttpsError("invalid-argument", "Số tài khoản liên ngân hàng không hợp lệ.");
        }
        return {
            accountNumber: accountNumber.trim(),
            accountName: mockInterbankHolderName(accountNumber),
            bankCode,
        };
    },
);
