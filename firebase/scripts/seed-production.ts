/**
 * Seed data cho môi trường PRODUCTION find-353a4 (KHÔNG phải emulator).
 *
 * Cách chạy (1 lần duy nhất, sau khi đã có service-account key):
 *   1. Tải key: Firebase Console → Project find-353a4 → Project Settings
 *      → Service Accounts → "Generate new private key" → lưu file JSON.
 *   2. Di chuyển file vào firebase/ và ĐỔI TÊN thành service-account-find.json
 *      (tên này đã nằm trong .gitignore — TUYỆT ĐỐI không commit).
 *   3. PowerShell:
 *        $env:GOOGLE_APPLICATION_CREDENTIALS = "D:\fin.d\Fin.D\firebase\service-account-find.json"
 *        cd D:\fin.d\Fin.D\firebase
 *        npx ts-node scripts/seed-production.ts
 *
 * Script KHÔNG set biến emulator — admin SDK tự dùng Application Default
 * Credentials từ service-account key.
 *
 * Tài khoản tạo ra:
 *   - customer@find.vn / Customer@123        (CUSTOMER, 3 tài khoản)
 *   - officer@find.vn   / Officer@123         (BANK_OFFICER)
 *   - officer.admin@find.vn / FinD@Officer2026! (BANK_OFFICER admin)
 *   - ~12 giao dịch mẫu COMPLETED cho customer (để test màn lịch sử)
 */

