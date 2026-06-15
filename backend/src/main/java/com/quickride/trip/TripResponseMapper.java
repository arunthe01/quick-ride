package com.quickride.trip;

import com.quickride.common.domain.TripStatus;
import com.quickride.ride.Ride;
import com.quickride.ride.RideRepository;
import com.quickride.trip.dto.TripDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@RequiredArgsConstructor
public class TripResponseMapper {

    private final RideRepository rideRepository;
    private final com.quickride.pricing.SurgePricingService surgePricingService;

    public TripDto.TripResponse toResponse(Trip trip) {
        TripDto.TripResponse response = new TripDto.TripResponse();
        response.setId(trip.getId());
        response.setRideId(trip.getRideId());
        response.setDriverId(trip.getDriverId());
        response.setStatus(trip.getStatus());
        response.setStartedAt(trip.getStartedAt());
        response.setPausedAt(trip.getPausedAt());
        response.setEndedAt(trip.getEndedAt());
        response.setDistanceKm(trip.getDistanceKm());
        response.setDurationMin(trip.getDurationMin());
        response.setSurgeMultiplier(trip.getSurgeMultiplier());

        if (trip.getStatus() == TripStatus.COMPLETED) {
            response.setFareAmount(trip.getFareAmount());
        } else {
            rideRepository.findById(trip.getRideId()).ifPresent(ride ->
                    response.setEstimatedFare(estimateFare(ride, trip.getSurgeMultiplier())));
        }
        return response;
    }

    private BigDecimal estimateFare(Ride ride, double surge) {
        return surgePricingService.estimateFare(
                ride.getPickupLat(), ride.getPickupLng(),
                ride.getDestLat(), ride.getDestLng(), surge);
    }
}
