/**
 * Seed script cho Firebase Emulator (Auth + Firestore).
 *
 * Cách chạy:
 *   1. firebase emulators:start --only auth,firestore
 *   2. firebase emulators:exec --only auth,firestore "npx ts-node scripts/seed.ts"
 *      (hoặc: npm run build && node lib/../scripts/seed.js tuỳ setup)
 *
 * Lưu ý: Firestore emulator dùng port 8180 vì 8080 trên máy dev đang bị
 * một service hệ thống (AgentService) chiếm — xem firebase.json.
 *
 * Script ép cứng kết nối Emulator — KHÔNG BAO GIỜ trỏ vào production.
 */

// Ép cứng Emulator TRƯỚC khi import firebase-admin để tránh ghi nhầm production.
process.env.FIRESTORE_EMULATOR_HOST = process.env.FIRESTORE_EMULATOR_HOST ?? "127.0.0.1:8180";
process.env.FIREBASE_AUTH_EMULATOR_HOST = process.env.FIREBASE_AUTH_EMULATOR_HOST ?? "127.0.0.1:9099";
process.env.FIREBASE_STORAGE_EMULATOR_HOST = process.env.FIREBASE_STORAGE_EMULATOR_HOST ?? "127.0.0.1:9199";
process.env.GCLOUD_PROJECT = "find-353a4";

import * as admin from "firebase-admin";

admin.initializeApp({ projectId: "find-353a4" });

const db = admin.firestore();
const auth = admin.auth();

const PROJECT_ID = "find-353a4";

interface SeedUser {
    readonly email: string;
    readonly password: string;
    readonly fullName: string;
    readonly phone: string;
    readonly dateOfBirth?: string;
    readonly nationalId?: string;
    readonly role: "CUSTOMER" | "BANK_OFFICER";
    readonly ekycStatus: "UNVERIFIED" | "PENDING" | "VERIFIED";
    readonly address?: string;
}

const USERS: readonly SeedUser[] = [
    {
        email: "customer@find.vn",
        password: "Customer@123",
        fullName: "Nguyễn Văn An",
        phone: "0901234567",
        dateOfBirth: "1985-04-12",
        nationalId: "000000000001",
        role: "CUSTOMER",
        ekycStatus: "VERIFIED",
        address: "12 Nguyễn Huệ, Quận 1, TP.HCM",
    },
    {
        email: "officer@find.vn",
        password: "Officer@123",
        fullName: "Trần Thị Bình",
        phone: "0907654321",
        role: "BANK_OFFICER",
        ekycStatus: "VERIFIED",
    },
];

interface SeedAccount {
    readonly accountNumber: string;
    readonly type: "CHECKING" | "SAVING" | "MORTGAGE";
    readonly balanceVnd: number;
    readonly interestRatePercent?: number;
    readonly mortgagePaymentAmount?: number;
    readonly mortgageCycle?: "BI_WEEKLY" | "MONTHLY";
}

const ACCOUNTS: readonly SeedAccount[] = [
    {
        accountNumber: "101-001-0001",
        type: "CHECKING",
        balanceVnd: 25_500_000,
    },
    {
        accountNumber: "202-002-0002",
        type: "SAVING",
        balanceVnd: 180_000_000,
        interestRatePercent: 5.5,
    },
    {
        accountNumber: "303-003-0003",
        type: "MORTGAGE",
        balanceVnd: 1_250_000_000,
        mortgagePaymentAmount: 12_500_000,
        mortgageCycle: "MONTHLY",
    },
];

