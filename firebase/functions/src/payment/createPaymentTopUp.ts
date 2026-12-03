import { HttpsError, onCall } from "firebase-functions/v2/https";
import * as admin from "firebase-admin";
import { FieldValue } from "firebase-admin/firestore";
import * as crypto from "crypto";
import Stripe from "stripe";
import { hashOtp, OTP_MAX_ATTEMPTS } from "../security/otpService";

interface CreateTopUpPayload {
    readonly targetAccountId?: string;
    readonly provider?: "STRIPE" | "VNPAY";
    readonly amountVnd?: number;
    readonly idempotencyKey?: string;
    readonly otpCode?: string;
}

/**
 * Tạo phiên nạp tiền qua cổng: Stripe PaymentIntent (client_secret) hoặc
 * VNPay URL đã ký HMAC-SHA512. Lưu `payment_sessions/{sessionId}` PENDING —
 * số dư CHỈ được cộng bởi webhook/IPN đã xác thực chữ ký (xem settlePaymentSession).
 *
 * Emulator không có Stripe/VNPay thật → trả về checkout giả lập
 * (`emulator://topup/...`), client demo gọi `devSimulatePaymentCallback`.
 */
export const createPaymentTopUp = onCall<CreateTopUpPayload>(
    { region: "asia-southeast1" },
    async (request) => {
        if (!request.auth) {
            throw new HttpsError("unauthenticated", "Vui lòng đăng nhập lại.");
        }

        const uid = request.auth.uid;
        const { targetAccountId, provider, amountVnd, idempotencyKey, otpCode } = request.data ?? {};

        if (!targetAccountId || (provider !== "STRIPE" && provider !== "VNPAY")) {
            throw new HttpsError("invalid-argument", "Thông tin phiên nạp không hợp lệ.");
        }
        if (!Number.isInteger(amountVnd) || (amountVnd as number) < 20_000 || (amountVnd as number) > 50_000_000) {
            throw new HttpsError("invalid-argument", "Số tiền nạp phải từ 20.000 ₫ đến 50.000.000 ₫.");
        }
        if (!idempotencyKey || idempotencyKey.length < 8) {
            throw new HttpsError("invalid-argument", "Thiếu idempotencyKey.");
        }
        if (!/^\d{6}$/.test(otpCode ?? "")) {
            throw new HttpsError("invalid-argument", "Thiếu hoặc sai mã OTP 6 số.");
        }

        const db = admin.firestore();
        const accSnap = await db.collection("accounts").doc(targetAccountId).get();
        if (!accSnap.exists || accSnap.data()!.ownerId !== uid) {
            throw new HttpsError("permission-denied", "Tài khoản nhận không hợp lệ.");
        }

        // Chống tạo trùng phiên khi client retry cùng idempotencyKey —
        // replay trả về session cũ mà không đốt thêm OTP.
        const idemSnap = await db
            .collection("payment_sessions")
            .where("ownerId", "==", uid)
            .where("idempotencyKey", "==", idempotencyKey)
            .limit(1)
            .get();
        if (!idemSnap.empty) {
            const existing = idemSnap.docs[0].data();
            return {
                sessionId: idemSnap.docs[0].id,
                provider,
                checkoutUrlOrClientSecret: existing.checkoutRef as string,
                amountVnd,
                feeVnd: Number(existing.feeVnd ?? 0),
                totalCharge: Number(existing.totalCharge ?? amountVnd),
            };
        }

        // Xác thực OTP 2FA: hash SHA-256 + salt, TTL 60s, tối đa 5 lần sai,
        // gắn chặt txSessionId === idempotencyKey (client xin OTP bằng cùng key).
        // Đánh dấu used ngay trong transaction — OTP dùng 1 lần.
        const otpRef = db.collection("otp_sessions").doc(uid);

        // Pre-check OTP ngoài transaction — sai OTP vẫn ghi attempts + 1
        // (tránh Firestore rollback lượt đếm → brute-force vô hạn)
        const preOtpSnap = await otpRef.get();
        if (!preOtpSnap.exists) {
            throw new HttpsError("failed-precondition", "Chưa yêu cầu mã OTP.", {
                finDError: "INVALID_OR_EXPIRED_OTP",
            });
        }
        const preOtp = preOtpSnap.data()!;
        if (preOtp.used || Date.now() > (preOtp.expiresAtMs as number) || preOtp.txSessionId !== idempotencyKey) {
            throw new HttpsError("failed-precondition", "Mã OTP đã hết hạn hoặc không khớp giao dịch.", {
                finDError: "INVALID_OR_EXPIRED_OTP",
            });
        }
        if ((preOtp.attempts ?? 0) >= OTP_MAX_ATTEMPTS) {
            throw new HttpsError("resource-exhausted", "Nhập sai OTP quá 5 lần. Phiên OTP đã bị khóa.", {
                finDError: "OTP_RATE_LIMITED",
            });
        }
        if (hashOtp(otpCode as string, preOtp.salt as string) !== preOtp.otpHash) {
            await otpRef.update({ attempts: FieldValue.increment(1) });
            throw new HttpsError("permission-denied", "Mã OTP không chính xác.", {
                finDError: "INVALID_OR_EXPIRED_OTP",
            });
        }

        await db.runTransaction(async (tx) => {
            const otpSnap = await tx.get(otpRef);
            if (!otpSnap.exists) {
                throw new HttpsError("failed-precondition", "Chưa yêu cầu mã OTP.", {
                    finDError: "INVALID_OR_EXPIRED_OTP",
                });
            }
            const otpData = otpSnap.data()!;
            if (
                otpData.used ||
                Date.now() > (otpData.expiresAtMs as number) ||
                otpData.txSessionId !== idempotencyKey
            ) {
                throw new HttpsError("failed-precondition", "Mã OTP đã hết hạn hoặc không khớp giao dịch.", {
                    finDError: "INVALID_OR_EXPIRED_OTP",
                });
            }
            if ((otpData.attempts ?? 0) >= OTP_MAX_ATTEMPTS) {
                throw new HttpsError("resource-exhausted", "Nhập sai OTP quá 5 lần. Phiên OTP đã bị khóa.", {
                    finDError: "OTP_RATE_LIMITED",
                });
            }
            if (hashOtp(otpCode as string, otpData.salt as string) !== otpData.otpHash) {
                tx.update(otpRef, { attempts: FieldValue.increment(1) });
                throw new HttpsError("permission-denied", "Mã OTP không chính xác.", {
                    finDError: "INVALID_OR_EXPIRED_OTP",
                });
            }
            tx.update(otpRef, { used: true, usedAt: FieldValue.serverTimestamp() });
        });

        const feeVnd = provider === "STRIPE" ? 3_300 : 0;
        const totalCharge = (amountVnd as number) + feeVnd;
        const sessionRef = db.collection("payment_sessions").doc();

        let checkoutRef = "";
        const isEmulator = process.env.FUNCTIONS_EMULATOR === "true";
        const stripeKey = process.env.STRIPE_SECRET_KEY;

        if (provider === "STRIPE") {
            if (isEmulator && !stripeKey) {
                checkoutRef = `emulator://stripe/${sessionRef.id}`;
            } else {
                const stripe = new Stripe(stripeKey!, { apiVersion: "2024-06-20" });
                const intent = await stripe.paymentIntents.create(
                    {
                        amount: totalCharge, // VND là zero-decimal currency trên Stripe
                        currency: "vnd",
                        metadata: {
                            sessionId: sessionRef.id,
                            uid,
                            targetAccountId,
                            amountVnd: String(amountVnd),
                        },
                    },
                    { idempotencyKey: `${uid}_${idempotencyKey}` },
                );
                checkoutRef = intent.client_secret!;
            }
        } else {
            // Ký URL VNPay Sandbox bằng HMAC-SHA512
            const tmnCode = process.env.VNPAY_TMN_CODE ?? "FIND_SANDBOX";
            const hashSecret = process.env.VNPAY_HASH_SECRET ?? "DEV_SANDBOX_SECRET";
            const returnUrl =
                process.env.VNPAY_RETURN_URL ?? "findapp://payment/vnpay-return";
            if (isEmulator && !process.env.VNPAY_HASH_SECRET) {
                checkoutRef = `emulator://vnpay/${sessionRef.id}`;
            } else {
                const rawParams =
                    `vnp_Amount=${totalCharge * 100}&vnp_Command=pay&vnp_CurrCode=VND` +
                    `&vnp_ReturnUrl=${encodeURIComponent(returnUrl)}&vnp_TmnCode=${tmnCode}` +
                    `&vnp_TxnRef=${sessionRef.id}&vnp_Version=2.1.0`;
                const secureHash = crypto
                    .createHmac("sha512", hashSecret)
                    .update(rawParams)
                    .digest("hex");
                checkoutRef =
                    `https://sandbox.vnpayment.vn/paymentv2/vpcpay.html?${rawParams}` +
                    `&vnp_SecureHash=${secureHash}`;
            }
        }

        await sessionRef.set({
            sessionId: sessionRef.id,
            ownerId: uid,
            targetAccountId,
            provider,
            amountVnd,
            feeVnd,
            totalCharge,
            status: "PENDING",
            idempotencyKey,
            checkoutRef,
            createdAt: FieldValue.serverTimestamp(),
        });

        return {
            sessionId: sessionRef.id,
            provider,
            checkoutUrlOrClientSecret: checkoutRef,
            amountVnd,
            feeVnd,
            totalCharge,
        };
    },
);
