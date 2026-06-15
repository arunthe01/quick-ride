import { useState } from "react";
import { loadStripe } from "@stripe/stripe-js";
import {
  Elements,
  PaymentElement,
  useElements,
  useStripe,
} from "@stripe/react-stripe-js";
import * as api from "@/shared/api/client";
import type { Payment, PaymentIntent } from "@/shared/types";

function StripePayForm({
  intent,
  onPaid,
  onError,
}: {
  intent: PaymentIntent;
  onPaid: (payment: Payment) => void;
  onError: (message: string) => void;
}) {
  const stripe = useStripe();
  const elements = useElements();
  const [busy, setBusy] = useState(false);

  async function submit(e: React.FormEvent) {
    e.preventDefault();
    if (!stripe || !elements || !intent.clientSecret) return;

    setBusy(true);
    onError("");
    try {
      const { error } = await stripe.confirmPayment({
        elements,
        confirmParams: { return_url: window.location.href },
        redirect: "if_required",
      });
      if (error) {
        onError(error.message ?? "Payment failed");
        return;
      }
      const payment = await api.syncPayment(intent.paymentId);
      onPaid(payment);
    } catch (err) {
      onError(err instanceof Error ? err.message : "Payment failed");
    } finally {
      setBusy(false);
    }
  }

  return (
    <form onSubmit={submit} className="qr-stripe-form">
      <PaymentElement />
      <button type="submit" className="qr-btn primary" disabled={!stripe || busy}>
        {busy ? "Processing…" : `Pay $${intent.amount.toFixed(2)}`}
      </button>
    </form>
  );
}

export function PaymentCheckout({
  intent,
  onPaid,
  onError,
}: {
  intent: PaymentIntent;
  onPaid: (payment: Payment) => void;
  onError: (message: string) => void;
}) {
  if (intent.stub || !intent.clientSecret || !intent.publishableKey) {
    return null;
  }

  const stripePromise = loadStripe(intent.publishableKey);

  return (
    <Elements
      stripe={stripePromise}
      options={{ clientSecret: intent.clientSecret, appearance: { theme: "stripe" } }}
    >
      <StripePayForm intent={intent} onPaid={onPaid} onError={onError} />
    </Elements>
  );
}
