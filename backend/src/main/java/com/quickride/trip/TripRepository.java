package com.quickride.trip;

import com.quickride.common.domain.TripStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TripRepository extends JpaRepository<Trip, String> {
    Optional<Trip> findByRideId(String rideId);

    Optional<Trip> findFirstByDriverIdAndStatusInOrderByCreatedAtDesc(
            String driverId, Collection<TripStatus> statuses);

    List<Trip> findByDriverIdAndStatusOrderByEndedAtDesc(String driverId, TripStatus status, Pageable pageable);

    @Query("""
            SELECT t FROM Trip t
            JOIN Ride r ON t.rideId = r.id
            WHERE r.riderId = :riderId AND t.status = :status
            ORDER BY t.endedAt DESC
            """)
    List<Trip> findCompletedTripsForRider(
            @Param("riderId") String riderId,
            @Param("status") TripStatus status,
            Pageable pageable);
}
