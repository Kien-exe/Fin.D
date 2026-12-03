import * as admin from "firebase-admin";
import { Timestamp } from "firebase-admin/firestore";

export interface MonthlyFinancialSummary {
    monthLabel: string;
    totalBalanceVnd: number;
    checkingBalanceVnd: number;
    savingBalanceVnd: number;
    mortgageBalanceVnd: number;
    monthlyIncomeVnd: number;
    monthlyExpenseVnd: number;
    transactionCount: number;
    topExpenseCategory: string;
}

/**
 * Tổng hợp dữ liệu tài chính tháng hiện tại của [uid] — chỉ đọc, chỉ trong
 * phạm vi uid đang đăng nhập (composite index ownerId+createdAt).
 * Trả về bản tóm tắt gọn để đưa vào context Gemini mà không lộ số TK/PII.
 */
export async function buildMonthlySummary(uid: string): Promise<MonthlyFinancialSummary> {
    const db = admin.firestore();
    const now = new Date();
    const startOfMonth = new Date(now.getFullYear(), now.getMonth(), 1, 0, 0, 0, 0);
    const monthLabel = `${String(now.getMonth() + 1).padStart(2, "0")}/${now.getFullYear()}`;

    const [accountsSnap, txSnap] = await Promise.all([
        db.collection("accounts").where("ownerId", "==", uid).get(),
        db
            .collection("transactions")
            .where("ownerId", "==", uid)
            .where("createdAt", ">=", Timestamp.fromDate(startOfMonth))
            .orderBy("createdAt", "desc")
            .limit(200)
            .get(),
    ]);

    let checkingBalanceVnd = 0;
    let savingBalanceVnd = 0;
    let mortgageBalanceVnd = 0;

    for (const doc of accountsSnap.docs) {
        const data = doc.data();
        const bal = Math.max(0, Number(data.balance ?? 0));
        if (data.type === "CHECKING") checkingBalanceVnd += bal;
        else if (data.type === "SAVING") savingBalanceVnd += bal;
        else if (data.type === "MORTGAGE") mortgageBalanceVnd += bal;
    }

    let monthlyIncomeVnd = 0;
    let monthlyExpenseVnd = 0;
    const expenseByType: Record<string, number> = {};

    for (const doc of txSnap.docs) {
        const data = doc.data();
        const amount = Math.max(0, Number(data.amount ?? 0));
        if (data.direction === "CREDIT") {
            monthlyIncomeVnd += amount;
        } else {
            monthlyExpenseVnd += amount;
            const key = String(data.utilityCategory ?? data.type ?? "OTHER");
            expenseByType[key] = (expenseByType[key] ?? 0) + amount;
        }
    }

    let topExpenseCategory = "Chưa có chi tiêu";
    let maxExpense = 0;
    for (const [cat, total] of Object.entries(expenseByType)) {
        if (total > maxExpense) {
            maxExpense = total;
            topExpenseCategory = cat;
        }
    }

    return {
        monthLabel,
        totalBalanceVnd: checkingBalanceVnd + savingBalanceVnd,
        checkingBalanceVnd,
        savingBalanceVnd,
        mortgageBalanceVnd,
        monthlyIncomeVnd,
        monthlyExpenseVnd,
        transactionCount: txSnap.size,
        topExpenseCategory,
    };
}
