import { HttpsError, onCall } from "firebase-functions/v2/https";
import * as admin from "firebase-admin";
import { FieldValue } from "firebase-admin/firestore";

interface UpdateRatePayload {
    readonly accountId?: string; // Cập nhật cho 1 tài khoản SAVING cụ thể
    readonly rateId?: string; // Hoặc cập nhật bảng interest_rates/{rateId}
    readonly newRatePercent?: number;
}

/**
 * Bank Officer cập nhật lãi suất:
 *  - `accountId`: đổi `interestRatePercent` của tài khoản SAVING + audit_logs.
 *  - `rateId`: cập nhật bảng niêm yết `interest_rates/{rateId}`.
 * Mọi thay đổi đều ghi `audit_logs` (append-only, rules chặn client ghi).
 */
export const updateInterestRate = onCall({ region: "asia-southeast1" }, async (request) => {
    if (!request.auth || request.auth.token.role !== "BANK_OFFICER") {
        throw new HttpsError("permission-denied", "Chỉ Bank Officer được phép thay đổi lãi suất.");
    }

    const { accountId, rateId, newRatePercent } = request.data as UpdateRatePayload;
    if (typeof newRatePercent !== "number" || newRatePercent < 0 || newRatePercent > 25) {
        throw new HttpsError("invalid-argument", "Lãi suất phải nằm trong khoảng 0% - 25%/năm.");
    }
    if (!accountId && !rateId) {
        throw new HttpsError("invalid-argument", "Thiếu accountId hoặc rateId");
    }

    const db = admin.firestore();
    const now = FieldValue.serverTimestamp();
    const officerUid = request.auth.uid;

    await db.runTransaction(async (tx) => {
        if (accountId) {
            const accRef = db.collection("accounts").doc(accountId);
            const snap = await tx.get(accRef);
            if (!snap.exists || snap.data()!.type !== "SAVING") {
                throw new HttpsError("failed-precondition", "Tài khoản không tồn tại hoặc không phải SAVING.");
            }
            const oldRate = (snap.data()!.interestRatePercent as number | undefined) ?? 0;
            tx.update(accRef, { interestRatePercent: newRatePercent, updatedAt: now });
            tx.set(db.collection("audit_logs").doc(), {
                action: "OFFICER_UPDATE_SAVING_RATE",
                actorUid: officerUid,
                actorRole: "BANK_OFFICER",
                targetAccountId: accountId,
                before: { interestRatePercent: oldRate },
                after: { interestRatePercent: newRatePercent },
                createdAt: now,
            });
        }

        if (rateId) {
            const rateRef = db.collection("interest_rates").doc(rateId);
            const rateSnap = await tx.get(rateRef);
            if (!rateSnap.exists) {
                throw new HttpsError("not-found", "Không tìm thấy interest_rates/{rateId}");
            }
            tx.set(
                rateRef,
                { ratePercent: newRatePercent, updatedByOfficerId: officerUid, updatedAt: now },
                { merge: true },
            );
            tx.set(db.collection("audit_logs").doc(), {
                action: "OFFICER_UPDATE_INTEREST_RATE_TABLE",
                actorUid: officerUid,
                actorRole: "BANK_OFFICER",
                targetRateId: rateId,
                before: { ratePercent: rateSnap.data()!.ratePercent ?? null },
                after: { ratePercent: newRatePercent },
                createdAt: now,
            });
        }
    });

    return { success: true };
});
