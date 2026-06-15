package com.quickride.driver;

import com.quickride.cache.DistributedLockService;
import com.quickride.cache.DriverStateCache;
import com.quickride.common.config.QuickRideProperties;
import com.quickride.common.domain.DriverStatus;
import com.quickride.common.domain.RideStatus;
import com.quickride.common.domain.TripStatus;
import com.quickride.common.exception.ConflictException;
import com.quickride.common.exception.InvalidStateTransitionException;
import com.quickride.common.exception.ResourceNotFoundException;
import com.quickride.driver.dto.DriverDto;
import com.quickride.matching.DriverMatchingService;
import com.quickride.notification.NotificationService;
import com.quickride.pricing.SurgePricingService;
import com.quickride.ride.Ride;
import com.quickride.ride.RideRepository;
import com.quickride.ride.RideService;
import com.quickride.trip.Trip;
import com.quickride.trip.TripRepository;
import com.quickride.trip.TripResponseMapper;
import com.quickride.trip.dto.TripDto;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class DriverService {

    private static final Logger log = LoggerFactory.getLogger(DriverService.class);

    private final DriverRepository driverRepository;
    private final RideRepository rideRepository;
    private final TripRepository tripRepository;
    private final DriverLocationService locationService;
    private final DriverMatchingService matchingService;
    private final DriverStateCache driverStateCache;
    private final DistributedLockService lockService;
    private final RideService rideService;
    private final NotificationService notificationService;
    private final QuickRideProperties properties;
    private final TripResponseMapper tripMapper;
    private final SurgePricingService surgePricingService;

    public DriverDto.DriverResponse updateLocation(String driverId, DriverDto.LocationUpdateRequest request) {
        return locationService.updateLocation(driverId, request);
    }

    @Transactional
    public DriverDto.DriverResponse goOffline(String driverId) {
        Driver driver = driverRepository.findByIdForUpdate(driverId)
                .orElseThrow(() -> new ResourceNotFoundException("Driver not found: " + driverId));

        if (driver.getStatus() == DriverStatus.ON_TRIP) {
            boolean activeTrip = tripRepository.findFirstByDriverIdAndStatusInOrderByCreatedAtDesc(
                    driverId, List.of(TripStatus.PENDING, TripStatus.IN_PROGRESS, TripStatus.PAUSED)).isPresent();
            if (activeTrip) {
                throw new ConflictException("Cannot go offline while on an active trip");
            }
        }

        driver.setStatus(DriverStatus.OFFLINE);
        driverRepository.save(driver);
        driverStateCache.updateStatus(driverId, DriverStatus.OFFLINE);
        matchingService.removeDriverFromIndex(driverId, driver.getRegion());

        notificationService.publishDriverUpdate(driverId, "DRIVER_OFFLINE", Map.of());
        log.info("Driver {} went offline", driverId);
        return getDriver(driverId);
    }

    @Transactional
    public Trip acceptRide(String driverId, String rideId) {
        Driver driver = driverRepository.findByIdForUpdate(driverId)
                .orElseThrow(() -> new ResourceNotFoundException("Driver not found: " + driverId));

        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found: " + rideId));

        if (!driverId.equals(ride.getAssignedDriverId())) {
            throw new ConflictException("Ride not assigned to this driver");
        }

        // Idempotent retry: already accepted by this driver — return existing trip
        if (ride.getStatus() == RideStatus.ACCEPTED || ride.getStatus() == RideStatus.IN_PROGRESS) {
            return tripRepository.findByRideId(rideId)
                    .orElseThrow(() -> new ConflictException("Ride accepted but trip not found"));
        }
        if (ride.getStatus() != RideStatus.ASSIGNED) {
            throw new InvalidStateTransitionException("Ride is not in ASSIGNED state");
        }
        if (driver.getStatus() != DriverStatus.AVAILABLE) {
            throw new ConflictException("Driver is not available");
        }

        lockService.releaseLock(driverId, rideId);
        driver.setStatus(DriverStatus.ON_TRIP);
        driverRepository.save(driver);
        driverStateCache.updateStatus(driverId, DriverStatus.ON_TRIP);
        matchingService.removeDriverFromIndex(driverId, driver.getRegion());

        rideService.transitionToAccepted(rideId);

        Trip trip = Trip.builder()
                .rideId(rideId)
                .driverId(driverId)
                .status(TripStatus.PENDING)
                .surgeMultiplier(ride.getSurgeMultiplier())
                .build();
        trip = tripRepository.save(trip);

        notificationService.publishDriverUpdate(driverId, "RIDE_ACCEPTED",
                Map.of("rideId", rideId, "tripId", trip.getId()));
        log.info("Driver {} accepted ride {}, trip {}", driverId, rideId, trip.getId());
        return trip;
    }

    @Transactional
    public void declineRide(String driverId, String rideId) {
        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found: " + rideId));

        if (!driverId.equals(ride.getAssignedDriverId())) {
            throw new ConflictException("Ride not assigned to this driver");
        }
        if (ride.getStatus() != RideStatus.ASSIGNED) {
            throw new InvalidStateTransitionException("Ride is not in ASSIGNED state");
        }

        lockService.releaseLock(driverId, rideId);
        driverStateCache.updateStatus(driverId, DriverStatus.AVAILABLE);

        driverRepository.findById(driverId).ifPresent(driver -> {
            driver.setStatus(DriverStatus.AVAILABLE);
            driverRepository.save(driver);
            if (driver.getLatitude() != null && driver.getLongitude() != null) {
                matchingService.indexDriverLocation(driverId, driver.getRegion(),
                        driver.getLatitude(), driver.getLongitude());
            }
        });

        ride.setAssignedDriverId(null);
        ride.setOfferExpiresAt(null);
        ride.setStatus(RideStatus.MATCHING);
        ride.setMatchAttempts(ride.getMatchAttempts() + 1);
        rideRepository.save(ride);

        notificationService.publishDriverUpdate(driverId, "RIDE_DECLINED", Map.of("rideId", rideId));
        rideService.matchDriverAsync(rideId);
    }

    @Transactional(readOnly = true)
    public List<DriverDto.PendingOfferResponse> getPendingOffers(String driverId) {
        driverRepository.findById(driverId)
                .orElseThrow(() -> new ResourceNotFoundException("Driver not found: " + driverId));

        return rideRepository.findByAssignedDriverIdAndStatusOrderByCreatedAtAsc(driverId, RideStatus.ASSIGNED)
                .stream()
                .map(this::toPendingOffer)
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<DriverDto.PendingOfferResponse> getPendingOffer(String driverId) {
        return getPendingOffers(driverId).stream().findFirst();
    }

    private DriverDto.PendingOfferResponse toPendingOffer(Ride ride) {
        DriverDto.PendingOfferResponse offer = new DriverDto.PendingOfferResponse();
        offer.setRideId(ride.getId());
        offer.setPickupLat(ride.getPickupLat());
        offer.setPickupLng(ride.getPickupLng());
        offer.setDestLat(ride.getDestLat());
        offer.setDestLng(ride.getDestLng());
        offer.setTier(ride.getTier().name());
        offer.setEstimatedFare(surgePricingService.estimateFare(
                ride.getPickupLat(), ride.getPickupLng(),
                ride.getDestLat(), ride.getDestLng(),
                ride.getSurgeMultiplier()));
        offer.setOfferTimeoutMs(properties.getOfferTimeoutMs());
        offer.setExpiresAt(ride.getOfferExpiresAt());
        return offer;
    }

    @Transactional(readOnly = true)
    public Optional<TripDto.TripResponse> getActiveTrip(String driverId) {
        driverRepository.findById(driverId)
                .orElseThrow(() -> new ResourceNotFoundException("Driver not found: " + driverId));

        return tripRepository.findFirstByDriverIdAndStatusInOrderByCreatedAtDesc(
                        driverId, java.util.List.of(TripStatus.PENDING, TripStatus.IN_PROGRESS, TripStatus.PAUSED))
                .map(tripMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public DriverDto.DriverResponse getDriver(String driverId) {
        return driverStateCache.get(driverId)
                .map(this::toResponse)
                .orElseGet(() -> {
                    Driver driver = driverRepository.findById(driverId)
                            .orElseThrow(() -> new ResourceNotFoundException("Driver not found: " + driverId));
                    driverStateCache.warmFromDb(driver);
                    return toResponse(driver);
                });
    }

    private DriverDto.DriverResponse toResponse(DriverStateCache.CachedDriverState state) {
        DriverDto.DriverResponse response = new DriverDto.DriverResponse();
        response.setId(state.getDriverId());
        response.setName(state.getName());
        response.setRegion(state.getRegion());
        response.setTier(state.getTier().name());
        response.setStatus(state.getStatus().name());
        response.setLatitude(state.getLatitude());
        response.setLongitude(state.getLongitude());
        return response;
    }

    private DriverDto.DriverResponse toResponse(Driver driver) {
        DriverDto.DriverResponse response = new DriverDto.DriverResponse();
        response.setId(driver.getId());
        response.setName(driver.getName());
        response.setRegion(driver.getRegion());
        response.setTier(driver.getTier().name());
        response.setStatus(driver.getStatus().name());
        response.setLatitude(driver.getLatitude());
        response.setLongitude(driver.getLongitude());
        return response;
    }
}