// Giao dịch mẫu COMPLETED cho customer — schema Sprint 3 Dev B:
// id, ownerId, accountId, type, direction, amount, counterpartyName, note,
// otpVerified, status, createdAt.
const SAMPLE_TRANSACTIONS = [
    { type: "DEPOSIT", amount: 5_000_000, counterpartyName: "Nạp tiền mặt", note: "Nạp tiền tại quầy", daysAgo: 0 },
    { type: "UTILITY_BILL", amount: 450_000, counterpartyName: "EVN HCMC", note: "Tiền điện tháng 10", daysAgo: 1 },
    { type: "INTERNAL_TRANSFER", amount: 2_000_000, counterpartyName: "Trần Văn Minh", note: "Chuyển tiền mua sắm", daysAgo: 2 },
    { type: "PHONE_TOPUP", amount: 100_000, counterpartyName: "VNPT", note: "Nạp thẻ điện thoại", daysAgo: 3 },
    { type: "WITHDRAW", amount: 1_500_000, counterpartyName: "Rút tiền ATM", note: "Rút tiền mặt", daysAgo: 4 },
    { type: "BOOKING_ECOMMERCE", amount: 320_000, counterpartyName: "Shopee VN", note: "Đơn hàng #84213", daysAgo: 5 },
    { type: "INTERNAL_TRANSFER", amount: 750_000, counterpartyName: "Lê Hoàng Nam", note: "Chia sẻ chi phí", daysAgo: 7 },
    { type: "UTILITY_BILL", amount: 280_000, counterpartyName: "SAWACO", note: "Tiền nước tháng 10", daysAgo: 8 },
    { type: "DEPOSIT", amount: 10_000_000, counterpartyName: "Chuyển khoản lương", note: "Lương tháng 10", daysAgo: 10 },
    { type: "WITHDRAW", amount: 500_000, counterpartyName: "Rút tiền ATM", note: "Rút tiền mặt", daysAgo: 12 },
    { type: "BOOKING_ECOMMERCE", amount: 1_250_000, counterpartyName: "Grab Vietnam", note: "Chuyến xe + đồ ăn", daysAgo: 14 },
    { type: "INTERNAL_TRANSFER", amount: 3_000_000, counterpartyName: "Phạm Thu Hà", note: "Quà tặng sinh nhật", daysAgo: 18 },
];

// Sprint 6 Dev B: schema khớp BankBranch (BranchMapContract) — id = doc id,
// location {latitude, longitude}, openHours, phone.
const BRANCHES = [
    { name: "Chi nhánh Lê Lợi", address: "45 Lê Lợi, Quận 1, TP.HCM", openHours: "08:00 - 17:00 (T2 - T6)", phone: "028 3822 0001", location: { latitude: 10.7725, longitude: 106.704 } },
    { name: "Chi nhánh Nguyễn Huệ", address: "12 Nguyễn Huệ, Quận 1, TP.HCM", openHours: "08:00 - 17:00 (T2 - T6)", phone: "028 3822 0002", location: { latitude: 10.7759, longitude: 106.7055 } },
    { name: "Chi nhánh Bến Thành", address: "20 Trần Hưng Đạo, Quận 1, TP.HCM", openHours: "08:30 - 16:30 (T2 - T6)", phone: "028 3822 0003", location: { latitude: 10.772, longitude: 106.6989 } },
    { name: "Chi nhánh Thảo Điền", address: "88 Quốc Hương, TP. Thủ Đức, TP.HCM", openHours: "08:00 - 16:30 (T2 - T6)", phone: "028 3822 0004", location: { latitude: 10.8032, longitude: 106.7292 } },
    { name: "Chi nhánh Bình Thạnh", address: "150 Xô Viết Nghệ Tĩnh, Quận Bình Thạnh, TP.HCM", openHours: "08:00 - 17:00 (T2 - T6)", phone: "028 3822 0005", location: { latitude: 10.7957, longitude: 106.7105 } },
    { name: "Chi nhánh Quận 7", address: "18 Nguyễn Thị Thập, Quận 7, TP.HCM", openHours: "08:30 - 17:00 (T2 - T6)", phone: "028 3822 0006", location: { latitude: 10.732, longitude: 106.72 } },
];

// Sprint 6 Dev B: hóa đơn Điện/Nước/E-commerce mẫu — doc id = "{CATEGORY}_{customerCode}"
// (inquireUtilityBill tra `${category}_${cleanCode}`). status PENDING → PAID sau thanh toán.
const UTILITY_BILLS = [
    { docId: "ELECTRICITY_PE01001234", category: "ELECTRICITY", customerCode: "PE01001234", providerName: "EVN HCMC", customerName: "NGUYỄN VĂN AN", billingPeriod: "10/2025", amountVnd: 685_000, status: "PENDING" },
    { docId: "ELECTRICITY_PE02005678", category: "ELECTRICITY", customerCode: "PE02005678", providerName: "EVN HCMC", customerName: "TRẦN THỊ BÌNH", billingPeriod: "10/2025", amountVnd: 1_120_000, status: "PENDING" },
    { docId: "WATER_WA098765", category: "WATER", customerCode: "WA098765", providerName: "SAWACO", customerName: "NGUYỄN VĂN AN", billingPeriod: "10/2025", amountVnd: 245_000, status: "PENDING" },
    { docId: "WATER_WA112233", category: "WATER", customerCode: "WA112233", providerName: "SAWACO", customerName: "LÊ MINH CHÂU", billingPeriod: "10/2025", amountVnd: 198_000, status: "PENDING" },
    { docId: "ECOMMERCE_SHOPEE_88442211", category: "ECOMMERCE", customerCode: "SHOPEE_88442211", providerName: "Shopee VN", customerName: "NGUYỄN VĂN AN", billingPeriod: "Đơn hàng #88442211", amountVnd: 356_000, status: "PENDING" },
    { docId: "ECOMMERCE_TIKI_55667788", category: "ECOMMERCE", customerCode: "TIKI_55667788", providerName: "Tiki", customerName: "PHẠM THU HÀ", billingPeriod: "Đơn hàng #55667788", amountVnd: 729_000, status: "PENDING" },
];

