package com.quickride.payment.psp;

import java.math.BigDecimal;
import java.util.UUID;

/** Local fallback when Stripe keys are not configured. */
public class StubPaymentProvider implements PaymentServiceProvider {

  @Override
  public String providerName() {
    return "stub";
  }

  @Override
  public boolean isStub() {
    return true;
  }

  @Override
  public PspIntent createPaymentIntent(String paymentId, String tripId, BigDecimal amount, String currency) {
    String ref = "STUB-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    return new PspIntent(ref, null, true);
  }

  @Override
  public PspPaymentStatus syncPayment(String pspReference) {
    return PspPaymentStatus.COMPLETED;
  }
}
