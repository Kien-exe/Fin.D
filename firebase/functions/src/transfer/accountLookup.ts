import * as admin from "firebase-admin";

/**
 * Chuẩn hóa số tài khoản: client gửi digits-only ("1010010001"), còn doc
 * `accounts` dùng dạng có gạch ("101-001-0001"). Sinh mọi candidate để tra cứu.
 */
export function accountNumberCandidates(raw: string): string[] {
    const trimmed = raw.trim();
    const digits = trimmed.replace(/\D/g, "");
    const candidates = new Set<string>([trimmed, digits]);
    // Pattern nội bộ Fin.D: NNN-NNN-NNNN (10 chữ số)
    if (digits.length === 10) {
        candidates.add(`${digits.slice(0, 3)}-${digits.slice(3, 6)}-${digits.slice(6)}`);
    }
    candidates.delete("");
    return [...candidates];
}

/** Tìm doc `accounts` theo số tài khoản (thử mọi định dạng candidate). */
export async function findAccountByNumber(
    db: admin.firestore.Firestore,
    rawAccountNumber: string,
): Promise<admin.firestore.QueryDocumentSnapshot | null> {
    for (const candidate of accountNumberCandidates(rawAccountNumber)) {
        const snap = await db
            .collection("accounts")
            .where("accountNumber", "==", candidate)
            .limit(1)
            .get();
        if (!snap.empty) return snap.docs[0];
    }
    return null;
}
