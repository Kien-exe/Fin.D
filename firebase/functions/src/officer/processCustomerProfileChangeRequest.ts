import { HttpsError, onCall } from "firebase-functions/v2/https";
import * as admin from "firebase-admin";
import { FieldValue } from "firebase-admin/firestore";
import { requireBankOfficer } from "../middleware/verifyOfficer";

interface ProcessRequestPayload {
    readonly requestId: string;
    readonly approve: boolean;
}

export const processCustomerProfileChangeRequest = onCall({ region: "asia-southeast1" }, async (request) => {
    const officerUid = requireBankOfficer(request);
    const payload = request.data as ProcessRequestPayload;
    if (!payload?.requestId || typeof payload.approve !== "boolean") {
        throw new HttpsError("invalid-argument", "Thiếu mã yêu cầu hoặc lựa chọn xử lý.");
    }

    const db = admin.firestore();
    const requestRef = db.collection("profile_change_requests").doc(payload.requestId);
    await db.runTransaction(async (tx) => {
        const requestSnap = await tx.get(requestRef);
        if (!requestSnap.exists) throw new HttpsError("not-found", "Không tìm thấy yêu cầu hồ sơ.");
        const requestData = requestSnap.data()!;
        if (requestData.status !== "PENDING") {
            throw new HttpsError("failed-precondition", "Yêu cầu này đã được xử lý.");
        }

        const customerUid = requestData.customerUid as string | undefined;
        if (!customerUid) throw new HttpsError("failed-precondition", "Yêu cầu thiếu mã khách hàng.");
        const userRef = db.collection("users").doc(customerUid);
        const userSnap = await tx.get(userRef);
        if (!userSnap.exists || userSnap.data()?.role !== "CUSTOMER") {
            throw new HttpsError("not-found", "Không tìm thấy khách hàng hợp lệ.");
        }

        const before: Record<string, unknown> = {};
        const after = (requestData.requestedChanges ?? {}) as Record<string, unknown>;
        const updates: Record<string, unknown> = { updatedAt: FieldValue.serverTimestamp() };
        if (payload.approve) {
            for (const field of ["fullName", "phone", "address", "dateOfBirth", "nationalId"] as const) {
                const requestedValue = after[field];
                if (typeof requestedValue !== "string") continue;
                before[field] = userSnap.get(field) ?? "";
                updates[field] = requestedValue;
            }
            tx.update(userRef, updates);
        }

        const status = payload.approve ? "APPROVED" : "REJECTED";
        tx.update(requestRef, {
            status,
            processedBy: officerUid,
            processedAt: FieldValue.serverTimestamp(),
        });
        tx.set(db.collection("audit_logs").doc(), {
            action: payload.approve ? "OFFICER_APPROVE_PROFILE_CHANGE" : "OFFICER_REJECT_PROFILE_CHANGE",
            actorUid: officerUid,
            actorRole: "BANK_OFFICER",
            targetUid: customerUid,
            reason: payload.approve ? "Duyệt yêu cầu cập nhật hồ sơ của khách hàng" : "Từ chối yêu cầu cập nhật hồ sơ",
            before: payload.approve ? before : {},
            after: payload.approve ? after : {},
            createdAt: FieldValue.serverTimestamp(),
        });
    });

    return { success: true, status: payload.approve ? "APPROVED" : "REJECTED" };
});
