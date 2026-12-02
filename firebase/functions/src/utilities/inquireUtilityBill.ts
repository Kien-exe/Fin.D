import { onCall, HttpsError } from "firebase-functions/v2/https";
import * as admin from "firebase-admin";

interface InquireBillPayload {
    category: "ELECTRICITY" | "WATER" | "MOVIE_TICKET" | "ECOMMERCE";
    customerCode: string; // Mã KH EVN/Nước, mã đơn TMĐT, hoặc showtimeId với MOVIE_TICKET
}

/**
 * Tra cứu hóa đơn Điện/Nước/E-commerce từ `utility_bills`, từ chối ngay nếu
 * hóa đơn đã thanh toán (PAID). Với MOVIE_TICKET trả về suất chiếu + sơ đồ ghế.
 */
export const inquireUtilityBill = onCall<InquireBillPayload>(
    { region: "asia-southeast1" },
    async (request) => {
        if (!request.auth) {
            throw new HttpsError("unauthenticated", "Vui lòng đăng nhập lại.");
        }

        const { category, customerCode } = request.data;
        const cleanCode = (customerCode ?? "").trim().toUpperCase();
        if (cleanCode.length < 4) {
            throw new HttpsError("invalid-argument", "Mã tra cứu không hợp lệ.");
        }

        const db = admin.firestore();

        if (category === "MOVIE_TICKET") {
            const showSnap = await db.collection("movie_showtimes").doc(cleanCode).get();
            if (!showSnap.exists) {
                throw new HttpsError("not-found", "Không tìm thấy suất chiếu phim.");
            }
            const data = showSnap.data()!;
            const booked = (data.bookedSeats as string[]) ?? [];
            const allSeats = (data.allSeats as string[]) ?? [];
            return {
                category,
                customerCode: cleanCode,
                providerName: data.cinemaName,
                customerName: data.movieTitle,
                billingPeriod: data.showtimeLabel,
                amountVnd: Number(data.ticketPriceVnd),
                bookedSeats: booked,
                availableSeats: allSeats.filter((s) => !booked.includes(s)),
            };
        }

        const billSnap = await db.collection("utility_bills").doc(`${category}_${cleanCode}`).get();
        if (!billSnap.exists) {
            throw new HttpsError("not-found", "Không tìm thấy hóa đơn với mã khách hàng này.");
        }

        const bill = billSnap.data()!;
        if (bill.status === "PAID") {
            throw new HttpsError("failed-precondition", "Hóa đơn kỳ này đã được thanh toán trước đó.", {
                code: "BILL_ALREADY_PAID",
            });
        }

        return {
            category,
            customerCode: cleanCode,
            providerName: bill.providerName,
            customerName: bill.customerName,
            billingPeriod: bill.billingPeriod,
            amountVnd: Number(bill.amountVnd),
        };
    },
);