if (!process.env.GOOGLE_APPLICATION_CREDENTIALS) {
    throw new Error(
        "Thiếu GOOGLE_APPLICATION_CREDENTIALS. " +
            "Tải service-account key từ Firebase Console rồi set biến môi trường trước khi chạy.",
    );
}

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
    {
        email: "officer.admin@find.vn",
        password: "FinD@Officer2026!",
        fullName: "Trần Thu Hà",
        phone: "0909000111",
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

const BRANCHES = [
    { name: "Chi nhánh Lê Lợi", address: "45 Lê Lợi, Quận 1, TP.HCM", lat: 10.7725, lng: 106.704, phone: "028 3822 0001" },
    { name: "Chi nhánh Nguyễn Huệ", address: "12 Nguyễn Huệ, Quận 1, TP.HCM", lat: 10.7759, lng: 106.7055, phone: "028 3822 0002" },
    { name: "Chi nhánh Bến Thành", address: "20 Trần Hưng Đạo, Quận 1, TP.HCM", lat: 10.772, lng: 106.6989, phone: "028 3822 0003" },
    { name: "Chi nhánh Thảo Điền", address: "88 Quốc Hương, TP. Thủ Đức, TP.HCM", lat: 10.8032, lng: 106.7292, phone: "028 3822 0004" },
    { name: "Chi nhánh Bình Thạnh", address: "150 Xô Viết Nghệ Tĩnh, Quận Bình Thạnh, TP.HCM", lat: 10.7957, lng: 106.7105, phone: "028 3822 0005" },
];

const INTEREST_RATES = [
    { accountType: "SAVING", termMonths: 0, ratePercent: 4.5, description: "Tiết kiệm không kỳ hạn" },
    { accountType: "SAVING", termMonths: 3, ratePercent: 5.5, description: "Tiết kiệm 3 tháng" },
    { accountType: "SAVING", termMonths: 6, ratePercent: 6.0, description: "Tiết kiệm 6 tháng" },
    { accountType: "SAVING", termMonths: 12, ratePercent: 6.5, description: "Tiết kiệm 12 tháng" },
    { accountType: "CHECKING", termMonths: 0, ratePercent: 0.5, description: "Thanh toán không kỳ hạn" },
    { accountType: "MORTGAGE", termMonths: 12, ratePercent: 8.0, description: "Lãi suất vay mua nhà 12 tháng đầu" },
];

// Danh sách ngân hàng hỗ trợ chuyển khoản — khớp interbankSimulator.ts (Sprint 4).
const BANKS = [
    { code: "FIND", shortName: "Fin.D", fullName: "Ngân hàng số Fin.D", isInternal: true, flatFeeVnd: 0 },
    { code: "VCB", shortName: "Vietcombank", fullName: "Ngân hàng TMCP Ngoại thương Việt Nam", isInternal: false, flatFeeVnd: 5500 },
    { code: "BIDV", shortName: "BIDV", fullName: "Ngân hàng TMCP Đầu tư và Phát triển Việt Nam", isInternal: false, flatFeeVnd: 5500 },
    { code: "TCB", shortName: "Techcombank", fullName: "Ngân hàng TMCP Kỹ thương Việt Nam", isInternal: false, flatFeeVnd: 0 },
    { code: "OCB", shortName: "OCB", fullName: "Ngân hàng TMCP Phương Đông", isInternal: false, flatFeeVnd: 3300 },
    { code: "MBB", shortName: "MB Bank", fullName: "Ngân hàng TMCP Quân đội", isInternal: false, flatFeeVnd: 3300 },
];

// Giao dịch mẫu COMPLETED cho customer — phục vụ màn Lịch sử giao dịch.
// Schema Sprint 3 Dev B: id, ownerId, accountId, type, direction, amount,
// counterpartyName, note, otpVerified, status, createdAt.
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
    console.log(`[seed-prod] Target projectId = ${PROJECT_ID}`);
    console.log(`[seed-prod] ⚠️  ĐANG GHI VÀO PRODUCTION — không phải emulator.`);

    const now = admin.firestore.FieldValue.serverTimestamp();
    const uids: Record<string, string> = {};

    // 1. Users (Auth + Firestore mirror)
    for (const user of USERS) {
        const uid = await upsertAuthUser(user);
        uids[user.email] = uid;
        await db.collection("users").doc(uid).set(
            {
                uid,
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
        console.log(`[seed-prod] user ${user.email} -> uid=${uid} role=${user.role}`);
    }

    // 2. Accounts cho Customer (3 loại)
    const customerUid = uids["customer@find.vn"];
    const accountDocIds: Record<string, string> = {};
    for (const account of ACCOUNTS) {
        const ref = db.collection("accounts").doc(account.accountNumber);
        accountDocIds[account.type] = ref.id;
        await ref.set(
            {
                id: ref.id,
                ownerId: customerUid,
                accountNumber: account.accountNumber,
                accountNumberDisplay: account.accountNumber,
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
        console.log(`[seed-prod] account ${account.accountNumber} (${account.type}) balance=${account.balanceVnd}`);
    }

    // 3. Transactions mẫu cho customer (lịch sử giao dịch)
    const dayMs = 24 * 60 * 60 * 1000;
    for (const [index, tx] of SAMPLE_TRANSACTIONS.entries()) {
        const txRef = db.collection("transactions").doc();
        await txRef.set({
            id: txRef.id,
            ownerId: customerUid,
            accountId: accountDocIds["CHECKING"],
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
    console.log(`[seed-prod] transactions: ${SAMPLE_TRANSACTIONS.length}`);

    // 4. Branches tại TP.HCM
    for (const [index, branch] of BRANCHES.entries()) {
        await db.collection("branches").doc(`br-${String(index + 1).padStart(3, "0")}`).set(branch);
    }
    console.log(`[seed-prod] branches: ${BRANCHES.length}`);

    // 5. Interest rates
    for (const [index, rate] of INTEREST_RATES.entries()) {
        await db.collection("interest_rates").doc(`ir-${String(index + 1).padStart(3, "0")}`).set({
            ...rate,
            effectiveFrom: now,
        });
    }
    console.log(`[seed-prod] interest_rates: ${INTEREST_RATES.length}`);

    // 6. Banks hỗ trợ chuyển khoản (Sprint 4)
    for (const bank of BANKS) {
        await db.collection("banks").doc(bank.code).set(bank);
    }
    console.log(`[seed-prod] banks: ${BANKS.length}`);

    console.log("[seed-prod] Done.");
}

main()
    .then(() => process.exit(0))
    .catch((error) => {
        console.error("[seed-prod] FAILED:", error);
        process.exit(1);
    });
