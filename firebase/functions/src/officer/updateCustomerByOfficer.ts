import { HttpsError, onCall } from "firebase-functions/v2/https";
import * as admin from "firebase-admin";
import { requireBankOfficer } from "../middleware/verifyOfficer";

interface UpdateCustomerPayload {
    readonly customerUid: string;
    readonly fullName?: string;
    readonly phone?: string;
    readonly ekycStatus?: "UNVERIFIED" | "PENDING" | "VERIFIED";
    readonly reason: string; // Lý do chỉnh sửa — bắt buộc cho audit trail
}

/**
 * Bank Officer cập nhật hồ sơ Customer trong Firestore Transaction,
 * ghi diff before/after vào audit_logs (append-only).
 * Chặn sửa role/uid; chỉ cho phép target là CUSTOMER.
 */
export const updateCustomerByOfficer = onCall(async (request) => {
    const officerUid = requireBankOfficer(request);
    const payload = request.data as UpdateCustomerPayload;

    if (!payload?.customerUid || !payload.reason?.trim()) {
        throw new HttpsError("invalid-argument", "Thiếu mã khách hàng hoặc lý do chỉnh sửa.");
    }

    const db = admin.firestore();
    const userRef = db.collection("users").doc(payload.customerUid);

    await db.runTransaction(async (tx) => {
        const snap = await tx.get(userRef);
        if (!snap.exists) {
            throw new HttpsError("not-found", "Không tìm thấy hồ sơ khách hàng.");
        }

        const currentData = snap.data()!;
        if (currentData.role !== "CUSTOMER") {
            throw new HttpsError("permission-denied", "Không được phép chỉnh sửa tài khoản quản trị khác.");
        }

        const updates: Record<string, unknown> = {
            updatedAt: admin.firestore.FieldValue.serverTimestamp(),
        };
        const diffBefore: Record<string, unknown> = {};
        const diffAfter: Record<string, unknown> = {};

        if (payload.fullName && payload.fullName.trim() !== currentData.fullName) {
            diffBefore.fullName = currentData.fullName;
            diffAfter.fullName = payload.fullName.trim();
            updates.fullName = payload.fullName.trim();
        }
        if (payload.phone && payload.phone.trim() !== currentData.phone) {
            diffBefore.phone = currentData.phone;
            diffAfter.phone = payload.phone.trim();
            updates.phone = payload.phone.trim();
        }
        if (payload.ekycStatus && payload.ekycStatus !== currentData.ekycStatus) {
            diffBefore.ekycStatus = currentData.ekycStatus;
            diffAfter.ekycStatus = payload.ekycStatus;
            updates.ekycStatus = payload.ekycStatus;
        }

        if (Object.keys(diffAfter).length === 0) {
            return; // Không có trường nào thay đổi
        }

        tx.update(userRef, updates);

        const auditRef = db.collection("audit_logs").doc();
        tx.set(auditRef, {
            action: "OFFICER_UPDATE_CUSTOMER",
            actorUid: officerUid,
            actorRole: "BANK_OFFICER",
            targetUid: payload.customerUid,
            reason: payload.reason.trim(),
            before: diffBefore,
            after: diffAfter,
            createdAt: admin.firestore.FieldValue.serverTimestamp(),
        });
    });

    return { success: true };
});
