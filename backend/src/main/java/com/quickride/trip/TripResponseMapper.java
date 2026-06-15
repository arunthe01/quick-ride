package com.quickride.trip;

import com.quickride.common.domain.TripStatus;
import com.quickride.trip.dto.TripDto;
import org.springframework.stereotype.Component;

@Component
public class TripResponseMapper {

    public TripDto.TripResponse toResponse(Trip trip) {
        TripDto.TripResponse response = new TripDto.TripResponse();
        response.setId(trip.getId());
        response.setRideId(trip.getRideId());
        response.setDriverId(trip.getDriverId());
        response.setStatus(trip.getStatus());
        response.setStartedAt(trip.getStartedAt());
        response.setEndedAt(trip.getEndedAt());
        response.setDistanceKm(trip.getDistanceKm());
        response.setDurationMin(trip.getDurationMin());
        response.setSurgeMultiplier(trip.getSurgeMultiplier());
        // Fare is final only after trip ends — not shown during IN_PROGRESS / PAUSED
        if (trip.getStatus() == TripStatus.COMPLETED) {
            response.setFareAmount(trip.getFareAmount());
        }
        return response;
    }
}
