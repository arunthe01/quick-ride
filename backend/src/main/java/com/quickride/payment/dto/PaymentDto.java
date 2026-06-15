package com.quickride.payment.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

public class PaymentDto {

    @Data
    public static class CreateIntentRequest {
        @NotBlank
        private String tripId;
    }

    @Data
    public static class IntentResponse {
        private String paymentId;
        private String tripId;
        private BigDecimal amount;
        private String currency;
        private String provider;
        private boolean stub;
        private String clientSecret;
        private String publishableKey;

        /** Used by idempotency cache (expects {@code getId}). */
        public String getId() {
            return paymentId;
        }
    }

    @Data
    public static class ConfigResponse {
        private String provider;
        private String publishableKey;
        private boolean stub;
    }

    @Data
    public static class PaymentResponse {
        private String id;
        private String tripId;
        private BigDecimal amount;
        private String currency;
        private String paymentMethod;
        private String status;
        private String pspReference;
        private String provider;
    }
}