// Sprint 6 Dev B: suất chiếu phim mẫu — doc id = showtimeId (vd "SHOW_CGV_001").
// allSeats/bookedSeats dùng cho sơ đồ ghế + khóa ghế nguyên tử trong payUtilityWithOtp.
const MOVIE_SHOWTIMES = [
    {
        docId: "SHOW_CGV_001",
        cinemaName: "CGV Vincom Center",
        movieTitle: "Địa Đạo Tuyệt Chủng",
        showtimeLabel: "Suất 19:30 - Rạp 3",
        ticketPriceVnd: 85_000,
        allSeats: ["A1", "A2", "A3", "A4", "B1", "B2", "B3", "B4", "C1", "C2", "C3", "C4"],
        bookedSeats: ["A1", "B2"],
    },
    {
        docId: "SHOW_GALAXY_002",
        cinemaName: "Galaxy Nguyễn Du",
        movieTitle: "Mai",
        showtimeLabel: "Suất 20:00 - Rạp IMAX",
        ticketPriceVnd: 120_000,
        allSeats: ["D1", "D2", "D3", "D4", "D5", "E1", "E2", "E3", "E4", "E5"],
        bookedSeats: ["D3"],
    },
];

const INTEREST_RATES = [
    { accountType: "SAVING", termMonths: 0, ratePercent: 4.5, description: "Tiết kiệm không kỳ hạn" },
    { accountType: "SAVING", termMonths: 3, ratePercent: 5.5, description: "Tiết kiệm 3 tháng" },
    { accountType: "SAVING", termMonths: 6, ratePercent: 6.0, description: "Tiết kiệm 6 tháng" },
    { accountType: "SAVING", termMonths: 12, ratePercent: 6.5, description: "Tiết kiệm 12 tháng" },
    { accountType: "CHECKING", termMonths: 0, ratePercent: 0.5, description: "Thanh toán không kỳ hạn" },
    { accountType: "MORTGAGE", termMonths: 12, ratePercent: 8.0, description: "Lãi suất vay mua nhà 12 tháng đầu" },
];

// Danh sách ngân hàng hỗ trợ chuyển khoản — khớp interbankSimulator.ts
// (feeVnd chỉ để tham khảo UI; phí thật tính server-side trong initiateTransfer).
const BANKS = [
    { code: "FIND", shortName: "Fin.D", fullName: "Ngân hàng số Fin.D", isInternal: true, flatFeeVnd: 0 },
    { code: "VCB", shortName: "Vietcombank", fullName: "Ngân hàng TMCP Ngoại thương Việt Nam", isInternal: false, flatFeeVnd: 5500 },
    { code: "BIDV", shortName: "BIDV", fullName: "Ngân hàng TMCP Đầu tư và Phát triển Việt Nam", isInternal: false, flatFeeVnd: 5500 },
    { code: "TCB", shortName: "Techcombank", fullName: "Ngân hàng TMCP Kỹ thương Việt Nam", isInternal: false, flatFeeVnd: 0 },
    { code: "OCB", shortName: "OCB", fullName: "Ngân hàng TMCP Phương Đông", isInternal: false, flatFeeVnd: 3300 },
    { code: "MBB", shortName: "MB Bank", fullName: "Ngân hàng TMCP Quân đội", isInternal: false, flatFeeVnd: 3300 },
];

async function upsertAuthUser(user: SeedUser): Promise<string> {
    try {
        const existing = await auth.getUserByEmail(user.email);
        await auth.updateUser(existing.uid, {
            password: user.password,
            emailVerified: true,
            displayName: user.fullName,
        });
        // Custom Claim RBAC — Security Rules v2 đọc request.auth.token.role
        await auth.setCustomUserClaims(existing.uid, { role: user.role });
        return existing.uid;
    } catch {
        const created = await auth.createUser({
            email: user.email,
            password: user.password,
            emailVerified: true,
            displayName: user.fullName,
        });
        await auth.setCustomUserClaims(created.uid, { role: user.role });
        return created.uid;
    }
}

