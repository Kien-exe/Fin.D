import { onRequest } from "firebase-functions/v2/https";
import Stripe from "stripe";
import { settlePaymentSession } from "./settlePaymentSession";

/**
 * Stripe webhook: xác thực `Stripe-Signature` rồi cộng số dư nguyên tử qua
 * `settlePaymentSession` (idempotent — webhook lặp không cộng 2 lần).
 * Cấu hình endpoint này trong Stripe Dashboard → Webhooks.
 */
export const stripeWebhook = onRequest(
    { region: "asia-southeast1" },
    async (req, res) => {
        const sig = req.headers["stripe-signature"] as string | undefined;
        const webhookSecret = process.env.STRIPE_WEBHOOK_SECRET;
        const stripeKey = process.env.STRIPE_SECRET_KEY;

        if (!webhookSecret || !stripeKey) {
            res.status(500).send("Stripe webhook chưa được cấu hình (thiếu secrets).");
            return;
        }

        let event: Stripe.Event;
        try {
            const stripe = new Stripe(stripeKey, { apiVersion: "2024-06-20" });
            event = stripe.webhooks.constructEvent(req.rawBody, sig ?? "", webhookSecret);
        } catch {
            res.status(400).send("Webhook signature verification failed.");
            return;
        }

        if (event.type === "payment_intent.succeeded") {
            const intent = event.data.object as Stripe.PaymentIntent;
            const sessionId = intent.metadata.sessionId;
            if (sessionId) {
                await settlePaymentSession(sessionId, "SUCCESS", { stripeEventId: event.id });
            }
        } else if (event.type === "payment_intent.payment_failed") {
            const intent = event.data.object as Stripe.PaymentIntent;
            const sessionId = intent.metadata.sessionId;
            if (sessionId) {
                await settlePaymentSession(sessionId, "FAILED", {
                    stripeEventId: event.id,
                    failureReason: intent.last_payment_error?.message ?? "payment_failed",
                });
            }
        }

        res.status(200).json({ received: true });
    },
);
