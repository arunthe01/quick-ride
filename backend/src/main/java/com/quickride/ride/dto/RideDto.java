package com.quickride.ride.dto;

import com.quickride.common.domain.RideStatus;
import com.quickride.common.domain.VehicleTier;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.time.Instant;

public class RideDto {

    @Data
    public static class CreateRideRequest {
        @NotBlank
        private String riderId;

        @NotNull @DecimalMin("-90") @DecimalMax("90")
        private Double pickupLat;

        @NotNull @DecimalMin("-180") @DecimalMax("180")
        private Double pickupLng;

        @NotNull @DecimalMin("-90") @DecimalMax("90")
        private Double destLat;

        @NotNull @DecimalMin("-180") @DecimalMax("180")
        private Double destLng;

        @NotNull
        private VehicleTier tier;

        @NotBlank
        private String paymentMethod;

        private Instant scheduledAt;
    }

    @Data
    public static class RideResponse {
        private String id;
        private String riderId;
        private double pickupLat;
        private double pickupLng;
        private double destLat;
        private double destLng;
        private VehicleTier tier;
        private String paymentMethod;
        private RideStatus status;
        private double surgeMultiplier;
        private String assignedDriverId;
        private String region;
        private Instant scheduledAt;
        private Instant createdAt;
        private java.math.BigDecimal estimatedFare;
    }
}
