package com.quickride.trip;

import com.quickride.common.domain.TripStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.Optional;

public interface TripRepository extends JpaRepository<Trip, String> {
    Optional<Trip> findByRideId(String rideId);

    Optional<Trip> findFirstByDriverIdAndStatusInOrderByCreatedAtDesc(
            String driverId, Collection<TripStatus> statuses);
}
