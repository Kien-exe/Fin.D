import * as nodemailer from "nodemailer";

export interface SendOtpEmailParams {
    readonly toEmail: string;
    readonly otpCode: string;
    readonly txnId: string;
    readonly amountVnd?: number;
}

/**
 * Gửi OTP qua Email (SMTP). Credentials đọc từ env / Firebase Secrets —
 * KHÔNG hardcode. Trên Emulator (hoặc thiếu SMTP config) chỉ log ra console
 * để Dev test tức thì, không spam hộp thư thật.
 */
export async function sendOtpEmail(params: SendOtpEmailParams): Promise<void> {
    if (process.env.FUNCTIONS_EMULATOR === "true" || !process.env.SMTP_USER || !process.env.SMTP_PASS) {
        const amountText =
            params.amountVnd != null ? ` | Amount=${params.amountVnd}VND` : "";
        console.log(
            `[Fin.D Emulator OTP] Email=${params.toEmail} | Txn=${params.txnId}${amountText} | OTP=${params.otpCode}`,
        );
        return;
    }

    const transporter = nodemailer.createTransport({
        host: process.env.SMTP_HOST ?? "smtp.gmail.com",
        port: Number(process.env.SMTP_PORT ?? 465),
        secure: true,
        auth: {
            user: process.env.SMTP_USER,
            pass: process.env.SMTP_PASS,
        },
    });

    const amountText =
        params.amountVnd != null
            ? new Intl.NumberFormat("vi-VN").format(params.amountVnd)
            : null;

    await transporter.sendMail({
        from: `"Fin.D Digital Banking" <${process.env.SMTP_USER}>`,
        to: params.toEmail,
        subject: `[Fin.D] Mã xác thực OTP${amountText ? ` giao dịch ${amountText} ₫` : ""}`,
        html: `
      <div style="font-family: Inter, Arial, sans-serif; max-width: 480px; margin: 0 auto;">
        <h2 style="color: #0F172A;">Xác thực giao dịch Fin.D</h2>
        <p>Mã OTP cho giao dịch${amountText ? ` <strong>${amountText} ₫</strong>` : ""} (Mã phiên: <code>${params.txnId.slice(0, 12)}</code>):</p>
        <div style="font-family: 'JetBrains Mono', monospace; font-size: 28px; font-weight: bold; letter-spacing: 6px; color: #059669; padding: 12px 0;">
          ${params.otpCode}
        </div>
        <p style="color: #64748B; font-size: 12px;">Mã có hiệu lực trong 60 giây. Tuyệt đối không chia sẻ mã này cho bất kỳ ai.</p>
      </div>
    `,
    });
}
