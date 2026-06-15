package com.quickride.trip;

import com.quickride.auth.ForbiddenException;
import com.quickride.auth.UserRole;
import com.quickride.auth.AuthUser;
import com.quickride.common.exception.ResourceNotFoundException;
import com.quickride.ride.Ride;
import com.quickride.ride.RideRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class TripAuthorization {

    private final TripRepository tripRepository;
    private final RideRepository rideRepository;

    public Trip loadTrip(String tripId) {
        return tripRepository.findById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip not found: " + tripId));
    }

    public void requireDriver(Trip trip, String driverId) {
        if (!trip.getDriverId().equals(driverId)) {
            throw new ForbiddenException("Driver access denied");
        }
    }

    public void requireRider(Trip trip, String riderId) {
        Ride ride = loadRide(trip.getRideId());
        if (!ride.getRiderId().equals(riderId)) {
            throw new ForbiddenException("Cannot access another rider's trip");
        }
    }

    public void requireParticipant(Trip trip, AuthUser user) {
        if (user.role() == UserRole.DRIVER) {
            requireDriver(trip, user.userId());
        } else {
            requireRider(trip, user.userId());
        }
    }

    private Ride loadRide(String rideId) {
        return rideRepository.findById(rideId)
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found: " + rideId));
    }
}
