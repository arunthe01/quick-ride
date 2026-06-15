package com.quickride.payment.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "quickride.stripe")
@Getter
@Setter
public class StripeProperties {
  private String secretKey = "";
  private String publishableKey = "";
  private String webhookSecret = "";

  public boolean isConfigured() {
    return secretKey != null && !secretKey.isBlank();
  }
}
