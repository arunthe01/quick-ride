package com.quickride.payment.psp;

import com.quickride.payment.config.StripeProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PaymentProviderConfig {

  @Bean
  PaymentServiceProvider paymentServiceProvider(StripeProperties stripeProperties) {
    if (stripeProperties.isConfigured()) {
      return new StripePaymentProvider(stripeProperties);
    }
    return new StubPaymentProvider();
  }
}
