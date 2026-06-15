package com.quickride.trip.dto;

import com.quickride.common.domain.TripStatus;
import jakarta.validation.constraints.DecimalMin;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

public class TripDto {

    @Data
    public static class EndTripRequest {
        @DecimalMin("0")
        private Double distanceKm;

        @DecimalMin("0")
        private Double durationMin;
    }

    @Data
    public static class TripResponse {
        private String id;
        private String rideId;
        private String driverId;
        private TripStatus status;
        private Instant startedAt;
        private Instant endedAt;
        private Double distanceKm;
        private Double durationMin;
        private BigDecimal fareAmount;
        private double surgeMultiplier;
    }
}
