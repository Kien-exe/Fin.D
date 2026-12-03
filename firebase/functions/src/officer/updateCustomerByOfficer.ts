import { HttpsError, onCall } from "firebase-functions/v2/https";
import * as admin from "firebase-admin";
import { FieldValue } from "firebase-admin/firestore";
import { requireBankOfficer } from "../middleware/verifyOfficer";

interface UpdateCustomerPayload {
    readonly customerUid: string;
    readonly fullName?: string;
    readonly phone?: string;
    readonly address?: string;
    readonly dateOfBirth?: string;
    readonly nationalId?: string;
    readonly ekycStatus?: "UNVERIFIED" | "PENDING" | "VERIFIED";
    readonly reason: string; // Lý do chỉnh sửa — bắt buộc cho audit trail
}

/**
 * Bank Officer cập nhật hồ sơ Customer trong Firestore Transaction,
 * ghi diff before/after vào audit_logs (append-only).
 * Chặn sửa role/uid; chỉ cho phép target là CUSTOMER.
 */
export const updateCustomerByOfficer = onCall({ region: "asia-southeast1" }, async (request) => {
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
            updatedAt: FieldValue.serverTimestamp(),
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
        if (payload.address != null && payload.address.trim() !== (currentData.address ?? "")) {
            diffBefore.address = currentData.address ?? "";
            diffAfter.address = payload.address.trim();
            updates.address = payload.address.trim();
        }
        if (payload.dateOfBirth && payload.dateOfBirth !== currentData.dateOfBirth) {
            if (!isValidDate(payload.dateOfBirth)) {
                throw new HttpsError("invalid-argument", "Ngày sinh phải theo định dạng yyyy-MM-dd.");
            }
            diffBefore.dateOfBirth = currentData.dateOfBirth ?? "";
            diffAfter.dateOfBirth = payload.dateOfBirth;
            updates.dateOfBirth = payload.dateOfBirth;
        }
        if (payload.nationalId && payload.nationalId !== currentData.nationalId) {
            if (!/^\d{12}$/.test(payload.nationalId)) {
                throw new HttpsError("invalid-argument", "Số CCCD phải gồm đúng 12 chữ số.");
            }
            diffBefore.nationalId = currentData.nationalId ?? "";
            diffAfter.nationalId = payload.nationalId;
            updates.nationalId = payload.nationalId;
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
            createdAt: FieldValue.serverTimestamp(),
        });
    });

    return { success: true };
});

function isValidDate(value: string): boolean {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) return false;
    const date = new Date(`${value}T00:00:00Z`);
    return !Number.isNaN(date.getTime()) && date.toISOString().slice(0, 10) === value;
}
