package com.quickride.ride;

import com.quickride.cache.RideCacheService;
import com.quickride.common.config.QuickRideProperties;
import com.quickride.common.domain.DriverStatus;
import com.quickride.common.domain.RideStatus;
import com.quickride.common.domain.TripStatus;
import com.quickride.common.domain.VehicleTier;
import com.quickride.common.exception.ConflictException;
import com.quickride.common.exception.InvalidStateTransitionException;
import com.quickride.common.exception.ResourceNotFoundException;
import com.quickride.auth.ForbiddenException;
import com.quickride.cache.DriverStateCache;
import com.quickride.common.idempotency.IdempotencyService;
import com.quickride.driver.Driver;
import com.quickride.driver.DriverRepository;
import com.quickride.matching.DriverMatchingService;
import com.quickride.matching.RideOfferBroadcastService;
import com.quickride.notification.NotificationService;
import com.quickride.pricing.SurgePricingService;
import com.quickride.rider.RiderRepository;
import com.quickride.ride.dto.RideDto;
import com.quickride.trip.Trip;
import com.quickride.trip.TripRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class RideService {

    private static final Logger log = LoggerFactory.getLogger(RideService.class);

    private final RideRepository rideRepository;
    private final RiderRepository riderRepository;
    private final DriverMatchingService matchingService;
    private final RideOfferBroadcastService offerBroadcast;
    private final SurgePricingService surgePricingService;
    private final NotificationService notificationService;
    private final IdempotencyService idempotencyService;
    private final RideCacheService rideCache;
    private final RideResponseMapper rideMapper;
    private final QuickRideProperties properties;
    private final TripRepository tripRepository;
    private final DriverRepository driverRepository;
    private final DriverStateCache driverStateCache;

    @Transactional
    public RideDto.RideResponse createRide(RideDto.CreateRideRequest request, String idempotencyKey) {
        return idempotencyService.execute(idempotencyKey, "RIDE", RideDto.RideResponse.class, () -> {
            if (idempotencyKey != null) {
                rideRepository.findByIdempotencyKey(idempotencyKey).ifPresent(existing -> {
                    throw new ConflictException("Ride already exists for idempotency key");
                });
            }

            var rider = riderRepository.findById(request.getRiderId())
                    .orElseThrow(() -> new ResourceNotFoundException("Rider not found: " + request.getRiderId()));

            double surge = surgePricingService.calculateSurgeMultiplier(
                    rider.getRegion(), request.getPickupLat(), request.getPickupLng());

            Ride ride = Ride.builder()
                    .riderId(request.getRiderId())
                    .pickupLat(request.getPickupLat())
                    .pickupLng(request.getPickupLng())
                    .destLat(request.getDestLat())
                    .destLng(request.getDestLng())
                    .tier(VehicleTier.STANDARD)
                    .paymentMethod(request.getPaymentMethod())
                    .status(RideStatus.MATCHING)
                    .surgeMultiplier(surge)
                    .region(rider.getRegion())
                    .idempotencyKey(idempotencyKey)
                    .build();

            ride = rideRepository.save(ride);
            RideDto.RideResponse response = saveAndNotify(ride, "RIDE_CREATED");
            matchDriverAsync(ride.getId());
            return response;
        });
    }

    @Transactional(readOnly = true)
    public RideDto.RideResponse getRide(String id) {
        return rideCache.get(id).orElseGet(() -> {
            Ride ride = rideRepository.findById(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Ride not found: " + id));
            RideDto.RideResponse response = rideMapper.toResponse(ride);
            rideCache.put(response);
            return response;
        });
    }

    @Async("taskExecutor")
    public void matchDriverAsync(String rideId) {
        try {
            matchDriver(rideId);
        } catch (Exception e) {
            log.error("Failed to match driver for ride {}", rideId, e);
        }
    }

    @Transactional
    public void matchDriver(String rideId) {
        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found: " + rideId));

        if (ride.getStatus() != RideStatus.MATCHING) {
            return;
        }

        List<String> candidates = matchingService.findCandidateDrivers(
                ride.getRegion(), ride.getPickupLat(), ride.getPickupLng());

        if (candidates.isEmpty()) {
            log.warn("No drivers available for ride {}", rideId);
            notificationService.publishRideUpdate(rideId, "NO_DRIVERS",
                    Map.of("message", "No drivers available"));
            return;
        }

        Duration offerTtl = Duration.ofMillis(properties.getOfferTimeoutMs());
        Set<String> notified = new LinkedHashSet<>(candidates);

        offerBroadcast.broadcast(rideId, notified, offerTtl);

        ride.setAssignedDriverId(null);
        ride.setStatus(RideStatus.ASSIGNED);
        ride.setOfferExpiresAt(Instant.now().plus(offerTtl));
        ride = rideRepository.save(ride);

        saveAndNotify(ride, "OFFERS_BROADCAST");

        Map<String, Object> offerPayload = Map.of(
                "rideId", rideId,
                "pickup", Map.of("lat", ride.getPickupLat(), "lng", ride.getPickupLng()),
                "dest", Map.of("lat", ride.getDestLat(), "lng", ride.getDestLng()),
                "offerTimeoutMs", properties.getOfferTimeoutMs(),
                "expiresAt", ride.getOfferExpiresAt().toString());

        for (String driverId : notified) {
            notificationService.publishDriverUpdate(driverId, "RIDE_OFFER", offerPayload);
        }

        log.info("Broadcast ride {} offer to {} drivers: {}", rideId, notified.size(), notified);
    }

    @Transactional
    public void transitionToAccepted(String rideId, String driverId) {
        Ride ride = rideRepository.findByIdForUpdate(rideId)
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found: " + rideId));

        if (ride.getStatus() == RideStatus.ACCEPTED || ride.getStatus() == RideStatus.IN_PROGRESS) {
            if (driverId.equals(ride.getAssignedDriverId())) {
                return;
            }
            throw new ConflictException("Ride already accepted by another driver");
        }

        if (ride.getStatus() != RideStatus.ASSIGNED) {
            throw new InvalidStateTransitionException(
                    "Ride must be ASSIGNED to accept, current: " + ride.getStatus());
        }

        if (ride.getAssignedDriverId() != null && !ride.getAssignedDriverId().equals(driverId)) {
            throw new ConflictException("Ride already accepted by another driver");
        }

        ride.setAssignedDriverId(driverId);
        ride.setStatus(RideStatus.ACCEPTED);
        ride.setOfferExpiresAt(null);
        saveAndNotify(ride, "RIDE_ACCEPTED");
    }

    @Transactional
    public void transitionToInProgress(String rideId) {
        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found: " + rideId));
        ride.setStatus(RideStatus.IN_PROGRESS);
        saveAndNotify(ride, "TRIP_STARTED");
    }

    @Transactional
    public void transitionToCompleted(String rideId) {
        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found: " + rideId));
        ride.setStatus(RideStatus.COMPLETED);
        saveAndNotify(ride, "RIDE_COMPLETED");
    }

    @Transactional
    public RideDto.RideResponse cancelRide(String rideId, String riderId) {
        Ride ride = rideRepository.findByIdForUpdate(rideId)
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found: " + rideId));

        if (!ride.getRiderId().equals(riderId)) {
            throw new ForbiddenException("Cannot cancel another rider's ride");
        }

        if (ride.getStatus() == RideStatus.CANCELLED) {
            return rideMapper.toResponse(ride);
        }

        if (ride.getStatus() == RideStatus.COMPLETED || ride.getStatus() == RideStatus.IN_PROGRESS) {
            throw new InvalidStateTransitionException(
                    "Cannot cancel ride in status: " + ride.getStatus());
        }

        if (ride.getStatus() == RideStatus.ACCEPTED) {
            Trip trip = tripRepository.findByRideId(rideId)
                    .orElseThrow(() -> new ConflictException("Accepted ride has no trip record"));

            if (trip.getStatus() == TripStatus.IN_PROGRESS || trip.getStatus() == TripStatus.PAUSED) {
                throw new InvalidStateTransitionException("Cannot cancel after the trip has started");
            }

            trip.setStatus(TripStatus.CANCELLED);
            tripRepository.save(trip);
            releaseDriverAfterCancel(trip.getDriverId(), rideId);
        } else {
            notifyOfferedDriversCancelled(rideId);
        }

        ride.setStatus(RideStatus.CANCELLED);
        ride.setOfferExpiresAt(null);
        RideDto.RideResponse response = saveAndNotify(ride, "RIDE_CANCELLED");
        log.info("Ride {} cancelled by rider {}", rideId, riderId);
        return response;
    }

    private void releaseDriverAfterCancel(String driverId, String rideId) {
        Driver driver = driverRepository.findById(driverId)
                .orElseThrow(() -> new ResourceNotFoundException("Driver not found: " + driverId));

        driver.setStatus(DriverStatus.AVAILABLE);
        driverRepository.save(driver);
        driverStateCache.updateStatus(driverId, DriverStatus.AVAILABLE);

        if (driver.getLatitude() != null && driver.getLongitude() != null) {
            matchingService.indexDriverLocation(driverId, driver.getRegion(),
                    driver.getLatitude(), driver.getLongitude());
        }

        notificationService.publishDriverUpdate(driverId, "RIDE_CANCELLED", Map.of("rideId", rideId));
    }

    private void notifyOfferedDriversCancelled(String rideId) {
        Set<String> offered = offerBroadcast.getOfferedDrivers(rideId);
        offerBroadcast.clear(rideId);
        for (String driverId : offered) {
            notificationService.publishDriverUpdate(driverId, "RIDE_CANCELLED", Map.of("rideId", rideId));
        }
    }

    /**
     * Clears expired broadcast offers and cancels the ride when nobody accepts in time.
     */
    @Transactional
    public void handleExpiredOffer(String rideId) {
        Ride ride = rideRepository.findByIdForUpdate(rideId).orElse(null);
        if (ride == null || ride.getStatus() != RideStatus.ASSIGNED) {
            return;
        }
        if (ride.getAssignedDriverId() != null) {
            return;
        }
        if (ride.getOfferExpiresAt() == null || ride.getOfferExpiresAt().isAfter(Instant.now())) {
            return;
        }

        Set<String> offeredDrivers = offerBroadcast.getOfferedDrivers(rideId);
        offerBroadcast.clear(rideId);

        for (String driverId : offeredDrivers) {
            notificationService.publishDriverUpdate(driverId, "OFFER_EXPIRED",
                    Map.of("rideId", rideId));
        }

        ride.setOfferExpiresAt(null);
        ride.setStatus(RideStatus.CANCELLED);
        saveAndNotify(ride, "OFFER_EXPIRED");
        log.info("Ride {} offer expired — removed from drivers, ride cancelled", rideId);
    }

    private RideDto.RideResponse saveAndNotify(Ride ride, String event) {
        ride = rideRepository.save(ride);
        RideDto.RideResponse response = rideMapper.toResponse(ride);
        rideCache.put(response);
        notificationService.publishRideUpdate(ride.getId(), event, response);
        return response;
    }
}
