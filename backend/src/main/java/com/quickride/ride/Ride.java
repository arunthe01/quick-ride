package com.quickride.ride;

import com.quickride.common.domain.RideStatus;
import com.quickride.common.domain.VehicleTier;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "rides")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Ride {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "rider_id", nullable = false, length = 36)
    private String riderId;

    @Column(name = "pickup_lat", nullable = false)
    private double pickupLat;

    @Column(name = "pickup_lng", nullable = false)
    private double pickupLng;

    @Column(name = "dest_lat", nullable = false)
    private double destLat;

    @Column(name = "dest_lng", nullable = false)
    private double destLng;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VehicleTier tier;

    @Column(name = "payment_method", nullable = false, length = 30)
    private String paymentMethod;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RideStatus status;

    @Column(name = "surge_multiplier", nullable = false)
    private double surgeMultiplier;

    @Column(name = "assigned_driver_id", length = 36)
    private String assignedDriverId;

    @Column(nullable = false, length = 50)
    private String region;

    @Column(name = "scheduled_at")
    private Instant scheduledAt;

    @Column(name = "idempotency_key", length = 64)
    private String idempotencyKey;

    @Column(name = "offer_expires_at")
    private Instant offerExpiresAt;

    @Column(name = "match_attempts", nullable = false)
    private int matchAttempts;

    @Version
    @Column(nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void prePersist() {
        if (id == null) id = UUID.randomUUID().toString();
        Instant now = Instant.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
        if (status == null) status = RideStatus.REQUESTED;
        if (tier == null) tier = VehicleTier.STANDARD;
        if (surgeMultiplier == 0) surgeMultiplier = 1.0;
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
    }
}
