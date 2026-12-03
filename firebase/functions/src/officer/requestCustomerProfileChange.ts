import { HttpsError, onCall } from "firebase-functions/v2/https";
import * as admin from "firebase-admin";
import { FieldValue } from "firebase-admin/firestore";

interface ProfileChangePayload {
    readonly fullName?: string;
    readonly phone?: string;
    readonly address?: string;
    readonly dateOfBirth?: string;
    readonly nationalId?: string;
}

const ALLOWED_FIELDS = ["fullName", "phone", "address", "dateOfBirth", "nationalId"] as const;

export const requestCustomerProfileChange = onCall({ region: "asia-southeast1" }, async (request) => {
    if (!request.auth || request.auth.token.role !== "CUSTOMER") {
        throw new HttpsError("permission-denied", "Chỉ khách hàng đã đăng nhập mới được gửi yêu cầu.");
    }

    const payload = request.data as ProfileChangePayload;
    const db = admin.firestore();
    const userRef = db.collection("users").doc(request.auth.uid);
    const userSnap = await userRef.get();
    if (!userSnap.exists || userSnap.data()?.role !== "CUSTOMER") {
        throw new HttpsError("permission-denied", "Không tìm thấy hồ sơ khách hàng hợp lệ.");
    }

    const current = userSnap.data()!;
    const requestedChanges: Record<string, string> = {};
    for (const field of ALLOWED_FIELDS) {
        const value = payload?.[field];
        if (value !== undefined && typeof value !== "string") {
            throw new HttpsError("invalid-argument", "Dữ liệu yêu cầu không hợp lệ.");
        }
        const cleanValue = value?.trim();
        if (cleanValue && cleanValue !== (current[field] ?? "")) requestedChanges[field] = cleanValue;
    }

    if (Object.keys(requestedChanges).length === 0) {
        throw new HttpsError("invalid-argument", "Không có thay đổi mới để gửi.");
    }
    if (requestedChanges.fullName && requestedChanges.fullName.length < 2) {
        throw new HttpsError("invalid-argument", "Họ tên phải có ít nhất 2 ký tự.");
    }
    if (requestedChanges.phone && !/^(0|\+84)[0-9]{9}$/.test(requestedChanges.phone)) {
        throw new HttpsError("invalid-argument", "Số điện thoại Việt Nam không hợp lệ.");
    }
    if (requestedChanges.dateOfBirth && !isValidDate(requestedChanges.dateOfBirth)) {
        throw new HttpsError("invalid-argument", "Ngày sinh phải hợp lệ theo định dạng yyyy-MM-dd.");
    }
    if (requestedChanges.nationalId && !/^\d{12}$/.test(requestedChanges.nationalId)) {
        throw new HttpsError("invalid-argument", "Số CCCD phải gồm đúng 12 chữ số.");
    }
    if (requestedChanges.address && requestedChanges.address.length > 300) {
        throw new HttpsError("invalid-argument", "Địa chỉ quá dài.");
    }

    const existingRequest = await db.collection("profile_change_requests")
        .where("customerUid", "==", request.auth.uid)
        .limit(1)
        .get();
    if (existingRequest.docs.some((doc) => doc.data().status === "PENDING")) {
        throw new HttpsError("failed-precondition", "Bạn đang có yêu cầu chờ xử lý.");
    }

    const requestRef = db.collection("profile_change_requests").doc();
    await requestRef.set({
        customerUid: request.auth.uid,
        customerName: current.fullName ?? "",
        customerEmail: current.email ?? request.auth.token.email ?? "",
        requestedChanges,
        status: "PENDING",
        requestedAt: FieldValue.serverTimestamp(),
    });
    return { requestId: requestRef.id, status: "PENDING" };
});

function isValidDate(value: string): boolean {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) return false;
    const date = new Date(`${value}T00:00:00Z`);
    return !Number.isNaN(date.getTime()) && date.toISOString().slice(0, 10) === value;
}
