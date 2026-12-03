import { HttpsError, onCall } from "firebase-functions/v2/https";
import * as admin from "firebase-admin";
import { FieldValue } from "firebase-admin/firestore";
import * as crypto from "crypto";

const COSINE_THRESHOLD = 0.75;
const FACE_TOKEN_TTL_MS = 3 * 60 * 1000; // 3 phút trước bước nhập OTP
const EMBEDDING_DIM = 192;

interface VerifyFacePayload {
    readonly probeEmbedding?: number[]; // Vector 192 chiều đã L2-normalize từ MobileFaceNet
}

function cosineSimilarity(a: number[], b: number[]): number {
    if (a.length !== b.length || a.length === 0) return -1;
    let dot = 0;
    let magA = 0;
    let magB = 0;
    for (let i = 0; i < a.length; i++) {
        dot += a[i] * b[i];
        magA += a[i] * a[i];
        magB += b[i] * b[i];
    }
    const denom = Math.sqrt(magA) * Math.sqrt(magB);
    return denom === 0 ? -1 : dot / denom;
}

/**
 * Xác thực khuôn mặt cho giao dịch giá trị cao (>= 20tr): so khớp Cosine
 * Similarity phía SERVER (chống client giả mạo) rồi cấp `faceVerifyToken`
 * dùng 1 lần, TTL 3 phút — `initiateTransfer` bắt buộc token này.
 */
export const verifyHighValueFace = onCall<VerifyFacePayload>(
    { region: "asia-southeast1" },
    async (request) => {
        if (!request.auth) {
            throw new HttpsError("unauthenticated", "Vui lòng đăng nhập lại.");
        }

        const uid = request.auth.uid;
        const { probeEmbedding } = request.data ?? {};
        if (!Array.isArray(probeEmbedding) || probeEmbedding.length !== EMBEDDING_DIM) {
            throw new HttpsError("invalid-argument", "Vector khuôn mặt không hợp lệ.");
        }

        const db = admin.firestore();
        const profileSnap = await db.collection("ekyc_profiles").doc(uid).get();
        if (!profileSnap.exists || profileSnap.data()!.status !== "VERIFIED") {
            throw new HttpsError("failed-precondition", "Tài khoản chưa hoàn tất đăng ký eKYC.", {
                code: "EKYC_REQUIRED",
            });
        }

        const storedEmbedding = profileSnap.data()!.embedding as number[];
        const score = cosineSimilarity(storedEmbedding, probeEmbedding);

        if (score < COSINE_THRESHOLD) {
            await db.collection("audit_logs").add({
                action: "HIGH_VALUE_FACE_MISMATCH",
                actorUid: uid,
                similarityScore: Number(score.toFixed(4)),
                createdAt: FieldValue.serverTimestamp(),
            });
            throw new HttpsError("permission-denied", "Khuôn mặt không khớp hồ sơ eKYC đã đăng ký.");
        }

        // Cấp token xác thực khuôn mặt dùng 1 lần (TTL 3 phút) cho bước initiateTransfer -> OTP
        const faceVerifyToken = crypto.randomBytes(24).toString("hex");
        const expiresAtMs = Date.now() + FACE_TOKEN_TTL_MS;

        await db.collection("face_verify_sessions").doc(faceVerifyToken).set({
            uid,
            score: Number(score.toFixed(4)),
            used: false,
            expiresAtMs,
            createdAt: FieldValue.serverTimestamp(),
        });

        return { faceVerifyToken, expiresAtMs, similarityScore: Number(score.toFixed(4)) };
    },
);
