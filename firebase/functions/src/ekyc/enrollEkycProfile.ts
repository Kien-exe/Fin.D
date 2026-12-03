import { HttpsError, onCall } from "firebase-functions/v2/https";
import * as admin from "firebase-admin";
import { FieldValue } from "firebase-admin/firestore";
import { requireBankOfficer } from "../middleware/verifyOfficer";
import type { EkycMode } from "./ekycTypes";

const MAX_IMAGE_BASE64_LENGTH = 700_000; // ~500KB ảnh nén → base64 ~700KB, giới hạn doc Firestore 1MB
const EMBEDDING_DIM = 192;

interface EnrollEkycPayload {
    readonly targetCustomerUid?: string;
    readonly mode?: EkycMode;
    readonly imageBase64?: string;
    readonly embedding?: number[];
    readonly livenessSteps?: string[];
}

/**
 * Đăng ký/đồng bộ hồ sơ eKYC: lưu ảnh khuôn mặt (Base64 trong Firestore —
 * KHÔNG dùng Cloud Storage vì gói Spark) + vector embedding 192 chiều vào
 * `ekyc_profiles/{uid}`, cập nhật `users/{uid}.ekycStatus` +
 * `ekycFaceImageBase64`.
 *
 * - CUSTOMER_SELF_ENROLL / HIGH_VALUE_VERIFY probe: chỉ chính chủ, status → PENDING.
 * - OFFICER_ASSISTED_ENROLL: Bank Officer quét hộ khách → VERIFIED luôn (quầy có
 *   nhân viên giám sát), bắt buộc claim BANK_OFFICER.
 */
export const enrollEkycProfile = onCall<EnrollEkycPayload>(
    { region: "asia-southeast1" },
    async (request) => {
        if (!request.auth) {
            throw new HttpsError("unauthenticated", "Vui lòng đăng nhập lại.");
        }

        const callerUid = request.auth.uid;
        const { targetCustomerUid, mode, imageBase64, embedding, livenessSteps } = request.data ?? {};
        const resolvedMode: EkycMode =
            mode === "OFFICER_ASSISTED_ENROLL" ? "OFFICER_ASSISTED_ENROLL" : "CUSTOMER_SELF_ENROLL";
        const uid = resolvedMode === "OFFICER_ASSISTED_ENROLL" ? targetCustomerUid : callerUid;

        if (!uid) {
            throw new HttpsError("invalid-argument", "Thiếu định danh khách hàng.");
        }
        if (resolvedMode === "OFFICER_ASSISTED_ENROLL") {
            requireBankOfficer(request);
            if (uid === callerUid) {
                throw new HttpsError("invalid-argument", "Officer không tự enroll cho chính mình.");
            }
        } else if (uid !== callerUid) {
            throw new HttpsError("permission-denied", "Chỉ được enroll cho chính tài khoản.");
        }

        if (!imageBase64 || imageBase64.length > MAX_IMAGE_BASE64_LENGTH) {
            throw new HttpsError(
                "invalid-argument",
                "Ảnh khuôn mặt không hợp lệ hoặc vượt quá kích thước cho phép (~500KB).",
            );
        }
        if (!Array.isArray(embedding) || embedding.length !== EMBEDDING_DIM) {
            throw new HttpsError("invalid-argument", "Vector khuôn mặt (embedding) không hợp lệ.");
        }

        const db = admin.firestore();
        const userRef = db.collection("users").doc(uid);
        const userSnap = await userRef.get();
        if (!userSnap.exists) {
            throw new HttpsError("not-found", "Không tìm thấy hồ sơ người dùng.");
        }

        const nextStatus = resolvedMode === "OFFICER_ASSISTED_ENROLL" ? "VERIFIED" : "PENDING";
        const now = FieldValue.serverTimestamp();

        const batch = db.batch();
        batch.set(
            db.collection("ekyc_profiles").doc(uid),
            {
                uid,
                status: nextStatus,
                imageBase64,
                embedding,
                livenessSteps: livenessSteps ?? [],
                enrolledBy:
                    resolvedMode === "OFFICER_ASSISTED_ENROLL" ? callerUid : null,
                enrolledAt: now,
                updatedAt: now,
            },
            { merge: true },
        );
        batch.update(userRef, {
            ekycStatus: nextStatus,
            ekycFaceImageBase64: imageBase64,
            updatedAt: now,
        });
        if (resolvedMode === "OFFICER_ASSISTED_ENROLL") {
            batch.set(db.collection("audit_logs").doc(), {
                action: "EKYC_OFFICER_ASSISTED_APPROVED",
                actorUid: callerUid,
                targetUid: uid,
                createdAt: now,
            });
        } else {
            batch.set(db.collection("audit_logs").doc(), {
                action: "EKYC_SELF_ENROLL_SUBMITTED",
                actorUid: uid,
                createdAt: now,
            });
        }
        await batch.commit();

        return { uid, status: nextStatus };
    },
);
