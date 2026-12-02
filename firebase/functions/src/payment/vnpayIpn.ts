import { onRequest } from "firebase-functions/v2/https";
import * as admin from "firebase-admin";
import * as crypto from "crypto";
import { settlePaymentSession } from "./settlePaymentSession";

/**
 * VNPay IPN (Instant Payment Notification): GET/POST từ VNPay server sau khi
 * khách thanh toán. Xác thực `vnp_SecureHash` = HMAC-SHA512(query không ký,
 * sort alphabet, secret) rồi cộng số dư nguyên tử (idempotent).
 *
 * Cấu hình IPN URL trong VNPay Merchant Portal → https://<region>-<project>.cloudfunctions.net/vnpayIpn
 */
export const vnpayIpn = onRequest(
    { region: "asia-southeast1" },
    async (req, res) => {
        const hashSecret = process.env.VNPAY_HASH_SECRET;
        if (!hashSecret) {
            res.status(500).send("VNPay chưa được cấu hình (thiếu VNPAY_HASH_SECRET).");
            return;
        }

        // VNPay gửi params dạng query string (GET) hoặc form-urlencoded (POST)
        const params: Record<string, string> = {};
        for (const [key, value] of Object.entries({ ...req.query, ...req.body })) {
            if (typeof value === "string") params[key] = value;
        }

        const secureHash = params.vnp_SecureHash ?? "";
        const signData = Object.keys(params)
            .filter((k) => k !== "vnp_SecureHash" && k !== "vnp_SecureHashType" && params[k] !== "")
            .sort()
            .map((k) => `${k}=${encodeURIComponent(params[k]).replace(/%20/g, "+")}`)
            .join("&");

        const expected = crypto.createHmac("sha512", hashSecret).update(Buffer.from(signData, "utf-8")).digest("hex");

        if (secureHash.toLowerCase() !== expected.toLowerCase()) {
            res.status(400).send("Invalid signature");
            return;
        }

        const responseCode = params.vnp_ResponseCode ?? "";
        const txnRef = params.vnp_TxnRef ?? "";

        if (responseCode === "00" && txnRef) {
            // Kiểm tra session tồn tại + thuộc provider VNPAY trước khi settle
            const sessionSnap = await admin.firestore().collection("payment_sessions").doc(txnRef).get();
            if (sessionSnap.exists && sessionSnap.data()!.provider === "VNPAY") {
                await settlePaymentSession(txnRef, "SUCCESS", { vnpTransactionNo: params.vnp_TransactionNo ?? "" });
            }
        } else if (txnRef) {
            await settlePaymentSession(txnRef, "FAILED", { vnpResponseCode: responseCode });
        }

        // VNPay yêu cầu body "OK" để xác nhận đã nhận IPN
        res.status(200).send("OK");
    },
);
