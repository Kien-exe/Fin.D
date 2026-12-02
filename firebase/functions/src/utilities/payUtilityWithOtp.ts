import { onCall, HttpsError } from "firebase-functions/v2/https";
import * as admin from "firebase-admin";
import * as crypto from "crypto";

type UtilityCategory =
    | "ELECTRICITY"
    | "WATER"
    | "MOBILE_TOPUP"
    | "MOVIE_TICKET"
    | "FLIGHT_TICKET"
    | "HOTEL_BOOKING"
    | "ECOMMERCE";

interface PayUtilityPayload {
    fromAccountId: string;
    category: UtilityCategory;
    customerCode: string; // Mã KH, SĐT, hoặc showtimeId
    providerName: string; // EVN HCMC, SAWACO, VIETTEL/MOBIFONE/VINAPHONE, CGV...
    amountVnd: number;
    selectedSeats?: string[]; // Bắt buộc khi category === "MOVIE_TICKET"
    otpCode: string;
    idempotencyKey: string;
}

const VALID_CARRIERS = new Set(["VIETTEL", "MOBIFONE", "VINAPHONE"]);
const VALID_TOPUP_DENOMS = new Set([20000, 50000, 100000, 200000, 500000]);

function hashOtp(otp: string, salt: string): string {
    return crypto.createHash("sha256").update(`${otp}:${salt}`).digest("hex");
}

/**
 * Pipeline nguyên tử thanh toán tiện ích + 2FA OTP:
 * payBill (Điện/Nước/E-commerce), Nạp ĐT (carrier + mệnh giá whitelist),
 * Vé phim (khóa ghế nguyên tử chống double-booking).
 * Trả về receipt đầy đủ để client hiển thị biên lai.
 */
