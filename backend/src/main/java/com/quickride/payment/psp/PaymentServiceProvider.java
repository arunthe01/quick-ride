package com.quickride.payment.psp;

import java.math.BigDecimal;

/** External payment service provider (Stripe, etc.). */
public interface PaymentServiceProvider {

  String providerName();

  boolean isStub();

  PspIntent createPaymentIntent(String paymentId, String tripId, BigDecimal amount, String currency);

  PspPaymentStatus syncPayment(String pspReference);
}
