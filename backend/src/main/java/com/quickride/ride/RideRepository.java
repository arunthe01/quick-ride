package com.quickride.ride;

import com.quickride.common.domain.RideStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface RideRepository extends JpaRepository<Ride, String> {

    Optional<Ride> findByIdempotencyKey(String idempotencyKey);

    @Query("SELECT r FROM Ride r WHERE r.status = :status AND r.scheduledAt IS NOT NULL AND r.scheduledAt <= :now")
    List<Ride> findScheduledRidesReady(@Param("status") RideStatus status, @Param("now") Instant now);

    @Query("SELECT r FROM Ride r WHERE r.status = :status AND r.offerExpiresAt IS NOT NULL AND r.offerExpiresAt <= :now")
    List<Ride> findExpiredAssignedRides(@Param("status") RideStatus status, @Param("now") Instant now);

    List<Ride> findByAssignedDriverIdAndStatusOrderByCreatedAtAsc(
            String assignedDriverId, RideStatus status);

    Optional<Ride> findFirstByAssignedDriverIdAndStatusOrderByCreatedAtDesc(
            String assignedDriverId, RideStatus status);
}
