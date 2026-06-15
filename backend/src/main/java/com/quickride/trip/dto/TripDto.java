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
        private Instant pausedAt;
        private Instant endedAt;
        private Double distanceKm;
        private Double durationMin;
        private BigDecimal fareAmount;
        private BigDecimal estimatedFare;
        private double surgeMultiplier;
    }

    @Data
    public static class TripReceiptResponse {
        private String receiptId;
        private String tripId;
        private String rideId;
        private String driverId;
        private String driverName;
        private Instant startedAt;
        private Instant endedAt;
        private double pickupLat;
        private double pickupLng;
        private double destLat;
        private double destLng;
        private Double distanceKm;
        private Double durationMin;
        private BigDecimal fareAmount;
        private String currency;
        private double surgeMultiplier;
        private String paymentStatus;
        private String paymentId;
    }

    @Data
    public static class TripHistoryItem {
        private String tripId;
        private String rideId;
        private TripStatus status;
        private Instant startedAt;
        private Instant endedAt;
        private Double distanceKm;
        private Double durationMin;
        private BigDecimal fareAmount;
        private double pickupLat;
        private double pickupLng;
        private double destLat;
        private double destLng;
        private String driverId;
        private String driverName;
        private String riderId;
        private String riderName;
        private String paymentStatus;
    }
}
