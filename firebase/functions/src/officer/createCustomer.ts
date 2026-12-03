import { HttpsError, onCall } from "firebase-functions/v2/https";
import * as admin from "firebase-admin";
import { FieldValue } from "firebase-admin/firestore";
import { randomBytes } from "crypto";
import { requireBankOfficer } from "../middleware/verifyOfficer";

interface CreateCustomerPayload {
    readonly email: string;
    readonly tempPassword?: string;
    readonly fullName: string;
    readonly phone: string;
    readonly address?: string;
    readonly dateOfBirth: string;
    readonly nationalId: string;
}

function generateTempPassword(): string {
    return randomBytes(12).toString("base64url");
}

function generateAccountNumber(): string {
    // Tiền tố 1903 (Fin.D) + 8 chữ số ngẫu nhiên
    const randomDigits = Math.floor(10000000 + Math.random() * 90000000).toString();
    return `1903${randomDigits}`;
}

/**
 * Bank Officer tạo Customer: Auth user + Custom Claim CUSTOMER + users/{uid}
 * + tài khoản CHECKING mặc định + audit_logs trong 1 WriteBatch.
 * Rollback: nếu ghi Firestore lỗi sau khi tạo Auth user → xóa Auth user.
 */
export const createCustomer = onCall({ region: "asia-southeast1" }, async (request) => {
    const officerUid = requireBankOfficer(request);
    const payload = request.data as CreateCustomerPayload;

    const email = payload?.email?.trim().toLowerCase();
    const fullName = payload?.fullName?.trim();
    const phone = payload?.phone?.trim();
    const address = payload?.address?.trim() ?? "";
    const dateOfBirth = payload?.dateOfBirth?.trim();
    const nationalId = payload?.nationalId?.trim();
    const tempPassword = payload?.tempPassword ?? generateTempPassword();

    if (
        !email || !fullName || !phone || !dateOfBirth || !isValidDate(dateOfBirth) ||
        !nationalId || !/^\d{12}$/.test(nationalId) || tempPassword.length < 8
    ) {
        throw new HttpsError("invalid-argument", "Thông tin khách hàng, ngày sinh, CCCD hoặc mật khẩu không hợp lệ.");
    }

    const db = admin.firestore();
    const auth = admin.auth();
    let createdUid: string | null = null;

    try {
        const userRecord = await auth.createUser({
            email,
            password: tempPassword,
            displayName: fullName,
        });
        createdUid = userRecord.uid;

        await auth.setCustomUserClaims(createdUid, { role: "CUSTOMER" });

        const batch = db.batch();
        const now = FieldValue.serverTimestamp();
        const checkingAccRef = db.collection("accounts").doc();
        const accountNumber = generateAccountNumber();

        batch.set(db.collection("users").doc(createdUid), {
            uid: createdUid,
            role: "CUSTOMER",
            fullName,
            email,
            phone,
            address,
            dateOfBirth,
            nationalId,
            ekycStatus: "UNVERIFIED",
            ekycFaceImageUrl: null,
            createdByOfficerId: officerUid,
            createdAt: now,
            updatedAt: now,
        });

        batch.set(checkingAccRef, {
            id: checkingAccRef.id,
            ownerId: createdUid,
            accountNumber,
            accountNumberDisplay: accountNumber,
            type: "CHECKING",
            balance: 0, // VND nguyên (int64)
            status: "ACTIVE",
            createdAt: now,
            updatedAt: now,
        });

        const auditRef = db.collection("audit_logs").doc();
        batch.set(auditRef, {
            action: "OFFICER_CREATE_CUSTOMER",
            actorUid: officerUid,
            actorRole: "BANK_OFFICER",
            targetUid: createdUid,
            metadata: {
                email,
                defaultCheckingAccountNumber: accountNumber,
            },
            createdAt: now,
        });

        await batch.commit();

        return { uid: createdUid, accountNumber };
    } catch (error: unknown) {
        // ROLLBACK: xóa Auth user nếu ghi Firestore thất bại → không sinh tài khoản mồ côi
        if (createdUid) {
            await auth.deleteUser(createdUid).catch(() => undefined);
        }
        const err = error as { code?: string; message?: string };
        if (err.code === "auth/email-already-exists") {
            throw new HttpsError("already-exists", "Email này đã được đăng ký trong hệ thống.");
        }
        throw new HttpsError("internal", err.message ?? "Không thể tạo khách hàng lúc này.");
    }
});

function isValidDate(value: string): boolean {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) return false;
    const date = new Date(`${value}T00:00:00Z`);
    return !Number.isNaN(date.getTime()) && date.toISOString().slice(0, 10) === value;
}
