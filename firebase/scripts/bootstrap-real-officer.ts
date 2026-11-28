/**
 * Bootstrap Bank Officer đầu tiên trên môi trường THẬT find-353a4.
 *
 * Chạy 1 lần duy nhất:
 *   $env:GOOGLE_APPLICATION_CREDENTIALS = "D:\path\to\service-account-find.json"
 *   npx ts-node scripts/bootstrap-real-officer.ts
 *
 * TUYỆT ĐỐI không commit file service-account*.json lên Git (đã thêm .gitignore).
 * Script này KHÔNG ép emulator — chỉ dùng khi trỏ project thật.
 */

import * as admin from "firebase-admin";

if (!process.env.GOOGLE_APPLICATION_CREDENTIALS) {
    throw new Error("Thiếu biến môi trường GOOGLE_APPLICATION_CREDENTIALS trỏ tới Service Account Key.");
}

admin.initializeApp({ projectId: "find-353a4" });
const auth = admin.auth();
const db = admin.firestore();

async function bootstrapOfficer(): Promise<void> {
    const email = "officer.admin@find.vn";
    const password = "FinD@Officer2026!";

    let userRecord: admin.auth.UserRecord;
    try {
        userRecord = await auth.getUserByEmail(email);
    } catch {
        userRecord = await auth.createUser({
            email,
            password,
            displayName: "Trần Thu Hà (Bank Officer)",
        });
    }

    // Gán Custom Claim BANK_OFFICER bắt buộc cho RBAC & firestore.rules
    await auth.setCustomUserClaims(userRecord.uid, { role: "BANK_OFFICER" });

    await db.collection("users").doc(userRecord.uid).set(
        {
            uid: userRecord.uid,
            role: "BANK_OFFICER",
            fullName: "Trần Thu Hà",
            email,
            phone: "0909000111",
            ekycStatus: "VERIFIED",
            updatedAt: admin.firestore.FieldValue.serverTimestamp(),
        },
        { merge: true },
    );

    console.log(`Bootstrap BANK_OFFICER thành công trên find-353a4 — UID: ${userRecord.uid}`);
}

bootstrapOfficer().catch((err) => {
    console.error(err);
    process.exit(1);
});
