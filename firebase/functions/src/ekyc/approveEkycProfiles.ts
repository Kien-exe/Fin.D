import { HttpsError, onCall } from "firebase-functions/v2/https";
import * as admin from "firebase-admin";
import { FieldValue } from "firebase-admin/firestore";
import { requireBankOfficer } from "../middleware/verifyOfficer";

interface ApproveEkycPayload {
    readonly customerUids?: string[];
}

/**
 * Bank Officer duyệt hàng loạt hồ sơ eKYC đang PENDING → VERIFIED.
 * Cập nhật cả `ekyc_profiles/{uid}` lẫn `users/{uid}.ekycStatus` + audit_logs.
 */
export const approveEkycProfiles = onCall<ApproveEkycPayload>(
    { region: "asia-southeast1" },
    async (request) => {
        requireBankOfficer(request);

        const { customerUids } = request.data ?? {};
        if (!Array.isArray(customerUids) || customerUids.length === 0 || customerUids.length > 50) {
            throw new HttpsError("invalid-argument", "Danh sách khách hàng không hợp lệ.");
        }

        const db = admin.firestore();
        const now = FieldValue.serverTimestamp();
        const batch = db.batch();

        for (const uid of customerUids) {
            batch.set(
                db.collection("ekyc_profiles").doc(uid),
                { status: "VERIFIED", approvedBy: request.auth!.uid, approvedAt: now, updatedAt: now },
                { merge: true },
            );
            batch.update(db.collection("users").doc(uid), { ekycStatus: "VERIFIED", updatedAt: now });
            batch.set(db.collection("audit_logs").doc(), {
                action: "EKYC_APPROVED_BY_OFFICER",
                actorUid: request.auth!.uid,
                targetUid: uid,
                createdAt: now,
            });
        }
        await batch.commit();

        return { approvedCount: customerUids.length };
    },
);
