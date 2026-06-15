package com.quickride.ride;

import com.quickride.pricing.SurgePricingService;
import com.quickride.ride.dto.RideDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RideResponseMapper {

    private final SurgePricingService surgePricingService;

    public RideDto.RideResponse toResponse(Ride ride) {
        RideDto.RideResponse response = new RideDto.RideResponse();
        response.setId(ride.getId());
        response.setRiderId(ride.getRiderId());
        response.setPickupLat(ride.getPickupLat());
        response.setPickupLng(ride.getPickupLng());
        response.setDestLat(ride.getDestLat());
        response.setDestLng(ride.getDestLng());
        response.setTier(ride.getTier());
        response.setPaymentMethod(ride.getPaymentMethod());
        response.setStatus(ride.getStatus());
        response.setSurgeMultiplier(ride.getSurgeMultiplier());
        response.setAssignedDriverId(ride.getAssignedDriverId());
        response.setRegion(ride.getRegion());
        response.setScheduledAt(ride.getScheduledAt());
        response.setCreatedAt(ride.getCreatedAt());
        response.setEstimatedFare(surgePricingService.estimateFare(
                ride.getPickupLat(), ride.getPickupLng(),
                ride.getDestLat(), ride.getDestLng(),
                ride.getSurgeMultiplier()));
        return response;
    }
}