async function main(): Promise<void> {
    console.log(`[seed] Target projectId = ${PROJECT_ID}`);
    console.log(`[seed] Auth emulator    = ${process.env.FIREBASE_AUTH_EMULATOR_HOST}`);
    console.log(`[seed] Firestore emu    = ${process.env.FIRESTORE_EMULATOR_HOST}`);

    const now = admin.firestore.FieldValue.serverTimestamp();
    const uids: Record<string, string> = {};

    // 1. Users (Auth + Firestore mirror)
    for (const user of USERS) {
        const uid = await upsertAuthUser(user);
        uids[user.email] = uid;
        await db.collection("users").doc(uid).set(
            {
                fullName: user.fullName,
                email: user.email,
                phone: user.phone,
                dateOfBirth: user.dateOfBirth ?? null,
                nationalId: user.nationalId ?? null,
                role: user.role,
                ekycStatus: user.ekycStatus,
                ekycFaceImageUrl: null,
                address: user.address ?? null,
                createdAt: now,
                updatedAt: now,
            },
            { merge: true },
        );
        console.log(`[seed] user ${user.email} -> uid=${uid} role=${user.role}`);
    }

    // 2. Accounts cho Customer (3 loại)
    const customerUid = uids["customer@find.vn"];
    for (const account of ACCOUNTS) {
        await db.collection("accounts").doc(account.accountNumber).set(
            {
                ownerId: customerUid,
                accountNumber: account.accountNumber,
                type: account.type,
                balance: account.balanceVnd,
                interestRatePercent: account.interestRatePercent ?? null,
                mortgagePaymentAmount: account.mortgagePaymentAmount ?? null,
                mortgageCycle: account.mortgageCycle ?? null,
                status: "ACTIVE",
                createdAt: now,
                updatedAt: now,
            },
            { merge: true },
        );
        console.log(`[seed] account ${account.accountNumber} (${account.type}) balance=${account.balanceVnd}`);
    }

    // 2b. Transactions mẫu cho customer (lịch sử giao dịch)
    const dayMs = 24 * 60 * 60 * 1000;
    for (const tx of SAMPLE_TRANSACTIONS) {
        const txRef = db.collection("transactions").doc();
        await txRef.set({
            id: txRef.id,
            ownerId: customerUid,
            accountId: "101-001-0001",
            type: tx.type,
            direction: tx.type === "DEPOSIT" ? "CREDIT" : "DEBIT",
            amount: tx.amount,
            counterpartyName: tx.counterpartyName,
            note: tx.note,
            otpVerified: true,
            status: "COMPLETED",
            createdAt: admin.firestore.Timestamp.fromMillis(Date.now() - tx.daysAgo * dayMs),
        });
    }
    console.log(`[seed] transactions: ${SAMPLE_TRANSACTIONS.length}`);

    // 3. Branches tại TP.HCM
    for (const [index, branch] of BRANCHES.entries()) {
        await db.collection("branches").doc(`br-${String(index + 1).padStart(3, "0")}`).set(branch);
    }
    console.log(`[seed] branches: ${BRANCHES.length}`);

    // 4. Interest rates
    for (const [index, rate] of INTEREST_RATES.entries()) {
        await db.collection("interest_rates").doc(`ir-${String(index + 1).padStart(3, "0")}`).set({
            ...rate,
            effectiveFrom: now,
        });
    }
    console.log(`[seed] interest_rates: ${INTEREST_RATES.length}`);

    // 5. Banks hỗ trợ chuyển khoản (Sprint 4)
    for (const bank of BANKS) {
        await db.collection("banks").doc(bank.code).set(bank);
    }
    console.log(`[seed] banks: ${BANKS.length}`);

    // 6. Hóa đơn tiện ích + suất chiếu phim (Sprint 6 Dev B)
    for (const bill of UTILITY_BILLS) {
        const { docId, ...data } = bill;
        await db.collection("utility_bills").doc(docId).set(data);
    }
    console.log(`[seed] utility_bills: ${UTILITY_BILLS.length}`);

    for (const show of MOVIE_SHOWTIMES) {
        const { docId, ...data } = show;
        await db.collection("movie_showtimes").doc(docId).set(data);
    }
    console.log(`[seed] movie_showtimes: ${MOVIE_SHOWTIMES.length}`);

    console.log("[seed] Done.");
}

main()
    .then(() => process.exit(0))
    .catch((error) => {
        console.error("[seed] FAILED:", error);
        process.exit(1);
    });
