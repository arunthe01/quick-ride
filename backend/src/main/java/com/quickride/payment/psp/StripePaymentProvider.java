package com.quickride.payment.psp;

import com.quickride.payment.config.StripeProperties;
import com.stripe.Stripe;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.param.PaymentIntentCreateParams;
import lombok.RequiredArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;

@RequiredArgsConstructor
public class StripePaymentProvider implements PaymentServiceProvider {

  private final StripeProperties properties;

  @Override
  public String providerName() {
    return "stripe";
  }

  @Override
  public boolean isStub() {
    return false;
  }

  @Override
  public PspIntent createPaymentIntent(String paymentId, String tripId, BigDecimal amount, String currency) {
    ensureApiKey();
    try {
      long amountCents = amount.multiply(BigDecimal.valueOf(100))
              .setScale(0, RoundingMode.HALF_UP)
              .longValueExact();

      PaymentIntentCreateParams params = PaymentIntentCreateParams.builder()
              .setAmount(amountCents)
              .setCurrency(currency.toLowerCase())
              .putMetadata("paymentId", paymentId)
              .putMetadata("tripId", tripId)
              .setAutomaticPaymentMethods(
                      PaymentIntentCreateParams.AutomaticPaymentMethods.builder()
                              .setEnabled(true)
                              .build())
              .build();

      PaymentIntent intent = PaymentIntent.create(params);
      return new PspIntent(intent.getId(), intent.getClientSecret(), false);
    } catch (StripeException | ArithmeticException e) {
      throw new IllegalStateException("Stripe payment intent failed: " + e.getMessage(), e);
    }
  }

  @Override
  public PspPaymentStatus syncPayment(String pspReference) {
    ensureApiKey();
    try {
      PaymentIntent intent = PaymentIntent.retrieve(pspReference);
      return mapStatus(intent.getStatus());
    } catch (StripeException e) {
      throw new IllegalStateException("Stripe sync failed: " + e.getMessage(), e);
    }
  }

  private void ensureApiKey() {
    Stripe.apiKey = properties.getSecretKey();
  }

  private static PspPaymentStatus mapStatus(String stripeStatus) {
    return switch (stripeStatus) {
      case "succeeded" -> PspPaymentStatus.COMPLETED;
      case "canceled" -> PspPaymentStatus.FAILED;
      default -> PspPaymentStatus.PROCESSING;
    };
  }
}
