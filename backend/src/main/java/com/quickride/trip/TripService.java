package com.quickride.trip;

import com.quickride.cache.DriverStateCache;
import com.quickride.common.domain.DriverStatus;
import com.quickride.common.domain.TripStatus;
import com.quickride.common.exception.InvalidStateTransitionException;
import com.quickride.common.exception.ResourceNotFoundException;
import com.quickride.common.util.GeoUtils;
import com.quickride.driver.Driver;
import com.quickride.driver.DriverRepository;
import com.quickride.matching.DriverMatchingService;
import com.quickride.notification.NotificationService;
import com.quickride.pricing.SurgePricingService;
import com.quickride.ride.Ride;
import com.quickride.ride.RideRepository;
import com.quickride.ride.RideService;
import com.quickride.trip.dto.TripDto;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class TripService {

    private static final Logger log = LoggerFactory.getLogger(TripService.class);

    private final TripRepository tripRepository;
    private final RideRepository rideRepository;
    private final DriverRepository driverRepository;
    private final SurgePricingService surgePricingService;
    private final RideService rideService;
    private final DriverMatchingService matchingService;
    private final DriverStateCache driverStateCache;
    private final NotificationService notificationService;
    private final TripResponseMapper tripMapper;

    @Transactional
    public TripDto.TripResponse endTrip(String tripId, TripDto.EndTripRequest request) {
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip not found: " + tripId));

        if (trip.getStatus() != TripStatus.IN_PROGRESS && trip.getStatus() != TripStatus.PAUSED) {
            throw new InvalidStateTransitionException("Trip cannot be ended from status: " + trip.getStatus());
        }

        Ride ride = rideRepository.findById(trip.getRideId())
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found"));

        double distanceKm = GeoUtils.haversineKm(
                ride.getPickupLat(), ride.getPickupLng(), ride.getDestLat(), ride.getDestLng());
        double durationMin = GeoUtils.estimateDurationMinutes(distanceKm);
        BigDecimal fare = surgePricingService.estimateFare(
                ride.getPickupLat(), ride.getPickupLng(),
                ride.getDestLat(), ride.getDestLng(),
                trip.getSurgeMultiplier());

        trip.setStatus(TripStatus.COMPLETED);
        trip.setEndedAt(Instant.now());
        trip.setDistanceKm(distanceKm);
        trip.setDurationMin(durationMin);
        trip.setFareAmount(fare);
        trip = tripRepository.save(trip);

        rideService.transitionToCompleted(trip.getRideId());

        Driver driver = driverRepository.findById(trip.getDriverId())
                .orElseThrow(() -> new ResourceNotFoundException("Driver not found"));
        driver.setStatus(DriverStatus.AVAILABLE);
        driverRepository.save(driver);
        driverStateCache.updateStatus(driver.getId(), DriverStatus.AVAILABLE);

        if (driver.getLatitude() != null && driver.getLongitude() != null) {
            matchingService.indexDriverLocation(driver.getId(), driver.getRegion(),
                    driver.getLatitude(), driver.getLongitude());
        }

        TripDto.TripResponse response = tripMapper.toResponse(trip);
        notificationService.publishRideUpdate(trip.getRideId(), "TRIP_ENDED", response);
        notificationService.publishDriverUpdate(trip.getDriverId(), "TRIP_ENDED", Map.of(
                "tripId", tripId, "fare", fare
        ));

        log.info("Trip {} ended. Fare: {}", tripId, fare);
        return response;
    }

    @Transactional
    public TripDto.TripResponse pauseTrip(String tripId) {
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip not found: " + tripId));

        if (trip.getStatus() != TripStatus.IN_PROGRESS) {
            throw new InvalidStateTransitionException("Only in-progress trips can be paused");
        }

        trip.setStatus(TripStatus.PAUSED);
        trip.setPausedAt(Instant.now());
        trip = tripRepository.save(trip);

        notificationService.publishRideUpdate(trip.getRideId(), "TRIP_PAUSED", tripMapper.toResponse(trip));
        return tripMapper.toResponse(trip);
    }

    @Transactional(readOnly = true)
    public TripDto.TripResponse getTrip(String tripId) {
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip not found: " + tripId));
        return tripMapper.toResponse(trip);
    }

    @Transactional(readOnly = true)
    public java.util.Optional<TripDto.TripResponse> getTripByRideId(String rideId) {
        return tripRepository.findByRideId(rideId).map(tripMapper::toResponse);
    }
}
