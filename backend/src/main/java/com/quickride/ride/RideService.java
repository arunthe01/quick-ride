package com.quickride.ride;

import com.quickride.cache.DistributedLockService;
import com.quickride.cache.RideCacheService;
import com.quickride.common.config.QuickRideProperties;
import com.quickride.common.domain.RideStatus;
import com.quickride.common.exception.ConflictException;
import com.quickride.common.exception.InvalidStateTransitionException;
import com.quickride.common.exception.ResourceNotFoundException;
import com.quickride.common.idempotency.IdempotencyService;
import com.quickride.matching.DriverMatchingService;
import com.quickride.notification.NotificationService;
import com.quickride.pricing.SurgePricingService;
import com.quickride.rider.RiderRepository;
import com.quickride.ride.dto.RideDto;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class RideService {

    private static final Logger log = LoggerFactory.getLogger(RideService.class);

    private final RideRepository rideRepository;
    private final RiderRepository riderRepository;
    private final DriverMatchingService matchingService;
    private final SurgePricingService surgePricingService;
    private final NotificationService notificationService;
    private final IdempotencyService idempotencyService;
    private final RideCacheService rideCache;
    private final RideResponseMapper rideMapper;
    private final DistributedLockService lockService;
    private final QuickRideProperties properties;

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
                    .tier(request.getTier())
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
                ride.getRegion(), ride.getPickupLat(), ride.getPickupLng(), ride.getTier());

        if (candidates.isEmpty()) {
            log.warn("No drivers available for ride {}", rideId);
            notificationService.publishRideUpdate(rideId, "NO_DRIVERS",
                    Map.of("message", "No drivers available"));
            return;
        }

        Duration offerTtl = Duration.ofMillis(properties.getOfferTimeoutMs());

        for (String driverId : candidates) {
            if (!lockService.tryLockDriver(driverId, rideId, offerTtl)) {
                continue;
            }

            ride.setAssignedDriverId(driverId);
            ride.setStatus(RideStatus.ASSIGNED);
            ride.setOfferExpiresAt(Instant.now().plus(offerTtl));
            ride = rideRepository.save(ride);

            RideDto.RideResponse response = saveAndNotify(ride, "DRIVER_ASSIGNED");
            notificationService.publishDriverUpdate(driverId, "RIDE_OFFER", Map.of(
                    "rideId", rideId,
                    "pickup", Map.of("lat", ride.getPickupLat(), "lng", ride.getPickupLng()),
                    "offerTimeoutMs", properties.getOfferTimeoutMs()
            ));
            return;
        }

        notificationService.publishRideUpdate(rideId, "NO_DRIVERS",
                Map.of("message", "All nearby drivers are busy"));
    }

    @Transactional
    public void transitionToAccepted(String rideId) {
        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found: " + rideId));

        if (ride.getStatus() != RideStatus.ASSIGNED) {
            throw new InvalidStateTransitionException(
                    "Ride must be ASSIGNED to accept, current: " + ride.getStatus());
        }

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

    private RideDto.RideResponse saveAndNotify(Ride ride, String event) {
        ride = rideRepository.save(ride);
        RideDto.RideResponse response = rideMapper.toResponse(ride);
        rideCache.put(response);
        notificationService.publishRideUpdate(ride.getId(), event, response);
        return response;
    }
}