export const payUtilityWithOtp = onCall<PayUtilityPayload>(
    { region: "asia-southeast1" },
    async (request) => {
        if (!request.auth) {
            throw new HttpsError("unauthenticated", "Vui lòng đăng nhập lại.");
        }

        const uid = request.auth.uid;
        const {
            fromAccountId,
            category,
            customerCode,
            providerName,
            amountVnd,
            selectedSeats,
            otpCode,
            idempotencyKey,
        } = request.data;

        const cleanCode = (customerCode ?? "").trim().toUpperCase();
        if (!Number.isInteger(amountVnd) || amountVnd <= 0) {
            throw new HttpsError("invalid-argument", "Số tiền thanh toán không hợp lệ.");
        }
        if (!/^\d{6}$/.test(otpCode ?? "") || !idempotencyKey) {
            throw new HttpsError("invalid-argument", "Thiếu mã OTP 6 chữ số hoặc idempotencyKey.");
        }

        // Validate nghiệp vụ đặc thù cho Nạp tiền điện thoại & Vé phim
        if (category === "MOBILE_TOPUP") {
            if (!VALID_CARRIERS.has(providerName.toUpperCase())) {
                throw new HttpsError("invalid-argument", "Nhà mạng không được hỗ trợ.");
            }
            if (!VALID_TOPUP_DENOMS.has(amountVnd)) {
                throw new HttpsError("invalid-argument", "Mệnh giá nạp điện thoại không hợp lệ.");
            }
            if (!/^(0|\+84)[0-9]{9}$/.test(cleanCode)) {
                throw new HttpsError("invalid-argument", "Số điện thoại Việt Nam không hợp lệ.");
            }
        }
        if (category === "MOVIE_TICKET" && (!selectedSeats || selectedSeats.length === 0)) {
            throw new HttpsError("invalid-argument", "Vui lòng chọn ít nhất 1 ghế xem phim.");
        }

        const db = admin.firestore();
        const idemRef = db.collection("idempotency_keys").doc(`${uid}_${idempotencyKey}`);
        const otpRef = db.collection("otp_sessions").doc(uid);

        // 1. Pre-check OTP ngoài transaction — sai OTP vẫn ghi attempts + 1
        //    (tránh Firestore rollback lượt đếm → brute-force vô hạn)
        const preOtpSnap = await otpRef.get();
        if (!preOtpSnap.exists) {
            throw new HttpsError("failed-precondition", "Phiên OTP không tồn tại hoặc đã hết hạn.", {
                finDError: "INVALID_OR_EXPIRED_OTP",
            });
        }
        const preOtp = preOtpSnap.data()!;
        if (preOtp.used || Date.now() > preOtp.expiresAtMs || preOtp.txSessionId !== idempotencyKey) {
            throw new HttpsError("failed-precondition", "Mã OTP đã hết hạn hoặc không khớp phiên giao dịch.", {
                finDError: "INVALID_OR_EXPIRED_OTP",
            });
        }
        if ((preOtp.attempts ?? 0) >= 5) {
            throw new HttpsError("resource-exhausted", "Nhập sai OTP quá 5 lần. Phiên OTP đã bị khóa.", {
                finDError: "OTP_RATE_LIMITED",
            });
        }
        if (hashOtp(otpCode, preOtp.salt) !== preOtp.otpHash) {
            await otpRef.update({ attempts: admin.firestore.FieldValue.increment(1) });
            throw new HttpsError("permission-denied", "Mã OTP không chính xác.", {
                finDError: "INVALID_OR_EXPIRED_OTP",
            });
        }

        // 2. Nguyên tử: trừ tiền + gạch nợ hóa đơn / khóa ghế + biên lai + idempotency
        const receipt = await db.runTransaction(async (tx) => {
            const idemSnap = await tx.get(idemRef);
            if (idemSnap.exists) {
                return idemSnap.data()!.receipt;
            }

            const otpSnap = await tx.get(otpRef);
            if (!otpSnap.exists || otpSnap.data()!.used) {
                throw new HttpsError("failed-precondition", "Mã OTP đã được sử dụng.", {
                    finDError: "INVALID_OR_EXPIRED_OTP",
                });
            }

            const accRef = db.collection("accounts").doc(fromAccountId);
            const accSnap = await tx.get(accRef);
            if (!accSnap.exists || accSnap.data()!.ownerId !== uid) {
                throw new HttpsError("permission-denied", "Tài khoản nguồn không hợp lệ.");
            }
            const accData = accSnap.data()!;
            if (accData.status && accData.status !== "ACTIVE") {
                throw new HttpsError("failed-precondition", "Tài khoản nguồn đang bị khóa.");
            }

            let finalAmount = amountVnd;
            let referenceCode = `UTL-${crypto.randomBytes(4).toString("hex").toUpperCase()}`;

            // Kiểm tra & khóa đối tượng nghiệp vụ (Hóa đơn / Suất chiếu phim)
            if (category === "ELECTRICITY" || category === "WATER" || category === "ECOMMERCE") {
                const billRef = db.collection("utility_bills").doc(`${category}_${cleanCode}`);
                const billSnap = await tx.get(billRef);
                if (!billSnap.exists) {
                    throw new HttpsError("not-found", "Hóa đơn không tồn tại.");
                }
                const billData = billSnap.data()!;
                if (billData.status === "PAID") {
                    throw new HttpsError("failed-precondition", "Hóa đơn đã được thanh toán.", {
                        code: "BILL_ALREADY_PAID",
                    });
                }
                // Luôn lấy số tiền chuẩn từ server — bỏ qua số tiền client tự gửi
                finalAmount = Number(billData.amountVnd);
                tx.update(billRef, {
                    status: "PAID",
                    paidByUid: uid,
                    paidAt: admin.firestore.FieldValue.serverTimestamp(),
                });
            } else if (category === "MOVIE_TICKET") {
                const showRef = db.collection("movie_showtimes").doc(cleanCode);
                const showSnap = await tx.get(showRef);
                if (!showSnap.exists) {
                    throw new HttpsError("not-found", "Suất chiếu không tồn tại.");
                }
                const showData = showSnap.data()!;
                const booked = new Set<string>((showData.bookedSeats as string[]) ?? []);
                const conflictSeat = selectedSeats!.find((s) => booked.has(s));
                if (conflictSeat) {
                    throw new HttpsError("aborted", `Ghế ${conflictSeat} vừa có người đặt. Vui lòng chọn ghế khác.`, {
                        code: "SEAT_ALREADY_BOOKED",
                    });
                }
                finalAmount = Number(showData.ticketPriceVnd) * selectedSeats!.length;
                referenceCode = `MOV-${selectedSeats!.join("-")}-${crypto.randomBytes(2).toString("hex").toUpperCase()}`;
                tx.update(showRef, {
                    bookedSeats: admin.firestore.FieldValue.arrayUnion(...selectedSeats!),
                });
            } else if (category === "MOBILE_TOPUP") {
                referenceCode = `TOPUP-${providerName.toUpperCase()}-${cleanCode.slice(-4)}`;
            }

            const currentBalance = Number(accData.balance ?? 0);
            if (currentBalance < finalAmount) {
                throw new HttpsError("failed-precondition", "Số dư tài khoản không đủ.", {
                    code: "INSUFFICIENT_BALANCE",
                    finDError: "INSUFFICIENT_BALANCE",
                });
            }

            const now = admin.firestore.FieldValue.serverTimestamp();
            const txRef = db.collection("transactions").doc();
            const receiptPayload = {
                txId: txRef.id,
                category,
                providerName,
                customerCode: cleanCode,
                referenceCode,
                amountVnd: finalAmount,
                fromAccountNumber: accData.accountNumber,
                seats: selectedSeats ?? [],
                timestampMs: Date.now(),
            };

            tx.update(accRef, { balance: currentBalance - finalAmount, updatedAt: now });
            tx.update(otpRef, { used: true, usedAt: now });
            tx.set(txRef, {
                id: txRef.id,
                ownerId: uid,
                accountId: fromAccountId,
                type: "UTILITY_BILL",
                utilityCategory: category,
                direction: "DEBIT",
                amount: finalAmount,
                counterpartyName: `${providerName} (${cleanCode})`,
                note: `Mã biên lai: ${referenceCode}`,
                otpVerified: true,
                status: "COMPLETED",
                createdAt: now,
            });
            tx.set(db.collection("utility_receipts").doc(txRef.id), {
                ...receiptPayload,
                ownerId: uid,
                createdAt: now,
            });
            tx.set(idemRef, { txId: txRef.id, receipt: receiptPayload, createdAt: now });

            return receiptPayload;
        });

        return receipt;
    },
);
