import * as admin from "firebase-admin";
import { FieldValue } from "firebase-admin/firestore";

/**
 * Cộng số dư nguyên tử cho payment session — dùng chung bởi stripeWebhook,
 * vnpayIpn và dev simulator. Idempotent: session đã SUCCESS/FAILED thì bỏ qua,
 * đảm bảo webhook/IPN gửi lặp không cộng tiền 2 lần.
 *
 * @returns true nếu session được chuyển sang trạng thái kết quả lần đầu.
 */
export async function settlePaymentSession(
    sessionId: string,
    status: "SUCCESS" | "FAILED",
    metadata: Record<string, string> = {},
): Promise<boolean> {
    const db = admin.firestore();
    const sessionRef = db.collection("payment_sessions").doc(sessionId);

    return db.runTransaction(async (tx) => {
        const sessionSnap = await tx.get(sessionRef);
        if (!sessionSnap.exists) return false;
        const session = sessionSnap.data()!;

        if (session.status !== "PENDING") return false; // đã xử lý → idempotent

        const now = FieldValue.serverTimestamp();

        if (status === "SUCCESS") {
            const accRef = db.collection("accounts").doc(session.targetAccountId as string);
            const accSnap = await tx.get(accRef);
            if (!accSnap.exists) return false;

            const currentBalance = Number(accSnap.data()!.balance ?? 0);
            const txRef = db.collection("transactions").doc();

            tx.update(accRef, {
                balance: currentBalance + Number(session.amountVnd),
                updatedAt: now,
            });
            tx.set(txRef, {
                id: txRef.id,
                ownerId: session.ownerId,
                accountId: session.targetAccountId,
                type: "DEPOSIT",
                direction: "CREDIT",
                amount: Number(session.amountVnd),
                feeVnd: Number(session.feeVnd ?? 0),
                counterpartyName: `Nạp tiền qua ${session.provider}`,
                note: `Mã phiên ${sessionId.slice(0, 10)}`,
                otpVerified: true,
                status: "COMPLETED",
                createdAt: now,
            });
            tx.update(sessionRef, {
                status: "SUCCESS",
                txId: txRef.id,
                updatedAt: now,
                ...metadata,
            });
        } else {
            tx.update(sessionRef, {
                status: "FAILED",
                updatedAt: now,
                ...metadata,
            });
        }
        return true;
    });
}
