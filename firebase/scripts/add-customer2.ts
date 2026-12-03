process.env.FIRESTORE_EMULATOR_HOST = "127.0.0.1:8180";
process.env.FIREBASE_AUTH_EMULATOR_HOST = "127.0.0.1:9099";
process.env.GCLOUD_PROJECT = "find-353a4";
import * as admin from "firebase-admin";
admin.initializeApp({ projectId: "find-353a4" });
const db = admin.firestore();
const auth = admin.auth();

async function main() {
    let uid: string;
    try {
        const existing = await auth.getUserByEmail("customer2@find.vn");
        uid = existing.uid;
        await auth.updateUser(uid, { password: "Customer2@123" });
    } catch {
        const created = await auth.createUser({
            email: "customer2@find.vn",
            password: "Customer2@123",
            displayName: "Lê Minh Châu",
        });
        uid = created.uid;
    }
    await auth.setCustomUserClaims(uid, { role: "CUSTOMER" });
    const now = admin.firestore.FieldValue.serverTimestamp();
    await db.collection("users").doc(uid).set({
        uid,
        email: "customer2@find.vn",
        fullName: "Lê Minh Châu",
        phone: "0901234567",
        dateOfBirth: "1990-09-08",
        nationalId: "000000000002",
        role: "CUSTOMER",
        ekycStatus: "VERIFIED",
        createdAt: now,
        updatedAt: now,
    }, { merge: true });
    await db.collection("accounts").doc("104-004-0004").set({
        id: "104-004-0004",
        accountNumber: "104-004-0004",
        accountNumberDisplay: "104-004-0004",
        ownerId: uid,
        type: "CHECKING",
        balance: 50000000,
        currency: "VND",
        status: "ACTIVE",
        interestRatePercent: null,
        createdAt: now,
        updatedAt: now,
    }, { merge: true });
    console.log("customer2 uid=", uid);
    process.exit(0);
}
main().catch((e) => { console.error(e); process.exit(1); });
