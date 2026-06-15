package com.quickride.driver.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

public class DriverDto {

    @Data
    public static class LocationUpdateRequest {
        @NotNull @DecimalMin("-90") @DecimalMax("90")
        private Double latitude;

        @NotNull @DecimalMin("-180") @DecimalMax("180")
        private Double longitude;
    }

    @Data
    public static class AcceptRideRequest {
        @NotNull
        private String rideId;
    }

    @Data
    public static class DriverResponse {
        private String id;
        private String name;
        private String region;
        private String tier;
        private String status;
        private Double latitude;
        private Double longitude;
    }

    /** Ride offer waiting for this driver to accept or decline. */
    @Data
    public static class PendingOfferResponse {
        private String rideId;
        private double pickupLat;
        private double pickupLng;
        private double destLat;
        private double destLng;
        private String tier;
        private BigDecimal estimatedFare;
        private long offerTimeoutMs;
        private Instant expiresAt;
    }
}
